"""엔진이 늘 지켜야 하는 성질을 속성 기반 시험(Hypothesis)으로 확인한다.

시드, 차례를 자르는 지점, 끊는 지점, 버튼 사건의 자리를 Hypothesis가 고른다. 사람이 고른 사례로는 차례의 경계에
사이클이 정확히 걸리는 것 같은 곳을 잘 맞히지 못한다.

시험 구간은 02:00부터 10시간이다. 06:00의 작업일 경계, 작업지시가 바뀌는 18시 전후의 일이 들어가도록 잡았다.
"""

import json
from functools import cache

import pytest
from hypothesis import HealthCheck, given, settings
from hypothesis import strategies as st

from simulator.core.engine import Engine
from simulator.core.gametime import HOUR
from simulator.core.master import load_factory
from simulator.core.messages import EVENT_KINDS
from simulator.core.orders import demo_orders
from tests.helpers import kst, run_cuts

# 오래 걸리는 시험이다. 고치는 동안에는 `uv run pytest -m "not slow"`로 뺀다
pytestmark = pytest.mark.slow

START = kst("2026-05-01T02:00")
SPAN = 10 * HOUR
END = START + SPAN
FACTORY = load_factory()
ORDERS = demo_orders(FACTORY, kst("2026-04-30T06:00"), 3)

PROPERTY = settings(max_examples=20, deadline=None, suppress_health_check=[HealthCheck.too_slow])

seeds = st.integers(min_value=0, max_value=2**32 - 1)
# 구간 안의 시각. 밀리초 단위까지 고르므로 사이클이 끝나는 바로 그 시각에 걸리기도 한다
moments = st.integers(min_value=START, max_value=END)


def _engine(seed: int, telemetry: bool = True) -> Engine:
    engine = Engine(FACTORY, seed, START, telemetry=telemetry)
    engine.add_work_orders(ORDERS)
    return engine


@cache
def _whole(seed: int, telemetry: bool = True):
    messages, answers = run_cuts(_engine(seed, telemetry), [END])
    return tuple(messages), tuple(answers)


@PROPERTY
@given(seed=seeds)
def test_같은_시드로_두_번_돌리면_같다(seed):
    messages, answers = run_cuts(_engine(seed), [END])
    assert (tuple(messages), tuple(answers)) == _whole(seed)


@PROPERTY
@given(seed=seeds, cuts=st.lists(moments, max_size=40))
def test_차례를_어떻게_잘라도_한_번에_돌린_것과_같다(seed, cuts):
    messages, answers = run_cuts(_engine(seed), [*sorted(cuts), END])
    assert (tuple(messages), tuple(answers)) == _whole(seed)


@PROPERTY
@given(seed=seeds, cut=moments, telemetry=st.booleans())
def test_끊었다_JSON으로_되살려_이어_돌려도_끊지_않은_것과_같다(seed, cut, telemetry):
    first = _engine(seed, telemetry)
    before, before_answers = run_cuts(first, [cut])
    snapshot = json.loads(json.dumps(first.snapshot()))
    second = Engine.restore(FACTORY, snapshot, telemetry=telemetry)
    after, after_answers = run_cuts(second, [END])
    assert (tuple(before + after), tuple(before_answers + after_answers)) == _whole(seed, telemetry)


@PROPERTY
@given(seed=seeds, cut=moments)
def test_순번은_설비와_종류마다_1부터_빈칸_없이_이어진다(seed, cut):
    first = _engine(seed, telemetry=False)
    before, _ = run_cuts(first, [cut])
    second = Engine.restore(FACTORY, json.loads(json.dumps(first.snapshot())), telemetry=False)
    after, _ = run_cuts(second, [END])
    seen: dict[tuple[str, str], list[int]] = {}
    for message in before + after:
        if message.kind in EVENT_KINDS:
            seen.setdefault((message.machine, message.kind), []).append(message.seq)
    assert seen
    for numbers in seen.values():
        assert numbers == list(range(1, len(numbers) + 1))


@PROPERTY
@given(seed=seeds)
def test_계측값을_꺼도_사건은_그대로다(seed):
    with_telemetry = [m for m in _whole(seed)[0] if m.kind != "telemetry"]
    assert tuple(with_telemetry) == _whole(seed, telemetry=False)[0]


@PROPERTY
@given(
    seed=seeds,
    target=st.sampled_from([m.code for m in FACTORY.machines]),
    kind=st.sampled_from(["LONG_BREAKDOWN", "BAD_LOT"]),
    at=moments,
)
def test_버튼_사건은_그_설비만_바꾼다(seed, target, kind, at):
    if kind == "BAD_LOT" and target.startswith("as"):
        kind = "LONG_BREAKDOWN"
    engine = _engine(seed, telemetry=False)
    engine.inject(kind, target, at)
    messages, answers = run_cuts(engine, [END])
    base_messages, base_answers = _whole(seed, telemetry=False)
    assert [m for m in messages if m.machine != target] == [m for m in base_messages if m.machine != target]
    assert [a for a in answers if a.machine != target] == [a for a in base_answers if a.machine != target]
