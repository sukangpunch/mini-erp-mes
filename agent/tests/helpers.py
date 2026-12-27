"""시험이 함께 쓰는 가짜 LLM, 가짜 도구, 시험용 키."""

import base64
import json
import time
from collections.abc import Sequence
from typing import Any

import httpx
import jwt
from cryptography.hazmat.primitives import serialization
from cryptography.hazmat.primitives.asymmetric import rsa
from langchain_core.callbacks import CallbackManagerForLLMRun
from langchain_core.language_models import BaseChatModel
from langchain_core.messages import AIMessage, BaseMessage
from langchain_core.outputs import ChatGeneration, ChatResult
from langchain_core.tools import BaseTool, StructuredTool, ToolException
from pydantic import Field


class ScriptedChatModel(BaseChatModel):
    """정해 둔 답을 차례로 내는 가짜 LLM. 받은 메시지와 묶인 도구 이름을 남긴다."""

    # 예외를 넣으면 그 차례에 LLM 서버가 실패한 것처럼 던진다
    responses: list[Any]
    seen: list[list[BaseMessage]] = Field(default_factory=list)
    bound: list[str] = Field(default_factory=list)

    @property
    def _llm_type(self) -> str:
        return "scripted"

    def _generate(
        self,
        messages: list[BaseMessage],
        stop: list[str] | None = None,
        run_manager: CallbackManagerForLLMRun | None = None,
        **kwargs: Any,
    ) -> ChatResult:
        self.seen.append(list(messages))
        # 진짜 LLM처럼 매번 새 메시지를 낸다. 같은 객체를 다시 내면 그래프가 같은 id로 보고 덧붙이지 않고 바꿔 끼운다
        response = self.responses[min(len(self.seen), len(self.responses)) - 1]
        if isinstance(response, Exception):
            raise response
        message = response.model_copy(update={"id": None})
        return ChatResult(generations=[ChatGeneration(message=message)])

    def bind_tools(self, tools: Sequence[Any], **kwargs: Any) -> ScriptedChatModel:  # type: ignore[override]
        self.bound = [tool.name for tool in tools]
        return self


class FailingChatModel(BaseChatModel):
    """부를 때마다 정해 둔 예외를 던지는 가짜 LLM."""

    error: Exception

    @property
    def _llm_type(self) -> str:
        return "failing"

    def _generate(
        self,
        messages: list[BaseMessage],
        stop: list[str] | None = None,
        run_manager: CallbackManagerForLLMRun | None = None,
        **kwargs: Any,
    ) -> ChatResult:
        raise self.error

    def bind_tools(self, tools: Sequence[Any], **kwargs: Any) -> FailingChatModel:  # type: ignore[override]
        return self


def call(name: str, args: dict[str, Any], call_id: str) -> AIMessage:
    """도구 하나를 불러 달라는 LLM의 답."""
    return AIMessage(content="", tool_calls=[{"name": name, "args": args, "id": call_id, "type": "tool_call"}])


def say(text: str) -> AIMessage:
    """도구 없이 글로 답하는 LLM의 답."""
    return AIMessage(content=text)


def fake_tool(name: str, result: str, read_only: bool = True) -> BaseTool:
    """정해 둔 글을 돌려주는 도구. MCP 도구처럼 읽기 표시를 metadata에 둔다."""

    def run(**kwargs: Any) -> str:
        return result

    return StructuredTool.from_function(
        func=run,
        name=name,
        description=f"{name} 가짜 도구",
        args_schema={"type": "object", "properties": {}, "additionalProperties": True},
        metadata={"readOnlyHint": read_only},
    )


def rejected_by_core(status: int) -> ExceptionGroup[Exception]:
    """MCP 클라이언트가 core의 거절을 올려 보내는 모양. 작업 묶음의 예외 안에 HTTP 오류가 들어 있다."""
    request = httpx.Request("POST", "http://core/mcp")
    error = httpx.HTTPStatusError("거절", request=request, response=httpx.Response(status, request=request))
    return ExceptionGroup("unhandled errors in a TaskGroup", [error])


def failing_tool(name: str, error: Exception | None = None, read_only: bool | None = None) -> BaseTool:
    """예외를 던지는 도구. 정하지 않으면 연결이 끊긴 것처럼 던진다. read_only를 주면 읽기 표시를 붙인다."""

    def run(**kwargs: Any) -> str:
        raise error or ConnectionError("core에 닿지 못함")

    return StructuredTool.from_function(
        func=run,
        name=name,
        description=f"{name} 실패하는 도구",
        args_schema={"type": "object", "properties": {}, "additionalProperties": True},
        metadata=None if read_only is None else {"readOnlyHint": read_only},
    )


class KeyPair:
    """시험용 RSA 키 쌍. core처럼 검증 키를 X.509 DER의 base64로 낸다."""

    def __init__(self) -> None:
        self.private = rsa.generate_private_key(public_exponent=65537, key_size=2048)
        der = self.private.public_key().public_bytes(
            serialization.Encoding.DER, serialization.PublicFormat.SubjectPublicKeyInfo
        )
        self.public_base64 = base64.b64encode(der).decode()

    def token(self, scope: str | None = "agent", issuer: str = "mini-erp-mes-core", expires_in: int = 3600) -> str:
        now = int(time.time())
        claims: dict[str, Any] = {"iss": issuer, "sub": "1", "iat": now, "exp": now + expires_in}
        if scope is not None:
            claims["scope"] = scope
        return jwt.encode(claims, self.private, algorithm="RS256")


# 변경 도구의 가짜. 그래프, 속성 시험, 서비스 시험이 함께 쓴다
PROPOSE_ARGS = {"workOrderNo": "WO-31", "toEquipmentCode": "eq10", "toWorkDate": "2026-12-05", "reason": "eq09 고장"}
PROPOSED = json.dumps({"changeRequestId": 12, "status": "PROPOSED", "preview": {}})


def propose_tool(result: str = PROPOSED, calls: list[dict[str, Any]] | None = None) -> BaseTool:
    """변경안을 올리는 가짜 도구. core처럼 읽기 표시가 거짓이다."""

    def run(**kwargs: Any) -> str:
        if calls is not None:
            calls.append(kwargs)
        if not result.startswith("{"):
            # core의 업무 오류. MCP 어댑터처럼 status="error"인 결과가 되게 한다
            raise ToolException(result)
        return result

    return StructuredTool.from_function(
        func=run,
        name="propose_work_order_change",
        description="가짜 변경안 올리기",
        args_schema={"type": "object", "properties": {}, "additionalProperties": True},
        metadata={"readOnlyHint": False},
        handle_tool_error=lambda e: str(e),
    )


def execute_tool(executed: list[Any], result: str = '{"changeRequestId": 12, "status": "EXECUTED"}') -> BaseTool:
    def run(**kwargs: Any) -> str:
        executed.append(kwargs.get("changeRequestId"))
        return result

    return StructuredTool.from_function(
        func=run,
        name="execute_change",
        description="가짜 실행",
        args_schema={"type": "object", "properties": {}, "additionalProperties": True},
        metadata={"readOnlyHint": False},
    )
