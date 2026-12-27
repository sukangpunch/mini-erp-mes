"""LangGraph 그래프: llm 노드, tools 노드, 승인을 기다리는 노드, 실행 노드와 그 사이의 갈림길.

    START → llm ─(도구 호출 있음)→ tools → llm → ...
                ├(도구 호출 없음, 올린 변경안이 기다림)→ wait_approval ⏸ ─(APPROVED)→ execute → llm
                │                                                       └(REJECTED)→ llm
                ├(도구 호출 없음)→ END
                └(상한을 넘음)→ give_up → (기다리는 변경안이 있으면 wait_approval, 없으면 END)

wait_approval은 interrupt로 멈춘다. 대화는 체크포인트에 저장되고, 사람이 core에서 승인이나 거절을 한 뒤
화면이 그 결과를 실어 이어 가게 한다(결정 1, 4). 승인 뒤의 execute_change는 LLM이 아니라 execute 노드의
코드가 부르고, LLM에게는 그 도구를 보이지 않는다(결정 2). 승인됐는지는 체크포인트가 아니라 core가 판단한다.

그래프는 LLM, 도구, 체크포인트를 넘겨받기만 한다. 시험에서는 가짜를 넘긴다.
"""

import re
from collections.abc import Sequence
from dataclasses import dataclass
from typing import Any, Literal

from langchain_core.language_models import BaseChatModel
from langchain_core.messages import AIMessage, HumanMessage, SystemMessage, ToolCall, ToolMessage
from langchain_core.runnables import RunnableConfig
from langchain_core.tools import BaseTool
from langgraph.checkpoint.base import BaseCheckpointSaver
from langgraph.checkpoint.memory import InMemorySaver
from langgraph.graph import START, StateGraph
from langgraph.graph.state import CompiledStateGraph
from langgraph.types import Command, interrupt

from agent.client.llm import LLM_ERRORS
from agent.client.mcp_tools import EXECUTE_TOOL, PROPOSE_TOOL, core_rejected
from agent.graph.prompts import SYSTEM_PROMPT
from agent.graph.state import AgentState

GIVE_UP_ANSWER = "도구를 여러 번 불렀지만 답을 만들지 못했습니다. 질문을 좁혀 다시 물어 주세요."
NOTE_PREFIX = "[시스템] "
NOTE_SUFFIX = "\n결과를 사람에게 알려라."
# core가 아직 승인하지 않은 변경안이면 실행이 이 코드로 거부된다. 대화를 끝내지 않고 다시 기다린다
NOT_APPROVED = "CHANGE_REQUEST_NOT_APPROVED"
# 앞선 실행의 응답을 잃고 다시 부르면 core가 이 코드로 답한다. 이미 실행된 것이다
ALREADY_EXECUTED = "CHANGE_REQUEST_ALREADY_EXECUTED"
DECISIONS = ("APPROVED", "REJECTED")
Status = Literal["ANSWERED", "WAITING_APPROVAL"]


@dataclass(frozen=True)
class Answer:
    answer: str
    tool_calls: list[str]
    conversation_id: str = ""
    status: Status = "ANSWERED"
    change_request_id: int | None = None


class CoreUnreachable(Exception):
    """승인 뒤 실행을 부르다 core에 닿지 못했다. 대화는 실행 칸에 남아 다시 이어 갈 수 있다."""


class ConversationNotFound(Exception):
    pass


class ConversationNotWaiting(Exception):
    pass


