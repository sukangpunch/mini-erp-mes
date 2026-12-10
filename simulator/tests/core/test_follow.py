"""시계와 작업지시 목록을 따라 찍는 규칙(FOL-01 ~ FOL-06)을 사례로 확인한다.

시나리오는 docs/domain/scenarios/simulator-follow-clock.md 에 있다. 브로커 없이 감독관(Follower)에게 시계와 목록,
실제 시각을 직접 건넨다. 실제 시각도 게임 시각처럼 한국 시간의 epoch 밀리초다.
"""

from pathlib import Path

import yaml

from simulator.core.follow import Follower, GameClock, OrderList, parse_clock, parse_order_list
from simulator.core.gametime import MINUTE, SECOND
from simulator.core.messages import Cycle
from simulator.core.orders import WorkOrder
from tests.helpers import kst, of

REAL = kst("2026-12-04T10:00")
OPEN = kst("2026-12-04T10:00")
SPEED = 288


def _clock(base_game: int = OPEN, *, base_real: int = REAL, paused: bool = False) -> GameClock:
    return GameClock(base_real=base_real, base_game=base_game, speed=SPEED, paused=paused)


def _real_for(game: int, clock: GameClock) -> int:
    """그 게임 시각을 가리키는 실제 시각."""
    return clock.base_real + (game - clock.base_game) // clock.speed


def _follower(factory, clock: GameClock | None = None, *, seed: int = 7) -> Follower:
    follower = Follower(factory, seed, telemetry=False)
    if clock is not None:
        follower.on_clock(clock)
    return follower


def _lists(factory, valid_until: int, published_at: int, **orders: list[WorkOrder]) -> list[OrderList]:
    """설비 20대 모두의 목록. 작업지시는 설비 코드를 이름으로 넘긴다."""
    return [OrderList(m.code, published_at, valid_until, tuple(orders.get(m.code, []))) for m in factory.machines]


def _give(follower: Follower, lists: list[OrderList]) -> list[str]:
    errors: list[str] = []
    for order_list in lists:
        errors.extend(follower.on_order_list(order_list))
    return errors


def _now(follower: Follower) -> int:
    engine = follower.engine
    assert engine is not None
    return engine.now


# ───────────── FOL-01 처음 뜰 때 ─────────────


def test_늦게_떠도_공장이_문을_연_시각부터_찍는다(factory):
    clock = _clock()
    follower = _follower(factory, clock)

    turn = follower.step(REAL + 30 * SECOND)

    assert turn is not None
    assert _now(follower) == kst("2026-12-04T12:24")
    assert min(m.at for m in turn.messages) == OPEN


def test_뜨는_때가_달라도_같은_과거가_나온다(factory):
    clock = _clock()
    until = _real_for(kst("2026-12-04T12:30"), clock)
    runs = []
    for first_step in (REAL + 30 * SECOND, REAL + 31 * SECOND):
        follower = _follower(factory, clock)
        messages = []
        for real in (first_step, until):
            turn = follower.step(real)
            assert turn is not None
            messages.extend(turn.messages)
        runs.append(messages)

    assert runs[0] == runs[1]


# ───────────── FOL-02 시계를 따라가기 ─────────────


def test_1초마다_지금까지_찍는다(factory):
    follower = _follower(factory, _clock())
    follower.step(REAL)

    follower.step(REAL + 1 * SECOND)

    assert _now(follower) == OPEN + 4 * MINUTE + 48 * SECOND


def test_늦어지면_밀린_만큼_한꺼번에_찍고_나눠_찍은_것과_같다(factory):
    at_once = _follower(factory, _clock())
    one_by_one = _follower(factory, _clock())

    lumped = at_once.step(REAL + 4 * SECOND)
    split = [one_by_one.step(REAL + s * SECOND) for s in range(5)]

    assert _now(at_once) == OPEN + 19 * MINUTE + 12 * SECOND
    assert lumped is not None
    assert lumped.messages == [m for turn in split if turn is not None for m in turn.messages]


