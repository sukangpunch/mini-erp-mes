"""core의 도구 가운데 읽기 표시가 붙은 것만 에이전트에게 넘긴다."""

from agent.client.mcp_tools import execute_tool, for_llm, read_only
from tests.helpers import failing_tool, fake_tool


def test_읽기_표시가_참인_도구만_남는다() -> None:
    tools = [
        fake_tool("get_delivery_risk", "", read_only=True),
        fake_tool("propose_work_order_change", "", read_only=False),
        fake_tool("preview_work_order_change", "", read_only=True),
        failing_tool("no_metadata"),
    ]

    assert [t.name for t in read_only(tools)] == ["get_delivery_risk", "preview_work_order_change"]


def test_LLM에게는_조회_도구와_변경안_올리기만_보이고_실행은_따로_꺼낸다() -> None:
    tools = [
        fake_tool("get_delivery_risk", "", read_only=True),
        fake_tool("propose_work_order_change", "", read_only=False),
        fake_tool("execute_change", "", read_only=False),
        fake_tool("some_future_change", "", read_only=False),
    ]

    assert [t.name for t in for_llm(tools)] == ["get_delivery_risk", "propose_work_order_change"]
    execute = execute_tool(tools)
    assert execute is not None and execute.name == "execute_change"
