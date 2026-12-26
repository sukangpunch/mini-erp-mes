# agent

운영 에이전트. FastAPI + LangGraph. LLM은 OpenAI 호환 API의 로컬 mlxcel로 시작한다.

만드는 법과 명령은 `CLAUDE.md`, 첫 조각의 계획은 `docs/plan/agent-slice-1.md`에 있습니다.

- 시나리오 3종: 불량 원인 조사, 납기 위험 점검, 작업지시 변경
- 문서 RAG, 승인 단계
- 평가셋과 평가 스크립트

DB에 직접 접근하지 않고 core의 MCP 도구만 호출합니다.
