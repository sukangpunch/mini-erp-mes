"""질문 하나를 처리하는 순서: 토큰으로 도구를 가져와 그래프를 돌린다."""

import asyncio

import google.genai.errors
import httpx2
import openai
import pytest
from langchain_core.tools import BaseTool

from agent.config.auth import TokenError
from agent.service.runner import AgentUnavailable, make_runner
from tests.helpers import FailingChatModel, ScriptedChatModel, call, failing_tool, fake_tool, rejected_by_core, say


def test_받은_토큰으로_도구를_가져와_답한다() -> None:
    seen_tokens: list[str] = []

    async def load_tools(token: str) -> list[BaseTool]:
        seen_tokens.append(token)
        return [fake_tool("get_delivery_risk", "위험한 줄 없음")]

    llm = ScriptedChatModel(responses=[call("get_delivery_risk", {}, "c1"), say("위험한 수주가 없습니다.")])
    run = make_runner(llm, load_tools, max_tool_calls=10)

    result = asyncio.run(run("이번 주 납기 위험은?", "agent-token"))

    assert seen_tokens == ["agent-token"]
    assert result.answer == "위험한 수주가 없습니다."
    assert result.tool_calls == ["get_delivery_risk"]


def test_core에_닿지_못하면_CORE_UNAVAILABLE() -> None:
    async def load_tools(token: str) -> list[BaseTool]:
        raise ConnectionError("거부됨")

    run = make_runner(ScriptedChatModel(responses=[say("x")]), load_tools, max_tool_calls=10)

    with pytest.raises(AgentUnavailable) as e:
        asyncio.run(run("질문", "agent-token"))
    assert e.value.code == "CORE_UNAVAILABLE"


@pytest.mark.parametrize(("status", "code"), [(401, "UNAUTHENTICATED"), (403, "TOKEN_NOT_ALLOWED")], ids=["401", "403"])
def test_core가_토큰을_거절하면_그_상태를_그대로_돌려준다(status: int, code: str) -> None:
    async def load_tools(token: str) -> list[BaseTool]:
        raise rejected_by_core(status)

    run = make_runner(ScriptedChatModel(responses=[say("x")]), load_tools, max_tool_calls=10)

    with pytest.raises(TokenError) as e:
        asyncio.run(run("질문", "agent-token"))
    assert (e.value.status, e.value.code) == (status, code)


def test_core가_500을_돌려주면_CORE_UNAVAILABLE() -> None:
    async def load_tools(token: str) -> list[BaseTool]:
        raise rejected_by_core(500)

    run = make_runner(ScriptedChatModel(responses=[say("x")]), load_tools, max_tool_calls=10)

    with pytest.raises(AgentUnavailable) as e:
        asyncio.run(run("질문", "agent-token"))
    assert e.value.code == "CORE_UNAVAILABLE"


async def no_tools(token: str) -> list[BaseTool]:
    return []


def test_LLM_서버에_닿지_못하면_LLM_UNAVAILABLE() -> None:
    down = openai.APIConnectionError(request=httpx2.Request("POST", "http://127.0.0.1:8081/v1/chat/completions"))
    run = make_runner(FailingChatModel(error=down), no_tools, max_tool_calls=10)

    with pytest.raises(AgentUnavailable) as e:
        asyncio.run(run("질문", "agent-token"))
    assert e.value.code == "LLM_UNAVAILABLE"


def test_우리_코드의_버그는_LLM_탓으로_돌리지_않고_그대로_올린다() -> None:
    run = make_runner(FailingChatModel(error=KeyError("messages")), no_tools, max_tool_calls=10)

    with pytest.raises(KeyError):
        asyncio.run(run("질문", "agent-token"))


def test_도구를_부르는_중에_core가_토큰을_거절해도_그_상태를_돌려준다() -> None:
    # 도구 목록을 받은 뒤 LLM을 기다리는 사이에 토큰이 만료된 경우
    async def load_tools(token: str) -> list[BaseTool]:
        return [failing_tool("get_delivery_risk", rejected_by_core(401))]

    llm = ScriptedChatModel(responses=[call("get_delivery_risk", {}, "c1"), say("답")])
    run = make_runner(llm, load_tools, max_tool_calls=10)

    with pytest.raises(TokenError) as e:
        asyncio.run(run("질문", "agent-token"))
    assert e.value.status == 401


def test_Gemini의_서버_오류도_LLM_UNAVAILABLE() -> None:
    down = google.genai.errors.ServerError(503, {"error": {"message": "unavailable"}})
    run = make_runner(FailingChatModel(error=down), no_tools, max_tool_calls=10)

    with pytest.raises(AgentUnavailable) as e:
        asyncio.run(run("질문", "agent-token"))
    assert e.value.code == "LLM_UNAVAILABLE"
