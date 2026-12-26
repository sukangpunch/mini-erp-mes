"""그래프: 변경안을 올리면 멈추고, 승인이나 거절을 받아 이어 간다 (조각 2)."""

import asyncio
import json
from pathlib import Path
from typing import Any

import pytest
from langchain_core.messages import HumanMessage, ToolMessage
from langchain_core.tools import BaseTool, StructuredTool
from langgraph.checkpoint.sqlite.aio import AsyncSqliteSaver

from agent.graph.graph import (
    ConversationNotFound,
    ConversationNotWaiting,
    build_graph,
    resume,
    start,
)
from tests.helpers import ScriptedChatModel, call, fake_tool, say

PROPOSE_ARGS = {"workOrderNo": "WO-31", "toEquipmentCode": "eq10", "toWorkDate": "2026-12-05", "reason": "eq09 고장"}
PROPOSED = json.dumps({"changeRequestId": 12, "status": "PROPOSED", "preview": {}})


def propose_tool(result: str = PROPOSED, calls: list[dict[str, Any]] | None = None) -> BaseTool:
    """변경안을 올리는 가짜 도구. core처럼 읽기 표시가 거짓이다."""

    def run(**kwargs: Any) -> str:
        if calls is not None:
            calls.append(kwargs)
        return result

    return StructuredTool.from_function(
        func=run,
        name="propose_work_order_change",
        description="가짜 변경안 올리기",
        args_schema={"type": "object", "properties": {}, "additionalProperties": True},
        metadata={"readOnlyHint": False},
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
