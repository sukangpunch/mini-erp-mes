# FastAPI 서비스와 LangGraph 에이전트(MCP 도구 클라이언트 포함)의 프로젝트 구조 관례 (2026-12 기준)

조사일: 2026-12-02. 출처 표기: **[공식]** 공식 문서·공식 저장소, **[유명]** 널리 알려진 저자·프로젝트, **[커뮤니티]** 개인 글·포럼.
버전은 PyPI JSON API(`https://pypi.org/pypi/<패키지>/json`)를 2026-12-02에 직접 조회한 값이다.

| 패키지 | 최신 버전 | 올린 날 | requires_python |
| --- | --- | --- | --- |
| fastapi | 0.165.0 | 2026-11-18 | >=3.11 |
| pydantic-settings | 2.16.3 | 2026-11-13 | >=3.11 |
| httpx | 0.29.0 | 2026-11-26 | >=3.10 |
| langgraph | 1.2.25 (1.0.0은 2025-10-17) | 2026-12-01 | >=3.10 |
| langgraph-cli | 0.4.45 | 2026-12-01 | >=3.10 |
| langgraph-checkpoint-sqlite | 3.1.3 | 2026-10-30 | >=3.10 |
| langchain | 1.5.2 (extra `mcp` → `fastmcp>=4.0.11`) | 2026-11-18 | |
| langchain-core | 1.8.5 | 2026-11-25 | >=3.11 |
| langchain-aws | 1.10.0 | 2026-11-20 | >=3.11 |
| langchain-mcp-adapters | 0.3.2 (저장소 보관됨) | 2026-08-06 | >=3.10 |
| mcp (공식 Python SDK) | 2.3.0 (1.0.0은 2024-11-25) | 2026-10-02 | >=3.10 |

