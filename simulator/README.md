# simulator

공장 시뮬레이터. Python. 모든 데이터는 생성 데이터다.

- 설비별 상태 머신 (가동/대기/셋업/고장/비가동)
- 게임 시계: core가 건 시계(기준 시각과 배속)를 실제 1초쯤마다 읽어 따라 찍는다. 지금 배속은 60(실제 24분 = 게임 하루)이다. 따로 과거 데이터를 만들지 않고 돌린 만큼이 과거가 되며, 메시지는 같은 MQTT 길로 보낸다
- 설계: `docs/plan/simulator-design.md`
- 공장은 주 7일, 24시간 돈다. 쉬는 날은 근무 달력에 쉬는 날로 표시한 날뿐
- 사건 주입과 정답지 기록

## 지금 되는 것

엔진과 상태 머신(#114), core의 시계를 따라 찍기(#127), 찍은 사건을 MQTT로 보내기(#136)까지 만들었다. MQTT 없이 엔진만 돌려 JSONL 파일로 남길 수도 있다.

```bash
cd simulator
uv sync
uv run pytest
uv run simulator run --seed 42 --days 1 --out out/
```

`out/`에 메시지(`messages.jsonl`), 정답지(`answers.jsonl`), 이어 갈 상태(`snapshot.json`)가 생긴다. 작업지시를 주지 않으면 엔진을 시험하려고 만든 단순한 작업지시를 쓴다.

core가 건 시계와 작업지시 목록을 받아 따라 찍으면서, 찍은 사건을 계약(`ontology/contracts.md` 1절)대로 `factory/{설비}/{종류}`에 QoS 1로 보낸다. 계측값은 `--telemetry`를 줄 때만 QoS 0으로 보낸다. 파일에는 정답지(`answers.jsonl`)만 남는다. 다시 뜨면 시계의 기준 게임 시각부터 다시 찍으므로 실행마다 `run-날짜-시각` 폴더를 따로 만든다.

```bash
RABBITMQ_USER=… RABBITMQ_PASSWORD=… uv run simulator follow --out out/
RABBITMQ_USER=… RABBITMQ_PASSWORD=… uv run simulator watch    # 설비 20대의 지금을 터미널에 (개발 도구)
```

`watch`는 브로커의 게임 시계와 사건을 받아 설비마다 상태, 작업지시, 사이클 수, 정지 사유를 1초마다 다시 그린다(#139). 사건은 retained가 아니라서 켠 뒤에 바뀐 것부터 채운다. core를 거치지 않는 개발 도구이고, 웹의 공장 화면은 core의 SSE를 그린다.

Compose의 시뮬레이터가 떠 있으면 먼저 멈춘다(`docker compose stop simulator`). 둘이 같은 이름(`simulator`)으로 브로커에 붙으면 브로커가 먼저 붙은 쪽을 끊어, 서로 번갈아 끊기며 시계와 목록을 놓친다. 함께 돌려야 하면 `--client-id`를 다르게 준다.

## 컨테이너로 실행

`infra/`의 Compose가 이 폴더의 `Dockerfile`로 이미지를 만들어 `simulator follow`를 띄운다. 찍은 파일은 `simulator-out` 볼륨에 남는다.

```bash
cd infra
docker compose up -d --build --wait
docker compose exec simulator sh -c 'ls /app/out/*/'
```

검증한 것은 `docs/records/verification/2026-12-02-simulator-engine-properties.md`에 있다.
