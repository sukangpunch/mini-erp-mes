"""산업 동향 기사 후보를 모은다.

sources.yaml의 RSS를 읽어 최근 기사만 남기고, 키워드 점수로 거르고, 중복을 묶어
docs/research/industry-brief/raw/YYYY-MM-DD.json에 후보로 쓴다.
요약과 최종 분류는 이 스크립트가 하지 않는다. industry-brief 스킬의 절차에서 Claude가 한다.

실행 (저장소 루트에서):
  uv run --no-project --with pyyaml==6.0.4 python -I .claude/skills/industry-brief/scripts/collect.py .
"""

from __future__ import annotations

import argparse
import difflib
import email.utils
import html
import json
import re
import sys
import urllib.request
import xml.etree.ElementTree as ET
from datetime import datetime, timedelta, timezone
from pathlib import Path

import yaml

KST = timezone(timedelta(hours=9))
SKILL_DIR = Path(__file__).resolve().parent.parent
OUT_REL = Path("docs/research/industry-brief")
USER_AGENT = "Mozilla/5.0 (industry-brief collector)"
# 한국어 이름 뒤에 붙는 조사. "카라가", "에스엘은"은 잡고 "카라반"은 거른다.
PARTICLES = "은는이가을를의와과에도로서만으께보부까처라"


def load_yaml(name: str) -> dict:
    return yaml.safe_load((SKILL_DIR / name).read_text(encoding="utf-8"))


def companies_path(root: Path) -> Path:
    """지원 추천 목록은 개인 기록이라 결과물 폴더(커밋하지 않음)에 둔다. 없으면 형식 예시를 쓴다."""
    personal = root / OUT_REL / "companies.yaml"
    if personal.exists():
        return personal
    print(f"  ! {personal} 없음. 형식 예시(companies.example.yaml)로 기업을 찾는다")
    return SKILL_DIR / "companies.example.yaml"


def fetch(url: str) -> bytes:
    req = urllib.request.Request(url, headers={"User-Agent": USER_AGENT})
    with urllib.request.urlopen(req, timeout=20) as resp:
        return resp.read()


def strip_html(text: str) -> str:
    text = re.sub(r"<[^>]+>", " ", text or "")
    return re.sub(r"\s+", " ", html.unescape(text)).strip()


def parse_date(raw: str | None) -> datetime | None:
    if not raw:
        return None
    raw = raw.strip()
    try:
        dt = email.utils.parsedate_to_datetime(raw)
    except (TypeError, ValueError):
        dt = None
    if dt is None:
        for fmt in ("%Y-%m-%d %H:%M:%S", "%Y-%m-%dT%H:%M:%S%z", "%Y-%m-%d"):
            try:
                dt = datetime.strptime(raw, fmt)
                break
            except ValueError:
                continue
    if dt is None:
        return None
    if dt.tzinfo is None:  # 시간대가 없는 국내 매체는 한국 시간으로 본다
        dt = dt.replace(tzinfo=KST)
    return dt.astimezone(KST)


def parse_feed(data: bytes, source: dict) -> list[dict]:
    root = ET.fromstring(data)
    items = []
    for it in root.iter("item"):
        title = strip_html(it.findtext("title") or "")
        publisher = (it.findtext("source") or "").strip() or source["name"]
        # Google 뉴스 제목 끝의 " - 매체명"을 뗀다
        if source["id"].startswith("gnews") and title.endswith(" - " + publisher):
            title = title[: -len(" - " + publisher)]
        items.append(
            {
                "title": title,
                "url": (it.findtext("link") or "").strip(),
                "published": parse_date(it.findtext("pubDate")),
                "snippet": strip_html(it.findtext("description") or "")[:300],
                "publisher": publisher,
                "source_id": source["id"],
                "layer": source["layer"],
                "lang": source["lang"],
                "broad": bool(source.get("broad")),
            }
        )
    return items


_KW_CACHE: dict[str, re.Pattern] = {}


