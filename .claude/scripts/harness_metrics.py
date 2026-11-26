"""대화 기록의 사본과 훅의 기록에서 브랜치마다의 숫자를 뽑는다.

    python3 -I .claude/scripts/harness_metrics.py                 # 브랜치 전부를 표로
    python3 -I .claude/scripts/harness_metrics.py --branch feat/40-planning
    python3 -I .claude/scripts/harness_metrics.py --json
    python3 -I .claude/scripts/harness_metrics.py --refresh       # 대화 기록의 사본을 새로 뜬 뒤에 뽑는다

사본은 세션을 시작하고 끝낼 때만 떠지므로, 지금 세션의 숫자까지 보려면 --refresh 를 붙인다.

읽는 것은 .harness-log/ 의 두 가지다. 대화 기록의 사본(transcripts/, backup_transcripts.py 가 만든다)과
훅이 한 일(hook-events.jsonl, harness_log.py 가 쓴다).

작업 하나는 브랜치 하나이므로(이슈 → 브랜치 → PR) 브랜치로 나눈다. 기록의 줄마다 그때의 브랜치가 적혀 있다.

알아 둘 것:
- 대화 기록의 형식은 Claude Code 가 문서로 밝히지 않은 내부 형식이고 버전에 따라 바뀔 수 있다. 숫자가 이상하면 형식부터 의심한다.
- 응답 하나가 여러 줄로 나뉘어 적히고 줄마다 같은 사용량이 붙는다. 응답의 ID 로 묶어 한 번만 센다.
- 브랜치는 그 줄이 적힌 순간의 것이다. 브랜치를 만들기 전에 main 에서 나눈 이야기는 main 으로 잡힌다.
- 사용자 발화는 사람이 친 것만 세려고 꺾쇠로 시작하는 것(알림, 명령)을 뺀다. 붙여 넣은 글이 꺾쇠로 시작하면 빠진다.
- 여기서 나오는 것은 하네스가 있는 쪽의 숫자뿐이다. 없을 때와의 차이는 이 숫자로 말할 수 없다.
"""

from __future__ import annotations

import argparse
import re
import glob
import json
import os
import sys
from collections import Counter, defaultdict
from datetime import datetime, timedelta, timezone

LOG_DIR = ".harness-log"
HOOKS_DIR = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), "hooks")
KST = timezone(timedelta(hours=9))
USAGE_FIELDS = ("input_tokens", "output_tokens", "cache_read_input_tokens", "cache_creation_input_tokens")


def new_stats() -> dict:
    return {
        "first": None,
        "last": None,
        "user_prompts": 0,
        "responses": {},  # 응답의 ID → 사용량
        "subagent_responses": {},
        "tool_calls": {},  # 도구 호출의 ID → 도구 이름
        "hook_blocked": 0,
        "hook_allowed": 0,
    }


def is_typed_by_user(entry: dict) -> bool:
    if entry.get("type") != "user" or entry.get("isMeta") or entry.get("isSidechain"):
        return False
    content = (entry.get("message") or {}).get("content")
    if isinstance(content, list):
        # 도구의 결과도 user 줄로 적힌다. 글 조각만 본다
        content = "".join(part.get("text", "") for part in content if isinstance(part, dict) and part.get("type") == "text")
    return isinstance(content, str) and bool(content.strip()) and not content.lstrip().startswith("<")


def read_transcript(path: str, is_subagent: bool, stats: dict) -> None:
    with open(path, encoding="utf-8", errors="ignore") as lines:
        for line in lines:
            try:
                entry = json.loads(line)
            except json.JSONDecodeError:
                continue
            branch = entry.get("gitBranch")
            if not branch or entry.get("type") not in ("user", "assistant"):
                continue

            branch_stats = stats[branch]
            timestamp = entry.get("timestamp")
            if timestamp:
                branch_stats["first"] = min(branch_stats["first"] or timestamp, timestamp)
                branch_stats["last"] = max(branch_stats["last"] or timestamp, timestamp)

            if not is_subagent and is_typed_by_user(entry):
                branch_stats["user_prompts"] += 1
                continue

            message = entry.get("message")
            if entry.get("type") != "assistant" or not isinstance(message, dict):
                continue

            usage = message.get("usage")
            if usage and message.get("id"):
                bucket = "subagent_responses" if is_subagent or entry.get("isSidechain") else "responses"
                seen = branch_stats[bucket].setdefault(message["id"], dict.fromkeys(USAGE_FIELDS, 0))
                for field in USAGE_FIELDS:
                    # 같은 응답의 줄들에는 같은 값이 붙는다. 끊긴 줄이 있을 때를 생각해 가장 큰 값을 쓴다
                    seen[field] = max(seen[field], usage.get(field) or 0)

            for part in message.get("content") or []:
                if isinstance(part, dict) and part.get("type") == "tool_use" and part.get("id"):
                    branch_stats["tool_calls"][part["id"]] = part.get("name")


