# 파이썬 두 파트의 뼈대

simulator와 agent의 폴더 구조, 검사 도구, 시험 배치를 정한 기록입니다. 사용자가 파이썬의 관행을 잘 모르는 채로 정해야 해서, 먼저 조사하고(`docs/research/2026-12-python-architecture/report.md`) Claude가 질문을 하나씩 드려 사용자가 골랐습니다. 질문마다 비유와 숫자, 선택지와 결과, 흔한 방식, 권하는 것을 함께 보여 드렸습니다.

## 정한 것

| # | 질문 | 선택지 | 고른 것 | 사용자의 말 (그대로) | 날짜 |
| --- | --- | --- | --- | --- | --- |
| 1 | simulator의 폴더를 어떻게 나눌까 | S1. 한 폴더 그대로 + import 검사 / S2. `core/`와 `shell/` 두 폴더 / S3. 포트와 어댑터 | S2 (Claude가 권한 것) | "S2로 가자." | 2026-12-02 |
| 2 | 시험 폴더를 무엇을 기준으로 나눌까 | T1. 한 폴더 그대로 / T2. 소스를 따라 `tests/core/`, `tests/shell/` / T3. 종류별 `unit`, `properties`, `statistics`, `integration` | T2 (Claude가 권한 것) | "t2" | 2026-12-02 |
| 3 | 시험이 함께 쓰는 도구(`helpers.py`)를 어떻게 가져올까 | H1. 폴더마다 `__init__.py` + `from tests.helpers import kst` / H2. `conftest.py`의 픽스처로 / H3. 제품 코드 쪽(`simulator/testing.py`)으로 | H1 (Claude가 권한 것) | "H1" | 2026-12-02 |
| 4 | 평소에 시험을 어디까지 돌릴까 | A. 나누지 않음 / B. `slow` 이름표, 기본은 전체 / C. `slow` 이름표, 기본은 빠른 것만 | B (Claude가 권한 것). 처음 설명에 사용자가 "조금만더 쉽게 설명해줄래?"라고 되물어, 정비소의 정밀 점검과 간단 점검에 빗대 다시 설명함 | "B" | 2026-12-02 |
| 5 | "core는 shell을 쓰지 않는다"를 누가 지킬까 | 1. import-linter / 2. pytestarch / 3. 검사기 없이 리뷰 | 1 (Claude가 권한 것) | "1번" | 2026-12-02 |
| 6 | 타입 검사기를 쓸까, 쓴다면 무엇을 | mypy / pyright / ty / 안 씀 | mypy (Claude가 권한 것) | "mypy 로 가자" | 2026-12-02 |
| 7 | import 줄을 어떻게 쓸까 | 가. 전체 주소(절대 import)만 / 나. 상대 주소(`..`) 허용 | 가 (Claude가 권한 것) | "가" | 2026-12-02 |
| 8 | 구조를 옮기는 작업을 어느 PR에 담을까 | 가. 엔진의 PR(#114)을 먼저 내고 새 이슈로 따로 / 나. #114에 함께 | 가 (Claude가 권한 것) | "가" | 2026-12-03 |
| 9 | 어느 시험이 어느 파일을 실행하는지 재는 coverage.py를 언제 넣을까 | 이번 #116에 함께 / 다음 MQTT 작업에서 | 다음 MQTT 작업에서 | "다음 MQTT 작업에서 넣자." | 2026-12-03 |
| 10 | mypy가 타입 없는 함수의 몸통을 건너뛰는 것을 어떻게 할까 (#116의 로컬 리뷰가 짚음) | src만 엄격하게 / 시험까지 엄격하게(지금 오류 41개) / 그대로 두고 문서에 범위를 적음 | src만 엄격하게 (Claude가 권한 것) | "src만 엄격하게 (Recommended)" (선택지를 고름) | 2026-12-03 |

## 정한 것에서 따라 나오는 것

- **1번 S2:** 같은 시드면 같은 결과를 내야 하는 것(엔진, 설비, 난수, 시각, 기준정보, 작업지시, 메시지의 모양)은 `simulator/core/`에, 바깥과 만나는 것(파일 출력, MQTT, core의 차례 받기, 명령줄)은 `simulator/shell/`에 둡니다. `core`는 `shell`을 import하지 않습니다. 이 방향은 검사 도구로 막습니다(도구는 뒤의 질문에서 정함).
- **2번 T2:** 지금의 시험 파일 다섯은 `tests/core/`로 옮기고 파일 이름의 종류(`properties`, `machine_rules`, `statistics`)는 그대로 둡니다. MQTT와 차례 받기의 시험은 `tests/shell/`에 둡니다. 느린 시험을 빼고 돌리는 것은 폴더가 아니라 이름표(pytest 마커)로 합니다.
- **3번 H1:** `tests/`, `tests/core/`, `tests/shell/`에 빈 `__init__.py`를 두고 도구는 `from tests.helpers import kst`로 가져옵니다. 폴더가 다르면 같은 이름의 시험 파일을 둘 수 있습니다(2026-12-02에 스크래치에서 pytest 9.2.0의 `prepend`, `importlib` 두 방식으로 확인). 여러 시험이 나눠 쓰는 객체(`factory`)는 지금처럼 `conftest.py`의 픽스처로 둡니다.
- **4번 B:** 속성 시험(41초)과 30일 표본(8초)의 파일 맨 위에 `pytestmark = pytest.mark.slow`를 붙이고, `pyproject.toml`에 `slow`를 등록하고 잘못 쓴 이름표는 오류가 되게 합니다. `uv run pytest`는 늘 전체(약 50초)이고 CI와 같은 명령입니다. 고치는 동안에는 `uv run pytest -m "not slow"`(약 1초)를 돌리고, 마쳤다고 말하기 전에는 전체를 돌립니다.
- **5번 import-linter:** `pyproject.toml`의 `[tool.importlinter]`에 계약을 적습니다. `simulator.core`가 `simulator.shell`을 import하는 것(다른 모듈을 거치는 것까지)과 `simulator.core`가 MQTT 라이브러리를 import하는 것을 금지합니다. `uv run lint-imports`로 돌리고, CI의 "형식과 검사"에 한 줄을 더합니다. 버전은 더할 때 PyPI에서 확인해 고정합니다.
- **6번 mypy:** 2026-12-02에 지금 코드에 돌려 보니 mypy 2.4.1은 `machine.py`, `engine.py`에서 24개를 찾았고 그중 20개가 비어 있을 수 있는 값을 바로 쓴 것이었습니다(pyright 1.1.414는 시험까지 107개). 구조를 옮기면서 24개를 고치고, CI의 "형식과 검사"에 더합니다. ty는 1.0이 2026-12-01에 나와 몇 주 지켜본 뒤 다시 볼 수 있습니다. 셋 다 같은 타입 표기를 읽으므로 바꿀 때 코드는 그대로입니다.
- **7번 가:** import는 `from simulator.core.messages import Message`처럼 전체 주소로만 씁니다. ruff의 TID252를 켜서 상대 import(`from ..core import`)를 검사에서 막습니다.

## Claude가 정한 것

묻지 않고 정한 것입니다. 바꾸고 싶으면 말씀해 주세요.

- **Hypothesis의 설정은 지금 그대로 둡니다.** CI는 `CI` 환경 변수가 있어 Hypothesis의 `ci` 설정으로 매번 같은 입력 20개를 보고, 로컬은 돌릴 때마다 새 입력 20개를 봅니다(2026-12-02에 `CI`를 켜고 끄며 `derandomize`가 `True`, `False`로 바뀌는 것을 확인). 새 경우를 찾는 것은 로컬, 같은 것을 다시 보는 것은 CI라는 이 차이를 시험 규칙에 적습니다.
- **기준정보를 읽는 `load_factory`는 `core`에 둡니다.** 파일을 읽기는 하지만 저장소에 든 YAML 두 개를 읽을 뿐이고, 그 내용이 지문이 되어 같은 시드의 결과를 정합니다. 네트워크나 시계처럼 돌릴 때마다 달라지는 바깥이 아닙니다.
- **ruff의 INP001을 켭니다.** `__init__.py`가 빠진 폴더를 잡아, 3번의 약속(폴더마다 `__init__.py`)이 깨지지 않게 합니다.
- **MQTT와 agent의 질문은 그 작업을 시작할 때 묻습니다.** 보고서의 질문 가운데 MQTT 발행의 방식(동기와 비동기, 작업지시를 받는 때, 발행 확인을 기다릴지, 시험에서 쓸 브로커)과 agent의 구조, uv 워크스페이스는 그 코드를 쓰기 직전에 여쭙니다.

## 옮긴 뒤 확인한 것

2026-12-03에 #116에서 옮겼습니다.

- 옮기기 전과 뒤에 `uv run simulator run --seed 42 --days 2`를 돌려 나온 메시지(406,509개)와 정답지(188줄)가 바이트 단위로 같았습니다. 이어 갈 상태는 지문만 달랐습니다. `factory.yaml`의 주석에 적힌 시험 파일의 경로를 고쳐서입니다.
- 시험 41개가 통과합니다. 전체는 약 45초, `-m "not slow"`는 24개를 0.6초에 돌립니다.
- `lint-imports`의 두 계약은 `core/gametime.py`에 `shell`과 `paho`의 import를 일부러 넣었을 때 둘 다 깨졌습니다.
- mypy가 찾은 24개는 `_must`로 비어 있으면 멈추게 고쳤습니다. 난수를 꺼내는 순서와 횟수는 그대로입니다. 위의 바이트 비교가 그 확인입니다.
- 설비의 속을 열던 계측값 시험은 공정값을 뽑는 모듈 함수(`draw_setpoints`, `cycle_values`)를 바로 부르게 바꿨고, 같은 범위에서 통과합니다.
