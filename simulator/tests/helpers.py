"""시험이 함께 쓰는 도구."""

from simulator.core.engine import Engine
from simulator.core.gametime import parse_kst
from simulator.core.messages import Answer, Message


def kst(text: str) -> int:
    return parse_kst(text)


def run_cuts(engine: Engine, cuts: list[int]) -> tuple[list[Message], list[Answer]]:
    """차례를 cuts의 시각마다 끊어 돌리고, 나온 것을 이어 붙인다."""
    messages: list[Message] = []
    answers: list[Answer] = []
    for cut in cuts:
        turn = engine.advance_to(cut)
        messages.extend(turn.messages)
        answers.extend(turn.answers)
    return messages, answers


def of(messages: list[Message], machine: str, kind: str | None = None) -> list[Message]:
    return [m for m in messages if m.machine == machine and (kind is None or m.kind == kind)]
