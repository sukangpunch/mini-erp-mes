"""core의 /mcp에 붙어 도구를 가져온다."""

from collections.abc import Sequence

import httpx
from langchain_core.tools import BaseTool
from langchain_mcp_adapters.tools import load_mcp_tools

PROPOSE_TOOL = "propose_work_order_change"
EXECUTE_TOOL = "execute_change"


def read_only(tools: Sequence[BaseTool]) -> list[BaseTool]:
    """core가 읽기만 한다고 표시한(readOnlyHint) 도구만 남긴다."""
    return [tool for tool in tools if (tool.metadata or {}).get("readOnlyHint") is True]


def for_llm(tools: Sequence[BaseTool]) -> list[BaseTool]:
    """LLM에게 보일 도구: 조회 도구(미리보기 포함)와 변경안 올리기. 실행은 그래프의 코드만 부른다(조각 2 결정 2)."""
    return [*read_only(tools), *[tool for tool in tools if tool.name == PROPOSE_TOOL]]


def execute_tool(tools: Sequence[BaseTool]) -> BaseTool | None:
    return next((tool for tool in tools if tool.name == EXECUTE_TOOL), None)


async def load_tools(mcp_url: str, token: str) -> list[BaseTool]:
    """받은 에이전트용 토큰을 그대로 실어 도구 목록을 받는다. 도구를 부를 때도 같은 토큰이 실린다."""
    return await load_mcp_tools(
        None,
        connection={"transport": "streamable_http", "url": mcp_url, "headers": {"Authorization": f"Bearer {token}"}},
    )


def core_rejected(error: BaseException) -> int | None:
    """core가 토큰을 거절했으면 그 상태(401, 403)를, 아니면 None을 돌려준다.

    MCP 클라이언트는 HTTP 오류를 작업 묶음의 예외(ExceptionGroup) 안에 넣어 올리므로 안까지 찾아본다.
    """
    if isinstance(error, httpx.HTTPStatusError):
        status = error.response.status_code
        return status if status in (401, 403) else None
    for inner in getattr(error, "exceptions", ()):
        if (found := core_rejected(inner)) is not None:
            return found
    return None
