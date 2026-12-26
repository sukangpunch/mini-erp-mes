"""질문 하나를 처리하는 순서: 토큰으로 도구를 가져오고, 그래프를 만들어 돌린다."""

from collections.abc import Awaitable, Callable

from langchain_core.language_models import BaseChatModel
from langchain_core.tools import BaseTool

from agent.client.llm import LLM_ERRORS
from agent.client.mcp_tools import core_rejected
from agent.config.auth import TokenError
from agent.graph.graph import Answer, answer, build_graph

LoadTools = Callable[[str], Awaitable[list[BaseTool]]]
Runner = Callable[[str, str], Awaitable[Answer]]

# core가 토큰을 거절한 것은 연결이 아니라 토큰의 문제다.
# 상태를 바꾸지 않고 돌려줘 부른 쪽이 토큰을 새로 받게 한다
REJECTED = {
    401: ("UNAUTHENTICATED", "로그인이 필요합니다"),
    403: ("TOKEN_NOT_ALLOWED", "이 토큰으로는 부를 수 없는 주소입니다"),
}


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
            if status := core_rejected(e):
                raise TokenError(status, *REJECTED[status]) from e
            raise AgentUnavailable("CORE_UNAVAILABLE", "core에 닿지 못했습니다") from e
        graph = build_graph(llm, tools, max_tool_calls)
        try:
            return await answer(graph, question, max_tool_calls)
        except Exception as e:
            if status := core_rejected(e):
                # 도구 목록을 받은 뒤 LLM을 기다리는 사이에 토큰이 만료되면 도구를 부를 때 거절된다
                raise TokenError(status, *REJECTED[status]) from e
            if not isinstance(e, LLM_ERRORS):
                raise
            # LLM 서버의 오류만 바꾼다. 우리 코드의 버그는 위에서 그대로 올려 500과 로그로 드러나게 한다
            raise AgentUnavailable("LLM_UNAVAILABLE", "LLM이 답하지 못했습니다") from e

    return run
