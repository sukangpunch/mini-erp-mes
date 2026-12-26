# agent

운영 에이전트. FastAPI + LangGraph. LLM은 OpenAI 호환 API의 로컬 mlxcel로 시작한다.

만드는 법과 명령은 `CLAUDE.md`, 조각의 계획은 `docs/plan/agent-slice-1.md`, `docs/plan/agent-slice-2.md`에 있습니다.

| 시나리오 | 상태 |
| --- | --- |
| 납기 위험 점검 | 됨 (조각 1, #207) |
| 작업지시 변경: 변경안을 올리고 사람의 승인을 기다렸다 실행 | 됨 (조각 2, #209) |
| 불량 원인 조사, 문서 검색 | 조각 3, 4 |
| 평가셋과 평가 스크립트 | 5단계 |

변경안을 올리면 대화를 SQLite 파일에 저장해 멈추고, 사람이 core에서 승인하거나 거절하면 `POST /agent/chat/{conversationId}/resume`으로 이어 갑니다.

DB에 직접 접근하지 않고 core의 MCP 도구만 호출합니다.
