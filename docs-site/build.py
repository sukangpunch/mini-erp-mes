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
    ]},
    {"group": "도메인", "pages": [
        {"id": "factory-flow", "title": "공장 흐름", "source": "docs/domain/factory-flow.md"},
        {"id": "glossary", "title": "용어집", "source": "docs/domain/glossary.md"},
    ]},
    {"group": "규격", "pages": [
        {"id": "ontology", "title": "온톨로지", "template": "ontology", "script": "ontology-graph.js"},
        {"id": "contracts", "title": "계층 사이 계약", "source": "ontology/contracts.md"},
        {"id": "data-model", "title": "데이터 모델", "source": "docs-site/pages/data-model.md"},
        {"id": "erd-decisions", "title": "ERD 설계 이유", "source": "docs/design/erd-decisions.md"},
    ]},
    {"group": "만드는 방식", "pages": [
        {"id": "architecture", "title": "아키텍처", "source": "docs-site/pages/architecture.md"},
        {"id": "harness", "title": "개발 방식", "source": "docs-site/pages/harness.md"},
        {"id": "records", "title": "기록", "source": "docs/records/README.md"},
        {"id": "progress", "title": "진행 상황", "source": "docs/plan/progress.md"},
    ]},
]

# 원본의 그림 → 사이트의 img/ 아래 이름
IMAGES = {
    "docs/design/erd.svg": "erd.svg",
    "docs/design/architecture/mini-erp-mes-architecture.png": "mini-erp-mes-architecture.png",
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


def count_tools(ontology):
    return len({tool for node in ontology["nodes"] for tool in node["mcp_tools"]})


if dist.exists():
    shutil.rmtree(dist)
(dist / "pages").mkdir(parents=True)
(dist / "data").mkdir()
(dist / "img").mkdir()

ontology = build_ontology()
values = {
    "erd": count_erd(),
    "ontology": {"objects": len(ontology["nodes"]), "relations": len(ontology["edges"]), "tools": count_tools(ontology)},
}

for page in pages:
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
