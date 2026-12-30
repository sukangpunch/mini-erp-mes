"""같은 절 접기의 두 방식을 코드 변경 없이 흉내 낸다.

DB 에서 질문마다 가까운 조각 50개를 받고, (a) 내용이 똑같은 조각 접기, (b) 같은 절 이름 접기를 적용해 상위 5개를 다시 채점한다.
DB 비밀번호는 환경 변수 APP_USER, APP_USER_PASSWORD 에서 읽고 찍지 않는다.
"""

import json
import os
import re
import subprocess
import sys
import urllib.request
from pathlib import Path

import yaml

REPO = sys.argv[1]
POOL = int(os.environ.get("POOL", "50"))
SPLIT = re.compile(r" \(\d+/\d+\)$")


def embed(text):
    body = json.dumps({"model": "bge-m3-mlx-fp16", "input": [text]}).encode()
    req = urllib.request.Request(
        "http://127.0.0.1:8081/v1/embeddings", data=body, headers={"Content-Type": "application/json"}
    )
    with urllib.request.urlopen(req, timeout=60) as r:
        return json.loads(r.read())["data"][0]["embedding"]


def q(s):
    return "'" + s.replace("'", "''") + "'"


def sqlplus_output(result):
    """접속이나 SQL이 실패하면 빈 결과로 채점하지 않고 멈춘다. SQL*Plus 는 SQL 오류를 stdout 에 쓴다."""
    if result.returncode != 0 or re.search(r"^(ORA|SP2)-\d+", result.stdout, re.MULTILINE):
        raise SystemExit("법령 조회에 실패했습니다:\n" + (result.stdout + result.stderr)[-500:])
    return result.stdout


def search(text, filters):
    vec = "[" + ",".join(f"{x:.7f}" for x in embed(text)) + "]"
    where = ["d.embedding_model = 'bge-m3-mlx-fp16'"]
    if "documentType" in filters:
        where.append(f"d.document_type = {q(filters['documentType'])}")
    if "equipmentCode" in filters:
        where.append(
            f"(d.equipment_id IS NULL OR d.equipment_id = (SELECT equipment_id FROM equipment WHERE equipment_code = {q(filters['equipmentCode'])}))"
        )
    if "moldCode" in filters:
        where.append(
            f"(d.mold_id IS NULL OR d.mold_id = (SELECT mold_id FROM mold WHERE mold_code = {q(filters['moldCode'])}))"
        )
    if "defectTypeCode" in filters:
        where.append(f"(d.defect_type_code IS NULL OR d.defect_type_code = {q(filters['defectTypeCode'])})")
    # 벡터 글자가 길어 바인드 변수 대신 CLOB 로 나눠 붙인다
    parts = [vec[i : i + 2000] for i in range(0, len(vec), 2000)]
    plsql_vec = "\n || ".join(f"TO_CLOB({q(p)})" for p in parts)
    sql = f"""
SET PAGESIZE 0 LINESIZE 32767 FEEDBACK OFF HEADING OFF TRIMSPOOL ON
VARIABLE qv CLOB
BEGIN
  :qv := {plsql_vec};
END;
/
SELECT document_code || CHR(9) || section_label || CHR(9) || h || CHR(9) || TO_CHAR(dist, 'FM0.000000') FROM (
  SELECT d.document_code, c.section_label, c.chunk_id,
         RAWTOHEX(STANDARD_HASH(DBMS_LOB.SUBSTR(c.content, 4000, 1), 'SHA1')) AS h,
         VECTOR_DISTANCE(c.embedding, TO_VECTOR(:qv, 1024, FLOAT32), COSINE) AS dist
  FROM document_chunk c JOIN document d ON d.document_id = c.document_id
  WHERE {" AND ".join(where)}
  ORDER BY dist, c.chunk_id
  FETCH FIRST {POOL} ROWS ONLY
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
        if len(cols) == 4:
            rows.append(
                {"doc": cols[0], "sec": SPLIT.sub("", cols[1].strip()), "hash": cols[2], "dist": float(cols[3])}
            )
    if not rows:
        raise SystemExit("DB 결과가 없습니다: " + out[:300].replace(os.environ["APP_USER_PASSWORD"], "***"))
    return rows


def collapse(rows, key):
    """key 가 같은 조각은 첫 것 하나로 묶고, 묶인 문서 코드를 함께 둔다."""
    groups, order = {}, []
    for r in rows:
        k = key(r)
        if k not in groups:
            groups[k] = {"docs": [], "sec": r["sec"]}
            order.append(k)
        groups[k]["docs"].append(r["doc"])
    return [groups[k] for k in order]


def rank_of(groups, accepted):
    for i, g in enumerate(groups):
        if any((d, g["sec"]) in accepted for d in g["docs"]):
            return i + 1
    return None


questions = yaml.safe_load(Path(f"{REPO}/core/db/document-eval/questions.yaml").read_text(encoding="utf-8"))[
    "questions"
]
modes = {
    "none": lambda r: (r["doc"], r["sec"], r["hash"]),
    "same-content": lambda r: r["hash"],
    "same-section-name": lambda r: r["sec"],
    # 틀로 찍어 낸 문서(설비 매뉴얼 MAN-, 작업표준서 SOP-)만 묶는다. 불량 가이드와 절차는 이름이 같아도 내용이 다르다
    "family-section-name": lambda r: (
        (r["doc"].split("-")[0], r["sec"]) if r["doc"].startswith(("MAN-", "SOP-")) else (r["doc"], r["sec"], r["hash"])
    ),
}
result = {m: {} for m in modes}
for qn in questions:
    if not qn.get("core"):
        continue
    rows = search(qn["question"], qn.get("filters") or {})
    accepted = {(qn["core"]["document"], SPLIT.sub("", qn["core"]["section"]))}
    accepted |= {(t["document"], SPLIT.sub("", t["section"])) for t in qn.get("twins") or []}
    for m, key in modes.items():
        result[m][qn["id"]] = rank_of(collapse(rows, key), accepted)

for m, ranks in result.items():
    n = len(ranks)
    hit = sum(1 for r in ranks.values() if r and r <= 5) / n
    mrr = sum(1 / r for r in ranks.values() if r and r <= 10) / n
    print(f"{m:18} Hit@5 {hit:.2f}  MRR@10 {mrr:.3f}  " + " ".join(f"{k}:{v or '-'}" for k, v in ranks.items()))
