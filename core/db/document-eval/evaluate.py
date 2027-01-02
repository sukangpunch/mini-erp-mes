"""문서 검색 정답지로 core 의 search_documents 를 재고 Hit@5 와 MRR@10 을 낸다 (#218).

에이전트가 실제로 쓰는 길 그대로 부른다. 사람으로 로그인해 에이전트용 토큰을 받고, 그 토큰으로
/mcp 의 search_documents 도구를 부른다. 돌리려면 core, Oracle, 임베딩 서버가 떠 있고 원문이 넣어져 있어야 한다.

    uv run --no-project --with pyyaml python -I core/db/document-eval/evaluate.py . [--base-url http://localhost:8080]

로그인에는 사람의 아이디와 비밀번호가 필요하다. 환경 변수 MINIERP_LOGIN_ID, MINIERP_PASSWORD 에서
읽고, 없으면 묻는다. 비밀번호와 받은 토큰은 화면에 찍지 않는다.

지표 (docs/plan/agent-slice-3b.md "평가에서 정한 것")
- 맞은 조각: 문서 코드가 같고 절 이름이 같은 조각. 긴 절이 " (1/2)" 처럼 나뉘어도 같은 절로 센다.
  질문에 twins 가 있으면 core 와 twins 중 어느 것이든 맞은 조각이다.
- 순위: 맞은 조각이 처음 나온 자리(1부터). 10개 안에 없으면 없음.
- 접힌 문서(sameSectionIn)는 그 절의 본문이 대표와 똑같을 때만 맞은 조각으로 센다(2026-12-30에 사용자가 정함).
- Hit@5 = (1/N) x 합(순위 <= 5 이면 1, 아니면 0). N 은 근거 없음을 뺀 문항 수다.
- MRR@10 = (1/N) x 합(순위가 있으면 1/순위, 없으면 0).
- Recall@5(참고) = 상위 5개에 든 정답 절(core 와 extra) 수 / 정답 절 수. 문항마다 내고 평균한다.
- 근거 없음 문항은 점수에서 빼고 1등의 거리만 적는다.

시험용 정답지(heldout.yaml)는 --heldout 으로 잰다. 전체와 묶음별 점수만 찍고, 문항별 순위와 거리는
화면에도 결과 파일에도 남기지 않는다. 근거 없음의 1등 거리도 문항 id 없이 묶어서만 적는다(2027-01-02에 사용자가 정함).
"""

from __future__ import annotations

import argparse
import getpass
import hashlib
import json
import os
import re
import sys
import time
import urllib.error
import urllib.request
from datetime import datetime
from pathlib import Path

import yaml

QUESTIONS = Path("core/db/document-eval/questions.yaml")
HELDOUT = Path("core/db/document-eval/heldout.yaml")
SOURCES = Path("core/documents")
RESULTS_DIR = Path("core/db/document-eval/results")
LOGIN_PATH = "/api/auth/login"
AGENT_TOKEN_PATH = "/api/auth/agent-token"
MCP_PATH = "/mcp"
TOOL = "search_documents"
FETCH = 10
HIT_K = 5
TIMEOUT_SECONDS = 120
SPLIT_SUFFIX = re.compile(r" \(\d+/\d+\)$")


