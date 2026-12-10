"""1초마다 받은 것을 건네고 지금까지 찍는 바퀴.

엔진을 만지는 것은 이 바퀴 하나다. 받은 메시지는 바퀴의 처음에만 건넨다(broker의 설명).
"""

import logging
import threading
import time
from collections.abc import Callable
from dataclasses import dataclass, field

from simulator.core.follow import Follower, parse_clock, parse_order_list
from simulator.core.gametime import format_kst
from simulator.shell.broker import CLOCK_TOPIC, Received, machine_of
from simulator.shell.sinks import Sink

log = logging.getLogger(__name__)


def real_now_ms() -> int:
    return time.time_ns() // 1_000_000


@dataclass
class FollowLoop:
    follower: Follower
    drain: Callable[[], list[Received]]
    sink: Sink
    now: Callable[[], int] = real_now_ms
    interval_seconds: float = 1.0
    stopped: threading.Event = field(default_factory=threading.Event)
    # 처음 상태로 되돌렸을 때 정답지를 새 파일로 바꾼다(RST-08)
    on_reset: Callable[[], None] = lambda: None
    _missing: list[str] = field(default_factory=list)

    def turn(self) -> None:
        """한 바퀴. 받은 것을 건네고, 지금 실제 시각까지 찍어 내보낸다."""
        resets = self.follower.resets
        for item in self.drain():
            self._hand_over(item)
        if self.follower.resets != resets:
            log.warning("시계가 뒤로 갔다. 처음 상태로 되돌린 것으로 보고 엔진을 다시 만든다")
            self.on_reset()
        self._warn_missing_lists()
        try:
            result = self.follower.step(self.now())
        except Exception:
            # 엔진이 멈추면 이어 갈 수 없으므로 어디서 멈췄는지 남기고 프로세스를 끝낸다. 컨테이너가 다시 띄운다
            engine = self.follower.engine
            log.exception(
                "엔진이 멈췄다. 게임 %s, 시계 %s", format_kst(engine.now) if engine else "-", self.follower.clock
            )
            raise
        if result is not None:
            self.sink.write(result.messages, result.answers)

    def run(self) -> None:
        while not self.stopped.is_set():
            self.turn()
            self.stopped.wait(self.interval_seconds)

    def _hand_over(self, item: Received) -> None:
        # 모양이 틀린 메시지 하나 때문에 공장이 멈추지 않게 남기고 넘어간다
        try:
            if item.topic == CLOCK_TOPIC:
                problems = self.follower.on_clock(parse_clock(item.payload))
            elif not item.payload:
                # core가 처음 상태로 되돌리며 걸어 둔 목록을 지운 것이다. 받은 목록은 시계가 뒤로 갈 때 버린다(RST-08)
                return
            else:
                order_list = parse_order_list(item.payload)
                if order_list.machine != machine_of(item.topic):
                    log.error("토픽과 다른 설비의 목록을 버렸다: %s에 %s", item.topic, order_list.machine)
                    return
                problems = self.follower.on_order_list(order_list)
        except (ValueError, KeyError, TypeError, OverflowError) as error:
            log.error("읽을 수 없는 메시지를 버렸다 (%s): %s", item.topic, error)
            return
        for problem in problems:
            log.error("받은 목록에서 뺀 것: %s", problem)

    def _warn_missing_lists(self) -> None:
        # 한 대의 목록이 끝내 오지 않으면 공장 전체가 조용히 멈추므로, 바뀔 때마다 한 번 알린다
        missing = self.follower.missing_lists()
        if missing and missing != self._missing:
            log.warning("목록을 받지 못한 설비가 있어 그 시각에서 기다린다: %s", ", ".join(missing))
        self._missing = missing
