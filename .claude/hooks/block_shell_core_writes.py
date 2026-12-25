"""셸 명령으로 core 의 코드와 테스트(core/src/)를 쓰지 못하게 막는다.

Claude Code 의 PreToolUse 훅이다(.claude/settings.json, Bash). 테스트를 먼저 쓰게 하는 훅(require_test_first.py)은
Write 와 Edit 만 본다. sed -i 나 파이썬 스크립트로 파일을 고치면 그 훅이 보지 못하고 기록에도 남지 않는다.
#120 과 #122 에서 두 번 그렇게 고쳐 이 훅을 더했다(2026-12-04에 사용자가 정함).

적대적인 우회를 막는 장치가 아니라, 손에 익은 셸 수정을 Edit 로 돌려보내는 장치다. 명령의 글자를 보고 막는다.
- core/src/ 를 담은 명령 안의 sed -i, perl -i (xargs, find -exec, cd 로 들어가 고치는 것도)
- core/src/ 로 향하는 리디렉션(>, >>), tee, dd of=
- core/src/ 의 touch
- cd 로 core/src/ 안에 들어간 뒤 상대 경로로 쓰는 리디렉션, tee, touch. #156 에서 이 모양으로 DTO 여섯 개를 써 더했다
- cd 로 core/src/ 안에 들어간 뒤 파이썬, 노드, 루비 스크립트가 파일을 쓰기로 여는 것. #145 에서 이 모양으로 테스트 둘을 고쳤다
- 앞선 셸 호출로 이미 core 안에 있는 셸(훅이 받는 cwd)에서 하는 위의 것들. #190 에서 cd 없이 sed -i 로 테스트를 고쳤다
- core/src/ 로 들어오는 cp, install, rsync, 밖에서 들어오는 mv
- 파이썬, 노드, 루비 스크립트가 core/src/ 를 담고 파일을 쓰기로 여는 것(open(..., 'w'), write_text, write_bytes, shutil.copy)

막지 않는 것: 읽기(grep, cat, sed -n), 빌드(./gradlew 는 core/build/ 에 씀), core 에서 밖으로 꺼내는 cp,
core 안에서의 이름 바꾸기(mv, git mv)와 지우기(rm). 이름 바꾸기와 지우기는 Edit 와 Write 로 할 수 없기 때문이다.
heredoc 의 본문(커밋 메시지 같은 글)은 셸 도구의 모양을 찾을 때 보지 않는다. 스크립트가 파일을 여는 것은 본문까지 본다.

명령은 따옴표 밖의 구분자(|, ||, &&, &, ;, 줄바꿈)에서만 나눈다. 줄 이음(역슬래시 뒤의 줄바꿈)은 한 명령으로 본다.

놓치는 것: 스크래치패드에 둔 스크립트 파일을 실행해 고치는 것, git apply 와 patch, ln, 변수로 감춘 경로,
cd core/src 안에서 상대 경로로 하는 cp 와 mv,
$'…' 같은 셸의 특수한 따옴표가 뒤의 명령을 가리는 것. 이것들과 사람이 편집기로 쓰는 파일은 빌드의 LayerTestPresenceUnitTest 가 본다.

core/src 가 나오는 명령만 막았는지 통과시켰는지를 한 줄씩 남긴다(harness_log.py). 모든 셸 명령을 남기면 본 횟수가 뜻을 잃는다.
"""

from __future__ import annotations

import json
import os
import re
import shlex
import sys

# -I 로 돌리면 이 폴더가 모듈을 찾는 길에 없다. 옆의 harness_log 를 부르려고 직접 더한다
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

import harness_log  # noqa: E402

HOOK_NAME = "block_shell_core_writes"

CORE_PATH = r"\S*core/src(?:/|(?=[\s'\"]|$))"
# core 폴더로 들어간 명령(cd core)에서만 src/main/, src/test/ 를 core 로 본다. 다른 파트의 src 는 막지 않는다
BARE_SRC = r"(?<![\w/])src/(?:main|test)/"
CD_CORE = re.compile(r"\bcd\s+['\"]?\S*\bcore\b")
CD_TARGET = re.compile(r"(?:^|[\s(;{`])cd(?:\s+['\"]?([^\s'\"]*))?")
QUOTED = re.compile(r"'[^']*'|\"(?:\\.|[^\"\\])*\"")
# 따옴표를 지운 덩어리에서 상대 경로로 쓰는 리디렉션. 2>&1, > /dev/null, > ~/x, > $VAR 은 아니다
RELATIVE_REDIRECT = re.compile(r"(?:^|[^<>&\d])\d*>>?\|?\s*(?![/~$&\d\s])\S")