def test_멈춤이면_머물고_다시_가면_그_기준부터_이어_찍는다(factory):
    follower = _follower(factory, _clock())
    follower.step(REAL + 1 * MINUTE)
    paused = _clock(kst("2026-12-04T14:48"), base_real=REAL + 1 * MINUTE, paused=True)
    follower.on_clock(paused)

    follower.step(REAL + 5 * MINUTE)
    assert _now(follower) == kst("2026-12-04T14:48")

    follower.on_clock(_clock(kst("2026-12-04T14:48"), base_real=REAL + 5 * MINUTE))
    follower.step(REAL + 5 * MINUTE + 1 * SECOND)
    assert _now(follower) == kst("2026-12-04T14:52:48")


def test_시계를_받기_전에는_찍지_않는다(factory):
    follower = _follower(factory)

    assert follower.step(REAL + 1 * MINUTE) is None
    assert follower.engine is None


# ───────────── FOL-03 첫 목록 전 ─────────────


def test_첫_계획_전에는_놀면서_따라간다(factory):
    clock = _clock()
    follower = _follower(factory, clock)

    turn = follower.step(_real_for(kst("2026-12-04T20:00"), clock))

    assert _now(follower) == kst("2026-12-04T20:00")
    assert turn is not None
    assert not [m for m in turn.messages if m.kind == "cycle"]


def test_첫_목록이_늦으면_첫_계획_뒤의_06시에서_기다렸다가_생산을_잃지_않는다(factory):
    clock = _clock()
    follower = _follower(factory, clock)
    late = _real_for(kst("2026-12-05T07:24"), clock)

    follower.step(late)
    assert _now(follower) == kst("2026-12-05T06:00")

    wo = WorkOrder("WO-1", "eq01", "M-SM1-LH", qty=10, start_at=kst("2026-12-05T06:00"))
    _give(follower, _lists(factory, kst("2026-12-06T06:00"), kst("2026-12-05T05:00"), eq01=[wo]))
    turn = follower.step(late)

    assert turn is not None
    assert _now(follower) == kst("2026-12-05T07:24")
    first_status = of(turn.messages, "eq01", "status")[0]
    assert (first_status.status, first_status.at) == ("SETUP", kst("2026-12-05T06:00"))


def test_05시_앞에_문을_열면_그날의_06시까지다(factory):
    clock = _clock(kst("2026-12-04T04:00"))
    follower = _follower(factory, clock)

    follower.step(_real_for(kst("2026-12-04T09:00"), clock))

    assert _now(follower) == kst("2026-12-04T06:00")


def test_정확히_05시에_문을_열면_그날의_계획이_돌므로_그날의_06시까지다(factory):
    # core는 시작한 시각과 같은 경계의 계획도 돌린다(JobBoundaryCalculator)
    clock = _clock(kst("2026-12-04T05:00"))
    follower = _follower(factory, clock)

    follower.step(_real_for(kst("2026-12-04T09:00"), clock))

    assert _now(follower) == kst("2026-12-04T06:00")


def test_시뮬레이터가_아는_계획_시각은_core의_설정과_같다(factory):
    core_config = Path(__file__).parents[3] / "core/src/main/resources/application.yml"
    plan_at = yaml.safe_load(core_config.read_text(encoding="utf-8"))["minierp"]["clock"]["plan-at"]

    assert factory.behavior["core_plan_at"] == plan_at


# ───────────── FOL-04 찍어도 되는 마지막 시각 ─────────────


def _following_with_lists(factory) -> tuple[Follower, GameClock]:
    """12-05 05:00의 목록(마지막 시각 12-06 06:00)을 20대 모두 받은 시뮬레이터."""
    clock = _clock()
    follower = _follower(factory, clock)
    _give(follower, _lists(factory, kst("2026-12-06T06:00"), kst("2026-12-05T05:00")))
    return follower, clock


