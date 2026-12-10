"""엔진이 만든 것을 받는 출구.

따라 찍을 때(follow)는 사건과 계측값을 MQTT로 보내고 정답지만 파일에 남긴다(MqttSink).
사건의 원본은 core의 DB가 되므로 같은 것을 파일에 또 남기지 않는다(2026-12-05에 사용자가 정함).
MQTT 없이 엔진만 돌릴 때(run)는 둘 다 파일에 쓴다(JsonlSink).
"""

import json
from pathlib import Path
from typing import Any, Protocol, TextIO

from simulator.core.gametime import format_kst
from simulator.core.messages import Answer, Message, Telemetry, to_contract, to_dict

_TIME_KEYS = ("at", "started_at", "ended_at", "requested_at")


class Sink(Protocol):
    def write(self, messages: list[Message], answers: list[Answer]) -> None: ...


class Publisher(Protocol):
    def publish(self, topic: str, payload: bytes, qos: int) -> None: ...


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


def event_topic(message: Message) -> str:
    """`factory/{설비}/{종류}`. 종류는 cycle, status, inspection, charge, telemetry다."""
    return f"factory/{message.machine}/{message.kind}"


class MqttSink:
    """사건은 QoS 1, 계측값은 QoS 0으로 엔진이 찍은 순서대로 보내고, 정답지는 JSONL 파일에 적는다.

    끊긴 동안의 QoS 1 메시지는 paho가 메모리에 들고 있다가 다시 붙으면 보낸다(Claude가 정한 기본값).
    같은 연결 안의 중복(다시 보냄)은 같은 순번, 같은 내용이라 수집기가 설비 + 순번으로 거른다.
    프로세스가 다시 뜨면 앞 실행의 사건을 다시 만들지 못한다. 시계의 기준 게임 시각부터 찍지만 지난 작업지시는 받은
    목록에 없어 그동안 설비가 쉬고, 지금 목록의 작업지시를 순번 1부터 다시 찍는다.
    앞 실행과 순번이 겹치고 내용이 다르다.
    이어 갈 상태를 저장해 되살리기 전에는 다시 뜬 뒤의 사건을 수집기가 중복으로 버릴 수 있다.
    """

    def __init__(self, publisher: Publisher, answers_path: Path) -> None:
        self._publisher = publisher
        self._answers: TextIO = _open_answers(answers_path)

    def reopen(self, answers_path: Path) -> None:
        """처음 상태로 되돌렸으면 정답지를 새 파일에 쓴다. 앞 파일은 지난 공장의 정답으로 남긴다(RST-08)."""
        self._answers.close()
        self._answers = _open_answers(answers_path)

    def write(self, messages: list[Message], answers: list[Answer]) -> None:
        for message in messages:
            payload = json.dumps(to_contract(message), ensure_ascii=False).encode()
            qos = 0 if isinstance(message, Telemetry) else 1
            self._publisher.publish(event_topic(message), payload, qos)
        for answer in answers:
            self._answers.write(json.dumps(readable(answer), ensure_ascii=False) + "\n")
        self._answers.flush()

    def close(self) -> None:
        self._answers.close()


def _open_answers(path: Path) -> TextIO:
    path.parent.mkdir(parents=True, exist_ok=True)
    return path.open("w", encoding="utf-8")
