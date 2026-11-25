"""문서 사이트에 들어갈 쪽과 데이터를 원본에서 만든다.

원본은 docs/ 와 ontology/ 에 있고, 이 스크립트가 만드는 것은 커밋하지 않는다(site/.gitignore).
사용: uv run --no-project --with pyyaml python -I site/build.py .
"""

import json
import pathlib
import re
import shutil
import sys

import yaml

root = pathlib.Path(sys.argv[1] if len(sys.argv) > 1 else ".").resolve()
site = root / "site"
generated = site / "generated"
data_dir = site / "assets" / "data"
img_dir = site / "assets" / "img"

# 원본 문서 → 사이트의 쪽. 여기에 없는 문서는 사이트에 올라가지 않는다.
# 결정 일지(docs/journal)와 채용 공고 조사(docs/research)는 올리지 않는다.
PAGES = [
    # (원본, 제목, 주소, 부모, 순서)
    ("docs/domain/factory-flow.md", "공장 흐름", "/domain/factory-flow/", "도메인", 1),
    ("docs/domain/glossary.md", "용어집", "/domain/glossary/", "도메인", 2),
    ("ontology/contracts.md", "계층 사이 계약", "/contracts/", None, 5),
    ("docs/design/erd-decisions.md", "ERD 설계 이유", "/data-model/erd-decisions/", "데이터 모델", 1),
    ("docs/records/README.md", "기록", "/records/", None, 8),
    ("docs/plan/progress.md", "진행 상황", "/progress/", None, 9),
]

IMAGES = [
    "docs/design/erd.svg",
    "docs/design/architecture/mini-erp-mes-architecture.png",
]

LAYERS = ["tables", "api", "mcp_tools", "mqtt", "sse"]


def build_pages():
    if generated.exists():
        shutil.rmtree(generated)
    generated.mkdir(parents=True)
    for source, title, permalink, parent, order in PAGES:
        body = (root / source).read_text(encoding="utf-8")
        # 원본의 첫 제목은 사이트의 제목과 겹치므로 그대로 두되, 머리말만 붙인다.
        front = ["---", f"title: {title}", f"permalink: {permalink}", f"nav_order: {order}"]
        if parent:
            front.append(f"parent: {parent}")
        front += ["---", ""]
        note = f"\n\n---\n원본: `{source}`. 이 쪽은 저장소의 원본에서 자동으로 만들어집니다.\n"
        name = permalink.strip("/").replace("/", "-") + ".md"
        (generated / name).write_text("\n".join(front) + escape_liquid(body) + note, encoding="utf-8")


def escape_liquid(body):
    """문서 안의 {{ }} 와 {% %} 를 Jekyll 이 풀지 않게 한다. 경로의 {id} 는 건드리지 않는다."""
    if "{{" in body or "{%" in body:
        return "{% raw %}\n" + body + "\n{% endraw %}"
    return body


def object_groups(text):
    """ontology.yaml 의 '# ───── 묶음 ─────' 주석으로 객체가 속한 묶음을 얻는다."""
    groups, current = {}, "기타"
    in_objects = False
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
                edges.append(
                    {
                        "from": name,
                        "to": to,
                        "name": link,
                        "ko": target.get("ko", ""),
                        "via": target.get("via"),
                    }
                )

    known = {node["id"] for node in nodes}
    missing = sorted({edge["to"] for edge in edges} - known)
    if missing:
        sys.exit(f"온톨로지의 관계가 없는 객체를 가리킨다: {missing}")

    # YAML 1.1 은 on 이라는 열쇠를 참(True)으로 읽는다. 행위의 대상(on)을 글자 열쇠로 되돌린다.
    actions = {
        name: {("on" if key is True else key): value for key, value in spec.items()}
        for name, spec in ontology.get("actions", {}).items()
    }

    data_dir.mkdir(parents=True, exist_ok=True)
    (data_dir / "ontology.json").write_text(
        json.dumps(
            {
                "nodes": nodes,
                "edges": edges,
                "actions": actions,
                "messages": ontology.get("messages", {}),
                "roles": ontology.get("roles", {}),
            },
            ensure_ascii=False,
            indent=1,
        ),
        encoding="utf-8",
    )
    return len(nodes), len(edges)


def copy_images():
    img_dir.mkdir(parents=True, exist_ok=True)
    for image in IMAGES:
        shutil.copy(root / image, img_dir / pathlib.Path(image).name)


build_pages()
node_count, edge_count = build_ontology()
copy_images()
print(f"쪽 {len(PAGES)}개, 온톨로지 객체 {node_count}개와 관계 {edge_count}개, 그림 {len(IMAGES)}개")