def build_graph(
    llm: BaseChatModel,
    tools: Sequence[BaseTool],
    execute: BaseTool | None = None,
    checkpointer: BaseCheckpointSaver[Any] | None = None,
    max_tool_calls: int = 10,
) -> CompiledStateGraph[Any]:
    # execute_change는 LLM에게 보이지 않는다. 넘겨받은 목록에 섞여 와도 뺀다
    visible = [tool for tool in tools if tool.name != EXECUTE_TOOL]
    by_name = {tool.name: tool for tool in visible}
    model = llm.bind_tools(visible) if visible else llm

    async def call_llm(state: AgentState) -> dict[str, Any]:
        try:
            response = await model.ainvoke([SystemMessage(SYSTEM_PROMPT), *state["messages"]])
        except LLM_ERRORS:
            # 변경안이 core에 올라간 뒤에는 LLM이 실패해도 대화를 잃지 않는다. 기다리거나 결과를 알리는 말을 코드가 쓴다
            if state.get("change_request_id") is None:
                raise
            return {"messages": [AIMessage(_fallback(state))]}
        return {"messages": [response]}

    async def call_tools(state: AgentState) -> dict[str, Any]:
        calls = _last_ai(state).tool_calls
        change_request_id = state.get("change_request_id")
        results = []
        proposed_now = False
        for call in calls:
            if proposed_now:
                # 변경안이 core에 올라갔다. 같은 차례의 다른 호출이 실패해 그 번호를 잃지 않게 부르지 않는다
                results.append(_error(call, "SKIPPED: 변경안을 올려 승인을 기다리므로 부르지 않았습니다"))
                continue
            if call["name"] == PROPOSE_TOOL and change_request_id is not None:
                results.append(_error(call, "ONE_CHANGE_PER_CONVERSATION: 한 대화에서는 변경안을 하나만 올립니다"))
                continue
            result = await _run(by_name, call)
            if call["name"] == PROPOSE_TOOL and result.status != "error":
                change_request_id = _change_request_id(result)
                if change_request_id is None:
                    # core에는 올라갔는데 번호를 못 읽으면 기다릴 수 없다. 조용히 끝내지 않고 드러낸다
                    raise RuntimeError(f"변경안 올리기의 결과에서 changeRequestId를 찾지 못했다: {result.text[:200]}")
                proposed_now = True
            results.append(result)
        return {
            "messages": results,
            "tool_calls_made": state["tool_calls_made"] + len(calls),
            "tool_names": [call["name"] for call in calls],
            "change_request_id": change_request_id,
        }

    def give_up(state: AgentState) -> dict[str, Any]:
        # 답하지 못한 도구 호출에도 답을 달아 둔다. 이어 갈 때 LLM의 대화 기록이 깨지지 않게 한다
        skipped = [
            _error(call, "SKIPPED: 도구 호출 상한을 넘어 부르지 않았습니다") for call in _last_ai(state).tool_calls
        ]
        return {"messages": [*skipped, AIMessage(GIVE_UP_ANSWER)]}

    def wait_approval(state: AgentState) -> dict[str, Any]:
        # 여기서 멈춘다. 이어 갈 때 이 노드를 처음부터 다시 돌며 interrupt가 화면이 보낸 결과를 돌려준다
        decision = interrupt({"changeRequestId": state["change_request_id"]})
        return {"decision": decision}

    async def execute_change(state: AgentState) -> dict[str, Any]:
        number = state["change_request_id"]
        if execute is None:
            note = f"사람이 변경안 #{number}을 승인했지만 실행 도구가 없어 실행하지 못했다."
            return {"messages": [HumanMessage(NOTE_PREFIX + note + NOTE_SUFFIX)]}
        call = ToolCall(name=EXECUTE_TOOL, args={"changeRequestId": number}, id=f"execute-{number}")
        try:
            result = await execute.ainvoke({**call, "type": "tool_call"})
        except Exception as e:
            if core_rejected(e):
                raise
            # core에 닿지 못했다. 실행 실패로 끝내지 않고 이 칸에 남아 다시 이어 가면 다시 부른다
            raise CoreUnreachable(str(e)) from e
        assert isinstance(result, ToolMessage)
        if result.status == "error" and result.text.startswith(NOT_APPROVED):
            # 화면이 core보다 먼저 "승인"을 보냈다. 끝내지 않고 다시 기다린다
            wait_again = f"변경안 #{number}은 core에서 아직 승인되지 않았습니다. 승인을 계속 기다립니다."
            return {"messages": [AIMessage(wait_again)], "decision": None, "tool_names": [EXECUTE_TOOL]}
        if result.status == "error" and not result.text.startswith(ALREADY_EXECUTED):
            note = f"사람이 변경안 #{number}을 승인했지만 실행하지 못했다. 결과: {result.text}"
        else:
            note = f"사람이 변경안 #{number}을 승인해 시스템이 실행했다. 결과: {result.text}"
        return {"messages": [HumanMessage(NOTE_PREFIX + note + NOTE_SUFFIX)], "tool_names": [EXECUTE_TOOL]}

    def after_llm(state: AgentState) -> Literal["tools", "give_up", "wait_approval", "__end__"]:
        calls = _last_ai(state).tool_calls
        if calls:
            return "give_up" if state["tool_calls_made"] + len(calls) > max_tool_calls else "tools"
        return "wait_approval" if _waiting(state) else "__end__"

    def after_give_up(state: AgentState) -> Literal["wait_approval", "__end__"]:
        return "wait_approval" if _waiting(state) else "__end__"

    def after_wait(state: AgentState) -> Command[Literal["execute", "llm"]]:
        if state["decision"] == "APPROVED":
            return Command(goto="execute")
        note = f"사람이 변경안 #{state['change_request_id']}을 거절했다. 실행하지 않았다."
        return Command(goto="llm", update={"messages": [HumanMessage(NOTE_PREFIX + note + NOTE_SUFFIX)]})

    def after_execute(state: AgentState) -> Literal["wait_approval", "llm"]:
        return "wait_approval" if _waiting(state) else "llm"

    graph = StateGraph(AgentState)
    graph.add_node("llm", call_llm)
    graph.add_node("tools", call_tools)
    graph.add_node("give_up", give_up)
    graph.add_node("wait_approval", wait_approval)
    graph.add_node("after_wait", after_wait)
    graph.add_node("execute", execute_change)
    graph.add_edge(START, "llm")
    graph.add_conditional_edges("llm", after_llm)
    graph.add_edge("tools", "llm")
    graph.add_conditional_edges("give_up", after_give_up)
    graph.add_edge("wait_approval", "after_wait")
    graph.add_conditional_edges("execute", after_execute)
    return graph.compile(checkpointer=checkpointer or InMemorySaver())


