"""ERD, 온톨로지, 계약 문서가 서로 같은지 검사한다.

사용: uv run --no-project --with pyyaml python -I ontology/check_consistency.py .

검사하는 것
  - ERD 의 모든 테이블이 온톨로지의 객체 하나에 속하는가
  - MCP 도구, SSE 이벤트, MQTT 토픽이 온톨로지와 계약 문서에 똑같이 있는가
  - 온톨로지의 관계가 실제로 있는 객체와 테이블을 가리키는가

지금은 문서끼리만 대조한다. 코드가 생기면 실제 구현과의 대조를 여기에 더한다.
"""
import re, sys, yaml, pathlib
root = pathlib.Path(sys.argv[1])
o = yaml.safe_load((root / "ontology/ontology.yaml").read_text())
erd = set(re.findall(r"^Table (\w+) \{", (root / "docs/design/erd.dbml").read_text(), re.M))
c = (root / "ontology/contracts.md").read_text()
objs = o["objects"]; errs = []
owner = {}
for name, ob in objs.items():
    for t in ob.get("tables", []):
        if t in owner: errs.append(f"table {t} in both {owner[t]} and {name}")
        owner[t] = name
ont = set(owner)
if erd - ont: errs.append(f"ERD tables missing from ontology: {sorted(erd - ont)}")
if ont - erd: errs.append(f"ontology tables missing from ERD: {sorted(ont - erd)}")
tools_c = set(re.findall(r"^\| \d+ \| `(\w+)` \|", c, re.M))
tools_o = {t for ob in objs.values() for t in ob.get("mcp_tools", [])} | {s["mcp_tool"] for a in o["actions"].values() for s in a.get("steps", []) if "mcp_tool" in s}
if tools_c != tools_o: errs.append(f"tools only in contracts: {sorted(tools_c - tools_o)}; only in ontology: {sorted(tools_o - tools_c)}")
sse_c = set(re.findall(r"^\| `([a-z-]+\.[a-z]+)` \|", c, re.M))
sse_o = {e for ob in objs.values() for e in ob.get("sse", [])}
if sse_c != sse_o: errs.append(f"sse only in contracts: {sorted(sse_c - sse_o)}; only in ontology: {sorted(sse_o - sse_c)}")
# 토픽의 전체 경로를 견준다. 계약 문서의 {설비}는 온톨로지의 {equipment}와 같다. 설비에 매이지 않는 토픽(factory/clock)도 읽는다
top_c = {t.replace("{설비}", "{equipment}") for t in re.findall(r"`(factory/(?:\{설비\}/)?\w+)`", c)}
top_o = {m["topic"] for m in o["messages"].values()}
top_obj = {t for ob in objs.values() for t in ob.get("mqtt", [])}
if not (top_c == top_o == top_obj): errs.append(f"mqtt topics differ: contracts {sorted(top_c)} ontology.messages {sorted(top_o)} ontology.objects {sorted(top_obj)}")
for name, ob in objs.items():
    for ln, l in ob.get("links", {}).items():
        tos = l["to"] if isinstance(l["to"], list) else [l["to"]]
        for t in tos:
            if t not in objs: errs.append(f"{name}.{ln} points to unknown object {t}")
        if "via" in l and l["via"] not in erd: errs.append(f"{name}.{ln} via unknown table {l['via']}")
for m, d in o["messages"].items():
    if d["object"] not in objs: errs.append(f"message {m} unknown object")
print(f"objects {len(objs)} (planned {sum(1 for x in objs.values() if x.get('status') == 'planned')}), ERD tables {len(erd)}, tools {len(tools_c)}, sse {len(sse_c)}, mqtt {len(top_c)}")
print("OK: ERD, ontology, contracts agree" if not errs else "MISMATCH:\n  " + "\n  ".join(errs))
sys.exit(1 if errs else 0)
