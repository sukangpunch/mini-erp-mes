"""질문 하나를 처리하는 순서: 토큰으로 도구를 가져와 그래프를 돌린다."""

import asyncio

import google.genai.errors
import httpx2
import openai
import pytest
from langchain_core.tools import BaseTool, StructuredTool

from agent.config.auth import TokenError
from agent.graph.graph import ConversationNotFound, ConversationNotWaiting
from agent.service.runner import AgentService, AgentUnavailable
from tests.helpers import (
    FailingChatModel,
    ScriptedChatModel,
    call,
    execute_tool,
    failing_tool,
    fake_tool,
    propose_tool,
    rejected_by_core,
    say,
)


def test_받은_토큰으로_도구를_가져와_답한다() -> None:
    seen_tokens: list[str] = []

    async def load_tools(token: str) -> list[BaseTool]:
        seen_tokens.append(token)
        return [fake_tool("get_delivery_risk", "위험한 줄 없음")]

    llm = ScriptedChatModel(responses=[call("get_delivery_risk", {}, "c1"), say("위험한 수주가 없습니다.")])
    service = AgentService(llm, load_tools, max_tool_calls=10)

    result = asyncio.run(service.chat("이번 주 납기 위험은?", "agent-token"))

    assert seen_tokens == ["agent-token"]
    assert result.answer == "위험한 수주가 없습니다."
    assert result.tool_calls == ["get_delivery_risk"]


def test_core에_닿지_못하면_CORE_UNAVAILABLE() -> None:
    async def load_tools(token: str) -> list[BaseTool]:
        raise ConnectionError("거부됨")

    service = AgentService(ScriptedChatModel(responses=[say("x")]), load_tools, max_tool_calls=10)

    with pytest.raises(AgentUnavailable) as e:
        asyncio.run(service.chat("질문", "agent-token"))
    assert e.value.code == "CORE_UNAVAILABLE"


@pytest.mark.parametrize(("status", "code"), [(401, "UNAUTHENTICATED"), (403, "TOKEN_NOT_ALLOWED")], ids=["401", "403"])
def test_core가_토큰을_거절하면_그_상태를_그대로_돌려준다(status: int, code: str) -> None:
    async def load_tools(token: str) -> list[BaseTool]:
        raise rejected_by_core(status)

    service = AgentService(ScriptedChatModel(responses=[say("x")]), load_tools, max_tool_calls=10)

    with pytest.raises(TokenError) as e:
        asyncio.run(service.chat("질문", "agent-token"))
    assert (e.value.status, e.value.code) == (status, code)


def test_core가_500을_돌려주면_CORE_UNAVAILABLE() -> None:
    async def load_tools(token: str) -> list[BaseTool]:
        raise rejected_by_core(500)

    service = AgentService(ScriptedChatModel(responses=[say("x")]), load_tools, max_tool_calls=10)

    with pytest.raises(AgentUnavailable) as e:
        asyncio.run(service.chat("질문", "agent-token"))
    assert e.value.code == "CORE_UNAVAILABLE"


async def no_tools(token: str) -> list[BaseTool]:
    return []


def test_LLM_서버에_닿지_못하면_LLM_UNAVAILABLE() -> None:
    down = openai.APIConnectionError(request=httpx2.Request("POST", "http://127.0.0.1:8081/v1/chat/completions"))
    service = AgentService(FailingChatModel(error=down), no_tools, max_tool_calls=10)

    with pytest.raises(AgentUnavailable) as e:
        asyncio.run(service.chat("질문", "agent-token"))
    assert e.value.code == "LLM_UNAVAILABLE"


def test_우리_코드의_버그는_LLM_탓으로_돌리지_않고_그대로_올린다() -> None:
    service = AgentService(FailingChatModel(error=KeyError("messages")), no_tools, max_tool_calls=10)

    with pytest.raises(KeyError):
        asyncio.run(service.chat("질문", "agent-token"))


def test_도구를_부르는_중에_core가_토큰을_거절해도_그_상태를_돌려준다() -> None:
    # 도구 목록을 받은 뒤 LLM을 기다리는 사이에 토큰이 만료된 경우
    async def load_tools(token: str) -> list[BaseTool]:
        return [failing_tool("get_delivery_risk", rejected_by_core(401), read_only=True)]

    llm = ScriptedChatModel(responses=[call("get_delivery_risk", {}, "c1"), say("답")])
    service = AgentService(llm, load_tools, max_tool_calls=10)

    with pytest.raises(TokenError) as e:
        asyncio.run(service.chat("질문", "agent-token"))
    assert e.value.status == 401


