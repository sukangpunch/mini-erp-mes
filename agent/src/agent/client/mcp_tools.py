"""core의 /mcp에 붙어 도구를 가져온다."""

from collections.abc import Sequence

import httpx
from langchain_core.tools import BaseTool
from langchain_mcp_adapters.tools import load_mcp_tools


def read_only(tools: Sequence[BaseTool]) -> list[BaseTool]:
    """core가 읽기만 한다고 표시한(readOnlyHint) 도구만 남긴다. 변경 도구는 승인 단계와 함께 연다(조각 2)."""
    return [tool for tool in tools if (tool.metadata or {}).get("readOnlyHint") is True]


async def load_read_only_tools(mcp_url: str, token: str) -> list[BaseTool]:
    """받은 에이전트용 토큰을 그대로 실어 도구 목록을 받는다. 도구를 부를 때도 같은 토큰이 실린다."""
    tools = await load_mcp_tools(
        None,
        connection={"transport": "streamable_http", "url": mcp_url, "headers": {"Authorization": f"Bearer {token}"}},
    )
    return read_only(tools)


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
