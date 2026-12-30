"""조각마다 예상 질문을 붙이는 길(E, doc2query)을 core 를 고치지 않고 흉내 낸다 (#218).

사람의 말과 문서의 말이 멀어 질문 쪽을 고쳐서는 닿지 않았다. 원문을 보는 LLM 이 조각마다 "현장 사람이 이 절을 찾을 때 할 질문"을
만들어 함께 임베딩하면 문서 쪽에서 다리를 놓을 수 있는지 본다. 사내 문서만 한다. 법령은 DB 의 좌표를 그대로 쓴다.
지금의 core 처럼 같은 틀의 같은 절을 접고(DOC-12), 접힌 문서는 본문이 대표와 같을 때만 맞음으로 센다.

    uv run --no-project --with pyyaml --with numpy python -I \\
        core/db/document-eval/experiments/simulate_doc2query.py . chunks.jsonl [--questions 이전에 만든 질문.yaml]

chunks.jsonl 은 simulate_name_free.py 와 같다. 만든 질문은 results/{날짜}-doc2query-{모델}.yaml 에 남겨 다시 쓸 수 있다.
DB 비밀번호는 환경 변수 APP_USER, APP_USER_PASSWORD 에서 읽고 찍지 않는다.
"""

import argparse
import hashlib
import json
import os
import re
import subprocess
import urllib.request
from datetime import datetime
from pathlib import Path

import numpy as np
import yaml

EMBED_MODEL = "bge-m3-mlx-fp16"
BASE = "http://127.0.0.1:8081"
SPLIT = re.compile(r" \(\d+/\d+\)$")
FOLDED = {"EQUIPMENT_MANUAL", "WORK_STANDARD"}
PER_CHUNK = 5

PROMPT = """너는 자동차 외장 플라스틱 부품(사출성형과 조립) 공장의 현장을 잘 안다.
아래는 사내 문서의 한 절이다. 반장, 작업자, 설비 보전, 품질 담당, 생산기술 담당이 이 절의 내용이 필요할 때 실제로 할 법한 질문을 {n}개 쓴다.
- 문서의 표현을 그대로 베끼지 말고 현장 사람이 말하듯 쓴다. 현장에서 흔히 쓰는 줄임말과 외래어도 섞는다.
- 상황(무엇이 일어났고 무엇을 해 봤는지)을 담은 질문과 짧은 질문을 섞는다.
- 한 줄에 질문 하나만 쓰고 번호나 설명을 붙이지 않는다.

문서: {title}
절: {section}
본문:
{content}"""


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("repo", type=Path)
    parser.add_argument("chunks", type=Path)
    parser.add_argument("--questions", type=Path, help="이전에 만든 예상 질문. 주면 LLM 을 부르지 않는다")
    parser.add_argument("--llm", default="Qwen3.8-27B-4bit")
    args = parser.parse_args()

    chunks = [json.loads(line) for line in args.chunks.read_text(encoding="utf-8").splitlines() if line.startswith("{")]
    for c in chunks:
        c["embed_text"] = f"{c['title']} > {c['sec']}\n{c['content']}"
        # 틀로 찍어 낸 문서는 본문이 같으므로 절 이름과 본문이 같으면 질문을 한 번만 만든다
        c["gen_key"] = hashlib.sha1(f"{c['sec']}\n{c['content']}".encode()).hexdigest()

    generated = load_or_generate(args, chunks)

    orig = embed([c["embed_text"] for c in chunks])
    appended = embed([c["embed_text"] + "\n예상 질문:\n" + "\n".join(generated[c["gen_key"]]) for c in chunks])
    owner, texts = [], []
    for i, c in enumerate(chunks):
        for q in generated[c["gen_key"]]:
            owner.append(i)
            texts.append(q)
    question_vectors = embed(texts)
    owner_arr = np.array(owner)

    questions = yaml.safe_load((args.repo / "core/db/document-eval/questions.yaml").read_text(encoding="utf-8"))[
        "questions"
    ]
    questions = [q for q in questions if q.get("core")]
    sections = {(c["doc"], c["sec"]): c["content"] for c in chunks}

    def internal_distances(qv: np.ndarray, mode: str) -> np.ndarray:
        if mode == "appended":
            return 1 - appended @ qv
        d = 1 - orig @ qv
        if mode == "separate":
            qd = 1 - question_vectors @ qv
            best = np.full(len(chunks), np.inf)
            np.minimum.at(best, owner_arr, qd)
            d = np.minimum(d, best)
        return d

    for mode, name in (
        ("orig", "지금 core (접기)"),
        ("appended", "(가) 본문 뒤에 붙임"),
        ("separate", "(나) 질문마다 좌표"),
    ):
        ranks = {}
        for q in questions:
            qv = embed([q["question"]])[0]
            f = q.get("filters") or {}
            rows = [
                {"doc": c["doc"], "type": c["type"], "sec": c["sec"], "content": c["content"], "dist": float(d)}
                for c, d in zip(chunks, internal_distances(qv, mode), strict=True)
                if passes(c, f)
            ]
            if f.get("documentType", "LAW") == "LAW":
                rows += law_rows(qv)
            rows.sort(key=lambda r: r["dist"])
            ranks[q["id"]] = rank_of(core_results(rows), q, sections)
        n = len(ranks)
        hit = sum(1 for r in ranks.values() if r and r <= 5) / n
        mrr = sum(1 / r for r in ranks.values() if r and r <= 10) / n
        print(
            f"{name:16} Hit@5 {hit:.2f}  MRR@10 {mrr:.3f}  " + " ".join(f"{k[1:]}:{v or '-'}" for k, v in ranks.items())
        )