def main() -> int:
    parser = argparse.ArgumentParser(description="문서 검색 정답지로 search_documents 를 잰다")
    parser.add_argument("repo", type=Path, help="저장소의 맨 위")
    parser.add_argument("--base-url", default="http://localhost:8080")
    parser.add_argument("--label", default="baseline", help="결과 파일 이름에 붙일 말. 예: baseline, reranker")
    parser.add_argument("--compare", type=Path, help="견줄 이전 결과 파일. 정답지의 지문이 다르면 견주지 않는다")
    parser.add_argument(
        "--queries",
        type=Path,
        help="질문 대신 넣을 검색어 파일(experiments/rewrite_queries.py 의 결과). 조건과 정답지는 그대로 둔다",
    )
    parser.add_argument(
        "--questions",
        type=Path,
        help="정답지 대신 이 파일로 잰다. 원문이 바뀌어 정답 절을 옮겨 보는 임시 사본에 쓴다",
    )
    parser.add_argument(
        "--heldout",
        action="store_true",
        help="시험용 정답지(heldout.yaml)로 잰다. 점수만 보이고 문항별 결과는 남기지 않는다",
    )
    args = parser.parse_args()
    if args.heldout and (args.questions or args.queries):
        raise SystemExit("--heldout 은 --questions, --queries 와 함께 쓰지 않는다")

    questions_file = args.repo / HELDOUT if args.heldout else args.questions or args.repo / QUESTIONS
    label = f"heldout-{args.label}" if args.heldout else args.label
    questions = load_questions(questions_file)
    # 시험용 문항(H-)을 --questions 로 넘기면 문항별 결과가 새므로 막는다. 사본도 같이 막으려고 번호로 본다
    if not args.heldout and any(str(q["id"]).startswith("H-") for q in questions):
        raise SystemExit("시험용 문항(H-)은 --heldout 으로만 잰다")
    sections = load_sections(args.repo / SOURCES)
    check_references(questions, sections)
    fingerprint = questions_fingerprint(questions_file)
    previous = load_previous(args.compare, fingerprint) if args.compare else None
    queries = load_queries(args.queries) if args.queries else {}
    human_token = login(args.base_url)
    agent_token = issue_agent_token(args.base_url, human_token)
    mcp = McpClient(args.base_url + MCP_PATH, agent_token)
    mcp.initialize()

    rows = []
    for question in questions:
        started = time.monotonic()
        hits, expanded = mcp.search(queries.get(question["id"], question["question"]), question.get("filters") or {})
        elapsed_ms = round((time.monotonic() - started) * 1000)
        row = score(question, hits, elapsed_ms, sections)
        if question["id"] in queries:
            row["query"] = queries[question["id"]]
        if expanded:
            row["expandedTerms"] = expanded
        rows.append(row)

    summary = summarize(rows)
    if args.heldout:
        summary = hide_rows(summary)
        rows = []
    print_report(summary, rows)
    if previous:
        print_comparison(previous, summary, rows)
    out = write_result(args.repo, label, fingerprint, summary, rows, args.queries)
    print(f"\n결과를 {out} 에 썼습니다")
    return 0


def load_questions(path: Path) -> list[dict]:
    questions = yaml.safe_load(path.read_text(encoding="utf-8"))["questions"]
    empty = [q["id"] for q in questions if not q.get("question")]
    if empty:
        raise SystemExit(f"질문이 비어 있는 문항이 있습니다: {', '.join(empty)}")
    return questions


def questions_fingerprint(path: Path) -> str:
    """정답지 파일의 지문. 문항을 고치면 바뀌어 전후 숫자를 섞어 견주지 않게 한다."""
    return hashlib.sha256(path.read_bytes()).hexdigest()[:12]


def load_previous(path: Path, fingerprint: str) -> dict:
    previous = json.loads(path.read_text(encoding="utf-8"))
    if previous.get("questions_fingerprint") != fingerprint:
        raise SystemExit(
            f"정답지가 이전 결과와 다릅니다 ({previous.get('questions_fingerprint')} → {fingerprint}). "
            "문항을 고쳤으면 기준선부터 다시 잽니다"
        )
    return previous


def print_comparison(previous: dict, summary: dict, rows: list[dict]) -> None:
    before, after = previous["summary"]["overall"], summary["overall"]
    print(f"\n이전({previous['label']})과 견줌")
    for key, name in (("hit_at_5", "Hit@5"), ("mrr_at_10", "MRR@10"), ("recall_at_5", "Recall@5")):
        print(f"  {name:9} {before[key]} → {after[key]} ({after[key] - before[key]:+.3f})")
    if not rows:
        print("\n묶음별")
        for group, m in summary["by_group"].items():
            b = previous["summary"]["by_group"].get(group, {})
            if "hit_at_5" in b:
                print(f"  {group:18} Hit@5 {b['hit_at_5']} → {m['hit_at_5']} ({m['hit_at_5'] - b['hit_at_5']:+.3f})")
        return
    old = {r["id"]: r for r in previous["rows"]}
    changed = []
    for r in rows:
        o = old.get(r["id"])
        if not r["answerable"] or not o:
            continue
        if o["hit"] != r["hit"] or o["rank"] != r["rank"]:
            mark = (
                "틀림 → 맞음" if r["hit"] and not o["hit"] else "맞음 → 틀림" if o["hit"] and not r["hit"] else "순위만"
            )
            changed.append(f"  {r['id']} {mark} (순위 {o['rank'] or '10 밖'} → {r['rank'] or '10 밖'})")
    print("\n".join(changed) if changed else "  문항별로 바뀐 것 없음")


