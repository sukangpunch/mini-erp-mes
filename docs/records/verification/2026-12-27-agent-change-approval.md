# 에이전트의 변경안과 승인 기다리기: 승인 한 번, 거절 한 번

에이전트 조각 2(#209)를 로컬에서 진짜 LLM과 진짜 core로 돌린 기록입니다. 사람이 작업지시를 옮겨 달라고 하면 에이전트가 변경안을 올리고 멈추고, 사람이 core에서 승인하거나 거절한 뒤 그 결과를 실어 이어 가는 길을 봅니다. 계획은 `docs/plan/agent-slice-2.md`에 있습니다.

## 환경

- 개발 Mac: Apple M4 Pro, 메모리 48GB
- LLM: mlxcel 0.8.1의 `mlxcel-server`, `mlx-community/Qwen3.8-27B-4bit`(127.0.0.1:8081)
- core: 로컬 Compose(oracle, rabbitmq, core, simulator). 2026-12-26의 `main`(#208까지)
- agent: 이 브랜치. 도구 호출 상한 10번, 체크포인트는 `agent/data/checkpoints.sqlite`

## 준비

수주 SO-20261205-000021(F-GM1 3,000개 납기 12-09, F-RC1-LH 800개 납기 12-20)을 넣고 게임 시계를 켜 12-06 05:00의 계획을 돌렸습니다. 계획 카드를 확인하니 작업지시 넷이 생겼고, 12-06 06:00에 시작하기 전에 사람이 공장을 멈췄습니다(게임 시각 12-06 05:03).

| 작업지시 | 설비 | 품목 | 작업일 |
| --- | --- | --- | --- |
| WO-20261206-000021 | eq12 | S-GM1 | 12-06 |
| WO-20261206-000023 | eq06 | S-RC1-LH | 12-06 |
| WO-20261207-000022 | as03 | F-GM1 | 12-07 |
| WO-20261207-000024 | as01 | F-RC1-LH | 12-07 |

미리보기로 옮길 수 있는 자리를 찾아 두었습니다. S-GM1의 금형은 eq12에만, S-RC1-LH의 금형은 eq06과 eq08에만 올라갑니다.

## 승인

질문: "eq06이 고장이야. WO-20261206-000023을 오늘(12월 6일) eq08로 옮겨 줘."

| 걸음 | 결과 |
| --- | --- |
| ① `POST /agent/chat` | 200, 138.5초. `WAITING_APPROVAL`, 변경안 #21. 부른 도구: `preview_work_order_change`, `list_equipment`, `propose_work_order_change` |
| 답 | eq06 → eq08, 06:00 시작 22:07:30 끝(원래 20:45보다 1시간 22분 늦음), 금형 교체 필요, 기다리게 되는 조립 없음, 납기(12-20) 위험 없음, 승인하면 시스템이 실행 |
| ② 사람용 토큰으로 `POST /api/change-requests/21/approve` | 200, 승인됨 |
| ③ 새로 받은 에이전트용 토큰으로 `POST /agent/chat/{대화}/resume` `{"decision":"APPROVED"}` | 200, 12.6초. `ANSWERED`. 부른 도구 끝에 `execute_change` |
| 답 | 변경안 #21이 승인되어 실행됨, eq08 06:00~22:07:30 |
| ④ 같은 대화를 한 번 더 이어 감 | 409 `CONVERSATION_NOT_WAITING` |
| core | 변경안 #21 실행됨. `list_work_orders`에서 WO-20261206-000023이 eq08. 호출 기록에 `propose_work_order_change` OK, `execute_change` OK |
| 시계 | 사람이 멈춰 둔 공장이라 변경안이 끝나도 멈춘 채(APV-10) |

답의 숫자(시작과 끝, 셋업, 납기)는 core가 변경안에 적은 미리보기와 같습니다. 원래의 끝 20:45도 미리보기의 `from`과 같습니다.

## 거절

질문: "eq12 금형 점검이 오늘 잡혔어. WO-20261206-000021을 eq12의 12월 7일로 미뤄 줘."

| 걸음 | 결과 |
| --- | --- |
| ① 질문 | 200, 146.6초. `WAITING_APPROVAL`, 변경안 #22. 부른 도구: `list_work_orders`, `list_equipment`, `preview_work_order_change`, `propose_work_order_change` |
| 답 | 12/6 → 12/7, 같은 설비라 셋업 없음, 조립 WO-20261207-000022(as03)가 하루 기다리게 됨, 납기 12/9 위험 없음 |
| ② `POST /api/change-requests/22/reject` | 200, 거절됨 |
| ③ `resume` `{"decision":"REJECTED"}` | 200, 10.0초. `ANSWERED`. `execute_change`를 부르지 않음 |
| 답 | 변경안 #22가 거절되어 실행되지 않음, 작업지시는 eq12 12/6 그대로, 다시 하려면 새 변경안을 올려야 함 |
| ④ 한 번 더 이어 감 | 409 `CONVERSATION_NOT_WAITING` |
| core | 변경안 #22 거절됨. WO-20261206-000021은 eq12 그대로 |

## 본 것

- 첫 질문에 140초 안팎이 걸립니다. 27B가 도구를 서너 번 고르며 LLM을 네다섯 번 부르기 때문입니다. 이어 가기는 LLM을 한 번만 불러 10~13초입니다. 첫 조각 기록과 같은 문제로, 웹 패널을 붙일 때 다룹니다.
- 승인 질문에서 사람이 eq08을 말했는데도 LLM이 `list_equipment`를 한 번 더 불렀습니다. 틀린 것은 아니지만 시간이 듭니다.
- 이 기록 전에 옮길 자리를 찾으려고 미리보기를 손으로 열여섯 번 불렀습니다(대부분 `WORK_ORDER_CHANGE_NOT_ALLOWED`). 그 호출도 core의 호출 기록에 남아 있습니다.

## 세 칸

| 구분 | 내용 |
| --- | --- |
| 속성으로 검사한 것 | 승인 준수(에이전트 쪽): 무작위 LLM 대본(글, 조회, 변경안 올리기, `execute_change`를 이름으로 부르려는 시도)과 무작위 이어 가기(승인, 거절, 0~3번) 200가지에서 실행은 승인으로 이어 간 뒤 그 변경안으로 한 번뿐이고, 기다리지 않는 대화는 이어지지 않는다(`agent/tests/graph/test_approval_property.py`). core 쪽의 승인 준수는 `ChangeExecutionFacadePropertyTest`(#190) |
| 표본으로 확인한 것 | 위의 승인 한 번과 거절 한 번. 자동 시험 51개(가짜 LLM과 가짜 도구): 멈추기, 이어 가기, SQLite에 남아 그래프를 새로 만들어도 이어 가기, API의 상태 코드 |
| 가정한 것 | 화면이 실어 보내는 결과가 core의 결정과 같다(틀려도 승인 없이 바뀌지 않는 것은 core가 막는다). LangGraph의 `interrupt`가 이어 갈 때 멈춘 노드부터 다시 돈다(문서와 시험에서 확인) |

## 다시 해 보는 법

```bash
mlxcel-server -m mlx-community/Qwen3.8-27B-4bit --port 8081 --host 127.0.0.1
cd agent && JWT_PUBLIC_KEY=… AGENT_LLM_MODEL=Qwen3.8-27B-4bit uv run agent
# 사람용 토큰으로 POST /api/auth/agent-token → 에이전트용 토큰
curl -X POST 127.0.0.1:8000/agent/chat -H "Authorization: Bearer {에이전트용}" -H "Content-Type: application/json" \
  -d '{"question":"eq06이 고장이야. WO-…을 오늘 eq08로 옮겨 줘."}'
curl -X POST localhost:8080/api/change-requests/{번호}/approve -H "Authorization: Bearer {사람용}"
curl -X POST 127.0.0.1:8000/agent/chat/{conversationId}/resume -H "Authorization: Bearer {에이전트용}" \
  -H "Content-Type: application/json" -d '{"decision":"APPROVED"}'
```