async def start(
    graph: CompiledStateGraph[Any], conversation_id: str, question: str, max_tool_calls: int = 10
) -> Answer:
    initial = {
        "messages": [HumanMessage(question)],
        "tool_calls_made": 0,
        "tool_names": [],
        "change_request_id": None,
        "decision": None,
    }
    await graph.ainvoke(initial, _config(conversation_id, max_tool_calls))
    return await _answer(graph, conversation_id)


async def resume(
    graph: CompiledStateGraph[Any], conversation_id: str, decision: str, max_tool_calls: int = 10
) -> Answer:
    if decision not in DECISIONS:
        raise ValueError(f"decision은 {DECISIONS} 가운데 하나다: {decision}")
    snapshot = await graph.aget_state(_config(conversation_id, max_tool_calls))
    if not snapshot.values:
        raise ConversationNotFound(conversation_id)
    if snapshot.interrupts:
        await graph.ainvoke(Command(resume=decision), _config(conversation_id, max_tool_calls))
    elif snapshot.next:
        # 이어 가다 중간에 실패해(실행 중의 토큰 거절 등) 남은 칸이 있다.
        # 받은 결과는 이미 쓰였으니 남은 칸부터 다시 돈다
        await graph.ainvoke(None, _config(conversation_id, max_tool_calls))
    else:
        raise ConversationNotWaiting(conversation_id)
    return await _answer(graph, conversation_id)


async def answer(graph: CompiledStateGraph[Any], question: str, max_tool_calls: int = 10) -> Answer:
    """기다릴 일이 없는 질문 하나. 조각 1의 시험이 쓴다."""
    return await start(graph, "single", question, max_tool_calls)


def _config(conversation_id: str, max_tool_calls: int) -> RunnableConfig:
    # 한 바퀴는 llm과 tools 두 걸음이다. 상한까지 돌고 give_up, 기다리기, 실행까지 갈 만큼 걸음을 준다
    return {"configurable": {"thread_id": conversation_id}, "recursion_limit": 2 * max_tool_calls + 10}


async def _answer(graph: CompiledStateGraph[Any], conversation_id: str) -> Answer:
    snapshot = await graph.aget_state(_config(conversation_id, 0))
    state = snapshot.values
    last_ai = next(m for m in reversed(state["messages"]) if isinstance(m, AIMessage))
    return Answer(
        answer=last_ai.text,
        tool_calls=list(state["tool_names"]),
        conversation_id=conversation_id,
        status="WAITING_APPROVAL" if snapshot.interrupts else "ANSWERED",
        change_request_id=state.get("change_request_id"),
    )


def _fallback(state: AgentState) -> str:
    """LLM이 답하지 못할 때 코드가 쓰는 말.

    기다리는 중이면 변경안 번호를, 끝났으면 시스템이 알린 결과를 그대로 전한다.
    """
    number = state["change_request_id"]
    if state.get("decision") is None:
        return f"변경안 #{number}을 올렸습니다. 사람의 승인을 기다립니다. (LLM이 답하지 못해 미리보기 요약은 없습니다)"
    note = next((m.text for m in reversed(state["messages"]) if isinstance(m, HumanMessage)), "")
    return (
        note.removeprefix(NOTE_PREFIX).removesuffix(NOTE_SUFFIX)
        + " (LLM이 답하지 못해 시스템의 기록을 그대로 전합니다)"
    )


def _waiting(state: AgentState) -> bool:
    return state.get("change_request_id") is not None and state.get("decision") is None


def _last_ai(state: AgentState) -> AIMessage:
    last = state["messages"][-1]
    assert isinstance(last, AIMessage)
    return last


def _error(call: ToolCall, text: str) -> ToolMessage:
    return ToolMessage(text, tool_call_id=call["id"] or "", name=call["name"], status="error")


def _change_request_id(result: ToolMessage) -> int | None:
    """core가 돌려준 변경안의 JSON에서 번호를 꺼낸다. MCP 어댑터가 글이나 글 조각의 목록으로 넘긴다."""
    found = re.search(r'"changeRequestId"\s*:\s*(\d+)', result.text)
    return int(found.group(1)) if found else None


async def _run(by_name: dict[str, BaseTool], call: ToolCall) -> ToolMessage:
    tool = by_name.get(call["name"])
    if tool is None:
        return _error(call, f"UNKNOWN_TOOL: 없는 도구입니다 ({call['name']})")
    try:
        # core가 돌려준 업무 오류는 MCP 어댑터가 status="error"인 ToolMessage로 바꿔 준다
        result = await tool.ainvoke({**call, "type": "tool_call"})
    except Exception as e:  # noqa: BLE001 연결이 끊겨도 LLM이 사람에게 설명할 수 있게 넘긴다
        if core_rejected(e):
            # 토큰 거절은 LLM이 풀 수 없다. 올려 보내 부른 쪽이 토큰을 새로 받게 한다
            raise
        return _error(call, f"TOOL_FAILED: {e}")
    assert isinstance(result, ToolMessage)
    return result
