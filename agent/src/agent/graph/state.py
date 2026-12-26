"""그래프가 들고 다니는 것."""

from typing import Annotated, TypedDict

from langchain_core.messages import AnyMessage
from langgraph.graph.message import add_messages


class AgentState(TypedDict):
    # 질문, LLM의 답, 도구의 결과가 차례로 쌓인다
    messages: Annotated[list[AnyMessage], add_messages]
    # 지금까지 부른 도구의 수. 상한을 넘으면 멈춘다
    tool_calls_made: int