def load_or_generate(args, chunks) -> dict[str, list[str]]:
    if args.questions:
        return yaml.safe_load(args.questions.read_text(encoding="utf-8"))["questions"]
    generated: dict[str, list[str]] = {}
    unique = {c["gen_key"]: c for c in chunks}
    for n, (key, c) in enumerate(unique.items(), 1):
        prompt = PROMPT.format(n=PER_CHUNK, title=c["title"], section=c["sec"], content=c["content"])
        generated[key] = chat(args.llm, prompt)[:PER_CHUNK]
        print(f"[{n}/{len(unique)}] {c['doc']} {c['sec']}: {generated[key][:2]}", flush=True)
    out = args.repo / "core/db/document-eval/results" / f"{datetime.now():%Y-%m-%d-%H%M}-doc2query-{args.llm}.yaml"
    out.write_text(
        yaml.safe_dump(
            {"model": args.llm, "prompt": PROMPT, "questions": generated},
            allow_unicode=True,
            sort_keys=False,
            width=1000,
        ),
        encoding="utf-8",
    )
    print(f"예상 질문을 {out} 에 썼습니다", flush=True)
    return generated


def chat(model: str, prompt: str) -> list[str]:
    body = {
        "model": model,
        "messages": [{"role": "user", "content": prompt}],
        "temperature": 0,
        "max_tokens": 1024,
        "chat_template_kwargs": {"enable_thinking": False},
    }
    req = urllib.request.Request(
        BASE + "/v1/chat/completions",
        data=json.dumps(body, ensure_ascii=False).encode(),
        headers={"Content-Type": "application/json"},
    )
    with urllib.request.urlopen(req, timeout=600) as r:
        text = json.loads(r.read())["choices"][0]["message"]["content"]
    text = re.sub(r"<think>.*?</think>", "", text, flags=re.DOTALL)
    lines = [re.sub(r"^\s*(?:[-*]|\d+[.)])\s*", "", line).strip().strip('"') for line in text.splitlines()]
    return [line for line in lines if line]


def embed(texts: list[str]) -> np.ndarray:
    out = []
    for i in range(0, len(texts), 32):
        body = json.dumps({"model": EMBED_MODEL, "input": texts[i : i + 32]}).encode()
        req = urllib.request.Request(BASE + "/v1/embeddings", data=body, headers={"Content-Type": "application/json"})
        with urllib.request.urlopen(req, timeout=300) as r:
            data = sorted(json.loads(r.read())["data"], key=lambda d: d["index"])
        out += [d["embedding"] for d in data]
    v = np.array(out, dtype=np.float32)
    return v / np.linalg.norm(v, axis=1, keepdims=True)


def passes(c: dict, f: dict) -> bool:
    if "documentType" in f and c["type"] != f["documentType"]:
        return False
    if "equipmentCode" in f and c["eq"] not in (None, f["equipmentCode"]):
        return False
    if "moldCode" in f and c["mold"] not in (None, f["moldCode"]):
        return False
    return not ("defectTypeCode" in f and c["defect"] not in (None, f["defectTypeCode"]))


