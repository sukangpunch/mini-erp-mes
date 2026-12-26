"""core의 /mcp에 붙어 도구를 가져온다."""

from collections.abc import Sequence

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