HEREDOC_START = re.compile(r"(?<!<)<<-?\s*(['\"]?)([A-Za-z_]\w*)\1")

IN_PLACE = re.compile(r"\b(?:sed|perl)\b[^|;&\n]*?\s(?:-[nErsuzplaw0]*i\S*|--in-place\S*)(?=\s|$)")
INTERPRETER = re.compile(r"\b(?:python3?|node|ruby)\b")
# 쓰기가 되는 모드: w, a, x 와 r+ 계열. 읽기만 하는 r, rb 는 뺀다
WRITE_MODE = r"['\"](?:[wax][bt+]*|r[bt]*\+[bt]*)['\"]"
SCRIPT_WRITE = re.compile(
    r"open\([^)]*" + WRITE_MODE + r"|mode\s*=\s*" + WRITE_MODE + r"|write_text\(|write_bytes\(|shutil\.(?:copy|move)"
)
REDIRECT_TOKEN = re.compile(r"^\d*>>?(?:&\d*)?$|^\d*>>?\S+$|^&>")
COPY_VERBS = {"cp", "install", "rsync", "mv"}
# 명령의 머리에 오는 말. 서브셸과 묶음의 괄호 뒤도 본다
COMMAND_START = r"(?:^|[\s(;{`])"
COPY_WORD = re.compile(COMMAND_START + r"(?:cp|install|rsync|mv)\s")
TOUCH_WORD = re.compile(COMMAND_START + r"touch\s")


def core_pattern(cd_core: bool) -> re.Pattern[str]:
    return re.compile(CORE_PATH + (f"|{BARE_SRC}" if cd_core else ""))


def strip_heredoc_bodies(command: str) -> tuple[str, list[tuple[str, str]]]:
    """heredoc 의 본문을 뺀 명령의 줄과, (heredoc 이 시작한 줄, 본문)의 목록을 돌려준다.

    닫는 줄이 끝내 나오지 않으면 heredoc 이 아니었던 것(따옴표 안의 << 같은)으로 보고 명령 전체를 그대로 돌려준다.
    """
    kept: list[str] = []
    heredocs: list[tuple[str, str]] = []
    delimiter: str | None = None
    head = ""
    body: list[str] = []
    for line in command.split("\n"):
        if delimiter is not None:
            if line.strip() == delimiter:
                heredocs.append((head, "\n".join(body)))
                delimiter = None
            else:
                body.append(line)
            continue
        kept.append(line)
        start = HEREDOC_START.search(line)
        if start:
            delimiter, head, body = start.group(2), line, []
    if delimiter is not None:
        return command, []
    return "\n".join(kept), heredocs


def split_outside_quotes(text: str, *, semicolon: bool = False) -> list[str]:
    """따옴표 밖의 |, ||, &&, 줄바꿈(semicolon이면 ; 도)에서만 나눈다.

    따옴표 안에서 나누면 grep "a\\|b" 의 패턴이나 python3 -c '여러 줄' 의 스크립트가 다른 덩어리로 갈린다.
    스크립트를 볼 때는 ; 로 나누지 않는다(python3 -c "import x; open(...)").
    """
    segments: list[str] = []
    current: list[str] = []
    quote: str | None = None
    i = 0
    while i < len(text):
        char = text[i]
        if quote is not None:
            current.append(char)
            if char == "\\" and quote == '"' and i + 1 < len(text):
                current.append(text[i + 1])
                i += 1
            elif char == quote:
                quote = None
        elif char in ("'", '"'):
            quote = char
            current.append(char)
        elif (
            char == "\n"
            or text.startswith("&&", i)
            or char == "|"
            or (semicolon and char == ";")
            # 뒤에 돌리기(&)도 명령을 끝낸다. &&, &>, >&, 2>&1 의 & 는 아니다
            or (char == "&" and not text.startswith("&>", i) and (i == 0 or text[i - 1] not in ">&"))
        ):
            segments.append("".join(current))
            current = []
            if text.startswith("&&", i) or text.startswith("||", i):
                i += 1
        else:
            current.append(char)
        i += 1
    segments.append("".join(current))
    return segments


