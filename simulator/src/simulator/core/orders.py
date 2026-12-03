"""작업지시.

작업지시는 core가 만든다. 시뮬레이터는 받은 것을 찍기만 한다. 이번 작업에서는 시험과 명령줄이 직접 넣고,
MQTT로 받는 길은 만드는 순서의 3번에서 붙인다.
"""

from dataclasses import asdict, dataclass
from typing import Any

from simulator.core.gametime import DAY, HOUR
from simulator.core.master import Factory


@dataclass(frozen=True)
class WorkOrder:
    no: str
    machine: str
    tool: str
    qty: int
    start_at: int

    def to_dict(self) -> dict[str, Any]:
        return asdict(self)

    @staticmethod
    def from_dict(data: dict[str, Any]) -> WorkOrder:
        return WorkOrder(**data)


def demo_orders(factory: Factory, start_at: int, days: int, fill: float = 0.8) -> list[WorkOrder]:
    """손으로 돌려 보거나 숫자를 셀 때 쓰는 단순한 작업지시.

    설비마다 그 설비가 주 설비인 금형(받침대)을 돌아가며 하루 두 건(06시, 18시)을 준다. 한 건은 12시간의
    fill 비율만큼 찍을 양이다. 계획(core의 일)을 흉내 낸 것이 아니라 엔진을 시험하려는 것이다.
    """
    # 금형마다 주 설비 하나에만 준다. 보조 설비에도 주면 금형 하나가 같은 시간에 두 설비에 잡힌다
    by_machine: dict[str, list[str]] = {m.code: [] for m in factory.machines}
    for tool in factory.tools.values():
        by_machine[tool.primary].append(tool.code)

    orders: list[WorkOrder] = []
    for machine in factory.machines:
        tools = sorted(by_machine[machine.code])
        if not tools:
            continue
        for day in range(days):
            for half in range(2):
                turn = day * 2 + half
                tool = factory.tools[tools[turn % len(tools)]]
                cycles = int(12 * HOUR * fill / tool.cycle_ms[machine.code])
                orders.append(
                    WorkOrder(
                        no=f"WO-{machine.code}-{turn + 1:04d}",
                        machine=machine.code,
                        tool=tool.code,
                        qty=cycles * tool.cavity,
                        start_at=start_at + day * DAY + half * 12 * HOUR,
                    )
                )
    return orders
