"""그래프: 변경안을 올리면 멈추고, 승인이나 거절을 받아 이어 간다 (조각 2)."""

import asyncio
from pathlib import Path
from typing import Any

import httpx2
import openai
import pytest
from langchain_core.messages import AIMessage, HumanMessage, ToolMessage
from langchain_core.tools import BaseTool, StructuredTool
from langgraph.checkpoint.sqlite.aio import AsyncSqliteSaver

from agent.graph.graph import (
    ConversationNotFound,
    ConversationNotWaiting,
    CoreUnreachable,
    build_graph,
    resume,
    start,
)
from tests.helpers import (
    PROPOSE_ARGS,
    ScriptedChatModel,
    call,
    execute_tool,
    fake_tool,
    propose_tool,
    rejected_by_core,
    say,
)


def proposing_llm() -> ScriptedChatModel:
    return ScriptedChatModel(
        responses=[
            call("preview_work_order_change", {"workOrderNo": "WO-31"}, "c1"),
            call("propose_work_order_change", PROPOSE_ARGS, "c2"),
            say("변경안 #12를 올렸습니다. 승인을 기다립니다."),
            say("WO-31을 eq10으로 옮겼습니다."),
        ]
    )


def tools() -> list[BaseTool]:
    return [fake_tool("preview_work_order_change", "eq10 22시 시작, 납기 지킴"), propose_tool()]


def test_변경안을_올리면_LLM이_알린_뒤_멈추고_변경안_번호를_돌려준다() -> None:
    executed: list[Any] = []
    graph = build_graph(proposing_llm(), tools(), execute_tool(executed))

    result = asyncio.run(start(graph, "c7", "WO-31을 eq10으로 옮겨 줘"))

    assert result.status == "WAITING_APPROVAL"
    assert result.change_request_id == 12
    assert result.conversation_id == "c7"
    assert result.answer == "변경안 #12를 올렸습니다. 승인을 기다립니다."
    assert result.tool_calls == ["preview_work_order_change", "propose_work_order_change"]
    assert executed == []


def test_승인으로_이어_가면_코드가_그_변경안을_실행하고_LLM이_결과를_알린다() -> None:
    executed: list[Any] = []
    llm = proposing_llm()
    graph = build_graph(llm, tools(), execute_tool(executed))
    asyncio.run(start(graph, "c7", "옮겨 줘"))

    result = asyncio.run(resume(graph, "c7", "APPROVED"))

    assert executed == [12]
    assert result.status == "ANSWERED"
    assert result.change_request_id == 12
    assert result.answer == "WO-31을 eq10으로 옮겼습니다."
    assert result.tool_calls[-1] == "execute_change"
    # LLM은 실행 결과를 사람의 말로 바꿀 수 있게 본다
    assert "EXECUTED" in llm.seen[-1][-1].text


def test_거절로_이어_가면_실행하지_않고_LLM이_거절을_알린다() -> None:
    executed: list[Any] = []
    llm = proposing_llm()
    graph = build_graph(llm, tools(), execute_tool(executed))
    asyncio.run(start(graph, "c7", "옮겨 줘"))

    result = asyncio.run(resume(graph, "c7", "REJECTED"))

    assert executed == []
    assert result.status == "ANSWERED"
    last = llm.seen[-1][-1]
    assert isinstance(last, HumanMessage)
    assert "거절" in last.text


def test_LLM에게는_실행_도구가_보이지_않고_이름으로_불러도_실행되지_않는다() -> None:
    executed: list[Any] = []
    llm = ScriptedChatModel(responses=[call("execute_change", {"changeRequestId": 12}, "c1"), say("못 했습니다.")])
    graph = build_graph(llm, tools(), execute_tool(executed))

    result = asyncio.run(start(graph, "c7", "12번 실행해"))

    assert "execute_change" not in llm.bound
    assert executed == []
    assert result.status == "ANSWERED"
    error = llm.seen[-1][-1]
    assert isinstance(error, ToolMessage) and error.text.startswith("UNKNOWN_TOOL")


