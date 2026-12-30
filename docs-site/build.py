"""문서 사이트로 내보낼 폴더(docs-site/dist)를 원본에서 모은다.

마크다운을 HTML로 바꾸지 않는다. 변환은 방문자의 브라우저가 한다(index.html).
여기서 하는 일은 모으기다: 올릴 문서를 고르고, 문서 사이의 링크를 사이트의 주소로 바꾸고,
온톨로지를 그래프가 읽을 데이터로 바꾸고, 쪽에 들어갈 숫자를 원본에서 센다.

사용: uv run --no-project --with pyyaml python -I docs-site/build.py .
"""

import json
import pathlib
import posixpath
import re
import shutil
import sys

import yaml

root = pathlib.Path(sys.argv[1] if len(sys.argv) > 1 else ".").resolve()
here = root / "docs-site"
dist = here / "dist"

# 사이트의 목차. 여기에 없는 문서는 사이트에 올라가지 않는다.
# 결정 일지(docs/journal)와 채용 공고 조사(docs/research)는 올리지 않는다.
#   template  index.html 안에 직접 쓴 쪽
#   source    저장소의 원본 마크다운. 그대로 가져온다
NAV = [
    {"group": None, "pages": [
        {"id": "", "title": "홈", "template": "home"},
        {"id": "background", "title": "배경", "source": "docs/domain/background.md"},
    ]},
    {"group": "도메인", "pages": [
        {"id": "factory-flow", "title": "공장 흐름", "source": "docs/domain/factory-flow.md"},
        {"id": "users", "title": "누가 쓰는가", "source": "docs/domain/users.md"},
        {"id": "master-data", "title": "가상 공장의 기준정보", "source": "docs/domain/master-data.md"},
        {"id": "erp-mes-sap", "title": "ERP, MES, SAP란", "source": "docs/domain/erp-mes-sap.md"},
        {"id": "glossary", "title": "용어집", "source": "docs/domain/glossary.md"},
    ]},
    {"group": "규격", "pages": [
        {"id": "ontology", "title": "온톨로지", "template": "ontology", "script": "ontology-graph.js"},
        {"id": "contracts", "title": "계층 사이 계약", "source": "ontology/contracts.md"},
        {"id": "data-model", "title": "데이터 모델", "source": "docs-site/pages/data-model.md"},
        {"id": "erd-decisions", "title": "ERD 설계 이유", "source": "docs/design/erd-decisions.md"},
        {"id": "auth-token-decisions", "title": "사람용 토큰과 에이전트용 토큰", "source": "docs/design/auth-token-decisions.md"},
    ]},
    {"group": "만드는 방식", "pages": [
        {"id": "architecture", "title": "아키텍처", "source": "docs-site/pages/architecture.md"},
        {"id": "harness", "title": "개발 방식", "source": "docs-site/pages/harness.md"},
        {"id": "records", "title": "기록", "source": "docs/records/README.md"},
        {"id": "status", "title": "구현 상태", "generated": "status"},
        {"id": "progress", "title": "진행 상황", "source": "docs/plan/progress.md"},
    ]},
]

# 원본의 그림 → 사이트의 img/ 아래 이름
IMAGES = {
    "docs/design/erd.svg": "erd.svg",
    "docs/design/architecture/mini-erp-mes-architecture.png": "mini-erp-mes-architecture.png",
    "docs/design/architecture/chapter-1.svg": "architecture-chapter-1.svg",
    "docs/design/architecture/chapter-2.svg": "architecture-chapter-2.svg",
    "docs/design/architecture/chapter-3.svg": "architecture-chapter-3.svg",
    "docs/design/architecture/chapter-4.svg": "architecture-chapter-4.svg",
}

LAYERS = ["tables", "api", "mcp_tools", "mqtt", "sse"]
LINK = re.compile(r"(!?)\[([^\]]*)\]\(([^)\s]+)\)")
# 코드 블록과 코드 글자 안의 것은 링크가 아니므로 건드리지 않는다.
CODE = re.compile(r"(```.*?```|~~~.*?~~~|`[^`\n]*`)", re.S)

pages = [page for group in NAV for page in group["pages"]]
published = {page["source"]: page["id"] for page in pages if "source" in page}