def test_마지막_시각에서_기다리고_그_뒤의_것은_내보내지_않는다(factory):
    follower, clock = _following_with_lists(factory)

    turn = follower.step(_real_for(kst("2026-12-06T07:00"), clock))

    assert _now(follower) == kst("2026-12-06T06:00")
    assert turn is not None
    assert max(m.at for m in turn.messages) <= kst("2026-12-06T06:00")


def test_새_목록이_오면_몰아서_찍는다(factory):
    follower, clock = _following_with_lists(factory)
    follower.step(_real_for(kst("2026-12-06T07:00"), clock))

    _give(follower, _lists(factory, kst("2026-12-07T06:00"), kst("2026-12-06T05:00")))
    follower.step(_real_for(kst("2026-12-06T09:00"), clock))

    assert _now(follower) == kst("2026-12-06T09:00")


def test_한_대라도_늦으면_공장_전체가_그_시각에서_기다린다(factory):
    follower, clock = _following_with_lists(factory)
    late = [lst for lst in _lists(factory, kst("2026-12-07T06:00"), kst("2026-12-06T05:00")) if lst.machine != "eq07"]
    _give(follower, late)

    follower.step(_real_for(kst("2026-12-06T09:00"), clock))

    assert _now(follower) == kst("2026-12-06T06:00")
    assert follower.missing_lists() == []


def test_한_번도_목록을_받지_못한_설비를_알려_준다(factory):
    clock = _clock()
    follower = _follower(factory, clock)
    late = [lst for lst in _lists(factory, kst("2026-12-06T06:00"), kst("2026-12-05T05:00")) if lst.machine != "eq07"]

    _give(follower, late)

    assert follower.missing_lists() == ["eq07"]


def test_앞서_받은_것보다_옛_목록은_버린다(factory):
    follower, clock = _following_with_lists(factory)
    _give(follower, _lists(factory, kst("2026-12-07T06:00"), kst("2026-12-06T05:00")))

    problems = _give(follower, _lists(factory, kst("2026-12-06T06:00"), kst("2026-12-05T05:00")))
    follower.step(_real_for(kst("2026-12-06T09:00"), clock))

    assert len(problems) == 20
    assert _now(follower) == kst("2026-12-06T09:00")


# ───────────── FOL-05 같은 작업지시와 빠진 작업지시 ─────────────

DAY_START = kst("2026-12-05T06:00")


def _cycles(messages, work_order: str) -> int:
    return len([m for m in of(messages, "eq01", "cycle") if isinstance(m, Cycle) and m.work_order == work_order])


def _run_with(factory, *lists_in_order: tuple[int, list[WorkOrder]]) -> list:
    """(그 목록을 받는 게임 시각, eq01의 작업지시)를 차례로 건네며 12-06 05:00까지 찍는다."""
    clock = _clock()
    follower = _follower(factory, clock)
    messages = []
    for at, orders in lists_in_order:
        turn = follower.step(_real_for(at, clock))
        if turn is not None:
            messages.extend(turn.messages)
        _give(follower, _lists(factory, kst("2026-12-06T06:00"), kst("2026-12-05T05:00"), eq01=orders))
    turn = follower.step(_real_for(kst("2026-12-06T05:00"), clock))
    assert turn is not None
    messages.extend(turn.messages)
    return messages


WO1 = WorkOrder("WO-1", "eq01", "M-SM1-LH", qty=60, start_at=DAY_START)
WO2 = WorkOrder("WO-2", "eq01", "M-SM1-LH", qty=30, start_at=kst("2026-12-05T18:00"))


