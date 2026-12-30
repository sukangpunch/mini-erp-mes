"""이름을 뺀 임베딩을 core 를 고치지 않고 흉내 낸다 (#218).

사내 문서 조각은 임베딩할 글("제목 > 절 이름" + 본문)에서 설비, 금형, 지그, 품목 이름을 지우고 다시 임베딩한다.
법령은 이름이 없으므로 DB 의 좌표를 그대로 쓴다. 질문도 같은 규칙으로 이름을 지운 경우와 지우지 않은 경우를 견준다.

    # chunks.jsonl: 법령이 아닌 조각을 한 줄에 하나씩 뽑은 것. document_chunk 와 document(설비, 금형 코드를 이어)에서
    # {doc, type, title, sec, content, eq, mold, defect} 를 JSON_OBJECT 로 뽑는다
    uv run --no-project --with pyyaml --with numpy python -I core/db/document-eval/experiments/simulate_name_free.py . chunks.jsonl

DB 비밀번호는 환경 변수 APP_USER, APP_USER_PASSWORD 에서 읽고 찍지 않는다.
"""

import json
import os
import re
import subprocess
import sys
import urllib.request
from pathlib import Path

import numpy as np
import yaml

REPO, CHUNKS = sys.argv[1], sys.argv[2]
MODEL = "bge-m3-mlx-fp16"
SPLIT = re.compile(r" \(\d+/\d+\)$")

PRODUCT = r"(?:윈드실드 )?(?:사이드 몰딩|휠아치 몰딩|루프랙 커버|벨트라인 몰딩|필러 커버|그릴 몰딩)(?: V\d)?(?: (?:LH|RH|좌|우))?(?: 성형품)?"
# \\b 는 한글도 글자로 보아 "M-WA1-RH를", "eq05가"를 놓친다. 영문, 숫자, 붙임표만 경계로 본다
B = r"(?<![A-Za-z0-9-])"
E = r"(?![A-Za-z0-9-])"
CODE = rf"{B}(?:J-)?[FSMJ]-[A-Z]{{2}}\d(?:-(?:LH|RH))?{E}|{B}(?:eq|as)\d{{2}}{E}|\d+호기"
NAMES = re.compile(f"{CODE}|{PRODUCT}")
EQUIPMENT = re.compile(rf"{B}((?:eq|as)\d{{2}}){E}")
MOLD = re.compile(rf"{B}(M-[A-Z]{{2}}\d(?:-(?:LH|RH))?){E}")


def strip_names(text):
    return re.sub(r"[ \t]{2,}", " ", NAMES.sub(" ", text)).strip()


def embed(texts):
    out = []
    for i in range(0, len(texts), 32):
        body = json.dumps({"model": MODEL, "input": texts[i : i + 32]}).encode()
        req = urllib.request.Request(
            "http://127.0.0.1:8081/v1/embeddings", data=body, headers={"Content-Type": "application/json"}
        )
        with urllib.request.urlopen(req, timeout=300) as r:
            data = sorted(json.loads(r.read())["data"], key=lambda d: d["index"])
        out += [d["embedding"] for d in data]
    v = np.array(out, dtype=np.float32)
    return v / np.linalg.norm(v, axis=1, keepdims=True)


def sqlplus_output(result):
    """접속이나 SQL이 실패하면 빈 결과로 채점하지 않고 멈춘다. SQL*Plus 는 SQL 오류를 stdout 에 쓴다."""
    if result.returncode != 0 or re.search(r"^(ORA|SP2)-\d+", result.stdout, re.MULTILINE):
        raise SystemExit("법령 조회에 실패했습니다:\n" + (result.stdout + result.stderr)[-500:])
    return result.stdout


def law_rows(qvec, limit=1500):
    """법령 조각만 DB 에서 질문 좌표와의 거리로 받는다."""
    vec = "[" + ",".join(f"{x:.7f}" for x in qvec) + "]"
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
  WHERE d.document_type = 'LAW' AND d.embedding_model = '{MODEL}'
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
            rows.append({"doc": cols[0], "sec": SPLIT.sub("", cols[1].strip()), "dist": float(cols[2]), "type": "LAW"})
    return rows


chunks = [
    json.loads(line) for line in Path(CHUNKS).read_text(encoding="utf-8").splitlines() if line.strip().startswith("{")
]
for c in chunks:
    c["sec_key"] = SPLIT.sub("", c["sec"])
orig_doc = embed([f"{c['title']} > {c['sec']}\n{c['content']}" for c in chunks])
free_doc = embed([strip_names(f"{c['title']} > {c['sec']}\n{c['content']}") for c in chunks])
questions = [
    q
    for q in yaml.safe_load(Path(f"{REPO}/core/db/document-eval/questions.yaml").read_text(encoding="utf-8"))[
        "questions"
    ]
    if q.get("core")
]


def passes(c, f):
    if "documentType" in f and c["type"] != f["documentType"]:
        return False
    if "equipmentCode" in f and c["eq"] not in (None, f["equipmentCode"]):
        return False
    if "moldCode" in f and c["mold"] not in (None, f["moldCode"]):
        return False
    return not ("defectTypeCode" in f and c["defect"] not in (None, f["defectTypeCode"]))


def ranked(qtext, doc_vectors, filters):
    qv = embed([qtext])[0]
    dist = 1 - doc_vectors @ qv
    rows = [
        {"doc": c["doc"], "sec": c["sec_key"], "dist": float(d)} for c, d in zip(chunks, dist) if passes(c, filters)
    ]
    if filters.get("documentType", "LAW") == "LAW":
        rows += law_rows(qv)
    return sorted(rows, key=lambda r: r["dist"])


def rank_of(rows, q):
    acc = {(q["core"]["document"], SPLIT.sub("", q["core"]["section"]))}
    acc |= {(t["document"], SPLIT.sub("", t["section"])) for t in q.get("twins") or []}
    return next((i + 1 for i, r in enumerate(rows) if (r["doc"], r["sec"]) in acc), None)


def with_code_filters(q):
    """질문에 적힌 설비, 금형 코드를 조건으로 옮긴다. 조건이 이미 있으면 그대로 둔다."""
    f = dict(q.get("filters") or {})
    eq, mold = EQUIPMENT.findall(q["question"]), MOLD.findall(q["question"])
    if len(set(eq)) == 1 and "equipmentCode" not in f:
        f["equipmentCode"] = eq[0]
    if len(set(mold)) == 1 and "moldCode" not in f:
        f["moldCode"] = mold[0]
    return f


variants = {
    "기준선": lambda q: ranked(q["question"], orig_doc, q.get("filters") or {}),
    "질문만 이름 지움": lambda q: ranked(strip_names(q["question"]), orig_doc, q.get("filters") or {}),
    "문서만 이름 뺌": lambda q: ranked(q["question"], free_doc, q.get("filters") or {}),
    "문서와 질문 모두": lambda q: ranked(strip_names(q["question"]), free_doc, q.get("filters") or {}),
    "모두 + 코드를 조건으로": lambda q: ranked(strip_names(q["question"]), free_doc, with_code_filters(q)),
}
for name, run in variants.items():
    ranks = {q["id"]: rank_of(run(q), q) for q in questions}
    n = len(ranks)
    hit = sum(1 for r in ranks.values() if r and r <= 5) / n
    mrr = sum(1 / r for r in ranks.values() if r and r <= 10) / n
    print(f"{name:14} Hit@5 {hit:.2f}  MRR@10 {mrr:.3f}  " + " ".join(f"{k[1:]}:{v or '-'}" for k, v in ranks.items()))