def rewrite_links(body, source, page_id):
    """원본의 링크를 사이트의 주소(#/쪽?제목)로 바꾼다.

    사이트에 없는 문서를 가리키는 링크는 풀고 글자만 남긴다. 사이트에 없는 그림을 가리키면 빌드를 멈춘다.
    """

    def replace(match):
        image, text, target = match.groups()
        if re.match(r"^([a-z]+:|/|img/|#/)", target):
            return match.group(0)
        path, _, anchor = target.partition("#")
        suffix = f"?{anchor}" if anchor else ""
        if not path:
            return f"[{text}](#/{page_id}{suffix})"
        resolved = posixpath.normpath(posixpath.join(posixpath.dirname(source), path))
        if resolved in published:
            return f"[{text}](#/{published[resolved]}{suffix})"
        if resolved in IMAGES:
            return f"{image}[{text}](img/{IMAGES[resolved]})"
        if image:
            sys.exit(f"{source} 의 그림 {target} 이 IMAGES 에 없다. 더하거나 원본에서 뺀다")
        return text

    parts = CODE.split(body)
    return "".join(part if index % 2 else LINK.sub(replace, part) for index, part in enumerate(parts))


def count_erd():
    """쪽이 숫자를 직접 적지 않도록 ERD 에서 테이블 수를 센다."""
    erd = (root / "docs/design/erd.dbml").read_text(encoding="utf-8")
    groups = {
        name: len(re.findall(r"^\s+\w+\s*$", body, re.M))
        for name, body in re.findall(r"TableGroup (\w+) \{(.*?)\}", erd, re.S)
    }
    tables = len(re.findall(r"^Table \w+", erd, re.M))
    if sum(groups.values()) != tables:
        sys.exit(f"ERD 의 묶음에 든 테이블({sum(groups.values())})과 전체 테이블({tables})의 수가 다르다")
    return {"tables": tables, "groups": groups, "group_count": len(groups)}


def fill(body, values):
    """쪽 안의 {{erd.tables}} 같은 자리에 센 값을 넣는다. 모르는 이름이면 빌드를 멈춘다."""

    def replace(match):
        value = values
        for key in match.group(1).split("."):
            if not isinstance(value, dict) or key not in value:
                sys.exit(f"쪽이 모르는 값을 찾는다: {match.group(0)}")
            value = value[key]
        return str(value)

    return re.sub(r"\{\{([a-z_.]+)\}\}", replace, body)


def object_groups(text):
    """ontology.yaml 의 '# ───── 묶음 ─────' 주석으로 객체가 속한 묶음을 얻는다."""
    groups, current, in_objects = {}, "기타", False
    for line in text.splitlines():
        if re.match(r"^[a-z_]+:", line):
            in_objects = line.startswith("objects:")
        if not in_objects:
            continue
        header = re.match(r"^\s*#\s*─+\s*(.+?)\s*─+\s*$", line)
        if header:
            current = header.group(1)
        name = re.match(r"^  ([A-Z][A-Za-z0-9]*):\s*$", line)
        if name:
            groups[name.group(1)] = current
    return groups


def build_ontology():
    text = (root / "ontology/ontology.yaml").read_text(encoding="utf-8")
    ontology = yaml.safe_load(text)
    groups = object_groups(text)

    nodes, edges = [], []
    for name, spec in ontology["objects"].items():
        nodes.append(
            {
                "id": name,
                "ko": spec.get("ko", name),
                "description": spec.get("description", ""),
                "isa95": spec.get("isa95"),
                "group": groups.get(name, "기타"),
                "planned": spec.get("status") == "planned",
                "planned_stage": spec.get("planned_stage"),
                **{layer: spec.get(layer) or [] for layer in LAYERS},
            }
        )
        for link, target in (spec.get("links") or {}).items():
            # 관계 하나가 여러 객체를 가리킬 수 있다.
            targets = target["to"] if isinstance(target["to"], list) else [target["to"]]
            for to in targets:
                edges.append({"from": name, "to": to, "name": link, "ko": target.get("ko", ""), "via": target.get("via")})

    missing = sorted({edge["to"] for edge in edges} - {node["id"] for node in nodes})
    if missing:
        sys.exit(f"온톨로지의 관계가 없는 객체를 가리킨다: {missing}")

    # YAML 1.1 은 on 이라는 열쇠를 참(True)으로 읽는다. 행위의 대상(on)을 글자 열쇠로 되돌린다.
    actions = {
        name: {("on" if key is True else key): value for key, value in spec.items()}
        for name, spec in ontology.get("actions", {}).items()
    }
    return {
        "nodes": nodes,
        "edges": edges,
        "actions": actions,
        "messages": ontology.get("messages", {}),
        "roles": ontology.get("roles", {}),
    }


