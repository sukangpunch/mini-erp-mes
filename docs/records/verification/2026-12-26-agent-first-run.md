# 에이전트의 첫 한 바퀴: 납기 위험 점검

에이전트 조각 1(#207)을 로컬에서 진짜 LLM과 진짜 core로 돌린 기록입니다. 자동 시험은 가짜 LLM과 가짜 도구로 돌고, 이 기록은 그것이 보지 못하는 연결을 손으로 확인한 표본입니다. 계획은 `docs/plan/agent-slice-1.md`에 있습니다.

## 환경

- 개발 Mac: Apple M4 Pro, 메모리 48GB
- LLM: mlxcel 0.8.1의 `mlxcel-server`(OpenAI 호환, 127.0.0.1:8081)
- core: 로컬 Compose(oracle, rabbitmq, core, simulator). 2026-12-26의 `main`(#205까지)
- agent: `uv run agent`(127.0.0.1:8000). 도구 호출 상한 10번
- 게임 시각 2026-12-05 06:01, 공장은 멈춘 채

## 준비

수주 하나를 넣어 이번 주에 납기 위험이 생기게 했습니다.

| 수주 | 줄 | 품목 | 수량 | 납기 |
| --- | --- | --- | --- | --- |
| SO-20261205-000021 | 1 | F-GM1 그릴 몰딩 V1 | 3,000 | 2026-12-09 |
| SO-20261205-000021 | 2 | F-RC1-LH 루프랙 커버 V1 LH | 800 | 2026-12-20 |

계획 배치가 돌기 전이라 예약이 없습니다. `get_delivery_risk(days=7)`를 직접 부르면 1번 줄 하나가 위험이고 부족 수량은 3,000입니다. 2번 줄은 7일 밖입니다.

## 토큰의 문

같은 질문 창구(`POST /agent/chat`)에 토큰을 바꿔 보냈습니다.

| 보낸 토큰 | 결과 |
| --- | --- |
| 없음 | 401 `UNAUTHENTICATED` |
| 사람용 | 403 `TOKEN_NOT_ALLOWED` |
| 에이전트용 (사람용 토큰으로 `POST /api/auth/agent-token`에서 받음) | 200 |

## 모델별 결과

질문: "이번 주 납기 위험 있는 수주는?"

| 모델 | 크기 | 부른 도구 | 걸린 시간 | 수주번호 | 수량 | 한국어 |
| --- | --- | --- | --- | --- | --- | --- |
| `mlx-community/Qwen3-0.6B-4bit` | 335MB | `get_delivery_risk` 1번 | 3.6초 | 맞음 | 3,000을 적었으나 부족 수량인지 흐림 | 틀린 낱말("난기")과 같은 말의 되풀이 |

0.6B는 연결을 확인하려고 이미 받아 둔 작은 모델로 돌렸습니다. 도구는 맞게 골랐지만 답이 읽기 어렵습니다. 계획에서 고른 `mlx-community/Qwen3.8-27B-4bit`(16.1GB)는 내려받는 중입니다(초당 약 1MB).

core의 호출 기록(`GET /api/mcp/calls`)에 `get_delivery_risk`, 결과 `OK`, 사용자 1이 남았습니다. 에이전트가 받은 에이전트용 토큰이 그대로 실려 갔다는 뜻입니다.

## 세 칸

| 구분 | 내용 |
| --- | --- |
| 속성으로 검사한 것 | 없음. 에이전트는 이 조각에서 속성 시험을 두지 않았다 |
| 표본으로 확인한 것 | 위 질문 하나와 토큰 셋. 자동 시험 25개(가짜 LLM과 가짜 도구)는 그래프의 고리, 도구 오류, 상한, 읽기 전용 거르기, 토큰 검증, API의 모양을 본다 |
| 가정한 것 | mlxcel이 Qwen의 도구 호출을 OpenAI 모양으로 바꿔 준다(문서와 이 표본에서 확인). LLM의 답은 매번 조금씩 다르다 |

## 다시 해 보는 법

```bash
mlxcel-server -m mlx-community/Qwen3-0.6B-4bit --port 8081 --host 127.0.0.1
cd agent && JWT_PUBLIC_KEY=… AGENT_LLM_MODEL=Qwen3-0.6B-4bit uv run agent
# 사람용 토큰으로 POST /api/auth/agent-token → 받은 토큰으로
curl -X POST 127.0.0.1:8000/agent/chat -H "Authorization: Bearer {에이전트용}" \
  -H "Content-Type: application/json" -d '{"question":"이번 주 납기 위험 있는 수주는?"}'
```