def tee_writes_core(segment: str, core: re.Pattern[str]) -> bool:
    """tee 의 파일 인자가 core/src/ 인지 본다. 따옴표 안의 'tee '(grep 'tee ' core/src/…)는 tee 가 아니다."""
    try:
        tokens = [token.lstrip("({`$").rstrip(")}`") for token in shlex.split(segment, comments=True)]
    except ValueError:
        return bool(re.search(COMMAND_START + r"tee\s[^<>]*?['\"]?(?:" + core.pattern + ")", segment))
    if "tee" not in tokens:
        return False
    for token in tokens[tokens.index("tee") + 1 :]:
        # < 뒤는 tee 가 읽는 것이다
        if token.startswith("<"):
            return False
        if not token.startswith("-") and core.search(token):
            return True
    return False


def copy_destination_is_core(segment: str, core: re.Pattern[str]) -> bool:
    """cp, install, rsync, mv 가 core/src/ 로 들어오는지 본다. mv 는 core 안에서 이름만 바꾸는 것을 막지 않는다."""
    try:
        # 명령 끝의 셸 주석(# …)을 경로로 읽지 않는다. 따옴표 안의 # 은 남는다
        tokens = shlex.split(segment, comments=True)
    except ValueError:
        # 따옴표가 맞지 않아 읽지 못하면, 복사하는 말이 있을 때만 막는다. 읽기 명령(grep "a\|b")은 막지 않는다
        return bool(COPY_WORD.search(segment)) and bool(core.search(segment))

    # 서브셸과 묶음((cp …), { cp …; }, $(cp …))의 괄호를 떼고 본다
    tokens = [token.lstrip("({`$").rstrip(")}`") for token in tokens]
    verbs = [i for i, token in enumerate(tokens) if token in COPY_VERBS]
    if not verbs:
        return False
    verb = tokens[verbs[0]]
    args: list[str] = []
    skip_next = False
    for token in tokens[verbs[0] + 1:]:
        if skip_next:
            skip_next = False
            continue
        if token in (">", ">>", "2>", "2>>", "&>"):
            skip_next = True
            continue
        if REDIRECT_TOKEN.match(token):
            continue
        args.append(token)

    target: str | None = None
    paths: list[str] = []
    take_target = False
    for arg in args:
        if take_target:
            target, take_target = arg, False
        elif arg in ("-t", "--target-directory"):
            take_target = True
        elif arg.startswith("--target-directory="):
            target = arg.split("=", 1)[1]
        elif arg.startswith("-t") and len(arg) > 2 and not arg.startswith("--"):
            target = arg[2:]
        elif not arg.startswith("-"):
            paths.append(arg)

    if target is None:
        if len(paths) < 2:
            return False
        target, paths = paths[-1], paths[:-1]
    if not core.search(target):
        return False
    # core 안에서 이름만 바꾸는 mv 는 Edit 로 할 수 없으므로 둔다
    return not (verb == "mv" and paths and all(core.search(path) for path in paths))


def find_write(command: str) -> str | None:
    """core/src/ 를 쓰는 모양이 있으면 그 이름을, 없으면 None 을 돌려준다."""
    core = core_pattern(bool(CD_CORE.search(command)))
    lines, heredocs = strip_heredoc_bodies(command)
    # 줄 이음(\ 뒤의 줄바꿈)은 한 명령이다. 나누면 cp 와 경로가 다른 덩어리로 갈린다
    lines = lines.replace("\\\n", " ")

    # 제자리 고치기는 xargs, find -exec, cd 로 core 에 닿을 수 있어 같은 덩어리가 아니어도 막는다
    if IN_PLACE.search(lines):
        return "sed -i, perl -i"
    if re.search(r"(?:^|[^<>&\d])\d*>>?\|?\s*['\"]?(?:" + core.pattern + ")", lines):
        return "리디렉션"
    if re.search(r"\bdd\b[^|;&\n]*\bof=['\"]?(?:" + core.pattern + ")", lines):
        return "dd"

    found = relative_write_inside_core(lines, core, heredocs)
    if found is not None:
        return found

    for segment in split_outside_quotes(lines, semicolon=True):
        if not core.search(segment):
            continue
        if tee_writes_core(segment, core):
            return "tee"
        if TOUCH_WORD.search(segment):
            return "touch"
        if copy_destination_is_core(segment, core):
            return "cp, install, rsync, mv"

    # 스크립트는 같은 덩어리 안에 인터프리터, 쓰기, core 경로가 다 있어야 막는다
    for segment in split_outside_quotes(lines):
        if INTERPRETER.search(segment) and SCRIPT_WRITE.search(segment) and core.search(segment):
            return "스크립트로 쓰기"
    for head, body in heredocs:
        if INTERPRETER.search(head) and SCRIPT_WRITE.search(body) and core.search(body):
            return "스크립트로 쓰기"
    return None


