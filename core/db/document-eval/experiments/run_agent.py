"""에이전트를 그대로 돌려 정답지의 질문을 묻고, 에이전트가 부른 검색을 모두 모아 채점한다 (#220).

evaluate.py 는 질문을 검색어로 한 번 넣는다. 여기서는 에이전트(진짜 LLM, 진짜 core)가 질문을 읽고
검색어와 조건(설비, 금형, 문서 종류)을 스스로 정해 몇 번이든 찾는다. 정답지의 filters 는 넘기지 않는다.

    cd agent && uv run python -I ../core/db/document-eval/experiments/run_agent.py .. \
        [--base-url http://localhost:8080] [--llm-base-url http://127.0.0.1:8081/v1] [--model Qwen3.8-27B-4bit]

채점 (가를 주 지표로, 나를 참고로. Claude가 정했고 사용자가 바꿀 수 있다)
- 가. 검색 Hit@5: 에이전트가 부른 search_documents 가운데 어느 한 번이라도 상위 5개에 정답 절(core 나 twins)이
  있으면 맞음. 맞은 조각과 접힌 문서를 세는 법은 evaluate.py 와 같다.
- 첫 검색 Hit@5(참고): 첫 번째 검색만 본다. 다시 찾기가 얼마나 보탰는지 견주려는 것이다.
- 나. 인용(참고): 답에 정답 절의 문서(코드나 제목)와 절 이름이 함께 적혀 있으면 맞음. 글자 맞추기라 거칠다.
  답 전문을 결과 파일에 남겨 사람이 다시 본다.
"""

from __future__ import annotations

import argparse
import asyncio
import json
import re
import sys
import time
from datetime import datetime
from pathlib import Path

import httpx
from langchain_core.messages import AIMessage, ToolMessage
from langchain_openai import ChatOpenAI
from pydantic import SecretStr

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))

from evaluate import (  # noqa: E402
    HIT_K,
    QUESTIONS,
    RESULTS_DIR,
    SOURCES,
    check_references,
    covered,
    issue_agent_token,
    load_questions,
    load_sections,
    login,
    questions_fingerprint,
    section_key,
)

from agent.client.mcp_tools import load_tools, read_only  # noqa: E402
from agent.graph.graph import build_graph, start  # noqa: E402

SEARCH = "search_documents"
SKIPPED = "SKIPPED:"
MAX_TOOL_CALLS = 10
# 실제 에이전트에는 없는 상한이다. 생각이 끝나지 않으면 mlxcel 이 한 답을 수십 분 쓰고,
# 부른 쪽을 꺼도 서버는 계속 쓴다(2026-12-31 Q06). 서버가 스스로 멈추게 길이를 막고, 문항마다 시간도 막는다
MAX_OUTPUT_TOKENS = 8192
QUESTION_TIMEOUT_SECONDS = 15 * 60
NUMBER_PREFIX = re.compile(r"^\d+\.\s*")


def main() -> int:
    parser = argparse.ArgumentParser(description="에이전트를 그대로 돌려 문서 검색을 잰다")
    parser.add_argument("repo", type=Path, help="저장소의 맨 위")
    parser.add_argument("--base-url", default="http://localhost:8080")
    parser.add_argument("--llm-base-url", default="http://127.0.0.1:8081/v1")
    parser.add_argument("--model", default="Qwen3.8-27B-4bit")
    parser.add_argument("--label", default="agent")
    parser.add_argument("--only", help="이 문항만 돈다. 쉼표로 나눈다. 예: Q01,Q17")
    parser.add_argument(
        "--no-thinking",
        action="store_true",
        help="Qwen 의 생각 모드를 끈다(chat_template_kwargs enable_thinking false)",
    )
    args = parser.parse_args()
    return asyncio.run(run(args))