def keyword_pattern(k: str) -> re.Pattern:
    """영문 키워드는 단어 경계로 찾는다(MES가 games에, AX가 tax에 걸리지 않게). 한국어는 부분 일치."""
    if k not in _KW_CACHE:
        esc = re.escape(k)
        if re.fullmatch(r"[\x00-\x7f]+", k):
            esc = rf"(?<![A-Za-z0-9]){esc}(?![A-Za-z0-9])"
        _KW_CACHE[k] = re.compile(esc, re.IGNORECASE)
    return _KW_CACHE[k]


def keyword_hits(text: str, keywords: list[str]) -> int:
    return sum(1 for k in keywords if keyword_pattern(k).search(text))


def alias_pattern(alias: str) -> re.Pattern:
    esc = re.escape(alias)
    return re.compile(rf"(?<![가-힣A-Za-z0-9]){esc}(?=$|[^가-힣A-Za-z0-9]|[{PARTICLES}])", re.IGNORECASE)


def build_matchers(tags: dict, companies: dict):
    cats = [(c["id"], c["keywords"]) for c in tags["categories"]]
    techs = [(t["id"], t["keywords"]) for t in tags["tech_tags"]]
    comps = [(c["name"], [alias_pattern(a) for a in c["aliases"]]) for c in companies["companies"]]
    return cats, techs, comps


def annotate(item: dict, cats, techs, comps, excludes) -> dict:
    title, body = item["title"], item["snippet"]
    if keyword_hits(title, excludes):  # 이름만 같은 다른 분야(예: 리눅스 Mesa)
        item.update(score=0, guess_categories=[], guess_tech_tags=[], guess_companies=[])
        return item
    score = 0
    cat_hits = {}
    for cid, kws in cats:
        h = keyword_hits(title, kws) * 2 + keyword_hits(body, kws)
        if h:
            cat_hits[cid] = h
            score += h
    tech = [tid for tid, kws in techs if keyword_hits(title + " " + body, kws)]
    found = [name for name, pats in comps if any(p.search(title + " " + body) for p in pats)]
    score += 2 * len(found)
    item.update(
        score=score,
        guess_categories=sorted(cat_hits, key=cat_hits.get, reverse=True),
        guess_tech_tags=tech,
        guess_companies=found,
    )
    return item


def bigrams(t: str) -> set[str]:
    t = re.sub(r"[\W_]+", "", t.lower())
    return {t[i : i + 2] for i in range(len(t) - 1)}


def similar(a: set[str], b: set[str]) -> bool:
    # 짧은 쪽 제목의 글자 두 개 묶음이 42% 넘게 겹치면 같은 사건으로 본다.
    # 2026-12-06 후보로 맞춤: 같은 보도자료를 매체마다 다르게 쓴 제목이 0.42~0.67, 다른 사건은 0.3 아래였다.
    # 짧은 제목(묶음 8개 미만)은 긴 제목 아무 데나 들어맞으므로 묶지 않는다.
    small = min(len(a), len(b))
    return small >= 8 and len(a & b) / small >= 0.42


def load_seen_urls(out: Path, today: datetime) -> set[str]:
    seen = set()
    items_file = out / "data" / "items.jsonl"
    if items_file.exists():
        for line in items_file.read_text(encoding="utf-8").splitlines():
            if line.strip():
                rec = json.loads(line)
                seen.add(rec.get("url", ""))
                seen.update(rec.get("also_urls", []))
    for back in range(1, 4):  # Google 뉴스의 when:2d가 겹치므로 지난 사흘 후보도 본다
        day = (today - timedelta(days=back)).strftime("%Y-%m-%d")
        raw = out / "raw" / f"{day}.json"
        # 브리핑까지 끝난 날의 후보만 본 것으로 친다. 실패한 날의 후보는 오늘 다시 검토한다.
        if raw.exists() and (out / "briefs" / f"{day}.md").exists():
            for c in json.loads(raw.read_text(encoding="utf-8"))["candidates"]:
                seen.add(c["url"])
                seen.update(a["url"] for a in c.get("also", []))
    return seen