def relative_write_inside_core(
    lines: str,
    core: re.Pattern[str],
    heredocs: list[tuple[str, str]],
) -> str | None:
    """cd 로 core/src/ 안에 들어간 뒤의 덩어리에서 상대 경로로 쓰는 모양을 찾는다.

    덩어리를 앞에서부터 보며 cd 를 만날 때마다 안인지 밖인지를 바꾼다. 상대 경로의 cd 는 앞의 자리에 이어 붙여 본다.
    안에서 스크립트가 파일을 쓰기로 열면 경로가 상대 경로라 core/src 가 글자로 나오지 않아도 막는다.
    """
    inside = False
    for segment in split_outside_quotes(lines, semicolon=True):
        cd = CD_TARGET.search(segment)
        if cd is not None:
            target = cd.group(1) or ""
            if target.startswith(("/", "~", "$")) or not target:
                inside = bool(core.search(target))
            elif core.search(target):
                inside = True
            # 안에서 더 깊이 들어가는 상대 경로(cd dto)는 안이고, ..로 나가는 것은 알 수 없으니 밖으로 본다
            elif ".." in target.split("/"):
                inside = False
            continue
        if not inside:
            continue
        if INTERPRETER.search(segment) and script_writes(segment, heredocs):
            return "core/src 안에서 스크립트로 쓰기"
        bare = QUOTED.sub("''", segment)
        if RELATIVE_REDIRECT.search(bare):
            return "core/src 안에서 상대 경로로 리디렉션"
        tokens = bare.split()
        if "tee" in tokens and any(not token.startswith(("-", "/", "~", "$", "<")) for token in tokens[tokens.index("tee") + 1:]):
            return "core/src 안에서 상대 경로로 tee"
        if TOUCH_WORD.search(" " + bare):
            return "touch"
    return None


def script_writes(
    segment: str,
    heredocs: list[tuple[str, str]],
) -> bool:
    """덩어리의 스크립트(-c 의 글, 또는 그 덩어리가 연 heredoc 의 본문)가 파일을 쓰기로 여는지 본다."""
    if SCRIPT_WRITE.search(segment):
        return True
    if not HEREDOC_START.search(segment):
        return False
    return any(segment.strip() in head and SCRIPT_WRITE.search(body) for head, body in heredocs)


def with_start_dir(
    command: str,
    cwd: str | None,
    project_dir: str,
) -> str:
    """셸이 이미 core 안에 있으면 그 자리로 들어가는 cd 를 앞에 붙여 본다.

    셸의 자리는 호출 사이에 이어진다. #190 에서 앞선 호출로 core 에 들어가 있던 셸이 cd 없이
    sed -i 로 src/test/ 의 파일을 고쳤다. 훅이 받는 cwd 가 그 자리다.
    """
    if not cwd:
        return command
    relative = os.path.relpath(os.path.realpath(cwd), os.path.realpath(project_dir))
    if relative != "core" and not relative.startswith("core" + os.sep):
        return command
    return f"cd {shlex.quote(cwd)} && {command}"


def main() -> int:
    payload = json.load(sys.stdin)
    project_dir = os.environ.get("CLAUDE_PROJECT_DIR") or payload.get("cwd") or os.getcwd()
    original = (payload.get("tool_input") or {}).get("command")
    if not original:
        return 0
    command = with_start_dir(original, payload.get("cwd"), project_dir)
    if not core_pattern(bool(CD_CORE.search(command))).search(command):
        return 0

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
