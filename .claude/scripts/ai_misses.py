#!/usr/bin/env python3
"""AI가 틀린 것의 장부(docs/records/harness/ai-misses.csv)를 읽어 유형과 잡은 쪽으로 센다.

쓰는 법은 .claude/spec/ai-misses.md 에 있다.
"""
from __future__ import annotations

import argparse
import csv
import re
import sys
from collections import Counter
from datetime import date
from pathlib import Path

LEDGER = Path("docs/records/harness/ai-misses.csv")
ISSUE = re.compile(r"(#\d+)?")
COLUMNS = ["date", "pr", "type", "caught_by", "what", "source", "note"]
TYPES = ["틀린 결과", "규칙 위반", "틀린 보고", "전달 부족", "과한 범위"]
CATCHERS = ["사용자", "로컬 리뷰", "테스트와 빌드", "훅", "CI와 리뷰 봇", "Claude 스스로"]


def read_ledger(path: Path) -> list[dict[str, str]]:
    with path.open(encoding="utf-8", newline="") as f:
        reader = csv.DictReader(f)
        if reader.fieldnames != COLUMNS:
            sys.exit(f"칸이 다르다. 있어야 하는 것: {COLUMNS}, 있는 것: {reader.fieldnames}")
        rows = list(reader)

    errors = []
    for line_no, row in enumerate(rows, start=2):
        # 따옴표 없이 쉼표를 쓰면 칸이 밀린다. 남는 칸은 None 열쇠에, 모자란 칸은 None 값으로 들어온다
        if None in row or None in row.values():
            errors.append(f"{line_no}번째 줄: 칸이 {len(COLUMNS)}개가 아니다. 쉼표가 든 칸은 큰따옴표로 감싼다")
            continue
        try:
            date.fromisoformat(row["date"])
        except ValueError:
            errors.append(f"{line_no}번째 줄: 날짜가 YYYY-MM-DD 모양이 아니다: {row['date']!r}")
        if not ISSUE.fullmatch(row["pr"]):
            errors.append(f"{line_no}번째 줄: 이슈 번호가 #70 모양이 아니다: {row['pr']!r}")
        if row["type"] not in TYPES:
            errors.append(f"{line_no}번째 줄: 유형이 정해진 낱말이 아니다: {row['type']!r}")
        if row["caught_by"] not in CATCHERS:
            errors.append(f"{line_no}번째 줄: 잡은 쪽이 정해진 낱말이 아니다: {row['caught_by']!r}")
        if not row["date"] or not row["what"]:
            errors.append(f"{line_no}번째 줄: 날짜나 내용이 비어 있다")
    if errors:
        sys.exit("\n".join(errors))
    return rows


def cross_table(rows: list[dict[str, str]]) -> str:
    counts = Counter((row["type"], row["caught_by"]) for row in rows)
    lines = ["| 유형 | " + " | ".join(CATCHERS) + " | 합 |", "| --- |" + " ---: |" * (len(CATCHERS) + 1)]
    for miss_type in TYPES:
        cells = [counts[(miss_type, catcher)] for catcher in CATCHERS]
        lines.append(f"| {miss_type} | " + " | ".join(str(c) for c in cells) + f" | {sum(cells)} |")
    totals = [sum(counts[(miss_type, catcher)] for miss_type in TYPES) for catcher in CATCHERS]
    lines.append("| 합 | " + " | ".join(str(t) for t in totals) + f" | {sum(totals)} |")
    return "\n".join(lines)


def by_pr_table(rows: list[dict[str, str]]) -> str:
    counts: dict[str, Counter] = {}
    for row in rows:
        counts.setdefault(row["pr"] or "(없음)", Counter())[row["caught_by"]] += 1
    lines = ["| 이슈 | " + " | ".join(CATCHERS) + " | 합 |", "| --- |" + " ---: |" * (len(CATCHERS) + 1)]
    for pr in sorted(counts, key=lambda p: (not p.startswith("#"), int(p[1:]) if p.startswith("#") else 0)):
        cells = [counts[pr][catcher] for catcher in CATCHERS]
        lines.append(f"| {pr} | " + " | ".join(str(c) for c in cells) + f" | {sum(cells)} |")
    return "\n".join(lines)


def main() -> None:
    parser = argparse.ArgumentParser(description="AI가 틀린 것을 유형과 잡은 쪽으로 센다")
    parser.add_argument("--by-pr", action="store_true", help="작업(이슈)마다의 건수를 함께 낸다")
    parser.add_argument("--ledger", type=Path, default=LEDGER, help="장부의 경로")
    args = parser.parse_args()

    if not args.ledger.exists():
        sys.exit(f"장부가 없다: {args.ledger}. 저장소의 맨 위에서 실행한다")
    rows = read_ledger(args.ledger)
    dates = sorted(row["date"] for row in rows)
    print(f"{len(rows)}건 ({dates[0]} ~ {dates[-1]})\n" if rows else "0건\n")
    print(cross_table(rows))
    if args.by_pr:
        print()
        print(by_pr_table(rows))


if __name__ == "__main__":
    main()