def dedupe(items: list[dict]) -> list[dict]:
    """점수가 높은 기사를 대표로 두고 같은 사건의 다른 기사는 also에 붙인다. 최종 묶음은 Claude가 다시 본다."""
    kept: list[dict] = []
    for it in sorted(items, key=lambda x: x["score"], reverse=True):
        bg = bigrams(it["title"])
        # 대표 제목과만 비교한다. 묶인 제목까지 비교하면 서로 다른 사건이 사슬처럼 이어진다.
        twin = next((k for k in kept if k["url"] == it["url"] or similar(bg, k["_bg"])), None)
        if twin:
            twin.setdefault("also", []).append({"publisher": it["publisher"], "title": it["title"], "url": it["url"]})
        else:
            it["_bg"] = bg
            kept.append(it)
    for k in kept:
        k.pop("_bg", None)
    return kept


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("root", help="저장소 루트")
    ap.add_argument("--hours", type=int, default=36, help="이 시간 안에 나온 기사만 (기본 36)")
    ap.add_argument("--date", help="브리핑 날짜 YYYY-MM-DD (기본 오늘, 한국 시간)")
    args = ap.parse_args()

    now = datetime.now(KST)
    if args.date:
        # 지난 날을 다시 모을 때는 그날 끝(다음 날 0시)을 기준으로 창을 잡는다
        today = datetime.strptime(args.date, "%Y-%m-%d").replace(tzinfo=KST)
        until = min(now, today + timedelta(days=1))
    else:
        today, until = now, now
    out = Path(args.root) / OUT_REL
    (out / "raw").mkdir(parents=True, exist_ok=True)

    sources = load_yaml("sources.yaml")["sources"]
    tags = load_yaml("tags.yaml")
    cats, techs, comps = build_matchers(tags, yaml.safe_load(companies_path(Path(args.root)).read_text(encoding="utf-8")))
    excludes = tags.get("exclude_title", [])
    seen = load_seen_urls(out, today)
    since = until - timedelta(hours=args.hours)

    pool, report = [], []
    for s in sources:
        try:
            items = parse_feed(fetch(s["url"]), s)
        except Exception as e:  # 한 출처가 실패해도 나머지는 계속 모은다
            report.append({"source": s["id"], "error": f"{type(e).__name__}: {e}"})
            continue
        fresh = [i for i in items if i["published"] and since <= i["published"] < until + timedelta(seconds=1) and i["url"] not in seen]
        scored = [annotate(i, cats, techs, comps, excludes) for i in fresh]
        # 전반 매체(IT, 경제 전체)는 기준을 높여 점수 3 이상만 남긴다(제목 2점, 요약문 1점, 기업 2점)
        passed = [i for i in scored if i["score"] >= (3 if i["broad"] else 1)]
        report.append({"source": s["id"], "fetched": len(items), "fresh": len(fresh), "passed": len(passed)})
        pool.extend(passed)

    candidates = dedupe(pool)
    for c in candidates:
        c["published"] = c["published"].isoformat(timespec="minutes")
    result = {
        "date": today.strftime("%Y-%m-%d"),
        "collected_at": now.isoformat(timespec="seconds"),
        "window_hours": args.hours,
        "sources": report,
        "candidates": candidates,
    }
    if all("error" in r for r in report):
        for r in report:
            print(f"  ! {r['source']}: {r['error']}")
        print("모든 출처가 실패했다(네트워크 확인). 후보 파일을 쓰지 않고 실패로 끝낸다")
        return 1
    path = out / "raw" / f"{result['date']}.json"
    if args.date and path.exists():
        print(f"이미 있음: {path}. 지난 날의 후보는 덮어쓰지 않는다")
        return 1
    path.write_text(json.dumps(result, ensure_ascii=False, indent=1), encoding="utf-8")

    print(f"후보 {len(candidates)}건 → {path}")
    for r in report:
        if "error" in r:
            print(f"  ! {r['source']}: {r['error']}")
        else:
            print(f"  {r['source']:<20} 받음 {r['fetched']:>3}  최근 {r['fresh']:>3}  통과 {r['passed']:>3}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