def read_hook_events(path: str, stats: dict) -> None:
    if not os.path.isfile(path):
        return
    with open(path, encoding="utf-8") as lines:
        for line in lines:
            try:
                event = json.loads(line)
            except json.JSONDecodeError:
                continue
            key = {"blocked": "hook_blocked", "allowed": "hook_allowed"}.get(event.get("decision"))
            if key and event.get("branch"):
                stats[event["branch"]][key] += 1


def refresh_backup(transcripts: str) -> bool:
    """지금의 대화 기록을 사본으로 옮긴다. 복사는 세션 훅이 쓰는 것과 같은 코드로 한다."""
    # -I 로 돌리면 훅의 폴더가 모듈을 찾는 길에 없다
    sys.path.insert(0, HOOKS_DIR)
    import backup_transcripts

    # Claude Code 는 프로젝트의 경로에서 글자와 숫자가 아닌 것을 - 로 바꾼 이름의 폴더에 기록을 둔다
    source_dir = os.path.join(os.path.expanduser("~/.claude/projects"), re.sub(r"[^A-Za-z0-9]", "-", os.getcwd()))
    if not os.path.isdir(source_dir):
        print(f"{source_dir} 가 없다. 저장소의 맨 위에서 돌렸는지 확인한다.", file=sys.stderr)
        return False
    backup_transcripts.backup(source_dir, transcripts)
    return True


def to_kst_date(timestamp: str | None) -> str:
    if not timestamp:
        return ""
    return datetime.fromisoformat(timestamp.replace("Z", "+00:00")).astimezone(KST).strftime("%m-%d")


def summarize(branch: str, branch_stats: dict) -> dict:
    def total(bucket: str, field: str) -> int:
        return sum(usage[field] for usage in branch_stats[bucket].values())

    tools = Counter(branch_stats["tool_calls"].values())
    return {
        "branch": branch,
        "first": branch_stats["first"] or "",
        "from": to_kst_date(branch_stats["first"]),
        "to": to_kst_date(branch_stats["last"]),
        "user_prompts": branch_stats["user_prompts"],
        "responses": len(branch_stats["responses"]),
        "output_tokens": total("responses", "output_tokens"),
        "input_tokens": total("responses", "input_tokens") + total("responses", "cache_creation_input_tokens"),
        "cache_read_tokens": total("responses", "cache_read_input_tokens"),
        "subagent_output_tokens": total("subagent_responses", "output_tokens"),
        "tool_calls": sum(tools.values()),
        "top_tools": dict(tools.most_common(5)),
        "hook_blocked": branch_stats["hook_blocked"],
        "hook_allowed": branch_stats["hook_allowed"],
    }


def print_table(rows: list[dict]) -> None:
    print("| 브랜치 | 기간 | 사용자 발화 | 응답 | 출력 토큰 | 입력 토큰 | 캐시에서 읽은 토큰 | 하위 에이전트 출력 토큰 | 도구 호출 | 훅이 막음 / 봄 |")
    print("| --- | --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | --- |")
    for row in rows:
        period = row["from"] if row["from"] == row["to"] else f"{row['from']} ~ {row['to']}"
        hook_seen = row["hook_blocked"] + row["hook_allowed"]
        print(
            f"| `{row['branch']}` | {period} | {row['user_prompts']:,} | {row['responses']:,} | {row['output_tokens']:,} "
            f"| {row['input_tokens']:,} | {row['cache_read_tokens']:,} | {row['subagent_output_tokens']:,} "
            f"| {row['tool_calls']:,} | {row['hook_blocked']} / {hook_seen} |"
        )


def main() -> int:
    parser = argparse.ArgumentParser(description="브랜치마다의 토큰, 도구 호출, 훅이 막은 횟수를 뽑는다")
    parser.add_argument("--branch", help="이 브랜치만 본다")
    parser.add_argument("--json", action="store_true", help="표 대신 JSON 으로 낸다")
    parser.add_argument("--refresh", action="store_true", help="뽑기 전에 대화 기록의 사본을 새로 뜬다")
    parser.add_argument("--log-dir", default=LOG_DIR)
    args = parser.parse_args()

    transcripts = os.path.join(args.log_dir, "transcripts")
    # 새로 뜨지 못했으면 낡은 숫자를 내지 않고 멈춘다
    if args.refresh and not refresh_backup(transcripts):
        return 1
    if not os.path.isdir(transcripts):
        print(f"{transcripts} 가 없다. 세션을 한 번 시작하거나 backup_transcripts.py 를 먼저 돌린다.", file=sys.stderr)
        return 1

    stats: dict = defaultdict(new_stats)
    for path in glob.glob(os.path.join(transcripts, "**", "*.jsonl"), recursive=True):
        is_subagent = os.sep + "subagents" + os.sep in path
        read_transcript(path, is_subagent, stats)
    read_hook_events(os.path.join(args.log_dir, "hook-events.jsonl"), stats)

    rows = [summarize(branch, branch_stats) for branch, branch_stats in stats.items() if not args.branch or branch == args.branch]
    rows.sort(key=lambda row: (row["first"], row["branch"]))

    if args.json:
        print(json.dumps(rows, ensure_ascii=False, indent=2))
    else:
        print_table(rows)
    return 0


if __name__ == "__main__":
    sys.exit(main())
