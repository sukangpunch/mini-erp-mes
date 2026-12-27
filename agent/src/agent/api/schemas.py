"""/agent/chat의 요청과 응답. JSON의 칸 이름은 core의 API처럼 camelCase다."""

from typing import Literal

from pydantic import BaseModel, ConfigDict, Field
from pydantic.alias_generators import to_camel

QUESTION_MAX = 2000


class ChatRequest(BaseModel):
    question: str = Field(min_length=1, max_length=QUESTION_MAX)


class ResumeRequest(BaseModel):
    # 사람이 core에서 정한 것. 화면이 승인이나 거절을 마친 뒤 실어 보낸다(조각 2 결정 4)
    decision: Literal["APPROVED", "REJECTED"]


class ChatResponse(BaseModel):
    model_config = ConfigDict(alias_generator=to_camel, populate_by_name=True)

    conversation_id: str
    # ANSWERED: 끝남. WAITING_APPROVAL: 변경안을 올리고 사람의 승인을 기다리며 멈춤
    status: Literal["ANSWERED", "WAITING_APPROVAL"]
    answer: str
    tool_calls: list[str]
    change_request_id: int | None = None
