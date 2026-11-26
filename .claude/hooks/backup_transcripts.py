"""Claude Code 의 대화 기록을 저장소의 .harness-log/transcripts/ 로 복사한다.

세션을 시작할 때와 끝낼 때 도는 훅이다(.claude/settings.json 의 SessionStart, SessionEnd).
대화 기록(~/.claude/projects/<프로젝트>/)에는 사용자가 한 말, AI 의 답, 도구 호출, 응답마다의 토큰 사용량이 들어 있다.
Claude Code 는 이것을 30일(cleanupPeriodDays 의 기본값)이 지나면 지운다. 하네스의 효과를 나중에 세려면 남아 있어야 한다.

- 이 프로젝트의 기록 전부를 본다. 지난 세션의 것도 함께 복사하므로, 끝낼 때의 복사가 끊겨도 다음에 시작할 때 채워진다.
- 크기나 고친 시각이 다른 파일만 복사한다. 사본 쪽에서는 아무것도 지우지 않는다. 원본이 지워져도 사본은 남는다.
- memory/ 는 복사하지 않는다. Claude Code 가 지우지 않는 폴더다.
- 사본은 깃에 올리지 않는다(.gitignore). 사용자가 한 말이 그대로 들어 있는 개인 기록이다.

어떤 일이 있어도 0 으로 끝낸다. 복사의 실패가 세션을 막으면 안 된다.
"""

import json
import os
import shutil
import sys

BACKUP_DIR = os.path.join(".harness-log", "transcripts")
SKIPPED_DIRS = {"memory"}


def needs_copy(source: str, target: str) -> bool:
    if not os.path.exists(target):
        return True
    source_stat, target_stat = os.stat(source), os.stat(target)
    return source_stat.st_size != target_stat.st_size or int(source_stat.st_mtime) != int(target_stat.st_mtime)


def backup(source_dir: str, target_dir: str) -> int:
    copied = 0
    for root, dirs, files in os.walk(source_dir):
        if root == source_dir:
            dirs[:] = [name for name in dirs if name not in SKIPPED_DIRS]
        for name in files:
            source = os.path.join(root, name)
            target = os.path.join(target_dir, os.path.relpath(source, source_dir))
            if needs_copy(source, target):
                os.makedirs(os.path.dirname(target), exist_ok=True)
                # copy2 는 고친 시각까지 옮긴다. 다음에 같은 파일인지 견줄 때 쓴다
                shutil.copy2(source, target)
                copied += 1
    return copied


def main() -> int:
    try:
        payload = json.load(sys.stdin)
        transcript_path = payload.get("transcript_path")
        project_dir = os.environ.get("CLAUDE_PROJECT_DIR") or payload.get("cwd")
        if not transcript_path or not project_dir:
            return 0

        # 기록 파일은 프로젝트마다의 폴더 바로 아래에 있다. 그 폴더를 통째로 본다
        source_dir = os.path.dirname(os.path.expanduser(transcript_path))
        if os.path.isdir(source_dir):
            backup(source_dir, os.path.join(project_dir, BACKUP_DIR))
    except Exception:  # noqa: BLE001 - 복사의 실패가 세션을 막으면 안 된다
        pass
    return 0


if __name__ == "__main__":
    sys.exit(main())
