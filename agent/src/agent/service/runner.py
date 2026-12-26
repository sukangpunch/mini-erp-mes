"""질문 하나를 처리하는 순서: 토큰으로 도구를 가져오고, 그래프를 만들어 돌린다."""

from collections.abc import Awaitable, Callable

from langchain_core.language_models import BaseChatModel
from langchain_core.tools import BaseTool

from agent.graph.graph import Answer, answer, build_graph

LoadTools = Callable[[str], Awaitable[list[BaseTool]]]
Runner = Callable[[str, str], Awaitable[Answer]]


class AgentUnavailable(Exception):
    def __init__(self, code: str, message: str) -> None:
        super().__init__(message)
        self.code = code
        self.message = message


def make_runner(llm: BaseChatModel, load_tools: LoadTools, max_tool_calls: int) -> Runner:
    async def run(question: str, token: str) -> Answer:
        try:
            tools = await load_tools(token)
        except Exception as e:
            raise AgentUnavailable("CORE_UNAVAILABLE", "core에 닿지 못했습니다") from e
        graph = build_graph(llm, tools, max_tool_calls)
        try:
            return await answer(graph, question, max_tool_calls)
        except Exception as e:
            raise AgentUnavailable("LLM_UNAVAILABLE", "LLM이 답하지 못했습니다") from e

    return run
