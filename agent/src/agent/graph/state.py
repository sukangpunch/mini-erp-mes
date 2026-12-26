"""그래프가 들고 다니는 것. 멈출 때 이것이 통째로 체크포인트에 저장된다."""

import operator
from typing import Annotated, TypedDict

from langchain_core.messages import AnyMessage
from langgraph.graph.message import add_messages


class AgentState(TypedDict):
    # 질문, LLM의 답, 도구의 결과가 차례로 쌓인다
    messages: Annotated[list[AnyMessage], add_messages]
    # 지금까지 부른 도구의 수. 이어 간 뒤의 호출도 센다. 상한을 넘으면 멈춘다
    tool_calls_made: int
    # 부른 도구의 이름. LLM이 부른 것과 실행 칸이 부른 execute_change를 차례로 적는다
    tool_names: Annotated[list[str], operator.add]
    # 이 대화가 올린 변경안의 번호. 한 대화에 하나뿐이다
    change_request_id: int | None
    # 사람이 정한 것(APPROVED, REJECTED). 이어 갈 때 화면이 실어 보낸다
    decision: str | None