async def run(args: argparse.Namespace) -> int:
    repo = args.repo.resolve()
    questions_file = repo / QUESTIONS
    questions = load_questions(questions_file)
    if args.only:
        wanted = set(args.only.split(","))
        questions = [q for q in questions if q["id"] in wanted]
    sections = load_sections(repo / SOURCES)
    check_references(questions, sections)
    titles = load_titles(repo / SOURCES)
    llm_calls: list[dict] = []
    llm = ChatOpenAI(
        model=args.model,
        base_url=args.llm_base_url,
        api_key=SecretStr("local"),
        temperature=0,
        max_tokens=MAX_OUTPUT_TOKENS,
        max_retries=0,
        # ChatOpenAI 의 기본 시간 제한(600초)이 문항 상한(15분)보다 먼저 끊지 않게 한다
        http_async_client=httpx.AsyncClient(
            transport=TimingTransport(httpx.AsyncHTTPTransport(), llm_calls), timeout=QUESTION_TIMEOUT_SECONDS
        ),
        extra_body={"chat_template_kwargs": {"enable_thinking": False}} if args.no_thinking else None,
    )
    human_token = login(args.base_url)

    rows = []
    for question in questions:
        attempts = []
        graph = None
        for _ in range(2):
            llm_calls.clear()
            started = time.monotonic()
            try:
                # 에이전트용 토큰은 실제 1시간이라 문항마다 새로 받는다. 도구 목록을 못 받아도 그 문항만 오류로 센다
                agent_token = issue_agent_token(args.base_url, human_token)
                tools = await load_tools(args.base_url + "/mcp", agent_token)
                # 문서 질문을 재는 것이라 조회 도구만 준다. 변경안을 올리면 core의 시계가 멈춘 채 남는다
                graph = build_graph(llm, read_only(tools), max_tool_calls=MAX_TOOL_CALLS)
                answer = await asyncio.wait_for(
                    start(graph, question["id"], question["question"], MAX_TOOL_CALLS), QUESTION_TIMEOUT_SECONDS
                )
                error = None
            except Exception as e:  # noqa: BLE001 한 문항이 실패해도 나머지를 잰다
                answer, error = None, f"{type(e).__name__}: {e}"[:300]
            elapsed = round(time.monotonic() - started, 1)
            if error is None or error.startswith("TimeoutError"):
                # 시간 초과는 다시 돌아도 또 넘길 것이라 한 번만 센다
                break
            # LLM 서버가 한 번 실패하면(메모리 할당 오류 등) 그 문항만 처음부터 한 번 더 돈다
            attempts.append(error)
        searches = await searches_of(graph, question["id"]) if graph else []
        row = score(question, searches, answer.answer if answer else "", sections, titles)
        row.update(
            elapsed_s=elapsed,
            error=error,
            retried_after=attempts,
            tool_calls=answer.tool_calls if answer else [],
            llm_calls=list(llm_calls),
        )
        rows.append(row)
        print(line(row), flush=True)

    summary = summarize(rows)
    print_summary(summary)
    out = repo / RESULTS_DIR / f"{datetime.now():%Y-%m-%d-%H%M}-{args.label}.json"
    out.write_text(
        json.dumps(
            {
                "label": args.label,
                "model": args.model,
                "thinking": not args.no_thinking,
                "questions_fingerprint": questions_fingerprint(questions_file),
                "summary": summary,
                "rows": rows,
            },
            ensure_ascii=False,
            indent=2,
        )
        + "\n",
        encoding="utf-8",
    )
    print(f"\n결과를 {out.relative_to(repo)} 에 썼습니다")
    return 0