def built_tables():
    """스키마 파일(Flyway)에서 실제로 만들어진 테이블의 이름을 얻는다."""
    tables = set()
    for path in sorted((root / "core/src/main/resources/db/migration").glob("V*.sql")):
        sql = re.sub(r"--[^\n]*", "", path.read_text(encoding="utf-8"))
        tables |= {name.lower() for name in re.findall(r"CREATE TABLE (\w+)", sql, re.I)}
        tables -= {name.lower() for name in re.findall(r"DROP TABLE (\w+)", sql, re.I)}
    return tables


def built_apis():
    """core 가 실제로 가진 API. core 의 테스트가 springdoc 에서 뽑아 맞춰 두는 파일(core/api-paths.txt)에서 읽는다."""
    path = root / "core/api-paths.txt"
    if not path.exists():
        return set()
    return {normalize_api(line) for line in path.read_text(encoding="utf-8").splitlines() if line.strip()}


def normalize_api(api):
    """주소 안의 변수 이름은 비교하지 않는다. {orderNo} 와 {수주번호} 는 같은 자리다."""
    return re.sub(r"\{[^}]*\}", "{}", api.strip())


LAYER_NAMES = {"tables": "DB 테이블", "api": "API", "mcp_tools": "에이전트의 도구", "mqtt": "설비 메시지", "sse": "화면 이벤트"}
# 코드에서 실제로 있는지 확인하는 방법을 넣은 계층. 나머지는 그 계층의 첫 코드가 생길 때 넣는다.
CHECKED = {"tables", "api"}
HOW = {
    "tables": "스키마 파일의 `CREATE TABLE`",
    "api": "core를 띄우면 springdoc이 내놓는 API 목록. 테스트가 `core/api-paths.txt`와 맞춰 둡니다",
}


