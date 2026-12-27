"""질문 하나와 이어 가기 하나를 처리하는 순서: 토큰으로 도구를 가져오고, 그래프를 만들어 돌린다.

도구는 받은 토큰을 실어 요청마다 새로 가져온다. 그래서 이어 갈 때는 이어 가게 한 사람의 토큰으로
execute_change가 불린다(조각 2 결정 5). 대화는 체크포인트에 있어 그래프를 새로 만들어도 이어진다.
"""

import asyncio
import uuid
from collections.abc import Awaitable, Callable

from langchain_core.language_models import BaseChatModel
from langchain_core.tools import BaseTool
from langgraph.checkpoint.base import BaseCheckpointSaver
from langgraph.checkpoint.memory import InMemorySaver
from langgraph.graph.state import CompiledStateGraph

from agent.client.llm import LLM_ERRORS
from agent.client.mcp_tools import core_rejected, execute_tool, for_llm
from agent.config.auth import TokenError
from agent.graph.graph import Answer, CoreUnreachable, build_graph, resume, start

LoadTools = Callable[[str], Awaitable[list[BaseTool]]]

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


class AgentService:
    def __init__(
        self,
        llm: BaseChatModel,
        load_tools: LoadTools,
        max_tool_calls: int,
        checkpointer: BaseCheckpointSaver[str] | None = None,
    ) -> None:
        self._llm = llm
        self._load_tools = load_tools
        self._max_tool_calls = max_tool_calls
        self._checkpointer = checkpointer or InMemorySaver()
        # 같은 대화를 동시에 두 번 이어 가면 둘 다 멈춘 자리를 보고 실행할 수 있다. 대화마다 한 번에 하나만 이어 간다
        # 기다리는 요청이 없으면 잠금을 지워 지금까지 받은 대화 번호만큼 쌓이지 않게 한다
        self._locks: dict[str, asyncio.Lock] = {}
        self._holders: dict[str, int] = {}

    async def chat(self, question: str, token: str) -> Answer:
        graph = await self._graph(token)
        conversation_id = str(uuid.uuid4())
        return await self._guard(start(graph, conversation_id, question, self._max_tool_calls))

    async def resume(self, conversation_id: str, decision: str, token: str) -> Answer:
        lock = self._locks.setdefault(conversation_id, asyncio.Lock())
        self._holders[conversation_id] = self._holders.get(conversation_id, 0) + 1
        try:
            async with lock:
                graph = await self._graph(token)
                return await self._guard(resume(graph, conversation_id, decision, self._max_tool_calls))
        finally:
            self._holders[conversation_id] -= 1
            if not self._holders[conversation_id]:
                del self._holders[conversation_id]
                del self._locks[conversation_id]

    async def _graph(self, token: str) -> CompiledStateGraph:  # type: ignore[type-arg]
        try:
            tools = await self._load_tools(token)
        except Exception as e:
            if status := core_rejected(e):
                raise TokenError(status, *REJECTED[status]) from e
            raise AgentUnavailable("CORE_UNAVAILABLE", "core에 닿지 못했습니다") from e
        return build_graph(self._llm, for_llm(tools), execute_tool(tools), self._checkpointer, self._max_tool_calls)

    async def _guard(self, running: Awaitable[Answer]) -> Answer:
        try:
            return await running
        except Exception as e:
            if status := core_rejected(e):
                # 도구 목록을 받은 뒤 LLM을 기다리는 사이에 토큰이 만료되면 도구를 부를 때 거절된다
                raise TokenError(status, *REJECTED[status]) from e
            if isinstance(e, CoreUnreachable):
                raise AgentUnavailable("CORE_UNAVAILABLE", "core에 닿지 못했습니다. 다시 이어 가 주세요") from e
            if not isinstance(e, LLM_ERRORS):
                raise
            # LLM 서버의 오류만 바꾼다. 우리 코드의 버그는 위에서 그대로 올려 500과 로그로 드러나게 한다
            raise AgentUnavailable("LLM_UNAVAILABLE", "LLM이 답하지 못했습니다") from e
