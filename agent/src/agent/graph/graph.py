"""LangGraph 그래프: llm 노드, tools 노드, 그 사이의 갈림길.

    START → llm ─(도구 호출 있음)→ tools → llm → ...
                ├(도구 호출 없음)→ END
                └(상한을 넘음)→ give_up → END

그래프는 LLM과 도구를 넘겨받기만 한다. LLM이나 core에 스스로 연결하지 않으므로, 시험에서는 가짜를 넘긴다.
"""

from collections.abc import Sequence
from dataclasses import dataclass
from typing import Any, Literal

from langchain_core.language_models import BaseChatModel
from langchain_core.messages import AIMessage, HumanMessage, SystemMessage, ToolCall, ToolMessage
from langchain_core.tools import BaseTool
from langgraph.graph import END, START, StateGraph
from langgraph.graph.state import CompiledStateGraph

from agent.client.mcp_tools import core_rejected
from agent.graph.prompts import SYSTEM_PROMPT
from agent.graph.state import AgentState

GIVE_UP_ANSWER = "도구를 여러 번 불렀지만 답을 만들지 못했습니다. 질문을 좁혀 다시 물어 주세요."


@dataclass(frozen=True)
class Answer:
    answer: str
    tool_calls: list[str]


def build_graph(llm: BaseChatModel, tools: Sequence[BaseTool], max_tool_calls: int = 10) -> CompiledStateGraph[Any]:
    by_name = {tool.name: tool for tool in tools}
    model = llm.bind_tools(list(tools)) if tools else llm

    async def call_llm(state: AgentState) -> dict[str, Any]:
        response = await model.ainvoke([SystemMessage(SYSTEM_PROMPT), *state["messages"]])
        return {"messages": [response]}

    async def call_tools(state: AgentState) -> dict[str, Any]:
        calls = _last_ai(state).tool_calls
        results = [await _run(by_name, call) for call in calls]
        return {"messages": results, "tool_calls_made": state["tool_calls_made"] + len(calls)}

    def give_up(state: AgentState) -> dict[str, Any]:
        return {"messages": [AIMessage(GIVE_UP_ANSWER)]}

    def route(state: AgentState) -> Literal["tools", "give_up", "__end__"]:
        calls = _last_ai(state).tool_calls
        if not calls:
            return "__end__"
        if state["tool_calls_made"] + len(calls) > max_tool_calls:
            return "give_up"
        return "tools"

    graph = StateGraph(AgentState)
    graph.add_node("llm", call_llm)
    graph.add_node("tools", call_tools)
    graph.add_node("give_up", give_up)
    graph.add_edge(START, "llm")
    graph.add_conditional_edges("llm", route)
    graph.add_edge("tools", "llm")
    graph.add_edge("give_up", END)
    return graph.compile()


async def answer(graph: CompiledStateGraph[Any], question: str, max_tool_calls: int = 10) -> Answer:
    # 한 바퀴는 llm과 tools 두 걸음이다. 상한까지 돌고 give_up으로 끝날 만큼 걸음을 준다
    state = await graph.ainvoke(
        {"messages": [HumanMessage(question)], "tool_calls_made": 0},
        config={"recursion_limit": 2 * max_tool_calls + 5},
    )
    messages = state["messages"]
    return Answer(
        answer=messages[-1].text,
        tool_calls=[m.name or "" for m in messages if isinstance(m, ToolMessage)],
    )


def _last_ai(state: AgentState) -> AIMessage:
    last = state["messages"][-1]
    assert isinstance(last, AIMessage)
    return last


async def _run(by_name: dict[str, BaseTool], call: ToolCall) -> ToolMessage:
    tool = by_name.get(call["name"])
    call_id = call["id"] or ""
    if tool is None:
        return ToolMessage(
            f"UNKNOWN_TOOL: 없는 도구입니다 ({call['name']})", tool_call_id=call_id, name=call["name"], status="error"
        )
    try:
        # core가 돌려준 업무 오류는 MCP 어댑터가 status="error"인 ToolMessage로 바꿔 준다
        result = await tool.ainvoke({**call, "type": "tool_call"})
    except Exception as e:  # noqa: BLE001 연결이 끊겨도 LLM이 사람에게 설명할 수 있게 넘긴다
        if core_rejected(e):
            # 토큰 거절은 LLM이 풀 수 없다. 올려 보내 부른 쪽이 토큰을 새로 받게 한다
            raise
        return ToolMessage(f"TOOL_FAILED: {e}", tool_call_id=call_id, name=call["name"], status="error")
    assert isinstance(result, ToolMessage)
    return result