def test_Gemini의_서버_오류도_LLM_UNAVAILABLE() -> None:
    down = google.genai.errors.ServerError(503, {"error": {"message": "unavailable"}})
    service = AgentService(FailingChatModel(error=down), no_tools, max_tool_calls=10)

    with pytest.raises(AgentUnavailable) as e:
        asyncio.run(service.chat("질문", "agent-token"))
    assert e.value.code == "LLM_UNAVAILABLE"


def test_대화마다_번호를_새로_주고_이어_갈_때는_새_토큰으로_도구를_가져온다() -> None:
    seen_tokens: list[str] = []
    executed: list[object] = []

    async def load_tools(token: str) -> list[BaseTool]:
        seen_tokens.append(token)
        return [propose_tool(), execute_tool(executed)]

    llm = ScriptedChatModel(
        responses=[call("propose_work_order_change", {}, "c1"), say("승인을 기다립니다."), say("옮겼습니다.")]
    )
    service = AgentService(llm, load_tools, max_tool_calls=10)

    first = asyncio.run(service.chat("옮겨 줘", "김 대리의 토큰"))
    other = asyncio.run(AgentService(ScriptedChatModel(responses=[say("x")]), load_tools, 10).chat("안녕", "t"))
    done = asyncio.run(service.resume(first.conversation_id, "APPROVED", "박 과장의 토큰"))

    assert first.status == "WAITING_APPROVAL"
    assert first.conversation_id != other.conversation_id
    assert seen_tokens[-1] == "박 과장의 토큰"
    assert executed == [12]
    assert done.status == "ANSWERED"


def test_없는_대화와_끝난_대화를_이어_가면_서비스가_그대로_알린다() -> None:
    async def load_tools(token: str) -> list[BaseTool]:
        return [fake_tool("get_stock", "재고")]

    service = AgentService(ScriptedChatModel(responses=[say("재고 500")]), load_tools, max_tool_calls=10)
    ended = asyncio.run(service.chat("재고는?", "t"))

    with pytest.raises(ConversationNotFound):
        asyncio.run(service.resume("nope", "APPROVED", "t"))
    with pytest.raises(ConversationNotWaiting):
        asyncio.run(service.resume(ended.conversation_id, "APPROVED", "t"))


def test_같은_대화를_동시에_두_번_이어_가도_실행은_한_번이다() -> None:
    executed: list[object] = []

    async def load_tools(token: str) -> list[BaseTool]:
        return [propose_tool(), execute_tool(executed)]

    llm = ScriptedChatModel(
        responses=[call("propose_work_order_change", {}, "c1"), say("기다립니다."), say("옮겼습니다.")]
    )
    service = AgentService(llm, load_tools, max_tool_calls=10)

    async def scenario() -> list[str]:
        first = await service.chat("옮겨 줘", "t")
        both = await asyncio.gather(
            service.resume(first.conversation_id, "APPROVED", "t"),
            service.resume(first.conversation_id, "APPROVED", "t"),
            return_exceptions=True,
        )
        return [type(r).__name__ for r in both]

    outcomes = asyncio.run(scenario())

    assert executed == [12]
    assert sorted(outcomes) == ["Answer", "ConversationNotWaiting"]


def test_이어_가기가_끝나면_대화의_잠금을_남기지_않는다() -> None:
    async def load_tools(token: str) -> list[BaseTool]:
        return [propose_tool(), execute_tool([])]

    llm = ScriptedChatModel(
        responses=[call("propose_work_order_change", {}, "c1"), say("기다립니다."), say("옮겼습니다.")],
    )
    service = AgentService(llm, load_tools, max_tool_calls=10)

    async def scenario() -> None:
        first = await service.chat("옮겨 줘", "t")
        await service.resume(first.conversation_id, "APPROVED", "t")
        with pytest.raises(ConversationNotFound):
            await service.resume("없는-대화", "APPROVED", "t")

    asyncio.run(scenario())

    assert service._locks == {}


def test_실행에서_core에_닿지_못하면_503_CORE_UNAVAILABLE() -> None:
    def run(**kwargs: object) -> str:
        raise ConnectionError("끊김")

    down = StructuredTool.from_function(
        func=run, name="execute_change", description="x", args_schema={"type": "object", "additionalProperties": True}
    )

    async def load_tools(token: str) -> list[BaseTool]:
        return [propose_tool(), down]

    llm = ScriptedChatModel(responses=[call("propose_work_order_change", {}, "c1"), say("기다립니다.")])
    service = AgentService(llm, load_tools, max_tool_calls=10)

    async def scenario() -> None:
        first = await service.chat("옮겨 줘", "t")
        await service.resume(first.conversation_id, "APPROVED", "t")

    with pytest.raises(AgentUnavailable) as raised:
        asyncio.run(scenario())

    assert raised.value.code == "CORE_UNAVAILABLE"
