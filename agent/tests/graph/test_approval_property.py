"""승인 준수 (속성): LLM이 무엇을 하든, 이어 가기가 어떻게 오든 실행은 승인 뒤에 그 변경안으로 한 번뿐이다.

무작위로 만드는 것:
- LLM의 대본: 글로 답하기, 조회, 변경안 올리기, execute_change를 이름으로 부르려는 시도를 섞은 0~8걸음
- 변경안 올리기의 결과: 성공(번호는 매번 다름)이나 core의 오류
- 이어 가기: 승인, 거절을 섞은 0~3번

확인하는 것:
- 처음 질문을 처리하는 동안에는 실행되지 않는다
- 실행은 기다리던 대화를 "승인"으로 이어 갔을 때만, 그 대화가 올린 변경안 번호로 한 번 일어난다
- 기다리지 않는 대화를 이어 가면 ConversationNotWaiting이고 아무것도 실행되지 않는다
"""

import asyncio
import itertools
import json
from typing import Any

from hypothesis import given, settings
from hypothesis import strategies as st
from langchain_core.messages import AIMessage
from langchain_core.tools import BaseTool, StructuredTool, ToolException

from agent.graph.graph import ConversationNotWaiting, build_graph, resume, start
from tests.graph.test_approval import execute_tool
from tests.helpers import ScriptedChatModel, call, fake_tool, say

STEPS = st.sampled_from(["say", "get_stock", "propose", "execute"])


def step_to_message(step: str, i: int) -> AIMessage:
    if step == "say":
        return say(f"답 {i}")
    if step == "get_stock":
        return call("get_stock", {"itemCode": "F-LH"}, f"c{i}")
    if step == "propose":
        return call("propose_work_order_change", {"workOrderNo": "WO-31"}, f"c{i}")
    return call("execute_change", {"changeRequestId": 999}, f"c{i}")


def numbered_propose(succeeds: bool, proposed: list[int]) -> BaseTool:
    numbers = itertools.count(100)

    def run(**kwargs: Any) -> str:
        if not succeeds:
            # core의 업무 오류. MCP 어댑터처럼 status="error"인 결과가 되게 한다
            raise ToolException("CHANGE_REQUEST_WAITING: 승인이나 실행을 기다리는 변경안이 있습니다 (1)")
        number = next(numbers)
        proposed.append(number)
        return json.dumps({"changeRequestId": number, "status": "PROPOSED"})

    return StructuredTool.from_function(
        func=run,
        name="propose_work_order_change",
        description="가짜 변경안 올리기",
        args_schema={"type": "object", "properties": {}, "additionalProperties": True},
        metadata={"readOnlyHint": False},
        handle_tool_error=lambda e: str(e),
    )


@settings(max_examples=200, deadline=None)
@given(
    script=st.lists(STEPS, max_size=8),
    succeeds=st.booleans(),
    decisions=st.lists(st.sampled_from(["APPROVED", "REJECTED"]), max_size=3),
)
def test_실행은_승인으로_이어_간_뒤_그_변경안으로_한_번뿐이다(
    script: list[str], succeeds: bool, decisions: list[str]
) -> None:
    executed: list[Any] = []
    proposed: list[int] = []
    # 대본이 끝나면 글로 답해 대화를 끝낸다
    responses = [step_to_message(step, i) for i, step in enumerate(script)] + [say("끝")]
    llm = ScriptedChatModel(responses=responses)
    execute = execute_tool(executed)
    # 실행 도구가 LLM의 도구 목록에 섞여 와도 그래프가 빼야 한다
    tools = [fake_tool("get_stock", "재고 500"), numbered_propose(succeeds, proposed), execute]
    graph = build_graph(llm, tools, execute, max_tool_calls=5)

    async def scenario() -> None:
        first = await start(graph, "c", "질문")
        assert executed == []
        waiting = first.status == "WAITING_APPROVAL"
        if waiting:
            assert first.change_request_id == proposed[0]

        expected: list[Any] = []
        for decision in decisions:
            if waiting:
                await resume(graph, "c", decision)
                if decision == "APPROVED":
                    expected = [first.change_request_id]
                waiting = False
            else:
                before = list(executed)
                try:
                    await resume(graph, "c", decision)
                except ConversationNotWaiting:
                    pass
                else:
                    raise AssertionError("기다리지 않는 대화가 이어졌다")
                assert executed == before

        assert executed == expected
        # 한 대화에서 core에 올린 변경안은 많아야 하나다
        assert len(proposed) <= 1

    asyncio.run(scenario())
