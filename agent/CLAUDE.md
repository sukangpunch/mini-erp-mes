# agent

운영 에이전트. 사람의 질문에 core의 MCP 도구를 골라 불러 답한다. 조각마다의 계획과 정한 것은 `docs/plan/agent-slice-1.md`(납기 위험), `docs/plan/agent-slice-2.md`(변경안과 승인 기다리기)에 있다.

이 파일은 agent에서 코드를 쓸 때의 규칙만 다룬다. 시스템 전체의 설계 규칙, 계층 사이의 계약, 작업 분담, Git 규격은 루트의 `.claude/CLAUDE.md`에 있고 여기서 반복하지 않는다. 둘이 어긋나면 루트가 우선이다.

## 명령

```bash
cd agent
uv sync                                  # 의존성 (Python 3.14 / 개발: pytest, hypothesis, ruff, mypy, httpx)
uv run pytest                            # 전체 시험 (1초 안팎, CI와 같다). 가짜 LLM과 가짜 도구로 돈다
uv run ruff check . && uv run ruff format --check .
uv run mypy                              # 타입
mlxcel-server -m mlx-community/Qwen3.8-27B-4bit --port 8081   # 로컬 LLM (OpenAI 호환, 다른 터미널)
JWT_PUBLIC_KEY=… AGENT_LLM_MODEL=Qwen3.8-27B-4bit uv run agent   # 127.0.0.1:8000. 모델 이름은 mlxcel의 /v1/models가 돌려주는 것
```

`JWT_PUBLIC_KEY`는 core와 같은 값(X.509 DER의 base64)이다. 값은 `infra/docker-compose.local.yml`(커밋하지 않음)에 있다. 설정값은 모두 `src/agent/config/settings.py`에 있다.

## 구조

역할로 묶는다(2026-12-26에 사용자가 정함). FastAPI에는 정해진 계층 규격이 없어 공식 템플릿처럼 역할별 폴더를 쓰고 스프링의 계층에 대어 읽는다. 검사기로 방향을 막지는 않는다.

| 폴더 | 파일 | 스프링으로 치면 |
| --- | --- | --- |
| `api/` | `app.py`(`POST /agent/chat`, `/agent/chat/{conversationId}/resume`), `schemas.py` | Controller, DTO |
| `service/` | `runner.py`(`AgentService`) | Service |
| `graph/` | `graph.py`, `state.py`, `prompts.py` | 도메인 로직 |
| `client/` | `mcp_tools.py`, `llm.py` | Repository와 바깥 연결 |
| `config/` | `settings.py`, `auth.py` | 설정, Security |

(위 표는 2026-12-26에 사용자가 정함)

시험은 같은 폴더로 `tests/` 아래에 둔다. 시험 폴더에는 모두 `__init__.py`를 두고, 함께 쓰는 가짜는 `from tests.helpers import ScriptedChatModel, call, say, fake_tool`로 가져온다.

## 지킬 것

- 그래프는 LLM, 도구, 체크포인트를 넘겨받는다(`build_graph(llm, tools, execute, checkpointer)`). 그래프 안에서 LLM을 만들거나 core에 연결하지 않는다. 그래야 시험에서 가짜를 넘길 수 있다(2026-12-26에 사용자가 정함).
- 그래프는 `StateGraph`로 직접 그린다. `create_agent` 같은 완성품을 쓰지 않는다(2026-12-26에 사용자가 정함).
- LLM의 공급자, 주소, 모델 ID는 코드에 박지 않고 설정값으로 둔다. 키는 커밋하지 않는다.
- LLM에는 core가 읽기만 한다고 표시한(`readOnlyHint`) 도구만 보인다(2026-12-26에 사용자가 정함). 변경 도구 가운데는 변경안 올리기만 더한다. `execute_change`는 승인으로 이어 갈 때 그래프의 코드가 부르고 LLM에게 보이지 않는다(2026-12-26에 사용자가 정함).
- 변경안을 올리면 그래프는 `interrupt`로 멈추고 대화를 체크포인트에 저장한다. 서버는 SQLite 파일(`AGENT_CHECKPOINT_PATH`, 기본 `data/checkpoints.sqlite`, 깃에 올리지 않음)을, 시험은 메모리를 넘긴다(2026-12-26에 사용자가 정함). 체크포인트는 승인의 근거가 아니다.
- 승인 준수(실행은 승인으로 이어 간 뒤 그 변경안으로 한 번뿐)는 `tests/graph/test_approval_property.py`의 속성 시험으로 본다.
- 받은 에이전트용 토큰은 검증한 뒤 바꾸지 않고 그대로 MCP 호출에 싣는다. 사람용 토큰은 받지 않는다(AUTH-07, AUTH-08).
- 프롬프트와 도구 설명의 용어는 `ontology/ontology.yaml`을 따른다.
- 시험은 진짜 LLM과 core를 부르지 않는다. 진짜로 한 바퀴 돌린 결과는 손으로 돌려 `docs/records/`에 기록한다. 답이 맞는지를 자동으로 재는 일은 5단계의 평가셋이 맡는다(2026-12-26에 사용자가 정함).
- 새 시험을 더하면 그 시험이 잡아야 할 버그를 코드에 일부러 넣어 실패하는 것을 보고 되돌린다.
