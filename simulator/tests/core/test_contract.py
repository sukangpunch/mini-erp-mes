"""엔진의 메시지가 MQTT 계약(ontology/contracts.md 1절의 JSON 모양)대로 바뀌는지 본다. 기대값은 계약 문서의 예시다."""

from simulator.core.engine import Engine
from simulator.core.gametime import HOUR
from simulator.core.messages import Charge, Cycle, Inspection, Status, Telemetry, to_contract
from simulator.core.orders import demo_orders
from tests.helpers import kst


def test_사이클은_계약의_예시와_같다():
    values = {
        "barrel_temp": 250.4,
        "mold_temp": 60.2,
        "hopper_temp": 80.1,
        "injection_pressure": 140.3,
        "injection_speed": 55.0,
        "filling_time_sec": 4.41,
        "cushion": 8.0,
    }
    cycle = Cycle("eq01", 1201, kst("2026-07-03T14:05:12.418"), "WO-20260703-000007", 55214, values)

    assert to_contract(cycle) == {
        "equipment": "eq01",
        "seq": 1201,
        "at": "2026-07-03T14:05:12.418",
        "work_order": "WO-20260703-000007",
        "cycle_time_ms": 55214,
        "values": values,
    }


def test_조립의_사이클은_공정값을_빼지_않고_null로_둔다():
    cycle = Cycle("eq15", 3, kst("2026-07-03T14:05"), "WO-20260703-000009", 42000, None)

    data = to_contract(cycle)

    assert "values" in data
    assert data["values"] is None


def test_상태는_계약의_예시와_같다():
    status = Status("eq01", 88, kst("2026-07-03T14:20"), "DOWN", "취출 걸림")

    assert to_contract(status) == {
        "equipment": "eq01",
        "seq": 88,
        "at": "2026-07-03T14:20:00.000",
        "status": "DOWN",
        "reason": "취출 걸림",
    }


def test_돌고_있는_상태의_사유는_null이다():
    data = to_contract(Status("eq01", 89, kst("2026-07-03T14:40"), "RUNNING"))

    assert data["reason"] is None


def test_검사는_계약의_예시와_같다():
    inspection = Inspection(
        "eq01", 31, kst("2026-07-03T15:00"), "WO-20260703-000007", {"SILVER_STREAK": 3, "STARTUP_SCRAP": 1}
    )

    assert to_contract(inspection) == {
        "equipment": "eq01",
        "seq": 31,
        "at": "2026-07-03T15:00:00.000",
        "work_order": "WO-20260703-000007",
        "counts": {"SILVER_STREAK": 3, "STARTUP_SCRAP": 1},
    }


def test_투입은_계약의_예시와_같다():
    charge = Charge("eq01", 12, kst("2026-07-03T13:42:09.150"), "R-ASA", "LOT-R-ASA-2643A7", 25.0)

    assert to_contract(charge) == {
        "equipment": "eq01",
        "seq": 12,
        "at": "2026-07-03T13:42:09.150",
        "material": "R-ASA",
        "lot": "LOT-R-ASA-2643A7",
        "kg": 25.0,
    }


def test_계측값에는_순번이_없다():
    values = {"barrel_temp": 250.6, "mold_temp": 60.1, "hopper_temp": 80.0, "injection_pressure": 0.0}
    telemetry = Telemetry("eq01", kst("2026-07-03T14:05:10"), "RUNNING", 0.42, values)

    assert to_contract(telemetry) == {
        "equipment": "eq01",
        "at": "2026-07-03T14:05:10.000",
        "status": "RUNNING",
        "progress": 0.42,
        "values": values,
    }


def test_엔진이_찍은_사건은_모두_설비와_순번과_시각을_첫_칸에_둔다(factory):
    start = kst("2026-05-01T06:00")
    engine = Engine(factory, 42, start, telemetry=False)
    engine.add_work_orders(demo_orders(factory, start, 1))

    for message in engine.advance_to(start + 6 * HOUR).messages:
        data = to_contract(message)
        assert list(data)[:3] == ["equipment", "seq", "at"]
        assert "machine" not in data
        assert "kind" not in data
        assert not data["at"].endswith("+09:00")
