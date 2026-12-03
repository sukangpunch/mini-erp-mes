"""상태 머신의 규칙을 사례로 확인한다."""

import pytest

from simulator.core.engine import Engine
from simulator.core.gametime import DAY, MINUTE
from simulator.core.orders import WorkOrder
from tests.helpers import kst, of

START = kst("2026-05-01T06:00")


def _engine(factory, *orders: WorkOrder, seed: int = 7) -> Engine:
    engine = Engine(factory, seed, START, telemetry=False)
    engine.add_work_orders(orders)
    return engine


def _statuses(messages, machine):
    return [m.status for m in of(messages, machine, "status")]


def test_지시_수량을_다_찍으면_작업지시가_끝난다(factory):
    engine = _engine(factory, WorkOrder("WO-1", "eq01", "M-SM1-LH", qty=10, start_at=START))
    messages = engine.advance_to(START + DAY).messages

    cycles = of(messages, "eq01", "cycle")
    assert len(cycles) == 10
    assert {c.work_order for c in cycles} == {"WO-1"}
    statuses = _statuses(messages, "eq01")
    assert statuses[:3] == ["IDLE", "SETUP", "RUNNING"]
    assert statuses[-1] == "IDLE"


def test_조립기는_캐비티_1로_찍는다(factory):
    engine = _engine(factory, WorkOrder("WO-A", "as01", "J-F-SM1-LH", qty=7, start_at=START))
    cycles = of(engine.advance_to(START + DAY).messages, "as01", "cycle")
    assert len(cycles) == 7
    assert all(c.values is None for c in cycles)


def test_캐비티가_2면_사이클_수는_지시_수량의_절반이다(factory):
    engine = _engine(factory, WorkOrder("WO-B", "eq09", "M-BM1-LH", qty=20, start_at=START))
    assert len(of(engine.advance_to(START + DAY).messages, "eq09", "cycle")) == 10


def test_작업일이_끝나면_수량이_모자라도_멈춘다(factory):
    engine = _engine(factory, WorkOrder("WO-1", "eq01", "M-SM1-LH", qty=5_000, start_at=START))
    messages = engine.advance_to(START + 2 * DAY).messages

    cycles = of(messages, "eq01", "cycle")
    assert 0 < len(cycles) < 5_000
    # 06:00:00.000은 다음 작업일이므로 사이클은 그보다 앞에서 끝난다
    assert max(c.at for c in cycles) < START + DAY
    last_status = of(messages, "eq01", "status")[-1]
    assert last_status.status == "IDLE"
    assert last_status.at <= START + DAY


def test_고친_뒤_같은_작업지시를_이어_찍고_06시에_만든_만큼으로_끝난다(factory):
    """사용자가 정한 두 규칙.

    고장 뒤에는 같은 작업지시를 이어 찍고(설계 3번), 작업일이 끝나면 만든 만큼으로 끝난다(RES-05).

    루프랙 커버(60초)를 02:30에 3시간 멈추면 05:30에 고친다. 06:00까지 약 30번 더 찍고 멈춘다.
    """
    engine = _engine(factory, WorkOrder("WO-RC", "eq07", "M-RC1-RH", qty=5_000, start_at=START))
    engine.inject("LONG_BREAKDOWN", "eq07", kst("2026-05-02T02:30"), minutes=180)
    turn = engine.advance_to(START + DAY + 6 * 60 * MINUTE)

    answer = next(a for a in turn.answers if a.source == "BUTTON")
    assert answer.kind == "LONG_BREAKDOWN"
    assert kst("2026-05-02T02:30") <= answer.started_at < kst("2026-05-02T02:32")
    assert answer.ended_at - answer.started_at == 180 * MINUTE

    cycles = of(turn.messages, "eq07", "cycle")
    assert {c.work_order for c in cycles} == {"WO-RC"}
    assert not [c for c in cycles if answer.started_at < c.at <= answer.ended_at]
    after = [c for c in cycles if c.at > answer.ended_at]
    assert 25 <= len(after) <= 30
    assert max(c.at for c in after) < kst("2026-05-02T06:00")
    assert _statuses(turn.messages, "eq07")[-1] == "IDLE"


def test_같은_금형이_이어지면_셋업을_다시_하지_않는다(factory):
    engine = _engine(
        factory,
        WorkOrder("WO-1", "eq01", "M-SM1-LH", qty=10, start_at=START),
        WorkOrder("WO-2", "eq01", "M-SM1-LH", qty=10, start_at=START + 4 * 60 * MINUTE),
    )
    statuses = _statuses(engine.advance_to(START + DAY).messages, "eq01")
    assert statuses.count("SETUP") == 1


def test_금형이_바뀌면_셋업을_한다(factory):
    engine = _engine(
        factory,
        WorkOrder("WO-1", "eq03", "M-SM2-LH", qty=10, start_at=START),
        WorkOrder("WO-2", "eq03", "M-SM1-LH", qty=10, start_at=START + 4 * 60 * MINUTE),
    )
    messages = engine.advance_to(START + DAY).messages
    assert _statuses(messages, "eq03").count("SETUP") == 2
    setups = [m for m in of(messages, "eq03", "status") if m.status in ("SETUP", "RUNNING")]
    pairs = list(zip(setups, setups[1:], strict=False))
    durations = [b.at - a.at for a, b in pairs if a.status == "SETUP" and b.status == "RUNNING"]
    assert all(30 * MINUTE <= d <= 50 * MINUTE for d in durations)


