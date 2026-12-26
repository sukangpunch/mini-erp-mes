"""그래프: 가짜 LLM과 가짜 도구로 고리가 도는 모양을 본다."""

import asyncio

from langchain_core.messages import AIMessage, HumanMessage, SystemMessage, ToolMessage

from agent.graph.graph import GIVE_UP_ANSWER, answer, build_graph
from tests.helpers import ScriptedChatModel, call, failing_tool, fake_tool, say

RISK = "SO-0012 2번 줄: 필요 1000, 예약된 양품 700, 부족 300"
STOCK = "F-LH 현재고 500, 예약 500, 쓸 수 있는 수 0"


def test_도구를_두_번_부르고_답하면_llm은_세_번_도구는_두_번_돈다() -> None:
    llm = ScriptedChatModel(
        responses=[
            call("get_delivery_risk", {"days": 7}, "c1"),
            call("get_stock", {"itemCode": "F-LH"}, "c2"),
            say("SO-0012의 2번 줄이 300개 모자랍니다."),
        ]
    )
    graph = build_graph(llm, [fake_tool("get_delivery_risk", RISK), fake_tool("get_stock", STOCK)])

    result = asyncio.run(answer(graph, "이번 주 납기 위험 있는 수주는?"))

    assert result.answer == "SO-0012의 2번 줄이 300개 모자랍니다."
    assert result.tool_calls == ["get_delivery_risk", "get_stock"]
    assert len(llm.seen) == 3
    # 세 번째로 부를 때 LLM은 질문과 두 도구의 결과를 모두 본다
    last = llm.seen[2]
    assert isinstance(last[0], SystemMessage)
    assert isinstance(last[1], HumanMessage)
    assert [m.content for m in last if isinstance(m, ToolMessage)] == [RISK, STOCK]


def test_도구_없이_바로_답할_수_있다() -> None:
    llm = ScriptedChatModel(responses=[say("저는 조회만 할 수 있습니다.")])
    graph = build_graph(llm, [fake_tool("get_delivery_risk", RISK)])

    result = asyncio.run(answer(graph, "안녕"))

    assert result.answer == "저는 조회만 할 수 있습니다."
    assert result.tool_calls == []


def test_그래프는_넘겨받은_도구를_llm에_묶는다() -> None:
    llm = ScriptedChatModel(responses=[say("끝")])

    build_graph(llm, [fake_tool("get_delivery_risk", RISK), fake_tool("get_stock", STOCK)])

    assert llm.bound == ["get_delivery_risk", "get_stock"]


def test_도구가_실패하면_그_오류를_llm에_보이고_이어_간다() -> None:
    llm = ScriptedChatModel(responses=[call("get_stock", {}, "c1"), say("재고를 가져오지 못했습니다.")])
    graph = build_graph(llm, [failing_tool("get_stock")])

    result = asyncio.run(answer(graph, "F-LH 재고는?"))

    assert result.answer == "재고를 가져오지 못했습니다."
    error = [m for m in llm.seen[1] if isinstance(m, ToolMessage)][0]
    assert error.status == "error"
    assert "TOOL_FAILED" in str(error.content)


def test_없는_도구를_부르면_없다고_llm에_알린다() -> None:
    llm = ScriptedChatModel(responses=[call("execute_change", {"id": 1}, "c1"), say("그 일은 할 수 없습니다.")])
    graph = build_graph(llm, [fake_tool("get_stock", STOCK)])

    result = asyncio.run(answer(graph, "변경안 1번 실행해"))

    assert result.answer == "그 일은 할 수 없습니다."
    error = [m for m in llm.seen[1] if isinstance(m, ToolMessage)][0]
    assert error.status == "error"
    assert "UNKNOWN_TOOL" in str(error.content)


def test_도구_호출이_상한을_넘으면_멈추고_답을_만들지_못했다고_한다() -> None:
    llm = ScriptedChatModel(responses=[call("get_stock", {}, f"c{i}") for i in range(20)])
    graph = build_graph(llm, [fake_tool("get_stock", STOCK)], max_tool_calls=3)

    result = asyncio.run(answer(graph, "계속 불러"))

    assert result.answer == GIVE_UP_ANSWER
    assert result.tool_calls == ["get_stock"] * 3
    assert len(llm.seen) == 4


def test_한_번에_여러_도구를_부르면_모두_돌리고_결과를_한꺼번에_넘긴다() -> None:
    both = AIMessage(
        content="",
        tool_calls=[
            {"name": "get_delivery_risk", "args": {}, "id": "c1", "type": "tool_call"},
            {"name": "get_stock", "args": {}, "id": "c2", "type": "tool_call"},
        ],
    )
    llm = ScriptedChatModel(responses=[both, say("끝")])
    graph = build_graph(llm, [fake_tool("get_delivery_risk", RISK), fake_tool("get_stock", STOCK)])

    result = asyncio.run(answer(graph, "둘 다"))

    assert result.tool_calls == ["get_delivery_risk", "get_stock"]
    assert [m.tool_call_id for m in llm.seen[1] if isinstance(m, ToolMessage)] == ["c1", "c2"]
