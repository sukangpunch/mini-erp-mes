# simulator

공장 시뮬레이터. Python. 모든 데이터는 생성 데이터다.

- 설비별 상태 머신 (가동/대기/셋업/고장/비가동)
- 게임 시계: core가 건 시계(기준 시각과 배속)를 실제 1초쯤마다 읽어 따라 찍는다. 지금 배속은 288(실제 5분 = 게임 하루)이다. 따로 과거 데이터를 만들지 않고 돌린 만큼이 과거가 되며, 메시지는 같은 MQTT 길로 보낸다
- 설계: `docs/plan/simulator-design.md`
- 공장은 주 7일, 24시간 돈다. 쉬는 날은 근무 달력에 쉬는 날로 표시한 날뿐
- 사건 주입과 정답지 기록

## 지금 되는 것

엔진과 상태 머신까지 만들었다(#114). 아직 MQTT로 보내지 않고, 만든 메시지를 메모리나 JSONL 파일에 남긴다.

```bash
cd simulator
uv sync
uv run pytest
uv run simulator run --seed 42 --days 1 --out out/
```

`out/`에 메시지(`messages.jsonl`), 정답지(`answers.jsonl`), 이어 갈 상태(`snapshot.json`)가 생긴다. 작업지시를 주지 않으면 엔진을 시험하려고 만든 단순한 작업지시를 쓴다.

검증한 것은 `docs/records/verification/2026-12-02-simulator-engine-properties.md`에 있다.
