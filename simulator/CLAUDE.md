# simulator

가상 공장의 설비 20대를 흉내 내는 시뮬레이터. 설계는 `docs/plan/simulator-design.md`, 기준정보의 원본은 `docs/domain/master-data.md`에 있다.

이 파일과 `simulator/.claude/`는 simulator에서 코드를 쓸 때의 규칙만 다룬다. 시스템 전체의 설계 규칙, 계층 사이의 계약, 작업 분담, Git 규격은 루트의 `.claude/CLAUDE.md`에 있고 여기서 반복하지 않는다. 둘이 어긋나면 루트가 우선이다.

## 명령

```bash
cd simulator
uv sync                                  # 의존성 (Python 3.14, numpy, pyyaml / 개발: pytest, hypothesis, ruff, import-linter, mypy)
uv run pytest                            # 전체 시험 (약 50초, CI와 같다)
uv run pytest -m "not slow"              # 빠른 것만 (약 1초). 고치는 동안
uv run ruff check . && uv run ruff format --check .
uv run lint-imports                      # core가 shell과 MQTT 라이브러리를 import하지 않는지
uv run mypy                              # 타입
uv run simulator run --seed 42 --days 1 --out out/   # MQTT 없이 돌려 JSONL로 남긴다
RABBITMQ_USER=… RABBITMQ_PASSWORD=… uv run simulator follow --out out/   # core가 건 시계와 작업지시 목록을 받아 따라 찍고 MQTT로 보낸다
RABBITMQ_USER=… RABBITMQ_PASSWORD=… uv run simulator watch   # 설비 20대의 지금을 터미널에 1초마다 (개발 도구)
```

## 구조

소스는 같은 시드면 같은 결과를 내야 하는 `core`와 바깥과 만나는 `shell`로 나뉜다. `core`는 `shell`과 MQTT 라이브러리를 import하지 않고, `lint-imports`가 이를 막는다(2026-12-02에 사용자가 정함). 시험도 같은 모양으로 `tests/core/`, `tests/shell/`에 둔다(2026-12-02에 사용자가 정함). 정한 과정은 `docs/design/python-architecture-decisions.md`에 있다.

| 경로 | 하는 일 |
| --- | --- |
| `data/factory.yaml` | 기준정보 가운데 시뮬레이터가 쓰는 것. 원본 문서와 같은지는 `tests/core/test_master.py`가 본다 |
| `data/behavior.yaml` | 흔들림, 정지, 셋업, 불량, 사건의 숫자와 그 근거 |
| `src/simulator/core/engine.py` | 다음 일로 건너뛰는 엔진, `advance_to`, 이어 갈 상태(`snapshot`, `restore`) |
| `src/simulator/core/machine.py` | 설비 한 대의 상태 머신, 공정값을 뽑는 함수 |
| `src/simulator/core/rng.py` | 설비마다의 난수 주머니 |
| `src/simulator/core/` 그 밖 | 게임 시각(`gametime`), 기준정보 읽기(`master`), 메시지와 MQTT 계약의 JSON 모양(`messages`의 `to_contract`), 작업지시(`orders`) |
| `src/simulator/core/follow.py` | 받은 시계와 작업지시 목록으로 어디까지 찍을지 정하는 감독관. 실제 시각은 인자로 받는다(FOL-01 ~ FOL-06) |
| `src/simulator/shell/` | 브로커와의 연결 하나로 시계와 목록 받기와 사건 보내기(`broker`, paho-mqtt), 1초 바퀴(`follow_loop`), 출구(`sinks`: 따라 찍을 때는 MQTT와 정답지 파일, `run`은 JSONL 파일), 터미널 현황판(`board`, 브로커를 직접 보는 개발 도구), 명령줄(`cli`) |

## 규칙의 위치

`simulator/.claude/rules/`의 파일은 해당 경로의 파일을 다룰 때 읽힌다.

| 파일 | 내용 | 대상 경로 |
| --- | --- | --- |
| `code-convention.md` | 상태, 시각, 난수, 숫자, 메시지와 정답지, 서식 | `src/**/*.py` |
| `test-convention.md` | 세 가지 시험(속성, 규칙의 사례, 표본), 시험이 잡는지 보기 | `tests/**/*.py` |
| `data-files.md` | `factory.yaml`, `behavior.yaml`의 숫자를 바꾸는 순서 | `data/**` |

## 작업 분담에서 simulator에 해당하는 것

- 상태 머신은 함께 하는 영역이다. 상태, 사건, 규칙을 더하거나 바꾸기 전에 계획을 보여 주고 승인받는다. 계획이 길면 루트 규칙대로 조각마다 질문으로 이해를 검토한다.
- 메시지의 모양과 토픽은 계약이라 루트의 `contract-change` 절차를 따른다. 수집기의 멱등성 설계는 사용자가 직접 하므로, 시뮬레이터가 일부러 메시지를 빠뜨리거나 겹쳐 보내는 장치는 그 설계를 본 뒤에 만든다.

## 지킬 것

- 엔진의 상태는 모두 JSON으로 바꿀 수 있는 값으로 둔다. 제너레이터, 열린 파일, numpy 배열을 상태에 넣지 않는다. 이어 갈 상태는 시뮬레이터가 자기 디스크 볼륨에 JSON으로 저장한다(`docs/plan/simulator-design.md`의 결정 2-3).
- 난수는 그 설비의 주머니에서만 꺼낸다. 다른 설비나 전역 주머니에서 꺼내면 버튼 사건 하나가 공장 전체를 바꾼다(`test_버튼_사건은_그_설비만_바꾼다`).
- 계측값은 계측값용 주머니에서만 꺼낸다. 계측값을 꺼도 사건이 그대로여야 한다.
- 같은 게임 시각에 겹치는 일의 순서는 (시각, 종류의 순서, 설비 순번)으로만 정한다. 넣은 순서나 차례의 경계에 기대지 않는다.
- 숫자를 바꾸면 `behavior.yaml`의 근거 주석과 `tests/core/test_statistics.py`의 범위를 함께 본다.
- 메시지의 JSON 모양과 토픽은 루트의 MQTT 계약(`ontology/contracts.md`)을 따른다. 바꿀 때는 core와 한 커밋에서 고친다.
- 호퍼에 남은 kg은 포대를 언제 부을지 정하려고 엔진 안에서만 센다. 메시지로 내보내지 않는다. 루트 규칙의 "호퍼 잔량은 추적하지 않는다"는 장부(재고)의 이야기다.
- 덜 말랐다는 것, 일부러 넣은 사건이라는 것처럼 정답이 되는 것은 메시지에 싣지 않고 정답지에만 적는다. LOT 이름도 성한 것과 같은 모양으로 짓는다.
