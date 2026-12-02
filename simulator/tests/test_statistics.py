"""고장, 셋업, 초기 불량, 평소 불량, 공정값의 흔적이 정한 숫자 근처로 나오는지 표본으로 센다.

속성 시험과 달리 시드 하나로 30일을 돌려 세는 표본 확인이다. 범위는 behavior.yaml의 숫자와 그 근거(KAMP)에서 잡았다.
"""

import statistics
from collections import Counter, defaultdict
from functools import cache

import numpy as np
from helpers import kst

from simulator import rng as rngs
from simulator.engine import Engine
from simulator.gametime import DAY, MINUTE, workday_end
from simulator.machine import MachineRunner, MachineState
from simulator.master import load_factory
from simulator.orders import demo_orders

FACTORY = load_factory()
START = kst("2026-05-01T06:00")
DAYS = 30
MAIN_INJECTION = [m.code for m in FACTORY.machines if m.kind == "INJECTION" and m.volume == "MAIN"]


@cache
def _month():
    engine = Engine(FACTORY, 20261202, START, telemetry=False)
    engine.add_work_orders(demo_orders(FACTORY, START, DAYS))
    turn = engine.advance_to(START + DAYS * DAY)
    return turn.messages, turn.answers


def test_주력_사출기는_하루_4에서_5번_멈춘다():
    _, answers = _month()
    stops = Counter(a.machine for a in answers if a.kind == "ROUTINE_STOP")
    per_day = statistics.mean(stops[m] / DAYS for m in MAIN_INJECTION)
    # KAMP B: 생산한 날 하루 4~5번. 시험용 작업지시는 하루의 80%를 채우므로 조금 더 돈다
    assert 3.5 <= per_day <= 6.0, per_day


def test_30분_넘는_정지는_이틀에_한_번꼴이다():
    _, answers = _month()
    long_stops = [
        a
        for a in answers
        if a.kind == "ROUTINE_STOP" and a.machine in MAIN_INJECTION and a.ended_at - a.started_at >= 30 * MINUTE
    ]
    per_day = len(long_stops) / DAYS / len(MAIN_INJECTION)
    assert 0.3 <= per_day <= 0.9, per_day


def test_평소_불량률은_1퍼센트_아래다():
    messages, _ = _month()
    made = sum(
        FACTORY.tools[_tool(messages, c.machine, c.work_order)].cavity
        for c in messages
        if c.kind == "cycle" and c.values is not None
    )
    defects = Counter()
    for m in messages:
        if m.kind == "inspection":
            defects.update(m.counts)
    ordinary = sum(v for k, v in defects.items() if k not in ("STARTUP_SCRAP",))
    rate = ordinary / made
    # 은줄에는 불량 LOT의 몫이 섞여 있어 조금 높게 나올 수 있다
    assert 0.002 <= rate <= 0.01, rate


def test_셋업과_긴_정지_뒤에는_초기허용불량이_나온다():
    messages, answers = _month()
    setups = sum(1 for m in messages if m.kind == "status" and m.status == "SETUP" and m.machine.startswith("eq"))
    long_stops = sum(
        1
        for a in answers
        if a.machine.startswith("eq")
        and a.ended_at - a.started_at >= 30 * MINUTE
        and a.kind in ("ROUTINE_STOP", "LONG_BREAKDOWN")
    )
    startup = sum(m.counts.get("STARTUP_SCRAP", 0) for m in messages if m.kind == "inspection")
    # 5사이클 × 40% = 한 번에 평균 2개(캐비티가 크면 더)
    per_event = startup / (setups + long_stops)
    assert 1.5 <= per_event <= 4.0, per_event


def test_사이클_타임의_꼬리는_KAMP와_비슷하다():
    messages, _ = _month()
    slow = total = 0
    for c in messages:
        if c.kind != "cycle" or c.values is None:
            continue
        base = FACTORY.tools[_tool(messages, c.machine, c.work_order)].cycle_ms[c.machine]
        total += 1
        slow += c.cycle_time_ms > base + 500
    # KAMP A: 0.5초 넘게 느린 shot 1.23%
    assert 0.009 <= slow / total <= 0.016, slow / total