def test_작업일이_지난_작업지시는_찍지_않는다(factory):
    engine = Engine(factory, 7, START + DAY, telemetry=False)
    engine.add_work_orders([WorkOrder("WO-OLD", "eq01", "M-SM1-LH", qty=10, start_at=START)])
    assert of(engine.advance_to(START + 2 * DAY).messages, "eq01", "cycle") == []


def test_올릴_수_없는_설비의_작업지시는_받지_않는다(factory):
    engine = Engine(factory, 7, START, telemetry=False)
    with pytest.raises(ValueError, match="올릴 수 없다"):
        engine.add_work_orders([WorkOrder("WO-X", "eq12", "M-SM1-LH", qty=10, start_at=START)])


def test_불량_LOT는_은줄을_늘리고_정답지에_LOT가_남는다(factory):
    engine = _engine(factory, WorkOrder("WO-1", "eq01", "M-SM1-LH", qty=1_200, start_at=START))
    engine.inject("BAD_LOT", "eq01", START + 60 * MINUTE)
    turn = engine.advance_to(START + DAY)

    answer = next(a for a in turn.answers if a.kind == "BAD_LOT")
    # 이름만으로는 불량인지 알 수 없다. 덜 말랐다는 것은 정답지에만 있다
    assert answer.detail["lot"].startswith("LOT-R-ASA-")
    assert "BAD" not in answer.detail["lot"]
    assert answer.work_order == "WO-1"
    assert answer.detail["work_orders"] == ["WO-1"]
    charges = [c for c in of(turn.messages, "eq01", "charge") if c.lot == answer.detail["lot"]]
    assert len(charges) == 3
    silver_in = sum(
        i.counts.get("SILVER_STREAK", 0)
        for i in of(turn.messages, "eq01", "inspection")
        if answer.started_at < i.at <= answer.ended_at + 60 * MINUTE
    )
    # 포대 3개(75kg)는 사이드 몰딩 약 166개다. 은줄 8%면 13개 안팎이다
    assert silver_in >= 5


def test_설비는_사이클_메시지에_불량을_싣지_않는다(factory):
    engine = _engine(factory, WorkOrder("WO-1", "eq01", "M-SM1-LH", qty=50, start_at=START))
    cycle = of(engine.advance_to(START + DAY).messages, "eq01", "cycle")[0]
    assert set(cycle.values) == {
        "barrel_temp",
        "mold_temp",
        "hopper_temp",
        "injection_pressure",
        "injection_speed",
        "filling_time_sec",
        "cushion",
    }


def test_수지를_바꿔_불량_LOT가_끝나도_정답지에는_그_수지로_찍은_작업지시가_남는다(factory):
    """사출 2라인의 eq08은 ASA(루프랙 커버)만 찍으므로, 수지가 다른 1라인 eq05(PP, 휠아치)에서 본다."""
    engine = _engine(
        factory,
        WorkOrder("WO-PP", "eq05", "M-WA1-LH", qty=120, start_at=START),
        WorkOrder("WO-ASA", "eq05", "M-SM2-LH", qty=20, start_at=START + 6 * 60 * MINUTE),
    )
    engine.inject("BAD_LOT", "eq05", START + 60 * MINUTE)
    answers = engine.advance_to(START + DAY).answers
    answer = next(a for a in answers if a.kind == "BAD_LOT")
    assert answer.work_order == "WO-PP"
    assert answer.detail["work_orders"] == ["WO-PP"]


def test_금형이_다른_설비로_갔다_돌아오면_다시_셋업한다(factory):
    engine = _engine(
        factory,
        WorkOrder("WO-1", "eq01", "M-SM1-LH", qty=10, start_at=START),
        WorkOrder("WO-2", "eq03", "M-SM1-LH", qty=10, start_at=START + 2 * 60 * MINUTE),
        WorkOrder("WO-3", "eq01", "M-SM1-LH", qty=10, start_at=START + 6 * 60 * MINUTE),
    )
    messages = engine.advance_to(START + DAY).messages
    assert _statuses(messages, "eq01").count("SETUP") == 2
    assert _statuses(messages, "eq03").count("SETUP") == 1


def test_같은_작업지시를_다시_받아도_한_번만_찍는다(factory):
    order = WorkOrder("WO-1", "eq01", "M-SM1-LH", qty=10, start_at=START)
    engine = _engine(factory, order)
    engine.advance_to(START + 30 * MINUTE)
    engine.add_work_orders([order])
    engine.add_work_orders([order])
    messages = engine.advance_to(START + DAY).messages
    cycles = of(messages, "eq01", "cycle")
    assert len(cycles) == 10
    assert len([c for c in cycles if c.work_order == "WO-1"]) == len(cycles)


def test_지시_수량이_0이면_받지_않는다(factory):
    engine = Engine(factory, 7, START, telemetry=False)
    with pytest.raises(ValueError, match="1 이상"):
        engine.add_work_orders([WorkOrder("WO-0", "eq01", "M-SM1-LH", qty=0, start_at=START)])
