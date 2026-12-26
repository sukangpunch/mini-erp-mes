"""POST /agent/chat과 POST /agent/chat/{conversationId}/resume. 토큰을 먼저 보고, 본문을 읽고, 답을 돌려준다."""

from collections.abc import Awaitable, Callable
from typing import Protocol

from fastapi import FastAPI, Header, Request
from fastapi.responses import JSONResponse
from pydantic import BaseModel, ValidationError

from agent.api.schemas import ChatRequest, ChatResponse, ResumeRequest
from agent.config.auth import TokenError
from agent.graph.graph import Answer, ConversationNotFound, ConversationNotWaiting
from agent.service.runner import AgentUnavailable


class Agent(Protocol):
    async def chat(self, question: str, token: str) -> Answer: ...

    async def resume(self, conversation_id: str, decision: str, token: str) -> Answer: ...


def error(status: int, code: str, message: str, details: list[str] | None = None) -> JSONResponse:
    # core의 ErrorResponse와 같은 모양
    return JSONResponse(status_code=status, content={"code": code, "message": message, "details": details or []})


def create_app(verify: Callable[[str], str], agent: Agent) -> FastAPI:
    app = FastAPI(title="mini-erp-mes agent")

    @app.post("/agent/chat", response_model=ChatResponse, response_model_by_alias=True)
    async def chat(request: Request, authorization: str | None = Header(default=None)) -> ChatResponse | JSONResponse:
        return await _handle(request, authorization, ChatRequest, lambda body, token: agent.chat(body.question, token))

    @app.post("/agent/chat/{conversation_id}/resume", response_model=ChatResponse, response_model_by_alias=True)
    async def resume_chat(
        conversation_id: str, request: Request, authorization: str | None = Header(default=None)
    ) -> ChatResponse | JSONResponse:
        return await _handle(
            request,
            authorization,
            ResumeRequest,
            lambda body, token: agent.resume(conversation_id, body.decision, token),
        )

    async def _handle[B: BaseModel](
        request: Request,
        authorization: str | None,
        schema: type[B],
        run: Callable[[B, str], Awaitable[Answer]],
    ) -> ChatResponse | JSONResponse:
        # 본문을 읽기 전에 토큰부터 본다. 토큰이 없는 요청에 본문의 모양을 알려 주지 않는다
        token = authorization.removeprefix("Bearer ").strip() if authorization else ""
        try:
            verify(token)
        except TokenError as e:
            return error(e.status, e.code, e.message)
        try:
            body = schema.model_validate(await request.json())
        except (ValidationError, ValueError) as e:  # ValueError: JSON이 아니거나 UTF-8이 아닌 본문
            details = (
                [f"{'.'.join(map(str, x['loc']))}: {x['msg']}" for x in e.errors()]
                if isinstance(e, ValidationError)
                else []
            )
            return error(400, "INVALID_REQUEST", "요청의 모양이 틀렸습니다", details)
        try:
            result = await run(body, token)
        except TokenError as e:
            # 우리가 통과시킨 토큰을 core가 거절했다 (그 사이에 만료 등)
            return error(e.status, e.code, e.message)
        except AgentUnavailable as e:
            return error(503, e.code, e.message)
        except ConversationNotFound:
            return error(404, "CONVERSATION_NOT_FOUND", "대화를 찾을 수 없습니다")
        except ConversationNotWaiting:
            return error(409, "CONVERSATION_NOT_WAITING", "승인을 기다리는 대화가 아닙니다")
        return ChatResponse(
            conversation_id=result.conversation_id,
            status=result.status,
            answer=result.answer,
            tool_calls=result.tool_calls,
            change_request_id=result.change_request_id,
        )

    return app
