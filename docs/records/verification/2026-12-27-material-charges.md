# 자재 투입 받기와 에이전트의 LOT 조회: 시뮬레이터에서 에이전트까지 한 바퀴

#212를 로컬에서 진짜 시뮬레이터, 브로커, core, LLM으로 돌린 기록입니다. 시뮬레이터가 붓는 자재 투입이 `events.charge`를 지나 DB에 쌓이고, 에이전트가 `get_material_charges`로 그 시각의 LOT를 찾는지 봅니다. 규칙은 `docs/domain/scenarios/collector.md`의 COL-07 ~ COL-09와 `docs/domain/scenarios/material-charges.md`에 있습니다.

## 환경

- 개발 Mac: Apple M4 Pro, 메모리 48GB
- LLM: mlxcel의 `mlxcel-server`, `mlx-community/Qwen3.8-27B-4bit`(127.0.0.1:8081)
- core, 시뮬레이터: 로컬 Compose(oracle, rabbitmq, core, simulator). 이 브랜치(`feat/212-material-charge`)로 이미지를 다시 만듦
- agent: 이 브랜치. 프롬프트에 자재 투입의 두 줄을 더한 것

## 준비

- 조각 2의 기록 뒤에 멈춰 둔 DB를 그대로 썼습니다. 게임 시각 12-06 05:03에 멈춰 있었고, 작업지시는 그때의 계획이 만든 것입니다.
- core가 뜰 때 V14가 기존 DB에 적용됐습니다. 로그는 `Migrating schema "MES" to version "14 - material lot without receipt"`이고 0.063초가 걸렸습니다.
- core가 브로커에 붙을 때 `events.charge`와 `events.charge.dead`가 생기고 소비자 하나가 붙었습니다.
- 공장을 켜고(`POST /api/game-clock/start`) 기다렸습니다.

## 쌓인 것

12-06 06:44에 eq08과 eq12가 처음 수지와 마스터배치를 부었습니다. 아래는 MCP 도구로 본 eq08의 05:00 ~ 12:00 구간입니다.

| 부은 시각 | 순번 | 자재 | LOT | 양 | 구간 전 | 입고 기록 |
| --- | --- | --- | --- | --- | --- | --- |
| 06:44:11.846 | 1 | R-ASA | LOT-R-ASA-562E61 | 25 | 아니오 | 없음 |
| 06:44:11.846 | 2 | R-MB-BK | LOT-R-MB-BK-EA0ED5 | 5 | 아니오 | 없음 |

eq12의 08:00 ~ 09:00 구간에서는 구간 전의 줄이 자재마다 하나씩 붙었습니다(MCH-03).

| 부은 시각 | 순번 | LOT | 구간 전 |
| --- | --- | --- | --- |
| 06:44:19.666 | 2 | LOT-R-MB-GY-270240 | 예 |
| 07:46:49.557 | 6 | LOT-R-ASA-562E61 | 예 |
| 08:02:20.581 | 7 | LOT-R-ASA-562E61 | 아니오 |
| 08:17:50.403 | 8 | LOT-R-ASA-562E61 | 아니오 |
| 08:33:22.429 | 9 | LOT-R-ASA-562E61 | 아니오 |
| 08:49:22.436 | 10 | LOT-R-ASA-562E61 | 아니오 |

- eq08과 eq12는 같은 LOT `LOT-R-ASA-562E61`을 부었고, 두 설비의 투입 모두 그 LOT 하나에 이어졌습니다(COL-07).
- `events.charge.dead`는 0개였습니다. 버려진 투입이 없습니다.
- `get_stock`으로 본 R-ASA는 현재고 0, 최근 이동 없음이었습니다. 투입이 재고를 줄이지 않았습니다(COL-08).

## 에이전트에게 물은 것

게임 시각 12-06 07:11에 물었습니다.

> eq08에서 오늘 07시부터 08시까지 만든 성형품은 어떤 수지 LOT로 만들었어? 그 LOT의 공급사도 알려줘.

