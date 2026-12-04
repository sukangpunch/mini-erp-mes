"""엔진이 만든 것을 받는 출구. 이번에는 메모리와 JSONL 파일만 있고, MQTT는 만드는 순서 3번에서 더한다."""

import json
from pathlib import Path
from typing import Any, Protocol, TextIO

from simulator.core.gametime import format_kst
from simulator.core.messages import Answer, Message, to_dict

_TIME_KEYS = ("at", "started_at", "ended_at", "requested_at")


class Sink(Protocol):
    def write(self, messages: list[Message], answers: list[Answer]) -> None: ...


class MemorySink:
    def __init__(self) -> None:
        self.messages: list[Message] = []
        self.answers: list[Answer] = []

    def write(self, messages: list[Message], answers: list[Answer]) -> None:
        self.messages.extend(messages)
        self.answers.extend(answers)


def readable(item: Message | Answer) -> dict[str, Any]:
    """사람이 읽도록 시각을 한국 시간 글자로 바꾼 dict."""
    data = to_dict(item)
    for key in _TIME_KEYS:
        if isinstance(data.get(key), int):
            data[key] = format_kst(data[key])
    detail = data.get("detail")
    if isinstance(detail, dict) and isinstance(detail.get("requested_at"), int):
        detail["requested_at"] = format_kst(detail["requested_at"])
    return data


class JsonlSink:
    """메시지와 정답지를 각자의 JSONL 파일에 한 줄씩 적는다."""

    def __init__(self, messages_path: Path, answers_path: Path) -> None:
        self._messages: TextIO = messages_path.open("w", encoding="utf-8")
        self._answers: TextIO = answers_path.open("w", encoding="utf-8")

    def write(self, messages: list[Message], answers: list[Answer]) -> None:
        for message in messages:
            self._messages.write(json.dumps(readable(message), ensure_ascii=False) + "\n")
        for answer in answers:
            self._answers.write(json.dumps(readable(answer), ensure_ascii=False) + "\n")
        # 따라 찍는 동안 바깥에서 파일을 바로 볼 수 있게 바퀴마다 내려 쓴다
        self._messages.flush()
        self._answers.flush()

    def close(self) -> None:
        self._messages.close()
        self._answers.close()
