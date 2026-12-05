"""시뮬레이터가 내보내는 것.

설비가 보내는 메시지는 사건 네 가지(사이클, 상태, 검사, 투입)와 계측값이다. 사건에는 설비마다 종류별 순번이 붙는다.
JSON의 모양은 MQTT 계약(ontology/contracts.md 1절)이 정하고 to_contract가 그 모양으로 바꾼다.
토픽과 보내기는 shell이 맡는다.

정답지 항목은 설비가 보내지 않는다. 시뮬레이터만 아는 것(일부러 넣은 사건인지, 어느 LOT가 덜 말랐는지, 어느 작업지시가
그 영향을 받았는지)을 평가할 때 쓰려고 따로 적는다. 정지 사유는 실제 설비도 알람으로 띄우므로 상태 메시지에 싣는다
(ontology/contracts.md의 설비 상태).
"""

from dataclasses import asdict, dataclass, field
from typing import Any

from simulator.core.gametime import format_game


@dataclass(frozen=True)
class Cycle:
    machine: str
    seq: int
    at: int
    work_order: str
    cycle_time_ms: int
    # 사출의 공정값. 조립 설비는 없다. 불량인지는 담지 않는다(설비는 불량을 모른다)
    values: dict[str, float] | None
    kind: str = field(default="cycle", init=False)


@dataclass(frozen=True)
class Status:
    machine: str
    seq: int
    at: int
    status: str
    reason: str | None = None
    kind: str = field(default="status", init=False)


@dataclass(frozen=True)
class Inspection:
    machine: str
    seq: int
    at: int
    work_order: str
    counts: dict[str, int]
    kind: str = field(default="inspection", init=False)


@dataclass(frozen=True)
class Charge:
    machine: str
    seq: int
    at: int
    material: str
    lot: str
    kg: float
    kind: str = field(default="charge", init=False)


@dataclass(frozen=True)
class Telemetry:
    machine: str
    at: int
    status: str
    # 지금 사이클의 진행률(0~1). 돌지 않으면 없다
    progress: float | None
    values: dict[str, float] | None
    kind: str = field(default="telemetry", init=False)


Message = Cycle | Status | Inspection | Charge | Telemetry
EVENT_KINDS = ("cycle", "status", "inspection", "charge")


@dataclass(frozen=True)
class Answer:
    """정답지의 한 줄. 평소의 정지, 무작위 사건, 버튼 사건을 모두 적는다."""

    id: str
    kind: str
    source: str
    machine: str
    started_at: int
    ended_at: int
    work_order: str | None
    detail: dict[str, Any]


def to_dict(item: Message | Answer) -> dict[str, Any]:
    return asdict(item)


def to_contract(message: Message) -> dict[str, Any]:
    """MQTT 계약의 JSON 모양. 설비는 equipment, 시각은 +09:00 없는 글자다. 종류는 토픽이 말하므로 담지 않는다.

    값이 없는 칸도 빼지 않고 None(null)으로 둔다.
    """
    data = asdict(message)
    del data["kind"]
    data["at"] = format_game(data["at"])
    return {"equipment": data.pop("machine"), **data}