def test_변경안_올리기가_오류면_멈추지_않는다() -> None:
    waiting = "CHANGE_REQUEST_WAITING: 승인이나 실행을 기다리는 변경안이 있습니다 (11)"
    llm = ScriptedChatModel(
        responses=[call("propose_work_order_change", PROPOSE_ARGS, "c1"), say("11번이 먼저입니다.")]
    )
    graph = build_graph(llm, [propose_tool(waiting)], execute_tool([]))

    result = asyncio.run(start(graph, "c7", "옮겨 줘"))

    assert result.status == "ANSWERED"
    assert result.change_request_id is None


def test_한_대화에서_두_번째_변경안은_core를_부르지_않고_막는다() -> None:
    proposed: list[dict[str, Any]] = []
    llm = ScriptedChatModel(
        responses=[
            call("propose_work_order_change", PROPOSE_ARGS, "c1"),
            say("올렸습니다."),
            call("propose_work_order_change", PROPOSE_ARGS, "c2"),
            say("하나만 됩니다."),
        ]
    )
    graph = build_graph(llm, [propose_tool(calls=proposed)], execute_tool([]))
    asyncio.run(start(graph, "c7", "옮겨 줘"))

    result = asyncio.run(resume(graph, "c7", "REJECTED"))

    assert len(proposed) == 1
    assert result.status == "ANSWERED"
    blocked = llm.seen[-1][-1]
    assert isinstance(blocked, ToolMessage) and blocked.text.startswith("ONE_CHANGE_PER_CONVERSATION")


def test_없는_대화를_이어_가면_ConversationNotFound() -> None:
    graph = build_graph(proposing_llm(), tools(), execute_tool([]))

    with pytest.raises(ConversationNotFound):
        asyncio.run(resume(graph, "nope", "APPROVED"))


def test_끝난_대화를_다시_이어_가면_ConversationNotWaiting이고_두_번_실행하지_않는다() -> None:
    executed: list[Any] = []
    graph = build_graph(proposing_llm(), tools(), execute_tool(executed))
    asyncio.run(start(graph, "c7", "옮겨 줘"))
    asyncio.run(resume(graph, "c7", "APPROVED"))

    with pytest.raises(ConversationNotWaiting):
        asyncio.run(resume(graph, "c7", "APPROVED"))
    assert executed == [12]


def test_멈춘_대화는_SQLite에_남아_그래프를_새로_만들어도_이어_간다(tmp_path: Path) -> None:
    executed: list[Any] = []
    path = str(tmp_path / "checkpoints.sqlite")

    async def before_restart() -> None:
        async with AsyncSqliteSaver.from_conn_string(path) as saver:
            graph = build_graph(proposing_llm(), tools(), execute_tool(executed), saver)
            await start(graph, "c7", "옮겨 줘")

    async def after_restart() -> str:
        # 서버를 다시 켠 것처럼 저장 도구와 그래프를 새로 만든다
        llm = ScriptedChatModel(responses=[say("WO-31을 eq10으로 옮겼습니다.")])
        async with AsyncSqliteSaver.from_conn_string(path) as saver:
            graph = build_graph(llm, tools(), execute_tool(executed), saver)
            return (await resume(graph, "c7", "APPROVED")).answer

    asyncio.run(before_restart())
    assert asyncio.run(after_restart()) == "WO-31을 eq10으로 옮겼습니다."
    assert executed == [12]


def llm_down() -> Exception:
    return openai.APIConnectionError(request=httpx2.Request("POST", "http://127.0.0.1:8081/v1/chat/completions"))


