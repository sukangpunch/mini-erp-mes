"""items.jsonl이 규칙을 지키는지 검사한다. 하나라도 어기면 종료 코드 1.

- 필수 칸이 있고 비어 있지 않다
- category와 tech_tags는 tags.yaml에 있는 id다 (그래프가 같은 것을 한 칸으로 세도록)
- companies는 docs/research/industry-brief/companies.yaml(개인 목록)의 name이다. 목록에 없는 기업은 new_companies에 적는다
- url은 http(s)이고 같은 url이 두 번 나오지 않는다
- date는 YYYY-MM-DD, published는 ISO 시각이다

실행 (저장소 루트에서):
  uv run --no-project --with pyyaml==6.0.4 python -I .claude/skills/industry-brief/scripts/check.py .
"""

from __future__ import annotations

import json
import re
import sys
from datetime import datetime
from pathlib import Path

import yaml

SKILL_DIR = Path(__file__).resolve().parent.parent
REQUIRED = ["date", "published", "publisher", "title", "url", "category", "summary", "why_it_matters"]
LISTS = ["tech_tags", "companies", "new_companies", "also_urls", "terms"]


def main() -> int:
    root = Path(sys.argv[1] if len(sys.argv) > 1 else ".")
    items_file = root / "docs/research/industry-brief/data/items.jsonl"
    if not items_file.exists():
        print(f"없음: {items_file}")
        return 0

    tags = yaml.safe_load((SKILL_DIR / "tags.yaml").read_text(encoding="utf-8"))
    cats = {c["id"] for c in tags["categories"]}
    techs = {t["id"] for t in tags["tech_tags"]}
    comp_file = root / "docs/research/industry-brief/companies.yaml"
    if not comp_file.exists():
        comp_file = SKILL_DIR / "companies.example.yaml"
    names = {c["name"] for c in yaml.safe_load(comp_file.read_text(encoding="utf-8"))["companies"]}

    errors, urls, count = [], {}, 0
    for n, line in enumerate(items_file.read_text(encoding="utf-8").splitlines(), 1):
        if not line.strip():
            continue
        count += 1
        try:
            rec = json.loads(line)
        except json.JSONDecodeError as e:
            errors.append(f"{n}줄: JSON 아님 ({e})")
            continue
        if not isinstance(rec, dict):
            errors.append(f"{n}줄: 객체({{...}})가 아님")
            continue
        where = f"{n}줄 '{str(rec.get('title', ''))[:30]}'"
        for k in REQUIRED:
            v = rec.get(k)
            if not isinstance(v, str) or not v.strip():
                errors.append(f"{where}: {k}는 비어 있지 않은 글자여야 함")
        bad_lists = {k for k in LISTS if k in rec and not isinstance(rec[k], list)}
        for k in sorted(bad_lists):
            errors.append(f"{where}: {k}는 목록이어야 함")
        if isinstance(rec.get("category"), str) and rec["category"].strip() and rec["category"] not in cats:
            errors.append(f"{where}: category '{rec['category']}'는 tags.yaml에 없음")
        for t in [] if "tech_tags" in bad_lists else rec.get("tech_tags", []):
            if t not in techs:
                errors.append(f"{where}: tech_tag '{t}'는 tags.yaml에 없음 → 브리핑의 태그 후보로 옮길 것")
        for c in [] if "companies" in bad_lists else rec.get("companies", []):
            if c not in names:
                errors.append(f"{where}: 기업 '{c}'는 companies.yaml에 없음 → new_companies로 옮길 것")
        if "also_urls" not in bad_lists:
            for a in rec.get("also_urls", []):
                if not (isinstance(a, str) and re.match(r"https?://", a)):
                    errors.append(f"{where}: also_urls의 원소는 http(s) 주소 글자여야 함")
        url = str(rec.get("url", ""))
        if url and not re.match(r"https?://", url):
            errors.append(f"{where}: url이 http(s)가 아님")
        if url in urls:
            errors.append(f"{where}: url이 {urls[url]}줄과 겹침")
        urls.setdefault(url, n)
        try:
            datetime.strptime(rec.get("date", ""), "%Y-%m-%d")
        except (TypeError, ValueError):
            errors.append(f"{where}: date 형식이 YYYY-MM-DD가 아님")
        try:
            datetime.fromisoformat(rec.get("published", ""))
        except (TypeError, ValueError):
            errors.append(f"{where}: published가 ISO 시각이 아님")

    for e in errors:
        print("  ✗", e)
    print(f"기사 {count}건, 문제 {len(errors)}건")
    return 1 if errors else 0


if __name__ == "__main__":
    sys.exit(main())
