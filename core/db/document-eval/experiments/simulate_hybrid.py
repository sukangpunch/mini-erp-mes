"""낱말 검색(BM25)을 의미 검색에 섞는 길(하이브리드)을 core 를 고치지 않고 흉내 낸다 (#220).

질문과 문서의 낱말이 겹치는데도 좌표가 멀어 놓치는 정답이 있는지 본다. 사내 문서는 좌표를 다시 만들고("제목 > 절 이름" + 본문,
지금 core 와 같다), 법령은 DB 의 좌표를 쓴다. 낱말 검색은 모든 조각(법령 포함)의 제목, 절 이름, 본문을 낱말로 나눠 파이썬에서 센다.
한국어는 형태소 분석기 없이 한글 덩어리를 두 글자씩 겹쳐 자르고(바이그램), 영문과 숫자는 덩어리째 쓴다.
두 줄을 RRF(순위의 역수를 더함, k=60)로 섞은 뒤 지금 core 처럼 접는다(DOC-12).

    uv run --no-project --with pyyaml --with numpy python -I \\
        core/db/document-eval/experiments/simulate_hybrid.py . chunks.jsonl

chunks.jsonl 은 simulate_name_free.py 와 같다(법령이 아닌 조각). 법령 조각의 글은 DB 에서 읽는다.
DB 비밀번호는 환경 변수 APP_USER, APP_USER_PASSWORD 에서 읽고 찍지 않는다.
"""

import argparse
import json
import math
import os
import re
import subprocess
import sys
import time
import urllib.error
import urllib.request
from collections import Counter
from pathlib import Path

import numpy as np
import yaml

# python -I 는 스크립트의 폴더를 찾는 곳에 넣지 않는다. 옆의 흉내와 같은 접기, 채점을 쓰려고 직접 넣는다
sys.path.insert(0, str(Path(__file__).resolve().parent))
from simulate_doc2query import (
    core_results,
    embed,
    law_rows,
    passes,
    rank_of,
    sqlplus_output,
)