def load_queries(path: Path) -> dict[str, str]:
    data = yaml.safe_load(path.read_text(encoding="utf-8"))
    return {item["id"]: item["query"] for item in data["queries"]}


def load_sections(source_dir: Path) -> dict[tuple[str, str], str]:
    """원문의 (문서 코드, 절 이름) → 절의 본문. 정답지가 가리키는 절이 있는지, 접힌 절이 대표와 같은지 볼 때 쓴다."""
    sections = {}
    for path in sorted(source_dir.rglob("*.md")):
        text = path.read_text(encoding="utf-8")
        code = re.search(r"^document_code: (.+)$", text, re.MULTILINE)
        if not code:
            continue
        for label, body in re.findall(r"^## (.+?)\n(.*?)(?=^## |\Z)", text, re.MULTILINE | re.DOTALL):
            sections[(code.group(1).strip(), label.strip())] = body.strip()
    return sections


def check_references(questions: list[dict], sections: dict[tuple[str, str], str]) -> None:
    """원문의 절 이름이 바뀌어 정답지가 없는 절을 가리키면 재기 전에 멈춘다."""
    missing = []
    for q in questions:
        refs = ([q["core"]] if q.get("core") else []) + list(q.get("extra") or []) + list(q.get("twins") or [])
        missing += [
            f"{q['id']} {r['document']} {r['section']}"
            for r in refs
            if section_key(r["document"], r["section"]) not in sections
        ]
    if missing:
        raise SystemExit("정답지가 원문에 없는 절을 가리킵니다:\n  " + "\n  ".join(missing))


def section_key(document: str, section: str) -> tuple[str, str]:
    return document, SPLIT_SUFFIX.sub("", section.strip())


def covered(hit: dict, sections: dict[tuple[str, str], str]) -> set[tuple[str, str]]:
    """한 줄이 덮는 절. 대표의 절에 더해, 접힌 문서(sameSectionIn) 가운데 본문이 대표와 똑같은 절도 덮는다고 센다.
    에이전트가 실제로 받은 본문이 정답과 같을 때만 맞음으로 치려는 것이다(2026-12-30에 사용자가 정함)."""
    key = section_key(hit["documentCode"], hit["sectionLabel"])
    keys = {key}
    for code in hit.get("sameSectionIn") or []:
        other = (code, key[1])
        if other in sections and sections.get(other) == sections.get(key):
            keys.add(other)
    return keys


def score(question: dict, hits: list[dict], elapsed_ms: int, sections: dict[tuple[str, str], str]) -> dict:
    found = [covered(h, sections) for h in hits]
    top = [
        {"rank": i + 1, "document": h["documentCode"], "section": h["sectionLabel"], "distance": float(h["distance"])}
        for i, h in enumerate(hits)
    ]
    row = {
        "id": question["id"],
        "group": question["group"],
        "question": question["question"],
        "filtered": bool(question.get("filters")),
        "source": question.get("source"),
        "elapsed_ms": elapsed_ms,
        "top": top,
    }
    core = question.get("core") or {}
    if not core:
        row["answerable"] = False
        row["top1_distance"] = top[0]["distance"] if top else None
        return row

    accepted = {section_key(core["document"], core["section"])}
    accepted |= {section_key(t["document"], t["section"]) for t in question.get("twins") or []}
    rank = next((i + 1 for i, keys in enumerate(found) if keys & accepted), None)

    gold = [core] + list(question.get("extra") or [])
    gold_keys = {section_key(g["document"], g["section"]) for g in gold}
    in_top = gold_keys & set().union(*found[:HIT_K])
    row.update(
        answerable=True,
        rank=rank,
        hit=rank is not None and rank <= HIT_K,
        reciprocal_rank=1 / rank if rank else 0.0,
        recall=len(in_top) / len(gold_keys),
    )
    return row