class TimingTransport(httpx.AsyncBaseTransport):
    """LLM 을 부를 때마다 걸린 시간과 토큰 수를 남긴다.

    LangChain 은 Qwen 의 생각 글(reasoning_content)을 버리므로 응답 원문에서 직접 센다. mlxcel 의 usage 에는
    생각 토큰이 따로 없고 completion_tokens 에 섞여 있어, 생각 토큰은 글자 수의 비율로 나눈 추정이다.
    """

    def __init__(self, inner: httpx.AsyncBaseTransport, log: list[dict]) -> None:
        self.inner = inner
        self.log = log

    async def handle_async_request(self, request: httpx.Request) -> httpx.Response:
        started = time.monotonic()
        response = await self.inner.handle_async_request(request)
        body = await response.aread()
        record: dict = {"elapsed_s": round(time.monotonic() - started, 1), "status": response.status_code}
        try:
            data = json.loads(body)
            usage = data.get("usage") or {}
            message = data["choices"][0]["message"]
            reasoning = len(message.get("reasoning_content") or "")
            visible = len(message.get("content") or "") + len(json.dumps(message.get("tool_calls") or []))
            completion = usage.get("completion_tokens") or 0
            record.update(
                prompt_tokens=usage.get("prompt_tokens"),
                completion_tokens=completion,
                reasoning_chars=reasoning,
                visible_chars=visible,
                reasoning_tokens_est=round(completion * reasoning / (reasoning + visible)) if reasoning else 0,
                finish_reason=data["choices"][0].get("finish_reason"),
            )
        except ValueError, KeyError, IndexError, TypeError:
            pass
        self.log.append(record)
        headers = [
            (k, v) for k, v in response.headers.items() if k.lower() not in ("content-encoding", "content-length")
        ]
        return httpx.Response(response.status_code, headers=headers, content=body, request=request)

    async def aclose(self) -> None:
        await self.inner.aclose()


def load_titles(source_dir: Path) -> dict[str, str]:
    titles = {}
    for path in source_dir.rglob("*.md"):
        text = path.read_text(encoding="utf-8")
        code = re.search(r"^document_code: (.+)$", text, re.MULTILINE)
        title = re.search(r"^title: (.+)$", text, re.MULTILINE)
        if code and title:
            titles[code.group(1).strip()] = title.group(1).strip().strip('"')
    return titles


async def searches_of(graph, thread_id: str) -> list[dict]:
    """대화 기록에서 search_documents 를 부른 인자와 돌려받은 조각을 차례대로 꺼낸다."""
    snapshot = await graph.aget_state({"configurable": {"thread_id": thread_id}})
    messages = snapshot.values.get("messages", [])
    args_by_id = {}
    for m in messages:
        if isinstance(m, AIMessage):
            for call in m.tool_calls:
                args_by_id[call["id"]] = call["args"]
    searches = []
    for m in messages:
        # 도구 호출 상한에 걸려 부르지 않은 것(SKIPPED)은 검색으로 세지 않는다. 불렀다가 실패한 것은 센다
        if isinstance(m, ToolMessage) and m.name == SEARCH and not m.text.startswith(SKIPPED):
            searches.append(
                {"arguments": args_by_id.get(m.tool_call_id, {}), "error": m.status == "error", "hits": hits_of(m)}
            )
    return searches


def hits_of(message: ToolMessage) -> list[dict]:
    if message.status == "error":
        return []
    for payload in (getattr(message, "artifact", None), message.text):
        if isinstance(payload, dict) and "structured_content" in payload:
            payload = payload["structured_content"]
        if isinstance(payload, str):
            try:
                payload = json.loads(payload)
            except json.JSONDecodeError:
                continue
        if isinstance(payload, dict) and "results" in payload:
            return payload["results"]
    return []


def score(question: dict, searches: list[dict], answer: str, sections: dict, titles: dict[str, str]) -> dict:
    row = {
        "id": question["id"],
        "group": question["group"],
        "question": question["question"],
        "answer": answer,
        "searches": [
            {
                "arguments": s["arguments"],
                "error": s["error"],
                "top": [f"{h['documentCode']}/{h['sectionLabel']}" for h in s["hits"][:10]],
            }
            for s in searches
        ],
    }
    core = question.get("core") or {}
    if not core:
        row["answerable"] = False
        return row
    accepted = {section_key(core["document"], core["section"])}
    accepted |= {section_key(t["document"], t["section"]) for t in question.get("twins") or []}

    def rank_in(search: dict) -> int | None:
        found = [covered(h, sections) for h in search["hits"]]
        return next((i + 1 for i, keys in enumerate(found) if keys & accepted), None)

    ranks = [rank_in(s) for s in searches]
    hit_calls = [i + 1 for i, r in enumerate(ranks) if r is not None and r <= HIT_K]
    row.update(
        answerable=True,
        search_count=len(searches),
        ranks=ranks,
        hit=bool(hit_calls),
        hit_on_call=hit_calls[0] if hit_calls else None,
        first_hit=bool(ranks) and ranks[0] is not None and ranks[0] <= HIT_K,
        cited=any(cites(answer, doc, label, titles) for doc, label in accepted),
    )
    return row