RRF_K = 60
RERANK_POOL = 50
RERANK_MAX_TOKENS = 512
BM25_K1 = 1.2
BM25_B = 0.75
ASCII = re.compile(r"[A-Za-z0-9][A-Za-z0-9.\-]*")
HANGUL = re.compile(r"[가-힣]+")


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("repo", type=Path)
    parser.add_argument("chunks", type=Path)
    parser.add_argument(
        "--text-table",
        action="append",
        default=[],
        help="낱말 검색을 파이썬 대신 이 Oracle Text 실험 테이블(chunk_id, body)에서 받는다. 여러 번 줄 수 있다",
    )
    parser.add_argument(
        "--law-when-asked",
        action="store_true",
        help="DOC-13 흉내. 조건에 documentType LAW 가 있을 때만 법령을 후보에 넣는다",
    )
    parser.add_argument(
        "--questions",
        type=Path,
        help="정답지 대신 이 파일로 잰다(조건을 바꿔 보는 임시 사본)",
    )
    parser.add_argument(
        "--glossary",
        type=Path,
        help="현장 말 용어집(field_words.yaml). 주면 질문에 현장 말이 있을 때 문서 말을 덧붙여 찾는다",
    )
    parser.add_argument(
        "--rerank",
        help="리랭커 모델 이름(Hugging Face). 주면 접은 후보 50개를 다시 줄 세운다",
    )
    parser.add_argument(
        "--llm-rerank",
        type=int,
        metavar="N",
        help="섞기 + 리랭커의 상위 N개를 로컬 LLM(생각 끔)이 한 번 더 줄 세운다. --rerank 가 있어야 한다",
    )
    args = parser.parse_args()
    if args.llm_rerank and not args.rerank:
        parser.error("--llm-rerank 는 --rerank 와 함께 준다")

    internal = [
        json.loads(line) for line in args.chunks.read_text(encoding="utf-8").splitlines() if line.startswith("{")
    ]
    laws = law_chunks()
    vectors = embed_retry([f"{c['title']} > {c['sec']}\n{c['content']}" for c in internal])
    everything = internal + laws
    bm25 = Bm25([f"{c['title']} {c['sec']} {c['content']}" for c in everything])

    questions_file = args.questions or args.repo / "core/db/document-eval/questions.yaml"
    questions = yaml.safe_load(questions_file.read_text(encoding="utf-8"))["questions"]
    # 시험용 문항(H-)은 문항별 결과를 보이지 않으므로 이 실험에 넣지 않는다
    if any(str(q["id"]).startswith("H-") for q in questions):
        raise SystemExit("시험용 문항(H-)은 evaluate.py --heldout 으로만 잰다")
    questions = [q for q in questions if q.get("core")]
    expanded: set[str] = set()
    if args.glossary:
        glossary = load_glossary(args.glossary)
        for q in questions:
            added = expansions(glossary, q["question"])
            if added:
                print(f"{q['id']} 넓힘: {', '.join(added)}")
                q["question"] = f"{q['question']} ({' '.join(added)})"
                expanded.add(q["id"])
    sections = {(c["doc"], c["sec"]): c["content"] for c in everything}
    law_content = {(c["doc"], c["sec"]): c["content"] for c in laws}
    titles = {c["doc"]: c["title"] for c in everything}

    # 리랭커를 올리기 전에 질문의 좌표를 모두 받아 둔다. 둘이 함께 메모리를 쓰면 임베딩 서버가 늦어 504 를 돌려준다
    question_vectors = embed_retry([q["question"] for q in questions])
    reranker = load_reranker(args.rerank)
    results: dict[str, dict] = {
        "dense": {},
        "bm25": {},
        "rrf": {},
        "dense+rerank": {},
        "rrf+rerank": {},
        "rrf+rerank+llm": {},
    }
    llm_log: list[dict] = []
    by_key = {(c["doc"], c["sec"]): c for c in everything}
    for t in args.text_table:
        results[f"text:{t}"] = {}
        results[f"rrf:{t}"] = {}
    for q, qv in zip(questions, question_vectors, strict=True):
        f = q.get("filters") or {}
        dense = [
            {
                "doc": c["doc"],
                "type": c["type"],
                "sec": c["sec"],
                "content": c["content"],
                "dist": float(d),
            }
            for c, d in zip(internal, 1 - vectors @ qv, strict=True)
            if passes(c, f)
        ]
        law_allowed = f.get("documentType") == "LAW" if args.law_when_asked else f.get("documentType", "LAW") == "LAW"
        if law_allowed:
            dense += [{**r, "content": law_content.get((r["doc"], r["sec"]))} for r in law_rows(qv)]
        dense.sort(key=lambda r: r["dist"])

        scores = bm25.scores(q["question"])
        sparse = [
            {
                "doc": c["doc"],
                "type": c["type"],
                "sec": c["sec"],
                "content": c["content"],
                "score": s,
            }
            for c, s in zip(everything, scores, strict=True)
            if s > 0 and passes(c, f) and (c["type"] != "LAW" or law_allowed)
        ]
        sparse.sort(key=lambda r: -r["score"])

        fused = rrf(dense, sparse)
        for name, rows in (("dense", dense), ("bm25", sparse), ("rrf", fused)):
            results[name][q["id"]] = (
                rank_of(core_results(rows), q, sections),
                rank_of(core_results(rows, limit=50), q, sections),
            )
        for t in args.text_table:
            text = [
                {**by_key[k], "score": 0.0}
                for k in oracle_text_keys(t, q["question"])
                if k in by_key and passes(by_key[k], f) and (by_key[k]["type"] != "LAW" or law_allowed)
            ]
            for name, rows in ((f"text:{t}", text), (f"rrf:{t}", rrf(dense, text))):
                results[name][q["id"]] = (
                    rank_of(core_results(rows), q, sections),
                    rank_of(core_results(rows, limit=50), q, sections),
                )
        if reranker:
            for name, rows in (("dense+rerank", dense), ("rrf+rerank", fused)):
                pool = core_results(rows, limit=RERANK_POOL)
                reranked = rerank(reranker, q["question"], pool, titles)
                results[name][q["id"]] = (
                    rank_of(reranked[:10], q, sections),
                    rank_of(reranked, q, sections),
                )
                if name == "rrf+rerank" and args.llm_rerank:
                    head = reranked[: args.llm_rerank]
                    started = time.monotonic()
                    order, raw = llm_order(q["question"], head, titles)
                    seconds = round(time.monotonic() - started, 1)
                    reordered = [head[i] for i in order] + [g for i, g in enumerate(head) if i not in order]
                    reordered += reranked[args.llm_rerank :]
                    results["rrf+rerank+llm"][q["id"]] = (
                        rank_of(reordered[:10], q, sections),
                        rank_of(reordered, q, sections),
                    )
                    llm_log.append({"id": q["id"], "seconds": seconds, "order": [i + 1 for i in order], "raw": raw})
                    print(f"{q['id']} LLM {seconds}초: {raw}", flush=True)

    labels = {
        "dense": "지금 core (의미만)",
        "bm25": "낱말만 (BM25)",
        "rrf": "섞기 (RRF k=60)",
        "dense+rerank": "의미만 + 리랭커",
        "rrf+rerank": "섞기 + 리랭커",
        "rrf+rerank+llm": f"섞기 + 리랭커 + LLM 상위 {args.llm_rerank}",
    }
    for t in args.text_table:
        labels[f"text:{t}"] = f"Oracle Text만 {t}"
        labels[f"rrf:{t}"] = f"섞기 {t}"
    for name, label in labels.items():
        ranks = results[name]
        if not ranks:
            continue
        n = len(ranks)
        hit = sum(1 for r, _ in ranks.values() if r and r <= 5) / n
        mrr = sum(1 / r for r, _ in ranks.values() if r and r <= 10) / n
        in50 = sum(1 for _, r in ranks.values() if r) / n
        print(
            f"{label:18} Hit@5 {hit:.2f}  MRR@10 {mrr:.3f}  50위 안 {in50:.2f}  "
            + " ".join(f"{k[1:]}:{r50 or '-'}" for k, (_, r50) in ranks.items())
        )
        if expanded:
            for part, ids in (("넓힌 문항", expanded), ("나머지", set(ranks) - expanded)):
                h = sum(1 for i in ids if ranks[i][0] and ranks[i][0] <= 5)
                print(f"{'':18}   {part} {len(ids)}개: Hit@5 {h}/{len(ids)}")
    if llm_log:
        out = args.repo / "core/db/document-eval/results" / f"{time.strftime('%Y-%m-%d-%H%M')}-llm-rerank.json"
        seconds = sorted(r["seconds"] for r in llm_log)
        out.write_text(
            json.dumps(
                {
                    "model": LLM_MODEL,
                    "top_n": args.llm_rerank,
                    "glossary": str(args.glossary) if args.glossary else None,
                    "median_seconds": seconds[len(seconds) // 2],
                    "ranks": {k: v[0] for k, v in results["rrf+rerank+llm"].items()},
                    "rows": llm_log,
                },
                ensure_ascii=False,
                indent=2,
            ),
            encoding="utf-8",
        )
        print(f"LLM 시간 중앙값 {seconds[len(seconds) // 2]}초, {out} 에 썼습니다")


LLM_BASE = "http://127.0.0.1:8081"
LLM_MODEL = "Qwen3.8-27B-4bit"
LLM_SNIPPET_CHARS = 400
LLM_SYSTEM = (
    "너는 사출성형과 조립 공장의 문서 검색을 돕는다. 현장 질문 하나와 문서 조각 후보 목록을 받는다. "
    "질문에 답하는 근거가 직접 적힌 조각을 골라, 가장 알맞은 것부터 번호를 쉼표로만 나열한다. "
    "최대 10개까지 쓰고, 다른 말은 쓰지 않는다. 예: 3, 1, 7"
)


def llm_order(question: str, head: list[dict], titles: dict) -> tuple[list[int], str]:
    """후보를 번호와 함께 보여 주고 LLM이 고른 번호 순서(0부터)를 돌려준다. 못 읽은 번호는 버린다."""
    lines = []
    for i, g in enumerate(head, 1):
        body = re.sub(r"\s+", " ", g["content"] or "")[:LLM_SNIPPET_CHARS]
        lines.append(f"[{i}] {titles[g['doc']]} > {g['sec']}\n{body}")
    body = {
        "model": LLM_MODEL,
        "messages": [
            {"role": "system", "content": LLM_SYSTEM},
            {"role": "user", "content": f"질문: {question}\n\n후보:\n" + "\n\n".join(lines)},
        ],
        "temperature": 0,
        "max_tokens": 64,
        "chat_template_kwargs": {"enable_thinking": False},
    }
    req = urllib.request.Request(
        LLM_BASE + "/v1/chat/completions",
        data=json.dumps(body, ensure_ascii=False).encode(),
        headers={"Content-Type": "application/json"},
    )
    with urllib.request.urlopen(req, timeout=600) as response:
        raw = json.loads(response.read())["choices"][0]["message"]["content"] or ""
    raw = re.sub(r"<think>.*?</think>", "", raw, flags=re.DOTALL).strip()
    order: list[int] = []
    for n in re.findall(r"\d+", raw):
        i = int(n) - 1
        if 0 <= i < len(head) and i not in order:
            order.append(i)
    return order, raw


def load_glossary(path: Path) -> list[tuple[re.Pattern, list[str]]]:
    """용어집의 말마다 맞추는 식을 만든다. 한글은 앞이 한글이나 숫자가 아닐 때, 영어는 낱말 단위로 맞춘다."""
    out = []
    for e in yaml.safe_load(path.read_text(encoding="utf-8"))["entries"]:
        parts = []
        for w in e["words"]:
            if HANGUL.search(w):
                parts.append(r"(?<![가-힣0-9])" + re.escape(w))
            else:
                parts.append(r"(?<![A-Za-z])" + re.escape(w) + r"(?![A-Za-z])")
        out.append((re.compile("|".join(parts), re.IGNORECASE), e["expand"]))
    return out


def expansions(glossary: list[tuple[re.Pattern, list[str]]], question: str) -> list[str]:
    """질문에 맞는 문서 말을 모은다. 질문에 이미 있는 말은 덧붙이지 않는다. N호기는 eqNN 으로 바꿔 덧붙인다."""
    added: list[str] = []
    for pattern, words in glossary:
        if pattern.search(question):
            added += [w for w in words if w not in question and w not in added]
    for n in re.findall(r"(?<![0-9])(\d{1,2})호기", question):
        code = f"eq{int(n):02d}"
        if code not in question and code not in added:
            added.append(code)
    return added


def embed_retry(texts: list[str], attempts: int = 4) -> np.ndarray:
    """임베딩 서버가 모델을 다시 올리는 동안 504 를 돌려줄 때가 있어 잠시 기다렸다 다시 부른다."""
    for n in range(attempts):
        try:
            return embed(texts)
        except urllib.error.HTTPError as e:
            if e.code != 504 or n == attempts - 1:
                raise
            time.sleep(10 * (n + 1))
    raise AssertionError("닿지 않는다")


def load_reranker(name: str | None):
    if not name:
        return None
    from sentence_transformers import CrossEncoder

    return CrossEncoder(name, max_length=RERANK_MAX_TOKENS)


def rerank(model, question: str, pool: list[dict], titles: dict) -> list[dict]:
    """접은 뒤의 후보를 질문과 한 쌍씩 읽혀 다시 줄 세운다. 접힌 문서(sameSectionIn)는 대표를 따라간다."""
    pairs = [(question, f"{titles[g['doc']]} > {g['sec']}\n{g['content'] or ''}") for g in pool]
    scores = model.predict(pairs, batch_size=16)
    order = sorted(range(len(pool)), key=lambda i: -float(scores[i]))
    return [pool[i] for i in order]


def rrf(dense: list[dict], sparse: list[dict]) -> list[dict]:
    """두 줄의 순위로만 섞는다. 거리와 점수는 단위가 달라 더할 수 없다."""
    score: dict = {}
    row: dict = {}
    for rows in (dense, sparse):
        for rank, r in enumerate(rows, 1):
            key = (r["doc"], r["sec"])
            score[key] = score.get(key, 0.0) + 1 / (RRF_K + rank)
            row.setdefault(key, r)
    return [row[k] for k in sorted(score, key=lambda k: -score[k])]


def tokens(text: str) -> list[str]:
    out = [t.lower() for t in ASCII.findall(text)]
    for word in HANGUL.findall(text):
        out += [word] if len(word) == 1 else [word[i : i + 2] for i in range(len(word) - 1)]
    return out


class Bm25:
    def __init__(self, docs: list[str]) -> None:
        self.tfs = [Counter(tokens(d)) for d in docs]
        self.lengths = [sum(tf.values()) for tf in self.tfs]
        self.avg = sum(self.lengths) / len(self.lengths)
        df: Counter = Counter()
        for tf in self.tfs:
            df.update(tf.keys())
        n = len(docs)
        self.idf = {t: math.log(1 + (n - c + 0.5) / (c + 0.5)) for t, c in df.items()}

    def scores(self, query: str) -> list[float]:
        terms = [t for t in set(tokens(query)) if t in self.idf]
        out = []
        for tf, length in zip(self.tfs, self.lengths, strict=True):
            s = 0.0
            for t in terms:
                f = tf.get(t, 0)
                if f:
                    s += self.idf[t] * f * (BM25_K1 + 1) / (f + BM25_K1 * (1 - BM25_B + BM25_B * length / self.avg))
            out.append(s)
        return out


def oracle_text_query(question: str, bigram: bool) -> str:
    """질문의 낱말마다 중괄호로 감싸(연산자로 읽히지 않게) ACCUM 으로 잇는다. 여러 낱말이 맞을수록 점수가 커진다.
    본문을 두 글자씩 잘라 넣은 테이블에는 질문도 같은 규칙으로 잘라 묻는다."""
    if bigram:
        words = list(dict.fromkeys(tokens(question)))
    else:
        words = [re.sub(r"[^0-9A-Za-z가-힣\-]", "", w) for w in question.split()]
    return " ACCUM ".join("{" + w + "}" for w in words if w)


def oracle_text_keys(table: str, question: str, limit: int = 300) -> list[tuple[str, str]]:
    query = oracle_text_query(question, bigram="bigram" in table).replace("'", "''")
    sql = f"""
SET PAGESIZE 0 LINESIZE 32767 FEEDBACK OFF HEADING OFF TRIMSPOOL ON
SELECT d.document_code || CHR(9) || c.section_label FROM (
  SELECT chunk_id, SCORE(1) AS s FROM {table} WHERE CONTAINS(body, '{query}', 1) > 0
  ORDER BY s DESC, chunk_id FETCH FIRST {limit} ROWS ONLY
) t JOIN document_chunk c ON c.chunk_id = t.chunk_id JOIN document d ON d.document_id = c.document_id
ORDER BY t.s DESC, t.chunk_id;
EXIT
"""
    out = sqlplus_output(run_sqlplus(sql))
    return [tuple(line.split("\t")) for line in out.splitlines() if "\t" in line]


def run_sqlplus(sql: str) -> subprocess.CompletedProcess:
    login = f"{os.environ['APP_USER']}/{os.environ['APP_USER_PASSWORD']}@//localhost:1521/FREEPDB1"
    return subprocess.run(
        [
            "docker",
            "exec",
            "-i",
            "mini-erp-mes-oracle-1",
            "bash",
            "-c",
            "sqlplus -S -L /nolog",
        ],
        check=False,
        input=f"CONNECT {login}\n{sql}",
        capture_output=True,
        text=True,
        timeout=120,
    )


def law_chunks() -> list[dict]:
    sql = """
SET PAGESIZE 0 LINESIZE 32767 LONG 1000000 LONGCHUNKSIZE 32767 FEEDBACK OFF HEADING OFF TRIMSPOOL ON
SELECT JSON_OBJECT('doc' VALUE d.document_code, 'type' VALUE d.document_type, 'title' VALUE d.title,
                   'sec' VALUE c.section_label, 'content' VALUE c.content RETURNING CLOB)
FROM document_chunk c JOIN document d ON d.document_id = c.document_id
WHERE d.document_type = 'LAW'
ORDER BY c.chunk_id;
EXIT
"""
    login = f"{os.environ['APP_USER']}/{os.environ['APP_USER_PASSWORD']}@//localhost:1521/FREEPDB1"
    out = subprocess.run(
        [
            "docker",
            "exec",
            "-i",
            "mini-erp-mes-oracle-1",
            "bash",
            "-c",
            "sqlplus -S -L /nolog",
        ],
        check=False,
        input=f"CONNECT {login}\n{sql}",
        capture_output=True,
        text=True,
        timeout=120,
    )
    rows = [json.loads(line) for line in sqlplus_output(out).splitlines() if line.startswith("{")]
    if not rows:
        raise SystemExit("법령 조각을 읽지 못했습니다")
    for r in rows:
        r.update(eq=None, mold=None, defect=None)
    return rows


if __name__ == "__main__":
    main()