def test_무작위_사건은_하루_1에서_2건이다():
    _, answers = _month()
    # 버튼 사건이 없는 달이다. 아직 일어나지 않은 불량 LOT는 정답지에 없으므로 범위를 조금 넓게 잡는다
    count = sum(1 for a in answers if a.source == "RANDOM")
    assert DAYS * 0.9 <= count <= DAYS * 2, count


def test_불량_사이클에만_충전_시간의_흔적이_남고_배럴_온도는_그대로다():
    runner = MachineRunner.__new__(MachineRunner)
    runner.behavior = FACTORY.behavior
    runner.rng = rngs.spawn(1, 1)[0]
    runner.engine = type("E", (), {"factory": FACTORY})()
    tool = FACTORY.tools["M-SM1-LH"]
    runner.s = MachineState(code="eq01")
    runner.s.setpoints = runner._draw_setpoints(tool)
    runner.s.ar_dev = {"injection_pressure": 0.0, "cushion": 0.0}
    good = [runner._cycle_values(tool, traced=False) for _ in range(2_000)]
    bad = [runner._cycle_values(tool, traced=True) for _ in range(2_000)]

    def shift(key):
        sd = np.std([g[key] for g in good])
        return (np.mean([b[key] for b in bad]) - np.mean([g[key] for g in good])) / sd

    # KAMP B: 충전 시간 +7.1, 사출 속도 -3.9, 사출 압력 +3.6 (양품 표준편차 단위). 배럴 온도는 0.2 미만
    assert 6.0 <= shift("filling_time_sec") <= 8.0
    assert -4.5 <= shift("injection_speed") <= -3.3
    assert 2.0 <= shift("injection_pressure") <= 4.5
    assert abs(shift("barrel_temp")) < 0.2


_tools_by_order: dict[str, str] = {}


def _tool(messages, machine, work_order):
    if not _tools_by_order:
        for order in demo_orders(FACTORY, START, DAYS):
            _tools_by_order[order.no] = order.tool
    return _tools_by_order[work_order]


def test_설비마다_물량이_다르다():
    messages, _ = _month()
    by_machine = defaultdict(int)
    for m in messages:
        if m.kind == "cycle":
            by_machine[m.machine] += 1
    # 금형이 없는 예비 설비(eq13, eq14)는 돌지 않는다
    assert by_machine["eq13"] == 0 and by_machine["eq14"] == 0
    assert by_machine["eq01"] > 0


def test_사이클은_자기_작업지시의_작업일_안에서_끝난다():
    messages, _ = _month()
    starts = {o.no: o.start_at for o in demo_orders(FACTORY, START, DAYS)}
    assert all(c.at < workday_end(starts[c.work_order]) for c in messages if c.kind == "cycle")


def test_조립기는_조립기의_정지_사유를_쓴다():
    messages, _ = _month()
    allowed = {r for c in FACTORY.behavior["stops"] for r in c["reasons"]["ASSEMBLY"]}
    allowed |= set(FACTORY.behavior["incidents"]["kinds"]["LONG_BREAKDOWN"]["reasons"]["ASSEMBLY"])
    reasons = {m.reason for m in messages if m.kind == "status" and m.status == "DOWN" and m.machine.startswith("as")}
    assert reasons
    assert reasons <= allowed


def test_시험용_작업지시는_금형_하나를_두_설비에_같은_시간에_주지_않는다():
    orders = demo_orders(FACTORY, START, DAYS)
    by_slot: dict[tuple[str, int], set[str]] = defaultdict(set)
    for order in orders:
        by_slot[(order.tool, order.start_at)].add(order.machine)
    assert all(len(machines) == 1 for machines in by_slot.values())