def law_rows(qv: np.ndarray, limit: int = 1500) -> list[dict]:
    vec = "[" + ",".join(f"{x:.7f}" for x in qv) + "]"
    parts = [vec[i : i + 2000] for i in range(0, len(vec), 2000)]
    plsql = "\n || ".join("TO_CLOB('" + p + "')" for p in parts)
    sql = f"""
SET PAGESIZE 0 LINESIZE 32767 FEEDBACK OFF HEADING OFF TRIMSPOOL ON
VARIABLE qv CLOB
BEGIN
  :qv := {plsql};
END;
/
SELECT document_code || CHR(9) || section_label || CHR(9) || TO_CHAR(dist, 'FM0.000000') FROM (
  SELECT d.document_code, c.section_label, c.chunk_id,
         VECTOR_DISTANCE(c.embedding, TO_VECTOR(:qv, 1024, FLOAT32), COSINE) AS dist
  FROM document_chunk c JOIN document d ON d.document_id = c.document_id
  WHERE d.document_type = 'LAW' AND d.embedding_model = '{EMBED_MODEL}'
  ORDER BY dist, c.chunk_id FETCH FIRST {limit} ROWS ONLY
);
EXIT
"""
    login = f"{os.environ['APP_USER']}/{os.environ['APP_USER_PASSWORD']}@//localhost:1521/FREEPDB1"
    out = subprocess.run(
        ["docker", "exec", "-i", "mini-erp-mes-oracle-1", "bash", "-c", "sqlplus -S -L /nolog"],
        check=False,
        input=f"CONNECT {login}\n{sql}",
        capture_output=True,
        text=True,
        timeout=120,
    )
    out = sqlplus_output(out)
    rows = []
    for line in out.splitlines():
        cols = line.split("\t")
        if len(cols) == 3:
            rows.append(
                {"doc": cols[0], "type": "LAW", "sec": cols[1].strip(), "content": None, "dist": float(cols[2])}
            )
    return rows


def core_results(rows: list[dict], limit: int = 10) -> list[dict]:
    """core 의 DocumentService 처럼 가까운 50개를 접고, limit 개를 못 채우면 네 배로 넓혀 다시 접는다."""
    pool = 50
    while True:
        folded = fold(rows[:pool])
        if len(folded) >= limit or pool >= len(rows):
            return folded[:limit]
        pool *= 4


def fold(rows: list[dict]) -> list[dict]:
    """core 의 DocumentSectionFolder 와 같은 규칙(DOC-12). 종류, 절 이름, 본문이 모두 같을 때만 접는다."""
    groups: dict = {}
    for i, r in enumerate(rows):
        key = (r["type"], r["sec"], r["content"]) if r["type"] in FOLDED else i
        if key in groups:
            groups[key]["sameSectionIn"].append(r["doc"])
        else:
            groups[key] = {**r, "sameSectionIn": []}
    return list(groups.values())


def rank_of(groups: list[dict], q: dict, sections: dict) -> int | None:
    def key(d, s):
        return d, SPLIT.sub("", s)

    accepted = {key(q["core"]["document"], q["core"]["section"])}
    accepted |= {key(t["document"], t["section"]) for t in q.get("twins") or []}
    for i, g in enumerate(groups):
        covered = {key(g["doc"], g["sec"])}
        # 접힌 문서는 본문이 대표와 같을 때만 맞음(2026-12-30에 사용자가 정함)
        covered |= {
            key(d, g["sec"])
            for d in g["sameSectionIn"]
            if (d, g["sec"]) in sections and sections[(d, g["sec"])] == sections.get((g["doc"], g["sec"]))
        }
        if covered & accepted:
            return i + 1
    return None


def sqlplus_output(result: subprocess.CompletedProcess) -> str:
    """접속이나 SQL이 실패하면 빈 결과로 채점하지 않고 멈춘다. SQL*Plus 는 SQL 오류를 stdout 에 쓴다."""
    if result.returncode != 0 or re.search(r"^(ORA|SP2)-\d+", result.stdout, re.MULTILINE):
        raise SystemExit("법령 조회에 실패했습니다:\n" + (result.stdout + result.stderr)[-500:])
    return result.stdout


if __name__ == "__main__":
    main()
