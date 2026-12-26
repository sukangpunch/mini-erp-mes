"""POST /agent/chat. 토큰을 먼저 보고, 질문을 읽고, 답을 돌려준다."""

from collections.abc import Callable

from fastapi import FastAPI, Header, Request
from fastapi.responses import JSONResponse
from pydantic import ValidationError

from agent.api.schemas import ChatRequest, ChatResponse
from agent.config.auth import TokenError
from agent.service.runner import AgentUnavailable, Runner


def error(status: int, code: str, message: str, details: list[str] | None = None) -> JSONResponse:
    # core의 ErrorResponse와 같은 모양
    return JSONResponse(status_code=status, content={"code": code, "message": message, "details": details or []})


def create_app(verify: Callable[[str], str], run_agent: Runner) -> FastAPI:
    app = FastAPI(title="mini-erp-mes agent")

    @app.post("/agent/chat", response_model=ChatResponse, response_model_by_alias=True)
    async def chat(request: Request, authorization: str | None = Header(default=None)) -> ChatResponse | JSONResponse:
        # 질문을 읽기 전에 토큰부터 본다. 토큰이 없는 요청에 질문의 모양을 알려 주지 않는다
        token = authorization.removeprefix("Bearer ").strip() if authorization else ""
        try:
            verify(token)
        except TokenError as e:
            return error(e.status, e.code, e.message)
        try:
            body = ChatRequest.model_validate(await request.json())
        except (ValidationError, ValueError) as e:  # ValueError: JSON이 아니거나 UTF-8이 아닌 본문
            details = (
                [f"{'.'.join(map(str, x['loc']))}: {x['msg']}" for x in e.errors()]
                if isinstance(e, ValidationError)
                else []
            )
            return error(400, "INVALID_REQUEST", "요청의 모양이 틀렸습니다", details)
        try:
            result = await run_agent(body.question, token)
        except TokenError as e:
            # 우리가 통과시킨 토큰을 core가 거절했다 (그 사이에 만료 등)
            return error(e.status, e.code, e.message)
        except AgentUnavailable as e:
            return error(503, e.code, e.message)
        return ChatResponse(answer=result.answer, tool_calls=result.tool_calls)

    return app
