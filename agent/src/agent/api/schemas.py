"""POST /agent/chat의 요청과 응답. JSON의 칸 이름은 core의 API처럼 camelCase다."""

from pydantic import BaseModel, ConfigDict, Field
from pydantic.alias_generators import to_camel

QUESTION_MAX = 2000


class ChatRequest(BaseModel):
    question: str = Field(min_length=1, max_length=QUESTION_MAX)


class ChatResponse(BaseModel):
    model_config = ConfigDict(alias_generator=to_camel, populate_by_name=True)

    answer: str
    tool_calls: list[str]