def test_변경안을_올린_뒤_LLM이_실패해도_승인을_기다리며_대화_번호를_돌려준다() -> None:
    executed: list[Any] = []
    llm = ScriptedChatModel(
        responses=[call("propose_work_order_change", PROPOSE_ARGS, "c1"), llm_down(), say("옮겼습니다.")]
    )
    graph = build_graph(llm, tools(), execute_tool(executed))

    waiting = asyncio.run(start(graph, "c7", "옮겨 줘"))
    done = asyncio.run(resume(graph, "c7", "APPROVED"))

    assert waiting.status == "WAITING_APPROVAL"
    assert waiting.change_request_id == 12
    assert "#12" in waiting.answer
    assert executed == [12]
    assert done.status == "ANSWERED"


def test_실행_뒤_LLM이_실패해도_실행_결과를_알리고_끝낸다() -> None:
    executed: list[Any] = []
    llm = ScriptedChatModel(
        responses=[call("propose_work_order_change", PROPOSE_ARGS, "c1"), say("기다립니다."), llm_down()]
    )
    graph = build_graph(llm, tools(), execute_tool(executed))
    asyncio.run(start(graph, "c7", "옮겨 줘"))

    done = asyncio.run(resume(graph, "c7", "APPROVED"))

    assert executed == [12]
    assert done.status == "ANSWERED"
    assert "EXECUTED" in done.answer


def test_실행에서_토큰이_거절되면_새_토큰으로_같은_대화를_다시_이어_갈_수_있다() -> None:
    executed: list[Any] = []
    rejected_once = {"left": 1}

    def run(**kwargs: Any) -> str:
        if rejected_once["left"]:
            rejected_once["left"] -= 1
            raise rejected_by_core(401)
        executed.append(kwargs.get("changeRequestId"))
        return '{"changeRequestId": 12, "status": "EXECUTED"}'

    flaky = StructuredTool.from_function(
        func=run, name="execute_change", description="x", args_schema={"type": "object", "additionalProperties": True}
    )
    graph = build_graph(proposing_llm(), tools(), flaky)
    asyncio.run(start(graph, "c7", "옮겨 줘"))

    with pytest.raises(ExceptionGroup):
        asyncio.run(resume(graph, "c7", "APPROVED"))
    done = asyncio.run(resume(graph, "c7", "APPROVED"))

    assert executed == [12]
    assert done.status == "ANSWERED"


def test_core가_아직_승인하지_않았는데_승인으로_이어_가면_다시_기다린다() -> None:
    executed: list[Any] = []
    answers = iter(["CHANGE_REQUEST_NOT_APPROVED: 승인된 변경안이 아닙니다 (12)", '{"status": "EXECUTED"}'])

    def run(**kwargs: Any) -> str:
        text = next(answers)
        executed.append(text)
        return text

    def as_error(**kwargs: Any) -> ToolMessage:
        text = run(**kwargs)
        status = "error" if text.startswith("CHANGE_REQUEST") else "success"
        return ToolMessage(text, tool_call_id=kwargs.get("id", ""), name="execute_change", status=status)

    class Early(StructuredTool):
        async def ainvoke(self, input: Any, config: Any = None, **kwargs: Any) -> ToolMessage:
            return as_error(id=input["id"])

    early = Early(name="execute_change", description="x", args_schema={"type": "object"}, func=lambda: "")
    llm = ScriptedChatModel(
        responses=[call("propose_work_order_change", PROPOSE_ARGS, "c1"), say("기다립니다."), say("옮겼습니다.")]
    )
    graph = build_graph(llm, tools(), early)
    asyncio.run(start(graph, "c7", "옮겨 줘"))

    again = asyncio.run(resume(graph, "c7", "APPROVED"))
    done = asyncio.run(resume(graph, "c7", "APPROVED"))

    assert again.status == "WAITING_APPROVAL"
    assert done.status == "ANSWERED"
    assert len(executed) == 2