def summarize(rows: list[dict]) -> dict:
    scored = [r for r in rows if r["answerable"]]

    def metrics(items: list[dict]) -> dict:
        n = len(items)
        if n == 0:
            return {"n": 0}
        return {
            "n": n,
            "hit_at_5": round(sum(r["hit"] for r in items) / n, 3),
            "mrr_at_10": round(sum(r["reciprocal_rank"] for r in items) / n, 3),
            "recall_at_5": round(sum(r["recall"] for r in items) / n, 3),
        }

    groups = sorted({r["group"] for r in scored}, key=[r["group"] for r in scored].index)
    return {
        "overall": metrics(scored),
        "by_group": {g: metrics([r for r in scored if r["group"] == g]) for g in groups},
        "by_filter": {
            "filtered": metrics([r for r in scored if r["filtered"]]),
            "unfiltered": metrics([r for r in scored if not r["filtered"]]),
        },
        "no_answer_top1_distance": {r["id"]: r["top1_distance"] for r in rows if not r["answerable"]},
        "answerable_top1_distance": sorted(r["top"][0]["distance"] for r in scored if r["top"]),
        "median_elapsed_ms": sorted(r["elapsed_ms"] for r in rows)[len(rows) // 2],
    }


def hide_rows(summary: dict) -> dict:
    """시험용은 문항 id 가 붙은 숫자를 지운다. 근거 없음의 1등 거리는 id 없이 작은 순으로만 남긴다."""
    hidden = dict(summary)
    hidden["no_answer_top1_distance"] = sorted(d for d in summary["no_answer_top1_distance"].values() if d is not None)
    return hidden


def print_report(summary: dict, rows: list[dict]) -> None:
    o = summary["overall"]
    print(f"전체 {o['n']}문항: Hit@5 {o['hit_at_5']}, MRR@10 {o['mrr_at_10']}, Recall@5(참고) {o['recall_at_5']}")
    print("\n묶음별 (참고 숫자)")
    for group, m in summary["by_group"].items():
        print(f"  {group:18} {m['n']}문항  Hit@5 {m['hit_at_5']}  MRR@10 {m['mrr_at_10']}")
    print("\n조건 유무")
    for name, m in summary["by_filter"].items():
        if m["n"]:
            print(f"  {name:18} {m['n']}문항  Hit@5 {m['hit_at_5']}  MRR@10 {m['mrr_at_10']}")
    if not rows:
        print("\n문항별 결과는 시험용이라 보이지 않습니다")
        print(f"근거 없음 1등 거리(작은 순) {summary['no_answer_top1_distance']}")
    else:
        print("\n문항별")
    for r in rows:
        if r["answerable"]:
            mark = "O" if r["hit"] else "X"
            rank = r["rank"] if r["rank"] else "10 밖"
            print(f"  {r['id']} {mark} 순위 {rank}")
        else:
            print(f"  {r['id']} 근거 없음, 1등 거리 {r['top1_distance']}")
    print(f"\n검색 한 번의 시간(가운데 값) {summary['median_elapsed_ms']}ms")


def write_result(
    repo: Path, label: str, fingerprint: str, summary: dict, rows: list[dict], queries: Path | None
) -> Path:
    out_dir = repo / RESULTS_DIR
    out_dir.mkdir(parents=True, exist_ok=True)
    stamp = datetime.now().strftime("%Y-%m-%d-%H%M")
    out = out_dir / f"{stamp}-{label}.json"
    out.write_text(
        json.dumps(
            {
                "label": label,
                "questions_fingerprint": fingerprint,
                "queries_file": str(queries) if queries else None,
                "summary": summary,
                "rows": rows,
            },
            ensure_ascii=False,
            indent=2,
        )
        + "\n",
        encoding="utf-8",
    )
    return out.relative_to(repo)


def login(base_url: str) -> str:
    login_id = os.environ.get("MINIERP_LOGIN_ID") or input("로그인 아이디: ")
    password = os.environ.get("MINIERP_PASSWORD") or getpass.getpass("비밀번호: ")
    status, body, _ = post_json(base_url + LOGIN_PATH, {"loginId": login_id, "password": password}, {})
    if status != 200:
        raise SystemExit(f"로그인하지 못했습니다 ({status} {body.get('code', '')})")
    return str(body["accessToken"])


def issue_agent_token(base_url: str, human_token: str) -> str:
    status, body, _ = post_json(base_url + AGENT_TOKEN_PATH, {}, {"Authorization": f"Bearer {human_token}"})
    if status != 200:
        raise SystemExit(f"에이전트용 토큰을 받지 못했습니다 ({status} {body.get('code', '')})")
    return str(body["accessToken"])


class McpClient:
    """Streamable HTTP 로 MCP 서버를 부른다. 답은 JSON 이거나 SSE(data: 줄) 다."""

    def __init__(self, url: str, token: str) -> None:
        self.url = url
        self.headers = {"Authorization": f"Bearer {token}", "Accept": "application/json, text/event-stream"}
        self.next_id = 1

    def initialize(self) -> None:
        result = self.call(
            "initialize",
            {
                "protocolVersion": "2025-06-18",
                "capabilities": {},
                "clientInfo": {"name": "document-eval", "version": "1"},
            },
        )
        if "protocolVersion" in result:
            self.headers["MCP-Protocol-Version"] = result["protocolVersion"]
        post_json(self.url, {"jsonrpc": "2.0", "method": "notifications/initialized"}, self.headers)

    def search(self, query: str, filters: dict) -> tuple[list[dict], list[str]]:
        """찾은 조각과, core 가 현장 말 때문에 덧붙인 문서 말(DOC-15)."""
        arguments = {"query": query, "limit": FETCH, **filters}
        result = self.call("tools/call", {"name": TOOL, "arguments": arguments})
        if result.get("isError"):
            raise SystemExit(f"검색 도구가 오류를 돌려줬습니다: {result.get('content')}")
        payload = result.get("structuredContent")
        if payload is None:
            payload = json.loads(result["content"][0]["text"])
        return payload["results"], payload.get("expandedTerms", [])

    def call(self, method: str, params: dict) -> dict:
        message = {"jsonrpc": "2.0", "id": self.next_id, "method": method, "params": params}
        self.next_id += 1
        status, body, headers = post_json(self.url, message, self.headers)
        if status != 200:
            raise SystemExit(f"MCP 의 {method} 가 실패했습니다 ({status} {body})")
        session = headers.get("Mcp-Session-Id")
        if session:
            self.headers["Mcp-Session-Id"] = session
        if "error" in body:
            raise SystemExit(f"MCP 의 {method} 가 오류를 돌려줬습니다: {body['error']}")
        return body["result"]


def post_json(url: str, payload: dict, headers: dict) -> tuple[int, dict, dict]:
    all_headers = {"Content-Type": "application/json", **headers}
    data = json.dumps(payload, ensure_ascii=False).encode("utf-8")
    req = urllib.request.Request(url, data=data, method="POST", headers=all_headers)
    try:
        with urllib.request.urlopen(req, timeout=TIMEOUT_SECONDS) as response:
            return (
                response.status,
                parse_body(response.read(), response.headers.get("Content-Type", "")),
                dict(response.headers),
            )
    except urllib.error.HTTPError as error:
        return error.code, parse_body(error.read(), error.headers.get("Content-Type", "")), dict(error.headers)
    except urllib.error.URLError as error:
        raise SystemExit(f"core 에 닿지 못했습니다: {error.reason}") from None


def parse_body(raw: bytes, content_type: str) -> dict:
    text = raw.decode("utf-8", "replace")
    if not text.strip():
        return {}
    if "text/event-stream" in content_type:
        events = [line[5:].strip() for line in text.splitlines() if line.startswith("data:")]
        for event in reversed(events):
            if event:
                return json.loads(event)
        return {}
    try:
        return json.loads(text)
    except json.JSONDecodeError:
        return {"body": text[:500]}


if __name__ == "__main__":
    sys.exit(main())