def test_끝낸_작업지시를_다시_받아도_다시_찍지_않는다(factory):
    # WO-1 60개는 55초 사이클로 약 1시간이다. 15:00에 같은 목록을 다시 받는다
    messages = _run_with(factory, (kst("2026-12-05T05:00"), [WO1, WO2]), (kst("2026-12-05T15:00"), [WO1, WO2]))

    assert _cycles(messages, "WO-1") == 60
    assert _cycles(messages, "WO-2") == 30


def test_시작하지_않은_작업지시가_빠지면_버린다(factory):
    messages = _run_with(factory, (kst("2026-12-05T05:00"), [WO1, WO2]), (kst("2026-12-05T06:30"), [WO1]))

    assert _cycles(messages, "WO-1") == 60
    assert _cycles(messages, "WO-2") == 0


def test_도는_작업지시가_빠져도_끝까지_찍는다(factory):
    messages = _run_with(factory, (kst("2026-12-05T05:00"), [WO1, WO2]), (kst("2026-12-05T06:30"), [WO2]))

    assert _cycles(messages, "WO-1") == 60
    assert _cycles(messages, "WO-2") == 30


def test_바퀴가_늦어도_목록은_발행_시각부터_적용한다(factory):
    # 05:00에서 멈춰 있던 사이 06:30에 발행된 빈 목록이 왔다. 앞 목록의 WO-1은 06:00에 시작했어야 한다
    clock = _clock()
    follower = _follower(factory, clock)
    _give(follower, _lists(factory, kst("2026-12-06T06:00"), kst("2026-12-05T05:00"), eq01=[WO1]))
    follower.step(_real_for(kst("2026-12-05T05:00"), clock))

    _give(follower, _lists(factory, kst("2026-12-06T06:00"), kst("2026-12-05T06:30")))
    turn = follower.step(_real_for(kst("2026-12-05T09:00"), clock))

    # 06:00에 시작해 06:30에는 도는 중이었으므로 빠져도 끝까지 찍는다(FOL-05-3)
    assert turn is not None
    assert _cycles(turn.messages, "WO-1") == 60
    assert [m.at for m in turn.messages] == sorted(m.at for m in turn.messages)


# ───────────── FOL-06 찍을 수 없는 작업지시 ─────────────


def test_올릴_수_없는_금형은_건너뛰고_나머지는_찍는다(factory):
    bad = WorkOrder("WO-9", "eq01", "M-PC2-LH", qty=10, start_at=DAY_START)
    clock = _clock()
    follower = _follower(factory, clock)

    errors = _give(follower, _lists(factory, kst("2026-12-06T06:00"), kst("2026-12-05T05:00"), eq01=[WO1, bad]))
    turn = follower.step(_real_for(kst("2026-12-05T12:00"), clock))

    assert len(errors) == 1 and "WO-9" in errors[0]
    assert turn is not None
    assert _cycles(turn.messages, "WO-1") == 60
    assert _cycles(turn.messages, "WO-9") == 0


# ───────────── 메시지 읽기 ─────────────


def test_계약의_시계_메시지를_읽는다():
    payload = (
        b'{"base_real": "2026-12-04T10:00:00.000", "base_game": "2026-12-04T10:00:00.000",'
        b' "speed": 288, "paused": false}'
    )

    clock = parse_clock(payload)

    assert clock == GameClock(base_real=REAL, base_game=OPEN, speed=288, paused=False)


def test_계약의_작업지시_목록을_읽는다():
    payload = (
        b'{"equipment": "eq01", "published_at": "2026-07-03T05:00:00.000", "valid_until": "2026-07-04T06:00:00.000",'
        b' "orders": [{"work_order": "WO-20260703-0001", "mold": "M-SM1-LH", "item": "P-SM1-LH", "qty": 1200,'
        b' "start_at": "2026-07-03T06:00:00.000", "end_at": "2026-07-03T19:45:00.000"}]}'
    )

    order_list = parse_order_list(payload)

    assert order_list == OrderList(
        machine="eq01",
        published_at=kst("2026-07-03T05:00"),
        valid_until=kst("2026-07-04T06:00"),
        orders=(WorkOrder("WO-20260703-0001", "eq01", "M-SM1-LH", qty=1200, start_at=kst("2026-07-03T06:00")),),
    )


