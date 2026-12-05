"""터미널 현황판. 브로커에서 시계와 사건을 받아 설비 20대의 지금을 1초마다 다시 그린다.

웹의 공장 화면 전에 지금 구조(계획 → 작업지시 목록 → 시뮬레이터 → MQTT)를 눈으로 확인하려는 개발 도구다.
core를 거치지 않고 브로커를 직접 본다. 루트 규칙의 "공장 화면은 core의 SSE만 그린다"는 웹 화면의 이야기다.
사건은 retained가 아니라서 켜기 전의 상태는 모른다. 켠 뒤에 바뀐 것부터 채운다.
"""

import json
import unicodedata
from collections import Counter
from dataclasses import dataclass

from simulator.core.follow import GameClock, parse_clock
from simulator.core.gametime import format_game
from simulator.core.master import Factory
from simulator.shell.broker import CLOCK_TOPIC

KINDS = {"cycle": "사이클", "status": "상태", "inspection": "검사", "charge": "투입"}
CLEAR = "\x1b[H\x1b[2J"
# 설비, 라인, 상태, 작업지시, 사이클, 마지막 사건 시각의 화면 폭. 정지 사유는 끝까지 쓴다
WIDTHS = (6, 12, 9, 21, 8, 10)


def topics() -> list[str]:
    """시계는 retained라 정확한 이름으로, 사건은 설비마다 와일드카드로 받는다."""
    return [CLOCK_TOPIC, *(f"factory/+/{kind}" for kind in KINDS)]


@dataclass
class MachineRow:
    status: str = "-"
    reason: str = ""
    work_order: str = "-"
    cycles: int = 0
    # 계약의 시각 글자는 자리가 고정이라 글자로 견줘도 시각 순서와 같다
    last_at: str = ""


class Board:
    def __init__(self, factory: Factory) -> None:
        self._machines = factory.machines
        self._rows = {m.code: MachineRow() for m in factory.machines}
        self._clock: GameClock | None = None
        self._counts: Counter[str] = Counter()

    def receive(self, topic: str, payload: bytes) -> None:
        if topic == CLOCK_TOPIC:
            self._receive_clock(payload)
            return
        kind = topic.rsplit("/", 1)[-1]
        try:
            data = json.loads(payload)
            row = self._rows[data["equipment"]]
        except ValueError, KeyError, TypeError:
            # 현황판 때문에 사건을 잃지는 않는다. 읽지 못한 것은 수만 센다
            self._counts["버림"] += 1
            return
        self._counts[KINDS.get(kind, kind)] += 1
        # QoS 1은 다시 보내거나 종류마다 늦게 올 수 있어 더 늦은 시각일 때만 바꾼다
        row.last_at = max(row.last_at, str(data.get("at", "")))
        if kind == "status":
            row.status = str(data.get("status", "-"))
            row.reason = str(data.get("reason") or "")
        elif kind == "cycle":
            row.work_order = str(data.get("work_order", "-"))
            row.cycles += 1

    def _receive_clock(self, payload: bytes) -> None:
        try:
            self._clock = parse_clock(payload)
        except ValueError, KeyError, TypeError, OverflowError:
            self._counts["버림"] += 1

    def render(self, real_now: int) -> str:
        lines = [self._header(real_now), ""]
        lines.append(_columns("설비", "라인", "상태", "작업지시", "사이클", "마지막", "정지 사유"))
        for machine in self._machines:
            row = self._rows[machine.code]
            lines.append(
                _columns(
                    machine.code,
                    machine.line,
                    row.status,
                    row.work_order,
                    str(row.cycles),
                    row.last_at[11:19] or "-",
                    row.reason,
                )
            )
        lines.append("")
        counts = "  ".join(f"{name} {self._counts[name]}" for name in [*KINDS.values(), "버림"])
        lines.append(f"켠 뒤에 받은 사건: {counts}")
        lines.append("사이클은 현황판을 켠 뒤에 받은 수다. 끝내려면 Ctrl+C")
        return "\n".join(lines)

    def _header(self, real_now: int) -> str:
        if self._clock is None:
            return "게임 시계를 기다리는 중 (core가 factory/clock을 걸면 보인다)"
        state = "멈춤" if self._clock.paused else "흐름"
        game = format_game(self._clock.game_at(real_now)).replace("T", " ")[:19]
        return f"게임 {game}   {state}   배속 {self._clock.speed}"


def _columns(*cells: str) -> str:
    """칸을 화면 폭에 맞춰 늘어놓는다. 마지막 칸은 그대로 둔다."""
    padded = [_pad(cell, width) for cell, width in zip(cells, WIDTHS, strict=False)]
    return "".join(padded) + "".join(cells[len(WIDTHS) :])


def _pad(text: str, width: int) -> str:
    # 한글은 터미널에서 두 칸을 차지해 글자 수로 맞추면 칸이 어긋난다
    shown = sum(2 if unicodedata.east_asian_width(ch) in "WF" else 1 for ch in text)
    return text + " " * max(1, width - shown)
