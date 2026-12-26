"""질문 하나를 처리하는 순서: 토큰으로 도구를 가져와 그래프를 돌린다."""

import asyncio

import pytest
from langchain_core.tools import BaseTool

from agent.service.runner import AgentUnavailable, make_runner
from tests.helpers import ScriptedChatModel, call, fake_tool, say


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


def test_LLM이_실패하면_LLM_UNAVAILABLE() -> None:
    async def load_tools(token: str) -> list[BaseTool]:
        return []

    run = make_runner(ScriptedChatModel(responses=[]), load_tools, max_tool_calls=10)

    with pytest.raises(AgentUnavailable) as e:
        asyncio.run(run("질문", "agent-token"))
    assert e.value.code == "LLM_UNAVAILABLE"
