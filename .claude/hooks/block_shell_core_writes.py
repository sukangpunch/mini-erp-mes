"""셸 명령으로 core 의 코드와 테스트(core/src/)를 쓰지 못하게 막는다.

Claude Code 의 PreToolUse 훅이다(.claude/settings.json, Bash). 테스트를 먼저 쓰게 하는 훅(require_test_first.py)은
Write 와 Edit 만 본다. sed -i 나 파이썬 스크립트로 파일을 고치면 그 훅이 보지 못하고 기록에도 남지 않는다.
#120 과 #122 에서 두 번 그렇게 고쳐 이 훅을 더했다(2026-12-04에 사용자가 정함).

보는 것은 명령의 글자다. 아래 모양이 core/src/ 를 대상으로 하면 막는다.
- 파일을 그 자리에서 고치는 sed -i, perl -i
- 리디렉션(>, >>)과 tee 로 쓰기
- cp, touch, install 로 만들기
- 파이썬, 노드, 루비 스크립트가 파일을 쓰기로 여는 것(open(..., 'w'), write_text, write_bytes, shutil.copy)

heredoc 의 본문(커밋 메시지 같은 글)은 셸 도구의 모양을 찾을 때 보지 않는다. 스크립트가 파일을 여는 것은 본문까지 본다.

막지 못하는 것: 스크래치패드에 둔 스크립트 파일을 실행해 고치는 것, git apply 와 patch, 변수로 경로를 감춘 것.
읽기(grep, cat, sed -n), 빌드(./gradlew 는 core/build/ 에 씀), 이름 바꾸기와 지우기(mv, rm, git mv)는 막지 않는다.
이름 바꾸기와 지우기는 Edit 와 Write 로 할 수 없기 때문이다.

core/src/ 가 나오는 명령만 막았는지 통과시켰는지를 한 줄씩 남긴다(harness_log.py). 모든 셸 명령을 남기면 본 횟수가 뜻을 잃는다.
"""

from __future__ import annotations

import json
import os
import re
import sys

# -I 로 돌리면 이 폴더가 모듈을 찾는 길에 없다. 옆의 harness_log 를 부르려고 직접 더한다
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

import harness_log  # noqa: E402

HOOK_NAME = "block_shell_core_writes"

# core/src/ 를 가리키는 경로. core 폴더로 들어가(cd core) src/main/ 이나 src/test/ 로 부르는 것도 본다
CORE_PATH = r"(?:\S*core/src/|(?<![\w/])src/(?:main|test)/)"
MENTIONS_CORE = re.compile(CORE_PATH)

# 명령을 한 덩어리씩 나눈다. 파이프와 ; && || 와 줄바꿈 사이의 글자를 한 명령으로 본다
SEGMENT_SPLIT = re.compile(r"\|\|?|;|&&|\n")

WRITE_PATTERNS = [
    ("sed -i", re.compile(r"\bsed\b(?:\s+-\S+)*\s+(?:-[a-zA-Z]*i|--in-place)")),
    ("perl -i", re.compile(r"\bperl\b(?:\s+-\S+)*\s+-[a-zA-Z]*i")),
    ("tee", re.compile(r"\btee\b")),
    ("touch", re.compile(r"(?:^|\s)touch\s")),
    # 복사는 core/src/ 로 들어오는 것만 막는다. core 에서 밖으로 꺼내는 것은 읽기다
    ("cp, install", re.compile(r"(?:^|\s)(?:cp|install)\s.*\s['\"]?" + CORE_PATH + r"\S*\s*$")),
]
REDIRECT = re.compile(r">>?\s*['\"]?" + CORE_PATH)
INTERPRETER = re.compile(r"\b(?:python3?|node|ruby)\b")
SCRIPT_WRITE = re.compile(
    r"open\([^)]*['\"][wax]b?\+?['\"]|mode\s*=\s*['\"][wax]|write_text\(|write_bytes\(|shutil\.(?:copy|move)"
)


HEREDOC_START = re.compile(r"<<-?\s*['\"]?(\w+)['\"]?")


def strip_heredoc_bodies(command: str) -> str:
    """heredoc 의 본문을 뺀다. 커밋 메시지처럼 명령이 아닌 글이 sed -i 나 core/src/ 를 담아도 막지 않게 한다."""
    kept: list[str] = []
    delimiter: str | None = None
    for line in command.split("\n"):
        if delimiter is not None:
            if line.strip() == delimiter:
                delimiter = None
            continue
        kept.append(line)
        start = HEREDOC_START.search(line)
        if start:
            delimiter = start.group(1)
    return "\n".join(kept)


def find_write(command: str) -> str | None:
    """core/src/ 를 쓰는 모양이 있으면 그 이름을, 없으면 None 을 돌려준다."""
    # 명령의 줄만 본다. cat <<EOF > core/src/X 처럼 쓰는 곳은 heredoc 이 시작하는 줄에 있다
    lines = strip_heredoc_bodies(command)
    if REDIRECT.search(lines):
        return "리디렉션"

    for segment in SEGMENT_SPLIT.split(lines):
        if not MENTIONS_CORE.search(segment):
            continue
        for name, pattern in WRITE_PATTERNS:
            if pattern.search(segment):
                return name

    # 스크립트는 heredoc 으로 여러 줄에 걸치므로 명령 전체를 본다
    if INTERPRETER.search(command) and SCRIPT_WRITE.search(command):
        return "스크립트로 쓰기"
    return None


def main() -> int:
    payload = json.load(sys.stdin)
    command = (payload.get("tool_input") or {}).get("command")
    if not command or not MENTIONS_CORE.search(command):
        return 0

    project_dir = os.environ.get("CLAUDE_PROJECT_DIR") or payload.get("cwd") or os.getcwd()
    found = find_write(command)
    if found is None:
        harness_log.record(project_dir, HOOK_NAME, "allowed", payload)
        return 0

    harness_log.record(project_dir, HOOK_NAME, "blocked", payload, pattern=found)
    print(
        f"core/src/ 의 파일을 셸로 쓰지 않는다({found}).\n"
        "Edit 나 Write 로 고쳐야 테스트를 먼저 쓰게 하는 훅이 보고 기록에 남는다.\n"
        "여러 파일을 같은 모양으로 고쳐야 하면 Edit 를 여러 번 쓴다. 이름 바꾸기와 지우기는 git mv, rm 으로 한다.",
        file=sys.stderr,
    )
    # 2 로 끝나면 Claude Code 가 이 명령을 막고 위의 말을 Claude 에게 돌려준다
    return 2


if __name__ == "__main__":
    sys.exit(main())