def cites(answer: str, document: str, label: str, titles: dict[str, str]) -> bool:
    names = [document] + ([titles[document]] if document in titles else [])
    plain = NUMBER_PREFIX.sub("", label)
    return any(n in answer for n in names) and (label in answer or (len(plain) >= 4 and plain in answer))


def summarize(rows: list[dict]) -> dict:
    scored = [r for r in rows if r.get("answerable")]
    n = len(scored) or 1
    counts = sorted(r["search_count"] for r in scored)
    return {
        "n": len(scored),
        "hit_at_5_any_search": round(sum(r["hit"] for r in scored) / n, 3),
        "hit_at_5_first_search": round(sum(r["first_hit"] for r in scored) / n, 3),
        "cited": round(sum(r["cited"] for r in scored) / n, 3),
        "no_search": sum(1 for r in scored if r["search_count"] == 0),
        "median_searches": counts[len(counts) // 2] if counts else 0,
        "errors": [r["id"] for r in rows if r.get("error")],
        "median_elapsed_s": sorted(r["elapsed_s"] for r in rows)[len(rows) // 2] if rows else 0,
        "llm": llm_totals(rows),
    }


def llm_totals(rows: list[dict]) -> dict:
    calls = [c for r in rows for c in r.get("llm_calls", [])]
    return {
        "calls": len(calls),
        "seconds": round(sum(c["elapsed_s"] for c in calls), 1),
        "prompt_tokens": sum(c.get("prompt_tokens") or 0 for c in calls),
        "completion_tokens": sum(c.get("completion_tokens") or 0 for c in calls),
        "reasoning_tokens_est": sum(c.get("reasoning_tokens_est") or 0 for c in calls),
    }


def line(row: dict) -> str:
    if not row.get("answerable"):
        return f"  {row['id']} 근거 없음 문항, 검색 {len(row['searches'])}번, {row['elapsed_s']}초{llm_line(row)}"
    mark = "O" if row["hit"] else "X"
    where = f"{row['hit_on_call']}번째 검색에서" if row["hit"] else ""
    cite = "인용 O" if row["cited"] else "인용 X"
    error = f" 오류 {row['error']}" if row.get("error") else ""
    return (
        f"  {row['id']} {mark} {where} 검색 {row['search_count']}번 {cite} {row['elapsed_s']}초{error}{llm_line(row)}"
    )


def llm_line(row: dict) -> str:
    t = llm_totals([row])
    return (
        f" | LLM {t['calls']}번 {t['seconds']}초, 읽음 {t['prompt_tokens']}, 씀 {t['completion_tokens']}"
        f"(생각 추정 {t['reasoning_tokens_est']})"
    )


def print_summary(s: dict) -> None:
    print(
        f"\n{s['n']}문항: 검색 Hit@5(어느 검색이든) {s['hit_at_5_any_search']}, "
        f"첫 검색 Hit@5 {s['hit_at_5_first_search']}, 인용(참고) {s['cited']}"
    )
    print(
        f"  검색을 안 한 문항 {s['no_search']}, 검색 횟수 중앙값 {s['median_searches']}, "
        f"걸린 시간 중앙값 {s['median_elapsed_s']}초, 오류 {s['errors'] or '없음'}"
    )


if __name__ == "__main__":
    sys.exit(main())