(위 표는 PyPI JSON API 조회 결과. 출처: [PyPI fastapi](https://pypi.org/pypi/fastapi/json), [PyPI langgraph](https://pypi.org/pypi/langgraph/json), [PyPI mcp](https://pypi.org/pypi/mcp/json), [PyPI langchain](https://pypi.org/pypi/langchain/json) 등 같은 형식의 URL)

## 1. FastAPI 공식 지침: 여러 파일로 나누기, 의존성 주입, lifespan, 설정, 테스트, 최근 변경

### Takeaway
FastAPI 공식 문서는 `app/` 패키지 아래 `routers/`(APIRouter 하나씩), `dependencies.py`, `internal/`을 두는 단순한 계층을 예로 들고, 설정은 `config.py`의 `BaseSettings` + `@lru_cache`된 `get_settings` 의존성, 자원 초기화는 `lifespan`, 테스트 대체는 `app.dependency_overrides`로 한다. 2026년 기준 SSE(`fastapi.sse.EventSourceResponse`, 0.135.0에 추가)와 `pyproject.toml`의 `[tool.fastapi] entrypoint`가 새로 생겼다.

### Cited Findings
- 공식 "Bigger Applications" 예시 트리(원문 그대로) — [공식: FastAPI Bigger Applications](https://fastapi.tiangolo.com/tutorial/bigger-applications/)
  ```
  .
  ├── app                  # "app" is a Python package
  │   ├── __init__.py      # this file makes "app" a "Python package"
  │   ├── main.py          # "main" module, e.g. import app.main
  │   ├── dependencies.py  # "dependencies" module, e.g. import app.dependencies
  │   └── routers          # "routers" is a "Python subpackage"
  │   │   ├── __init__.py  # makes "routers" a "Python subpackage"
  │   │   ├── items.py     # "items" submodule, e.g. import app.routers.items
  │   │   └── users.py     # "users" submodule, e.g. import app.routers.users
  │   └── internal         # "internal" is a "Python subpackage"
  │       ├── __init__.py  # makes "internal" a "Python subpackage"
  │       └── admin.py     # "admin" submodule, e.g. import app.internal.admin
  ```
- `APIRouter`는 "mini `FastAPI`" 클래스이고 `prefix`, `tags`, `dependencies`, `responses`를 라우터 단위로 준다. prefix는 끝에 `/`를 붙이지 않는다. 의존성 실행 순서는 "The router dependencies are executed first, then the `dependencies` in the decorator, and then the normal parameter dependencies." 라우터 수준 의존성은 "to require authentication for a whole group of _path operations_"에 쓴다 — [공식: Bigger Applications](https://fastapi.tiangolo.com/tutorial/bigger-applications/)
- `app.include_router(admin.router, prefix="/admin", tags=["admin"], dependencies=[Depends(get_token_header)])`처럼 포함할 때 설정을 덧붙이면 원래 라우터 파일을 고치지 않고 재사용할 수 있다. 라우터끼리 `router.include_router(other)`로 중첩할 수 있고, 포함 뒤 `router.routes`를 직접 고치지 말라고 경고한다 — [공식: Bigger Applications](https://fastapi.tiangolo.com/tutorial/bigger-applications/)
- 같은 이름 `router` 충돌을 피하려고 `from .routers import items, users`처럼 서브모듈을 가져오라고 한다. 상대 import(`..dependencies`)와 절대 import(`from app.routers import ...`) 둘 다 보여 준다 — [공식: Bigger Applications](https://fastapi.tiangolo.com/tutorial/bigger-applications/)
- `pyproject.toml`에 `[tool.fastapi] entrypoint = "app.main:app"`을 두라고 권한다(VS Code 확장, FastAPI Cloud가 앱을 찾게 함) — [공식: Bigger Applications](https://fastapi.tiangolo.com/tutorial/bigger-applications/)
- 설정: `pydantic_settings.BaseSettings` + `SettingsConfigDict(env_file=".env")`를 `config.py`에 두고 전역 인스턴스를 만들지 않는다("Notice that now we don't create a default instance `settings = Settings()`"). `@lru_cache def get_settings()`를 의존성으로 쓰면 "it behaves almost as if it was just a global variable. But as it uses a dependency function, then we can override it easily for testing." 테스트에서는 `app.dependency_overrides[get_settings] = get_settings_override`. "Prefer to use the `Annotated` version if possible." — [공식: FastAPI Settings](https://fastapi.tiangolo.com/advanced/settings/)
- lifespan: `@asynccontextmanager async def lifespan(app)`에서 `yield` 앞은 요청을 받기 전, 뒤는 종료 시 실행. "If you provide a `lifespan` parameter, `startup` and `shutdown` event handlers will no longer be called. It's all `lifespan` or all events, not both." `@app.on_event`는 옛 방식. lifespan은 메인 앱에서만 돌고 마운트한 하위 앱에서는 돌지 않는다. lifespan state(yield로 dict 넘기기)는 Starlette 문서로 넘긴다 — [공식: FastAPI Lifespan Events](https://fastapi.tiangolo.com/advanced/events/)
- SSE: `from fastapi.sse import EventSourceResponse`, 경로 함수에 `yield`를 쓰고 `response_class=EventSourceResponse`. event/id/retry를 정하려면 `ServerSentEvent`를 yield, dict·Pydantic 모델은 `data:`에 JSON으로 들어감. "Added in FastAPI 0.135.0". GET 외의 메서드(POST)에서도 쓸 수 있다 — [공식: FastAPI Server-Sent Events 튜토리얼](https://fastapi.tiangolo.com/tutorial/server-sent-events/), [공식: SSE 레퍼런스](https://fastapi.tiangolo.com/reference/sse/) (검색 요약으로 확인, 본문 전체는 읽지 않음)
- 공식 풀스택 템플릿의 backend 구조(2026-12-01 push, GitHub API로 조회): `backend/app/{main.py, models.py, crud.py, utils.py, initial_data.py}`, `backend/app/api/{deps.py, main.py, routes/{items,login,private,users,utils}.py}`, `backend/app/core/{config.py, db.py, security.py}`, `backend/tests/{conftest.py, api/routes/test_*.py, crud/, utils/}`, `backend/scripts/{format,lint,test,prestart,tests-start}.sh`. 즉 계층형(api/routes, core, crud)이고 테스트는 패키지 밖 `tests/`에 앱 구조를 따라 둔다 — [공식: full-stack-fastapi-template](https://github.com/fastapi/full-stack-fastapi-template)
- FastAPI 0.165.0(2026-11-18)은 Python >=3.11을 요구한다 — [PyPI fastapi](https://pypi.org/pypi/fastapi/json)

### Inferences
- Spring의 `@RestController` ↔ `APIRouter`, `@Configuration`/`@ConfigurationProperties` ↔ `BaseSettings` + `get_settings`, `@Bean` 초기화 ↔ `lifespan`, `@MockBean` ↔ `app.dependency_overrides`로 대응해 보면 이해가 쉽다.
- 라우터 수준 `dependencies=[Depends(...)]`는 "이 묶음의 모든 경로는 JWT 필요"를 한 줄로 거는 자리라서, JWT 검증 의존성을 둘 위치로 자연스럽다.
- 화면으로 그래프 진행을 흘리는 데는 0.135.0+의 내장 `EventSourceResponse`를 쓸 수 있으므로 `sse-starlette` 같은 별도 패키지가 필수는 아니다(다만 MCP SDK 2.x는 의존성으로 `sse-starlette`를 끌어온다 — [PyPI mcp](https://pypi.org/pypi/mcp/json)).

### Gaps
- FastAPI 0.135 이후 0.165까지의 릴리스 노트 전체는 읽지 않았다. 그 사이 deprecated 된 API가 있는지는 확인하지 못했다.
- 공식 `fastapi` CLI(`fastapi dev`/`fastapi run`)의 현재 옵션은 따로 확인하지 않았다(엔트리포인트 설정만 확인).

## 2. 커뮤니티 구조 가이드: 도메인별 패키지 vs 계층형, async 함정

### Takeaway
zhanymkanov의 가이드는 `src/<도메인>/{router,schemas,models,service,dependencies,config,...}.py`의 도메인별 패키지를 권하고, 공식 풀스택 템플릿은 `api/routes`, `core`, `crud`의 계층형을 쓴다. Netflix Dispatch는 도메인별 구조의 대표 예로 자주 인용되지만 저장소가 2025-09 이후 보관(archived) 상태다. async 경로 안의 블로킹 호출이 가장 흔한 함정이다.

### Cited Findings
- zhanymkanov/fastapi-best-practices의 예시 트리(원문 그대로, 일부) — [유명: zhanymkanov/fastapi-best-practices](https://github.com/zhanymkanov/fastapi-best-practices)
  ```
  fastapi-project
  ├── alembic/
  ├── src
  │   ├── auth
  │   │   ├── router.py
  │   │   ├── schemas.py  # pydantic models
  │   │   ├── models.py  # db models
  │   │   ├── dependencies.py
  │   │   ├── config.py  # local configs
  │   │   ├── constants.py
  │   │   ├── exceptions.py
  │   │   ├── service.py
  │   │   └── utils.py
  │   ├── aws
  │   │   ├── client.py  # client model for external service communication
  │   │   ├── schemas.py
  │   │   ├── config.py
  │   │   ├── constants.py
  │   │   ├── exceptions.py
  │   │   └── utils.py
  │   ├── posts
  │   │   ├── router.py
  │   │   ├── ...
  │   ├── config.py  # global configs
  │   ├── models.py  # global models
  │   ├── exceptions.py  # global exceptions
  │   ├── pagination.py  # global module e.g. pagination
  │   ├── database.py  # db connection related stuff
  │   └── main.py
  ├── tests/
  │   ├── auth
  │   ├── aws
  │   └── posts
  ├── requirements
  │   ├── base.txt
  │   ├── dev.txt
  │   └── prod.txt
  ├── .env
  └── ...
  ```
- 같은 가이드: "Store all domain directories inside `src` folder", 다른 패키지는 "import them with an explicit module name", 외부 서비스 연동은 `aws/client.py`처럼 클라이언트 모듈로 분리, BaseSettings는 "Split it across modules and domains." — [유명: fastapi-best-practices](https://github.com/zhanymkanov/fastapi-best-practices)
- async 함정: 블로킹 I/O를 `async def` 안에서 부르면 "the event loop won't be able to run other tasks until the blocking operation completes." 동기 `def` 경로는 스레드풀에서 돈다. CPU 작업은 "offload them to worker processes" — [유명: fastapi-best-practices](https://github.com/zhanymkanov/fastapi-best-practices)
- 의존성은 검증에도 쓰고("Dependencies can validate data against database constraints"), "FastAPI caches dependency's result within a request's scope by default" — [유명: fastapi-best-practices](https://github.com/zhanymkanov/fastapi-best-practices)
- 테스트: "Set the async test client immediately, using httpx with ASGITransport." — [유명: fastapi-best-practices](https://github.com/zhanymkanov/fastapi-best-practices)
- 공식 풀스택 템플릿은 계층형(`api/routes/*.py`, `api/deps.py`, `core/config.py`, `core/security.py`, `crud.py`) — [공식: full-stack-fastapi-template](https://github.com/fastapi/full-stack-fastapi-template)
- Netflix/dispatch 저장소는 `archived: true`, 마지막 push 2025-09-03(GitHub API 조회) — [유명: Netflix/dispatch](https://github.com/Netflix/dispatch)

### Inferences
- 계층형(routes/service/repository)은 Spring 개발자에게 익숙하고 작은 서비스에 맞다. 도메인별은 도메인이 여러 개일 때 응집이 좋다. `agent/`는 DB가 없고(규칙상 MCP만 호출) 도메인 수가 적을 가능성이 높아, "DB 모델/CRUD" 칸이 비는 대신 "MCP 클라이언트(외부 서비스 client.py)"와 "그래프" 칸이 생기는 모양이 된다.
- LangGraph 노드는 비동기로 MCP와 Bedrock을 호출하게 된다. boto3 기반 호출이 동기일 경우 async 노드 안에서 그대로 부르면 위 함정에 걸릴 수 있으므로 비동기 메서드(`ainvoke`) 사용 여부를 확인해야 한다(langchain-aws의 내부 구현은 확인하지 않음).
- Dispatch는 보관된 저장소이므로 "현재 관례"의 근거로 들기보다 과거 사례로만 인용하는 편이 안전하다.

### Gaps
- Dispatch의 실제 디렉터리 트리는 이번에 뽑지 못했다(GitHub tree 조회의 필터가 맞지 않았음).
- "계층형 vs 도메인형" 중 어느 쪽이 2026년 기준 더 흔한지에 대한 정량 근거는 찾지 못했다.

## 3. LangGraph 공식 프로젝트 구조, 템플릿, 버전, 핵심 API와 human-in-the-loop

### Takeaway
LangGraph 공식 문서는 `my_agent/{agent.py, utils/{tools,nodes,state}.py}` + `langgraph.json` + 의존성 파일 + `.env`를 기본 구조로 보인다. 현재 버전은 1.2.25(2026-12-01)이고 1.0은 2025-10-17에 나왔다. 사람 승인은 `interrupt()` + 체크포인터 + `thread_id` + `Command(resume=...)`로 하며, 재개 시 노드가 처음부터 다시 실행된다는 점이 설계의 핵심 제약이다.

### Cited Findings
- 공식 Application Structure 예시 트리(원문 그대로, pyproject 판) — [공식: LangGraph Application structure](https://docs.langchain.com/oss/python/langgraph/application-structure)
  ```plaintext
  my-app/
  ├── my_agent # all project code lies within here
  │   ├── utils # utilities for your graph
  │   │   ├── __init__.py
  │   │   ├── tools.py # tools for your graph
  │   │   ├── nodes.py # node functions for your graph
  │   │   └── state.py # state definition of your graph
  │   ├── __init__.py
  │   └── agent.py # code for constructing your graph
  ├── .env # environment variables
  ├── langgraph.json  # configuration file for LangGraph
  └── pyproject.toml # dependencies for your project
  ```
- `langgraph.json` 예: `{"dependencies": ["langchain_openai", "./your_package"], "graphs": {"my_agent": "./your_package/your_file.py:agent"}, "env": "./.env"}`. `graphs`는 컴파일된 그래프나 그래프를 만드는 함수를 가리킨다. 운영 환경의 환경변수는 배포 환경에서 설정하라고 권한다 — [공식: Application structure](https://docs.langchain.com/oss/python/langgraph/application-structure)
- 공식 템플릿 `langchain-ai/react-agent`: 루트에 `langgraph.json`, `pyproject.toml`, `uv.lock`, `Makefile`, `.env.example`, `src/react_agent/`, `tests/`. README가 언급하는 파일은 `graph.py`(핵심 로직), `tools.py`, `prompts.py`(기본 시스템 프롬프트), `context.py`(설정). 보관 배너는 보이지 않음 — [공식: langchain-ai/react-agent](https://github.com/langchain-ai/react-agent)
- `interrupt(value, response_schema=None)`: JSON 직렬화 가능한 값을 호출자에게 드러내고 재개될 때까지 무기한 기다린다. 필요 조건은 체크포인터("use a durable one in production")와 `config={"configurable": {"thread_id": ...}}`("effectively your persistent cursor"). 재개는 같은 thread_id로 `Command(resume=...)`, 그 값이 `interrupt()`의 반환값이 된다 — [공식: LangGraph Interrupts](https://docs.langchain.com/oss/python/langgraph/interrupts)
- 함정: 재개 시 "the runtime restarts the entire node from the beginning" → `interrupt()` 앞의 부작용은 "should (ideally) be idempotent", 부작용은 interrupt 뒤에 두라고 권함. 맨 try/except로 감싸면 interrupt 예외를 삼킨다. 한 노드의 여러 interrupt는 "Matching is strictly index-based". 한 노드 안의 `while True` + interrupt 대신 조건부 간선으로 다시 묻기 — [공식: Interrupts](https://docs.langchain.com/oss/python/langgraph/interrupts)
- interrupt 결과 노출: 기본 `invoke()`는 `result["__interrupt__"]`, `version="v2"`는 결과의 `interrupts` 필드, 이벤트 스트리밍 `graph.stream_events(..., version="v3")`는 `stream.interrupts`와 `stream.interrupted` — [공식: Interrupts](https://docs.langchain.com/oss/python/langgraph/interrupts)
- 체크포인터: `InMemorySaver`(RAM, 재시작 시 사라짐), `SqliteSaver`("Local file-based storage for development"), `PostgresSaver`/`AsyncPostgresSaver`(운영 권장). `thread_id`는 config로 넘긴다 — [공식: LangGraph Persistence](https://docs.langchain.com/oss/python/langgraph/persistence)
- `langgraph-checkpoint-sqlite` 최신은 3.1.3(2026-10-30) — [PyPI](https://pypi.org/pypi/langgraph-checkpoint-sqlite/json)

### Inferences
- 이 프로젝트 규칙(승인 기록은 Oracle, 체크포인트는 승인의 근거가 아님)과 맞추면, `interrupt()`는 "사람에게 묻고 멈추는 UI 흐름 장치"로만 쓰고, 재개 후 노드가 "core에 승인 여부를 다시 묻고 실행 도구를 부르는" 구조가 문서의 "부작용은 interrupt 뒤에" 권고와도 맞는다. 변경안 등록(1단계)을 interrupt 앞에 두면 재개 때 다시 등록될 수 있으므로, 등록을 별도 노드로 떼거나 멱등 키를 두어야 한다는 점이 공식 함정 목록에서 바로 따라 나온다.
- 공식 문서가 SQLite 체크포인터를 "development"로 분류하므로, SQLite를 운영에 쓰는 것은 이 프로젝트의 선택(포트폴리오, 단일 인스턴스)임을 문서에 밝혀 두는 것이 좋다.
- 스트리밍 API에 `version="v2"`, `version="v3"`가 공존하므로 버전을 고정하고 어느 스트림 버전을 쓰는지 정해야 한다.

### Gaps
- react-agent 템플릿의 `src/react_agent/` 내부 파일 목록과 tests 하위 구조는 페이지에서 펼쳐지지 않아 확인하지 못했다(`state.py`, `utils.py` 존재 여부 미확인). `new-langgraph-project`, `memory-agent` 템플릿은 이번에 보지 않았다.
- `AsyncSqliteSaver.from_conn_string` 사용법은 공식 Persistence 쪽에 없어서 확인하지 못했다.
- LangChain 1.x의 `HumanInTheLoopMiddleware`(create_agent용)는 이번 출처에서 다루지 않았다.

## 4. LangGraph를 FastAPI 안에서 직접 돌리기 vs LangGraph Platform/Agent Server

### Takeaway
`langgraph.json`은 Agent Server(`langgraph dev`, `langgraph up`, LangSmith 배포)를 위한 설정이고, 이 서버에 내 FastAPI 앱을 `http.app`으로 붙일 수도 있다. 반대로 FastAPI 안에서 그래프를 직접 컴파일해 부르면 `langgraph.json`은 필수가 아니고 체크포인터, 스트리밍, 인증을 직접 다룬다.

### Cited Findings
- `langgraph.json`의 `"http": {"app": "./src/agent/webapp.py:app"}`로 FastAPI/Starlette 앱을 Agent Server에 붙인다. "Routes in your app take priority over default endpoints". 로컬은 `langgraph dev --no-browser`(기본 포트 2024). "You can deploy this app as-is to LangSmith or to your self-hosted platform." — [공식: LangSmith Custom routes](https://docs.langchain.com/langsmith/custom-routes)
- Agent Server 위에서는 그래프 팩토리 안에서 `runtime.user.identity`로 호출자를 알고, 사용자별 토큰으로 MCP 클라이언트를 만드는 예가 있다(신원은 Agent Server의 custom auth handler에서 온다) — [공식: LangChain MCP Authentication](https://docs.langchain.com/oss/python/langchain/mcp/auth)
- langchain-mcp-adapters README도 LangGraph API 서버용으로 `make_graph` 비동기 팩토리를 `langgraph.json`에 등록하는 방식을 보인다 — [공식: langchain-mcp-adapters](https://github.com/langchain-ai/langchain-mcp-adapters)
- langgraph-cli 최신 0.4.45(2026-12-01) — [PyPI](https://pypi.org/pypi/langgraph-cli/json)

### Inferences
- 직접 FastAPI에 넣는 경우: 그래프 컴파일과 체크포인터 연결은 `lifespan`, JWT 검증은 라우터 의존성, 진행 스트림은 `EventSourceResponse`로 짠다. 구조가 단순하고 모든 코드가 내 것이라 면접 설명에 유리하다.
- Agent Server를 쓰는 경우: 스레드·런·스트리밍·체크포인트 관리를 서버가 해 주지만, 서버의 체크포인트 저장소와 인증 처리 방식(custom auth)을 따라야 하고 운영 요건이 추가된다.
- 둘 다 `langgraph.json`을 둬서 `langgraph dev`(LangGraph Studio)로 그래프를 시각 디버깅하는 용도만 쓰는 절충도 가능하다(공식 문서가 이 조합을 명시하지는 않음).

### Gaps
- 자체 호스팅 Agent Server의 라이선스, LangSmith API 키 필요 여부, Postgres/Redis 요건은 이번 출처에 없어 확인하지 못했다.

## 5. Python MCP 클라이언트: langchain-mcp-adapters, langchain.mcp, 공식 mcp SDK, JWT 전달, 조회/변경 분리

### Takeaway
2026-12 기준 큰 변화가 두 가지 있다. (1) `langchain-mcp-adapters`(MultiServerMCPClient) 저장소가 보관되었고 LangChain은 `langchain[mcp]>=1.4.0`의 `langchain.mcp.MCPAdapter`(FastMCP 기반, 베타)로 옮기라고 한다. (2) 공식 `mcp` SDK가 2.x가 되며 `streamablehttp_client` 삭제, `FastMCP` → `MCPServer` 개명, HTTP 스택이 `httpx2`로 바뀌었다. 사용자별 JWT는 "요청마다 그 토큰으로 클라이언트를 만든다"가 공식 예에 가장 가까운 형태다.

### Cited Findings
- `langchain-ai/langchain-mcp-adapters`: GitHub API상 `archived: true`, 마지막 push 2026-09-16. README는 MCP 지원이 `langchain[mcp]`의 `langchain.mcp`로 옮겨졌다고 안내 — [공식: langchain-mcp-adapters](https://github.com/langchain-ai/langchain-mcp-adapters). PyPI 최신 0.3.2(2026-08-06) — [PyPI](https://pypi.org/pypi/langchain-mcp-adapters/json)
- 옛 API(참고): `MultiServerMCPClient`에 서버별 `transport`(`stdio`, `http`/`streamable_http`, `sse`)와 `headers`(`"Authorization": "Bearer YOUR_TOKEN"`)를 정적으로 준다. 헤더는 sse/http만 지원. "Example above will start a new MCP `ClientSession` for each tool invocation." 명시적 세션은 `async with client.session("math") as session: tools = await load_mcp_tools(session)`. `handle_tool_errors=True`(기본)면 도구 실행 오류를 `ToolMessage(status="error")`로 모델에 돌려주고, 전송 오류는 항상 예외 — [공식: langchain-mcp-adapters](https://github.com/langchain-ai/langchain-mcp-adapters)
- 요청마다 헤더를 바꾸는 interceptor 방식은 포럼 글에만 보였다(공식 문서로 확인 못함) — [커뮤니티: LangChain forum](https://forum.langchain.com/t/using-custom-mcp-servers-with-assistants/3651) (검색 요약으로만 봄)
- 새 API: `pip install "langchain[mcp]"`, `from langchain.mcp import MCPAdapter`, `await adapter.list_tools()` 후 `create_agent`에 넘김. "requires `langchain[mcp]>=1.4.0`", 베타. 대상은 http(s) URL(Streamable HTTP), stdio 스크립트 `Path`, transport 객체, `MCPConfig` dict, 미리 만든 `fastmcp.Client` — [공식: LangChain MCP](https://docs.langchain.com/oss/python/langchain/mcp). langchain 1.5.2의 extra `mcp`는 `fastmcp>=4.0.11` — [PyPI langchain](https://pypi.org/pypi/langchain/json)
- 인증: "`async with MCPAdapter(Client(url, auth=token)) as adapter:`", `auth`는 bearer 문자열, `"oauth"`, 또는 `httpx.Auth`. 사용자별 예: `auth = BearerAuth(token_for(user))` 후 `MCPAdapter(Client(CONFIG, auth=auth))`를 그래프 팩토리(런마다 실행) 안에서 만든다. 캐시된 응답은 검증된 사용자별로 분리하라고 함 — [공식: LangChain MCP Authentication](https://docs.langchain.com/oss/python/langchain/mcp/auth)
- 공식 `mcp` SDK 2.x 클라이언트: `from mcp import Client`, `async with Client("http://localhost:8000/mcp") as client: result = await client.call_tool("add", {"a": 1, "b": 2})`, `result.structured_content` — [공식: modelcontextprotocol/python-sdk](https://github.com/modelcontextprotocol/python-sdk)
- v1→v2 이전 안내: `streamablehttp_client` 삭제(→ `streamable_http_client`), HTTP 스택이 `httpx`/`httpx-sse` → `httpx2`, 미리 만든 `httpx2.AsyncClient`를 `streamable_http_client(...)`에 넘김, `httpx.AsyncClient(auth=provider)`는 `TypeError`. 비 2xx 응답은 `MCPError`(JSON-RPC 오류)로 나옴. 타임아웃은 float 초. 서버 쪽 `from mcp.server.fastmcp import FastMCP` → `from mcp.server.mcpserver import MCPServer, Context`. 이 안내에서 SSE가 deprecated라는 말은 보이지 않았다 — [공식: MCP Python SDK Migration](https://py.sdk.modelcontextprotocol.io/migration/)
- `mcp` 2.3.0의 의존성에 `httpx2>=2.10.0`, `pyjwt[crypto]`, `sse-starlette`, `starlette`, `uvicorn`이 있다 — [PyPI mcp](https://pypi.org/pypi/mcp/json)

### Inferences
- core(Kotlin)가 MCP 서버이므로 agent 쪽은 클라이언트만 필요하다. 선택지는 (a) `langchain.mcp.MCPAdapter`(LangChain 도구로 바로 변환, 베타), (b) 공식 `mcp` SDK `Client`를 직접 쓰고 LangChain 도구로 감싸는 얇은 어댑터를 직접 작성, (c) 보관된 `langchain-mcp-adapters`를 버전 고정해 쓰기. (c)는 유지보수가 끝났고, (a)는 베타라 API가 바뀔 수 있으며, (b)는 코드가 늘지만 JWT 전달과 조회/변경 분리를 내 코드로 명확히 보여 줄 수 있다.
- JWT 전달: 공식 예가 "런마다 사용자별 auth로 클라이언트 생성"이므로, FastAPI 의존성에서 받은 JWT를 그래프 실행 config/context에 넣고, 노드나 도구 계층이 그 토큰으로 MCP 호출을 만드는 흐름이 자연스럽다. 이 경우 그래프와 클라이언트를 앱 시작 때 하나만 만들어 공유하면 토큰이 섞일 위험이 있으므로, "그래프는 공유, 클라이언트(또는 auth)는 런마다"를 구분해야 한다. 체크포인트에 JWT를 상태로 저장하면 SQLite에 토큰이 남으므로 상태가 아닌 실행 context로 넘기는 편이 안전하다(문서에 직접 적힌 말은 아님).
- 조회/변경 분리는 MCP 프로토콜이나 어댑터가 해 주지 않는다. 도구 이름 규칙이나 core가 내려주는 도구 메타데이터(예: MCP tool annotations의 readOnlyHint 같은 힌트 — 이번에 확인하지 않음)로 agent 쪽에서 목록을 둘로 나누고, 변경 도구는 LLM에 직접 bind하지 않고 승인 노드 뒤에서만 부르는 구조가 가능하다. 최종 권한 검증은 규칙대로 core MCP 서버가 한다.
- `mcp` SDK 2.x가 `httpx2`를 쓰고 FastAPI 테스트는 `httpx`를 쓰므로, 테스트에서 MCP 호출을 가로챌 때 어느 라이브러리를 mock 하는지 주의해야 한다.

### Gaps
- `langchain.mcp`의 tool interceptor, 연결(Connections) 페이지의 상태 유지/무상태 기본값은 이번에 읽지 못했다.
- MCP 도구 annotations(`readOnlyHint`, `destructiveHint`)의 현재 명세와 Kotlin MCP SDK의 지원 여부는 확인하지 않았다.
- `httpx2`라는 패키지 이름은 migration 문서와 PyPI 의존성 목록 두 곳에서 확인했지만, 그 패키지 자체의 성격(누가 관리하는지)은 확인하지 않았다.

## 6. 평가 코드 배치: 평가셋과 스크립트를 런타임 패키지 밖에 두기

### Takeaway
LangChain 공식 문서는 평가를 `agentevals`(궤적 일치·LLM 심판)와 LangSmith(pytest 표시 또는 데이터셋 + `client.evaluate`) 두 갈래로 보이며, 파일 위치에 대한 명시적 규칙은 없다. 예시는 pytest 파일(`test_trajectory.py`)과 별도 스크립트 형태다.

### Cited Findings
- `agentevals`: `from agentevals.trajectory.match import create_trajectory_match_evaluator`, 모드 `strict`/`unordered`/`subset`/`superset`. LLM 심판은 `agentevals.trajectory.llm`(참조 궤적 없이도 가능), 비동기판은 `create_async_...` — [공식: LangChain Evals](https://docs.langchain.com/oss/python/langchain/test/evals)
- LangSmith: `@pytest.mark.langsmith` + `pytest test_trajectory.py --langsmith-output`, 또는 `{"messages": [...]}` 형태의 데이터셋을 만들고 `client.evaluate(run_agent, data=..., evaluators=[...])`. `LANGSMITH_API_KEY`가 필요 — [공식: LangChain Evals](https://docs.langchain.com/oss/python/langchain/test/evals)
- LangChain 테스트 안내는 단위 테스트(가짜 모델 + 메모리 저장), 평가(궤적), LangSmith 대규모 평가를 별개 층으로 나눈다 — [공식: LangChain Test](https://docs.langchain.com/oss/python/langchain/test)
- 커뮤니티 가이드와 공식 템플릿 모두 테스트를 앱 패키지 밖 `tests/`에 둔다 — [유명: fastapi-best-practices](https://github.com/zhanymkanov/fastapi-best-practices), [공식: full-stack-fastapi-template](https://github.com/fastapi/full-stack-fastapi-template)

### Inferences
- 이 프로젝트는 "평가셋의 정답은 시뮬레이터 정답지에서 가져온다"는 규칙이 있으므로, 평가셋 생성(정답지 → 문항)과 채점(궤적 일치, 결과 일치)을 런타임 패키지(`src/<agent>`) 밖의 `evals/`(데이터셋, 스크립트)로 두고, 빠른 단위 테스트(`tests/`)와 실제 Bedrock을 부르는 느린 평가를 pytest 마커나 디렉터리로 분리하는 방식이 위 출처들과 맞는다.
- `agentevals`의 궤적 일치(`superset`/`subset`)는 "조회 도구를 불렀는가", "승인 없이 변경 도구를 부르지 않았는가" 같은 검사에 바로 쓸 수 있다. 다만 승인 준수는 규칙상 속성 기반 테스트로 검사하므로 평가 지표와는 별도다.
- LangSmith는 외부 SaaS이고 API 키가 필요하므로 쓰지 않을 경우 `agentevals`만 로컬로 쓰는 선택지가 있다(LLM 심판 모델을 Bedrock Claude로 바꿀 수 있는지는 확인 안 함).

### Gaps
- `agentevals`의 LLM 심판에 Bedrock 모델 문자열(`bedrock_converse:...` 등)을 넘길 수 있는지 확인하지 못했다.
- 공식 문서에서 "evals 디렉터리를 어디에 두라"는 명시 규칙은 찾지 못했다.

## 7. LangGraph 그래프 테스트: 노드 단위, 가짜 LLM, 가짜 MCP 도구

### Takeaway
공식 문서는 테스트마다 그래프를 새 체크포인터로 컴파일하고, `compiled.nodes["이름"].invoke(...)`로 노드 하나를, `update_state(as_node=...)` + `interrupt_after`로 그래프 일부를 시험하라고 한다. LLM은 `GenericFakeChatModel`(도구 호출이 든 `AIMessage`를 순서대로 돌려줌)로 대신한다.

### Cited Findings
- 테스트마다 `checkpointer = MemorySaver(); compiled_graph = create_graph().compile(checkpointer=checkpointer)`. 노드 하나: `compiled_graph.nodes["node1"].invoke({"my_key": "initial_value"})`(체크포인터를 거치지 않음). 부분 실행: `update_state(config, values, as_node="node1")` 후 `invoke(None, config, interrupt_after="node3")`. 또는 그 구간을 서브그래프로 떼어 따로 호출 — [공식: LangGraph Test](https://docs.langchain.com/oss/python/langgraph/test)
- 가짜 모델: `from langchain_core.language_models.fake_chat_models import GenericFakeChatModel`(`messages` 반복자의 `AIMessage`를 호출마다 하나씩, 스트리밍 지원), 도구 호출은 `content=""`와 `tool_calls=[ToolCall(name, args, id)]`인 `AIMessage`. `GenericFakeChatModel`은 `bind_tools`를 구현하지 않으므로 하위 클래스로 `bind_tools`가 `self`를 돌려주게 해야 함. `FakeListChatModel(responses=[...])`은 문자열을 돌아가며 반환. 반복자가 소진되므로 fixture는 function 범위로. 상태 유지 시험은 `InMemorySaver()` + 같은 `thread_id` — [공식: LangChain Unit testing](https://docs.langchain.com/oss/python/langchain/test/unit-testing)
- FastAPI 쪽은 `app.dependency_overrides`로 의존성(설정 등)을 바꿔 끼운다 — [공식: FastAPI Settings](https://fastapi.tiangolo.com/advanced/settings/)
- `langchain-mcp-adapters`는 도구 실행 오류를 `ToolMessage(status="error")`로 바꿔 모델에 돌려준다(오류 경로 테스트의 기대값) — [공식: langchain-mcp-adapters](https://github.com/langchain-ai/langchain-mcp-adapters)

### Inferences
- MCP 도구를 가짜로 바꾸는 공식 방법은 찾지 못했다. 노드가 "MCP 클라이언트" 인터페이스(포트)를 주입받게 하면, 테스트에서 메모리 가짜 구현을 넘기거나 FastAPI `dependency_overrides`로 바꿀 수 있다. Spring의 포트/어댑터와 같은 발상이다. 공식 `mcp` SDK는 in-process 서버(`MCPServer`)를 transport로 붙일 수 있다고 하므로(README의 "custom transport" 언급), 가짜 MCP 서버를 Python으로 띄워 계약 시험을 하는 것도 가능해 보인다(구체 API는 미확인).
- 승인 흐름 테스트는 `interrupt` → `Command(resume=False/True)`의 두 경로를 InMemorySaver로 돌리고, "재개 전에 변경 도구가 불리지 않았다"를 가짜 MCP 클라이언트의 호출 기록으로 검사하는 형태가 된다. 속성 기반 테스트(hypothesis 등)와 묶는 것은 프로젝트 규칙에서 요구하는 부분이다.
- 노드를 순수 함수(상태 → 부분 상태)로 쓰면 `nodes["x"].invoke` 없이도 일반 함수로 시험할 수 있다(공식 문서는 `nodes[...]` 방식을 보임).

### Gaps
- `nodes["x"].invoke`가 async 노드에서도 같은지(`ainvoke` 필요 여부)는 확인하지 않았다.
- `GenericFakeChatModel` 대신 `langchain-aws` 쪽 가짜 모델이나 Bedrock 스텁(botocore Stubber) 사용 사례는 찾지 않았다.
- MCP 클라이언트를 가짜로 바꾸는 공식 예시는 찾지 못했다.
