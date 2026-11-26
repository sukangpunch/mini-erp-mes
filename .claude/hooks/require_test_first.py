"""core 의 네 층(Controller, Facade, Service, Mapper)의 파일을 쓰기 전에 그 클래스의 테스트 파일이 있는지 본다.

Claude Code 의 PreToolUse 훅이다(.claude/settings.json). 테스트를 먼저 쓴다는 순서(core/.claude/rules/test-convention.md)를
파일을 쓰는 순간에 지키게 한다. 테스트 파일이 없으면 쓰기를 막고 먼저 만들 파일의 경로를 알려 준다.

같은 규격을 빌드에서 보는 것은 LayerTestPresenceUnitTest 다. 이 훅은 Claude 가 쓰는 파일만 보고,
사람이 편집기에서 쓰는 파일은 그 테스트와 CI 가 본다. 층과 테스트 이름의 대응을 고치면 두 곳을 함께 고친다.

보는 것은 테스트 파일이 있는가까지다. 그 안에 테스트가 들어 있는지, 실패하는 것을 확인했는지는 보지 못한다.
"""

import json
import os
import re
import sys

MAIN_ROOT = "core/src/main/kotlin/"
TEST_ROOT = "core/src/test/kotlin/"

# 층마다 있어야 하는 테스트의 꼬리말. 여럿이면 그 가운데 하나만 있어도 된다.
# 파사드는 API 가 없는 기능에서 입구의 통합 테스트(Test)를 먼저 쓰므로 둘 중 하나를 받는다.
REQUIRED_SUFFIXES = {
    "Controller": ["Test"],
    "Facade": ["UnitTest", "Test"],
    "Service": ["UnitTest"],
    "Mapper": ["Test"],
}

TARGET = re.compile(
    r"^(?P<dir>.*/(?P<layer>controller|facade|service|mapper))/(?P<name>\w+)\.kt$"
)


def find_missing_tests(file_path: str, project_dir: str) -> list[str]:
    """쓰려는 파일이 네 층의 클래스인데 테스트 파일이 없으면, 먼저 만들 파일의 후보를 돌려준다."""
    relative = os.path.relpath(os.path.abspath(file_path), project_dir).replace(os.sep, "/")
    if not relative.startswith(MAIN_ROOT):
        return []

    match = TARGET.match(relative[len(MAIN_ROOT):])
    if match is None:
        return []

    name = match.group("name")
    suffixes = REQUIRED_SUFFIXES.get(match.group("layer").capitalize())
    if suffixes is None or not name.endswith(match.group("layer").capitalize()):
        return []

    candidates = [f"{TEST_ROOT}{match.group('dir')}/{name}{suffix}.kt" for suffix in suffixes]
    if any(os.path.isfile(os.path.join(project_dir, candidate)) for candidate in candidates):
        return []

    return candidates


def main() -> int:
    payload = json.load(sys.stdin)
    file_path = (payload.get("tool_input") or {}).get("file_path")
    if not file_path:
        return 0

    project_dir = os.environ.get("CLAUDE_PROJECT_DIR") or payload.get("cwd") or os.getcwd()
    missing = find_missing_tests(file_path, project_dir)
    if not missing:
        return 0

    print(
        "테스트를 먼저 쓴다. 이 클래스의 테스트 파일이 아직 없다.\n"
        f"먼저 만들 파일: {' 또는 '.join(missing)}\n"
        "테스트를 쓰고 실패하는 것을 확인한 뒤에 이 파일을 쓴다 (core/.claude/rules/test-convention.md 의 순서).",
        file=sys.stderr,
    )
    # 2 로 끝나면 Claude Code 가 이 쓰기를 막고 위의 말을 Claude 에게 돌려준다
    return 2


if __name__ == "__main__":
    sys.exit(main())