def build_status(ontology):
    """온톨로지에 적힌 것이 코드에 실제로 있는지 확인해 구현 상태 쪽을 만든다.

    문서는 앞으로 만들 것까지 적는다. 이 쪽은 그중 지금 있는 것이 무엇인지를 코드에서 읽어 보여 준다.
    """
    built = built_tables()
    declared = {table for node in ontology["nodes"] for table in node["tables"]}
    extra = sorted(built - declared)
    if extra:
        sys.exit(f"스키마에는 있는데 온톨로지에 없는 테이블: {extra}. 온톨로지를 먼저 고친다")

    apis = built_apis()
    declared_apis = {normalize_api(api): api for node in ontology["nodes"] for api in node["api"]}
    extra_apis = sorted(apis - set(declared_apis))
    if extra_apis:
        sys.exit(f"코드에는 있는데 온톨로지에 없는 API: {extra_apis}. 온톨로지와 계약 문서를 먼저 고친다")

    summary, rows = [], []
    for layer, label in LAYER_NAMES.items():
        items = sorted({item for node in ontology["nodes"] for item in node[layer]})
        if layer == "tables":
            done = [item for item in items if item in built]
        elif layer == "api":
            done = [item for item in items if normalize_api(item) in apis]
        else:
            done = []
        summary.append((label, len(done), len(items), layer))
    for node in ontology["nodes"]:
        node["built_tables"] = [table for table in node["tables"] if table in built]
        node["built_apis"] = [api for api in node["api"] if normalize_api(api) in apis]
        if not node["tables"]:
            state = "예정" if node["planned"] else "테이블 없음"
        elif len(node["built_tables"]) == len(node["tables"]):
            state = "만들어짐"
        else:
            state = f"일부 ({len(node['built_tables'])}/{len(node['tables'])})"
        missing = [table for table in node["tables"] if table not in built]
        rows.append((node["ko"], node["group"], state, ", ".join(f"`{t}`" for t in node["built_tables"]), ", ".join(f"`{t}`" for t in missing)))

    lines = [
        "# 구현 상태",
        "",
        "문서에는 앞으로 만들 것까지 적혀 있습니다. 이 쪽은 그중 **지금 코드에 실제로 있는 것**을 보여 줍니다. "
        "사람이 적은 것이 아니라, 사이트를 내보낼 때마다 온톨로지와 코드를 대조해 만듭니다.",
        "",
        "## 계층별",
        "",
        "| 계층 | 만들어진 것 | 온톨로지에 적힌 것 | 어떻게 확인하나 |",
        "| --- | --- | --- | --- |",
    ]
    for label, done, total, layer in summary:
        how = HOW.get(layer, "아직 확인하지 않음. 이 계층의 첫 코드가 생길 때 넣습니다")
        lines.append(f"| {label} | {done if layer in CHECKED else '-'} | {total} | {how} |")
    lines += [
        "",
        "스키마에는 있는데 온톨로지에 없는 테이블이나, 코드에는 있는데 온톨로지에 없는 API가 생기면 사이트를 내보내는 일이 멈춥니다.",
        "",
        "## 만들어진 API",
        "",
        "| API | 객체 |",
        "| --- | --- |",
    ]
    lines += [
        f"| `{api}` | {node['ko']} |"
        for node in ontology["nodes"]
        for api in node["api"]
        if normalize_api(api) in apis
    ] or ["| 아직 없음 | |"]
    lines += [
        "",
        "## 객체별 테이블",
        "",
        "| 객체 | 묶음 | 상태 | 만들어진 테이블 | 아직 없는 테이블 |",
        "| --- | --- | --- | --- | --- |",
    ]
    lines += [f"| {' | '.join(row)} |" for row in rows]
    return "\n".join(lines) + "\n", {label: {"done": done, "total": total} for label, done, total, _ in summary}


def count_tools(ontology):
    return len({tool for node in ontology["nodes"] for tool in node["mcp_tools"]})


if dist.exists():
    shutil.rmtree(dist)
(dist / "pages").mkdir(parents=True)
(dist / "data").mkdir()
(dist / "img").mkdir()

ontology = build_ontology()
status_page, status_values = build_status(ontology)
values = {
    "erd": count_erd(),
    "ontology": {"objects": len(ontology["nodes"]), "relations": len(ontology["edges"]), "tools": count_tools(ontology)},
}

for page in pages:
    if page.get("generated") == "status":
        page["file"], page["site_only"] = f"pages/{page['id']}.md", True
        (dist / page["file"]).write_text(status_page, encoding="utf-8")
        continue
    if "source" not in page:
        continue
    body = (root / page["source"]).read_text(encoding="utf-8")
    body = rewrite_links(body, page["source"], page["id"])
    if page["source"].startswith("docs-site/"):
        body = fill(body, values)
        page["site_only"] = True
    page["file"] = f"pages/{page['id']}.md"
    (dist / page["file"]).write_text(body, encoding="utf-8")

for source, name in IMAGES.items():
    shutil.copy(root / source, dist / "img" / name)
for name in ["index.html", "ontology-graph.js"]:
    shutil.copy(here / name, dist / name)

(dist / "data" / "ontology.json").write_text(json.dumps(ontology, ensure_ascii=False, indent=1), encoding="utf-8")
(dist / "data" / "site.json").write_text(json.dumps({"nav": NAV, "values": values}, ensure_ascii=False, indent=1), encoding="utf-8")
# GitHub Pages 가 이 폴더를 Jekyll 로 다시 빌드하지 않게 한다.
(dist / ".nojekyll").write_text("", encoding="utf-8")

print(f"쪽 {len(pages)}개, 온톨로지 객체 {values['ontology']['objects']}개와 관계 {values['ontology']['relations']}개, "
      f"테이블 {values['erd']['tables']}개 → {dist.relative_to(root)}")