def test_실행이_실패하면_LLM에게_실행했다고_알리지_않는다() -> None:
    failed = "CHANGE_REQUEST_FAILED: 변경안을 실행하지 못했습니다 (12, 작업지시가 이미 시작됨)"

    class Failing(StructuredTool):
        async def ainvoke(self, input: Any, config: Any = None, **kwargs: Any) -> ToolMessage:
            return ToolMessage(failed, tool_call_id=input["id"], name="execute_change", status="error")

    llm = proposing_llm()
    graph = build_graph(
        llm, tools(), Failing(name="execute_change", description="x", args_schema={"type": "object"}, func=lambda: "")
    )
    asyncio.run(start(graph, "c7", "옮겨 줘"))

    asyncio.run(resume(graph, "c7", "APPROVED"))

    note = llm.seen[-1][-1].text
    assert "실행하지 못했다" in note
    assert "시스템이 실행했다" not in note


def test_변경안을_올렸다는데_번호가_없으면_조용히_넘어가지_않는다() -> None:
    llm = ScriptedChatModel(responses=[call("propose_work_order_change", PROPOSE_ARGS, "c1"), say("x")])
    graph = build_graph(llm, [propose_tool('{"status": "PROPOSED"}')], execute_tool([]))

    with pytest.raises(RuntimeError):
        asyncio.run(start(graph, "c7", "옮겨 줘"))


def test_변경안을_올린_뒤_같은_차례의_다른_도구는_부르지_않는다() -> None:
    rejected: list[Any] = []

    def run(**kwargs: Any) -> str:
        rejected.append(kwargs)
        raise rejected_by_core(401)

    stock = StructuredTool.from_function(
        func=run, name="get_stock", description="x", args_schema={"type": "object", "additionalProperties": True}
    )
    both = AIMessage(
        content="",
        tool_calls=[
            {"name": "propose_work_order_change", "args": PROPOSE_ARGS, "id": "c1", "type": "tool_call"},
            {"name": "get_stock", "args": {}, "id": "c2", "type": "tool_call"},
        ],
    )
    llm = ScriptedChatModel(responses=[both, say("기다립니다.")])
    graph = build_graph(llm, [propose_tool(), stock], execute_tool([]))

    waiting = asyncio.run(start(graph, "c7", "옮겨 줘"))

    assert waiting.status == "WAITING_APPROVAL"
    assert waiting.change_request_id == 12
    assert rejected == []


def test_실행에서_core에_닿지_못하면_실패로_끝내지_않고_다시_이어_갈_수_있다() -> None:
    executed: list[Any] = []
    down = {"left": 1}

    def run(**kwargs: Any) -> str:
        if down["left"]:
            down["left"] -= 1
            raise ConnectionError("core에 닿지 못함")
        executed.append(kwargs.get("changeRequestId"))
        return '{"changeRequestId": 12, "status": "EXECUTED"}'

    flaky = StructuredTool.from_function(
        func=run, name="execute_change", description="x", args_schema={"type": "object", "additionalProperties": True}
    )
    graph = build_graph(proposing_llm(), tools(), flaky)
    asyncio.run(start(graph, "c7", "옮겨 줘"))

    with pytest.raises(CoreUnreachable):
        asyncio.run(resume(graph, "c7", "APPROVED"))
    done = asyncio.run(resume(graph, "c7", "APPROVED"))

    assert executed == [12]
    assert done.status == "ANSWERED"


def test_이미_실행된_변경안이면_실행했다고_알린다() -> None:
    class Already(StructuredTool):
        async def ainvoke(self, input: Any, config: Any = None, **kwargs: Any) -> ToolMessage:
            text = "CHANGE_REQUEST_ALREADY_EXECUTED: 이미 실행한 변경안입니다 (12)"
            return ToolMessage(text, tool_call_id=input["id"], name="execute_change", status="error")

    llm = proposing_llm()
    already = Already(name="execute_change", description="x", args_schema={"type": "object"}, func=lambda: "")
    graph = build_graph(llm, tools(), already)
    asyncio.run(start(graph, "c7", "옮겨 줘"))

    asyncio.run(resume(graph, "c7", "APPROVED"))

    note = llm.seen[-1][-1].text
    assert "시스템이 실행했다" in note