# ───────────── RST-05, RST-08 처음 상태로 되돌리기 ─────────────


def _paused_at(game: int, clock: GameClock) -> GameClock:
    """그 게임 시각에 멈춘 시계. 멈추고 켜기는 기준 게임 시각을 앞으로만 옮긴다."""
    return _clock(game, base_real=_real_for(game, clock), paused=True)


def _messages_until(follower: Follower, clock: GameClock, game: int) -> list:
    turn = follower.step(_real_for(game, clock))
    assert turn is not None
    return turn.messages


def test_시계가_뒤로_가면_같은_시드로_처음부터_다시_만들어_지난번과_똑같이_찍는다(factory):
    # RST-05-1. 12-05 05:00의 목록으로 12-05 12:00까지 찍은 뒤 처음 상태로 되돌린다
    first_clock = _clock()
    follower = _follower(factory, first_clock)
    _give(follower, _lists(factory, kst("2026-12-06T06:00"), kst("2026-12-05T05:00"), eq01=[WO1]))
    first = _messages_until(follower, first_clock, kst("2026-12-05T12:00"))
    follower.on_clock(_paused_at(kst("2026-12-05T12:00"), first_clock))

    # core가 비우고 처음 시작 시각에서 새 시계를 건다. 실제 시각은 한 시간 뒤다
    reset_clock = _clock(base_real=REAL + 60 * MINUTE)
    follower.on_clock(reset_clock)
    _give(follower, _lists(factory, kst("2026-12-06T06:00"), kst("2026-12-05T05:00"), eq01=[WO1]))
    again = _messages_until(follower, reset_clock, kst("2026-12-05T12:00"))

    assert follower.resets == 1
    assert again == first


def test_처음으로_되돌리면_받은_목록을_버리고_첫_목록을_기다린다(factory):
    # RST-08. 지난 공장의 목록으로 찍으면 비운 DB에 없는 작업지시의 사이클이 들어간다
    follower, clock = _following_with_lists(factory)
    follower.step(_real_for(kst("2026-12-05T20:00"), clock))
    follower.on_clock(_paused_at(kst("2026-12-05T20:00"), clock))

    reset_clock = _clock(base_real=REAL + 60 * MINUTE)
    follower.on_clock(reset_clock)
    follower.step(_real_for(kst("2026-12-06T09:00"), reset_clock))

    # 첫 계획 뒤의 06:00까지만 놀면서 따라간다(FOL-03)
    assert _now(follower) == kst("2026-12-05T06:00")
    assert follower.missing_lists() == []


def test_멈춘_시계를_건너뛰고_같은_기준_시각의_시계가_와도_흐른_만큼_뒤로_갔으면_처음부터_다시_만든다(factory):
    # RST-08. 켠 뒤 한 번도 멈추지 않고 되돌리면, core가 묶어 보낸 탓에 기준 게임 시각이 같은 시계만 올 수 있다
    follower, clock = _following_with_lists(factory)
    follower.step(_real_for(kst("2026-12-05T20:00"), clock))

    follower.on_clock(_clock(clock.base_game, base_real=_real_for(kst("2026-12-05T20:00"), clock), paused=True))

    assert follower.resets == 1


def test_멈추고_켜는_것은_시계를_앞으로만_옮기므로_다시_만들지_않는다(factory):
    follower, clock = _following_with_lists(factory)
    follower.step(_real_for(kst("2026-12-05T20:00"), clock))
    engine = follower.engine

    follower.on_clock(_paused_at(kst("2026-12-05T20:00"), clock))
    follower.on_clock(_clock(kst("2026-12-05T20:00"), base_real=REAL + 60 * MINUTE))

    assert follower.engine is engine
    assert follower.resets == 0
