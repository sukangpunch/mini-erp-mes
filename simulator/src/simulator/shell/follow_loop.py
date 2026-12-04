"""1초마다 받은 것을 건네고 지금까지 찍는 바퀴.

엔진을 만지는 것은 이 바퀴 하나다. 받은 메시지는 바퀴의 처음에만 건넨다(inbox의 설명).
"""

import logging
import threading
import time
from collections.abc import Callable
from dataclasses import dataclass, field

from simulator.core.follow import Follower, parse_clock, parse_order_list
from simulator.shell.inbox import CLOCK_TOPIC, Received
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

    def turn(self) -> None:
        """한 바퀴. 받은 것을 건네고, 지금 실제 시각까지 찍어 내보낸다."""
        for item in self.drain():
            self._hand_over(item)
        result = self.follower.step(self.now())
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
            else:
                problems = self.follower.on_order_list(parse_order_list(item.payload))
        except (ValueError, KeyError, TypeError) as error:
            log.error("읽을 수 없는 메시지를 버렸다 (%s): %s", item.topic, error)
            return
        for problem in problems:
            log.error("찍을 수 없는 작업지시를 뺐다: %s", problem)
