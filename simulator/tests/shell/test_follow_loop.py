"""1초 바퀴가 받은 메시지를 감독관에게 건네고 찍은 것을 내보내는지 본다. 브로커와 실제 시계 없이 돌린다.

브로커에서 정말 받아 오는지는 Compose로 core와 함께 띄워 확인한다(2026-12-04, 속도를 먼저 두고 미룸).
"""

import json

from simulator.core.follow import Follower
from simulator.shell.broker import CLOCK_TOPIC, Received, order_topic, topics
from simulator.shell.follow_loop import FollowLoop
from simulator.shell.sinks import MemorySink
from tests.helpers import kst

REAL = kst("2026-12-04T10:00")
CLOCK = (
    b'{"base_real": "2026-12-04T10:00:00.000", "base_game": "2026-12-04T10:00:00.000", "speed": 288, "paused": false}'
)


def _loop(factory, received: list[Received], real_now: int) -> tuple[FollowLoop, MemorySink]:
    sink = MemorySink()
    pending = list(received)

    def drain() -> list[Received]:
        items, pending[:] = list(pending), []
        return items

    loop = FollowLoop(Follower(factory, 7, telemetry=False), drain, sink, now=lambda: real_now)
    return loop, sink


def test_시계와_설비_20대의_목록을_정확한_이름으로_구독한다(factory):
    subscribed = topics([m.code for m in factory.machines])

    assert len(subscribed) == 21
    assert subscribed[0] == "factory/clock"
    assert "factory/eq01/order" in subscribed
    assert not [t for t in subscribed if "+" in t or "#" in t]


def test_받은_시계로_찍어_내보낸다(factory):
    loop, sink = _loop(factory, [Received(CLOCK_TOPIC, CLOCK)], REAL + 30_000)

    loop.turn()

    assert sink.messages
    assert max(m.at for m in sink.messages) <= kst("2026-12-04T12:24")


def test_목록이_시계보다_먼저_와도_받는다(factory):
    order_list = {
        "equipment": "eq01",
        "published_at": "2026-12-05T05:00:00.000",
        "valid_until": "2026-12-06T06:00:00.000",
        "orders": [
            {
                "work_order": "WO-1",
                "mold": "M-SM1-LH",
                "item": "P-SM1-LH",
                "qty": 10,
                "start_at": "2026-12-05T06:00:00.000",
                "end_at": "2026-12-05T07:00:00.000",
            }
        ],
    }
    received = [Received(order_topic("eq01"), json.dumps(order_list).encode()), Received(CLOCK_TOPIC, CLOCK)]
    # 실제 5분 = 게임 하루. 12-05 10:00을 가리키지만 다른 설비의 목록이 없어 첫 계획 뒤의 06:00에서 멈춘다
    loop, sink = _loop(factory, received, REAL + 5 * 60_000)

    loop.turn()

    assert loop.follower.engine is not None
    assert loop.follower.engine.now == kst("2026-12-05T06:00")


def test_토픽과_다른_설비의_목록은_버린다(factory):
    order_list = {
        "equipment": "eq02",
        "published_at": "2026-12-05T05:00:00.000",
        "valid_until": "2026-12-06T06:00:00.000",
        "orders": [],
    }
    received = [Received(CLOCK_TOPIC, CLOCK), Received(order_topic("eq01"), json.dumps(order_list).encode())]
    loop, sink = _loop(factory, received, REAL + 1_000)

    loop.turn()

    assert loop.follower.missing_lists() == []


def test_읽을_수_없는_메시지는_버리고_계속_돈다(factory):
    loop, sink = _loop(factory, [Received(CLOCK_TOPIC, b"not json"), Received(CLOCK_TOPIC, CLOCK)], REAL + 1_000)

    loop.turn()

    assert sink.messages