| 무엇 | 값 |
| --- | --- |
| 걸린 시간 | 139.5초 |
| 부른 도구 | `list_equipment`, `get_material_charges` |
| 결론 | 수지 LOT는 LOT-R-ASA-562E61. 공급사는 알 수 없음 |

답의 근거로 06:44의 투입을 "구간 시작 시 호퍼에 있던 LOT"로 읽었습니다. 07:29의 투입은 같은 LOT라 07 ~ 08시 전체가 같은 LOT라고 답했습니다. 마스터배치는 수지가 아니라고 따로 적었습니다. 공급사는 `received: false`를 보고 "짐작해서 말씀드리기 어렵습니다"라고 답했습니다.

## 본 것

- 07:29의 투입은 물은 순간(07:11)에는 없었습니다. 답을 만드는 139.5초 동안 게임 시계가 약 2시간 20분 흘러, 도구를 부를 때는 이미 있었습니다. 시계를 켠 채로 물으면 "지금" 이후의 구간을 묻는 질문의 답이 도구를 부른 시각에 따라 달라집니다.
- core를 다시 띄운 직후 `events.status`에서 상태 순번 1이 SEQ_CONFLICT로 10번 따로 빠졌습니다(`events.status.dead`에 41개). 시뮬레이터 컨테이너를 다시 만들며 상태 순번을 1부터 다시 센 것으로 보이며, COL-02가 일부러 드러내는 경우입니다. 자재 투입은 이번에 처음 받아 부딪힐 옛 줄이 없었습니다. 시뮬레이터를 다시 만든 뒤에는 투입 순번도 같은 일을 겪습니다.
- 처음에 Compose를 로컬 파일 없이 띄워 core가 프로필 없이 떴고 DB 로그인이 거부됐습니다(ORA-01005). `-f docker-compose.yml -f docker-compose.local.yml`로 다시 띄웠습니다.

## 세 칸

| 속성으로 검사한 것 | 표본으로 확인한 것 | 가정한 것 |
| --- | --- | --- |
| 두 설비의 투입을 섞고 일부를 두 번 넣어도 투입은 설비와 순번마다 한 줄, LOT는 번호마다 한 줄(`CollectorFacadePropertyTest`, 실제 Oracle에서 40가지) | 이 기록의 eq08, eq12. 시뮬레이터가 보낸 투입이 DB에 쌓이고, 같은 LOT를 두 설비가 부어도 이어지며, 구간 전의 줄이 자재마다 하나 붙고, 재고가 줄지 않음. 에이전트의 질문 하나 | 큐의 소비자가 하나라 처음 보는 LOT를 두 투입이 동시에 만들지 않음. 늘리면 유일 제약과 다시 해 보기로 맞춰진다고 보았고 시험하지 않음 |

## 다시 해 보는 법

```bash
cd infra && docker compose -p mini-erp-mes -f docker-compose.yml -f docker-compose.local.yml up -d --build
mlxcel-server -m mlx-community/Qwen3.8-27B-4bit --port 8081 --host 127.0.0.1   # 터미널 하나
cd agent && JWT_PUBLIC_KEY=… AGENT_LLM_MODEL=Qwen3.8-27B-4bit uv run agent        # 다른 터미널. 키는 infra/docker-compose.local.yml 의 값
curl -s -X POST localhost:8080/api/game-clock/start
# 사람용 토큰으로 POST /api/auth/agent-token → 에이전트용 토큰
# 에이전트용 토큰으로 /mcp 의 get_material_charges {"equipmentCode":"eq08","from":"2026-12-06T05:00","to":"2026-12-06T12:00"}
curl -X POST 127.0.0.1:8000/agent/chat -H "Authorization: Bearer {에이전트용}" -H "Content-Type: application/json" \
  -d '{"question":"eq08에서 오늘 07시부터 08시까지 만든 성형품은 어떤 수지 LOT로 만들었어? 그 LOT의 공급사도 알려줘."}'
```
