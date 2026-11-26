"""훅이 한 일을 한 줄씩 남긴다. 다른 훅 스크립트가 불러 쓴다.

남기는 곳은 저장소의 .harness-log/hook-events.jsonl 이고 깃에는 올리지 않는다(.gitignore).
하네스가 실제로 몇 번 막았는지를 나중에 세려는 것이다. 세는 것은 .claude/scripts/harness_metrics.py 가 한다.

남기다가 실패해도 훅의 결과를 바꾸지 않는다. 기록 때문에 쓰기가 막히거나 통과하면 안 된다.
"""

from __future__ import annotations

import json
import os
from datetime import datetime, timedelta, timezone

LOG_DIR = ".harness-log"
EVENTS_FILE = "hook-events.jsonl"
KST = timezone(timedelta(hours=9))


def current_branch(project_dir: str) -> str | None:
    """git 을 띄우지 않고 .git/HEAD 를 읽는다. 훅은 파일을 쓸 때마다 도므로 가볍게 한다."""
    try:
        git_dir = os.path.join(project_dir, ".git")
        if os.path.isfile(git_dir):
            # 워크트리에서는 .git 이 폴더가 아니라 진짜 폴더를 가리키는 파일이다 ("gitdir: 경로")
            with open(git_dir, encoding="utf-8") as pointer:
                git_dir = os.path.join(project_dir, pointer.read().strip().removeprefix("gitdir: "))
        with open(os.path.join(git_dir, "HEAD"), encoding="utf-8") as head:
            ref = head.read().strip()
    except OSError:
        return None

    prefix = "ref: refs/heads/"
    return ref[len(prefix):] if ref.startswith(prefix) else "HEAD"


def record(project_dir: str, hook: str, decision: str, payload: dict, **details) -> None:
    """decision 은 blocked 또는 allowed 다. 막은 횟수만이 아니라 본 횟수도 남겨야 비율을 말할 수 있다."""
    try:
        event = {
            "at": datetime.now(KST).isoformat(timespec="seconds"),
            "hook": hook,
            "decision": decision,
            "branch": current_branch(project_dir),
            "session_id": payload.get("session_id"),
            "tool": payload.get("tool_name"),
            **details,
        }
        log_dir = os.path.join(project_dir, LOG_DIR)
        os.makedirs(log_dir, exist_ok=True)
        with open(os.path.join(log_dir, EVENTS_FILE), "a", encoding="utf-8") as events:
            events.write(json.dumps(event, ensure_ascii=False) + "\n")
    except Exception:  # noqa: BLE001 - 기록의 실패가 훅의 판단을 바꾸면 안 된다
        pass
