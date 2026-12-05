---
description: simulator의 Python 코드를 쓰거나 고칠 때의 규칙 (상태, 시각, 난수, 숫자, 메시지, 서식)
paths:
  - "src/**/*.py"
---

# 코드 규칙

엔진이 지켜야 할 성질(같은 시드, 차례 자르기, 이어 가기에 같은 결과)은 `simulator/CLAUDE.md`의 "지킬 것"에 있다. 여기에는 그 성질을 깨지 않게 코드를 쓰는 법을 적는다.

## 자리

- 같은 시드면 같은 결과를 내야 하는 것은 `src/simulator/core/`에, 바깥(파일, 네트워크, 실제 시계, 명령줄)과 만나는 것은 `src/simulator/shell/`에 둔다(2026-12-02에 사용자가 정함). 새 파일이 어느 쪽인지 애매하면, 돌릴 때마다 결과가 달라질 수 있는 것을 만지는지로 가른다. 저장소의 YAML만 읽는 `master.load_factory`는 `core`다.
- `core`는 `shell`과 MQTT 라이브러리(`paho`, `aiomqtt`)를 import하지 않는다. `uv run lint-imports`가 다른 모듈을 거치는 import까지 막는다(2026-12-02에 사용자가 정함). 계약은 `pyproject.toml`의 `[tool.importlinter]`에 있다.
- import는 `from simulator.core.messages import Message`처럼 전체 주소로만 쓴다. 상대 import(`from ..core import`)는 ruff의 TID252가 막는다(2026-12-02에 사용자가 정함).

## 상태

- 엔진과 설비의 상태는 `MachineState`처럼 JSON으로 바꿀 수 있는 값(int, float, str, bool, None, list, dict)만 담는다. numpy 배열, 제너레이터, 열린 파일, 다른 객체의 참조를 넣지 않는다.
- 상태에 칸을 더하면 `Engine.snapshot`과 `Engine._load`에 함께 넣는다. 빠뜨리면 이어 가기 시험(`test_끊었다_JSON으로_되살려_이어_돌려도_끊지_않은_것과_같다`)이 잡아야 한다. 잡지 못하면 그 칸이 시험 구간에서 쓰이지 않는 것이므로 시험의 입력을 넓힌다.
- 이어 갈 상태의 모양을 바꾸면 `SNAPSHOT_VERSION`을 올린다. 예전 상태를 되살리는 길은 만들지 않는다.
- 금형이 어느 설비에 올라가 있는지처럼 설비 사이에 걸친 것은 엔진이 쥔다(`Engine.mounted`). 설비가 다른 설비의 상태를 직접 읽지 않는다.

## 시각

- 게임 시각은 한국 시간의 epoch 밀리초 정수다. 소수의 초, `datetime` 객체를 상태나 메시지에 넣지 않는다. 바꾸는 것은 `gametime`의 함수(`parse_kst`, `format_kst`, MQTT 계약의 `+09:00` 없는 글자는 `format_game`)로만 한다.
- 엔진은 실제 시계(`time.time`, `datetime.now`)를 읽지 않는다. 시각은 `advance_to`가 받은 구간에서만 나온다. 걸린 시간을 재는 것은 `shell`(명령줄)과 시험에서만 한다.
- 작업일의 경계는 `workday_start`, `workday_end`로 구한다. 06:00:00.000은 다음 작업일이다. 끝나는 시각이 경계와 같은 일은 앞 작업일에 넣지 않는다(`>=`).

## 난수

- 난수는 `core/rng.py`가 만든 주머니에서만 꺼낸다. 설비마다 사건용과 계측값용이 하나씩, 무작위 사건의 계획용이 하나다. `random` 모듈, 시드 없는 `np.random.default_rng()`, numpy의 전역 함수(`np.random.normal` 등)를 쓰지 않는다.
- 꺼내는 순서와 횟수가 곧 결과다. 조건에 따라 꺼내는 횟수가 달라지는 코드를 더하면 그 설비의 뒤 결과가 모두 바뀐다. 고치는 동안 같은 시드의 결과가 바뀌는 것은 괜찮지만, 같은 입력에서 차례의 경계나 계측값의 켜고 끔에 따라 횟수가 달라지면 안 된다.
- 계측값은 계측값용 주머니에서만 꺼낸다. 사건용 주머니에서 꺼내면 계측값을 끌 때 사건이 바뀐다.

## 숫자

- 흔들림, 정지, 셋업, 불량, 사건의 숫자는 코드에 박지 않고 `data/behavior.yaml`에서 읽는다. 기준정보(설비, 금형, 캐비티, 사이클 타임)는 `data/factory.yaml`에서 읽는다.
- 단위가 바뀌는 곳(분 → 밀리초, 초 → 밀리초)은 `gametime`의 `MINUTE`, `SECOND`를 곱한다. `60_000` 같은 숫자를 직접 쓰지 않는다.

## 메시지와 정답지

- 설비가 내보내는 것은 `core/messages.py`의 클래스로만 만들고 `Engine.emit`으로 보낸다. 순번은 `emit`이 붙인다. 순번을 설비가 따로 세지 않는다.
- 정답이 되는 것(일부러 넣은 사건, 덜 마른 LOT, 그 영향을 받은 작업지시)은 `Engine.answer`로만 적는다. 메시지의 칸, LOT 이름, 정지 사유의 글자에 정답의 실마리를 넣지 않는다.
- 상태 메시지는 상태가 바뀔 때만 보낸다(`_set_status`). 같은 상태를 다시 보내지 않는다.

## 서식과 이름

- `ruff check`와 `ruff format`을 통과시킨다. 줄 길이 120, 규칙은 `pyproject.toml`의 `select`에 있다(E, F, I, B, UP, TID252, INP001).
- 함수의 인자와 반환값에 타입을 달고 `uv run mypy`를 통과시킨다(2026-12-02에 사용자가 정함). mypy는 타입이 없는 함수의 몸통을 건너뛰므로 `src`는 타입이 없으면 실패하게 했다(`disallow_untyped_defs`). 시험 함수에는 걸지 않는다(2026-12-03에 사용자가 정함). 값 객체는 `@dataclass(frozen=True)`로 둔다.
- 상태 머신의 그 자리에서 비어 있을 수 없는 값(가동 중의 작업지시, 사출 금형의 수지)은 `_must`로 꺼낸다. 비어 있으면 멈춘다. Kotlin의 `!!`와 같다. `# type: ignore`로 넘기지 않는다.
- 설비의 상태 없이 값만 받아 계산하는 것(공정값의 `draw_setpoints`, `cycle_values`)은 모듈의 함수로 둔다. 시험이 설비를 만들거나 밑줄 메서드를 부르지 않고 바로 확인할 수 있다.
- 식별자는 영어, 주석과 docstring은 한국어로 쓴다. 주석은 무엇을 하는지가 아니라 왜 그렇게 하는지, 어떤 근거의 숫자인지를 적는다.
- 의존성을 더하거나 올릴 때는 공식 문서와 릴리스로 버전을 확인하고 `pyproject.toml`에 정확한 판(`==`)으로 고정한 뒤 `uv lock`을 돌린다. numpy를 올리면 같은 시드의 결과가 바뀔 수 있으므로 시험의 표본 범위를 함께 본다.
