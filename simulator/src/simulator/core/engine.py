"""엔진. 설비 20대를 게임 시각 위에서 함께 돌린다.

시간을 1초씩 세지 않고, 다음 일이 일어날 게임 시각으로 바로 건너뛴다(이산 사건 방식).
core가 "여기까지"라고 알리면 advance_to(그 시각)로 그때까지 일어난 일을 시각 순서대로 돌려준다.

같은 게임 시각에 여러 일이 겹치면 (시각, 종류의 순서, 설비 순번)으로 줄을 세운다. 그래서 차례를 어떻게 자르든
꺼내는 순서가 같고, 같은 시드와 같은 입력이면 같은 결과가 나온다. 대기열(힙)을 따로 두지 않고 매번 가장 이른
것을 찾는다. 대기열이 없으니 이어 갈 상태에 넣을 것도 없다.
"""

import copy
import hashlib
from collections.abc import Callable, Iterable
from dataclasses import dataclass
from typing import Any

from simulator.core import rng as rngs
from simulator.core.gametime import DAY, MINUTE, SECOND, ceil_to, workday_start
from simulator.core.machine import MachineRunner, MachineState
from simulator.core.master import INJECTION, Factory
from simulator.core.messages import Answer, Message
from simulator.core.orders import WorkOrder

SNAPSHOT_VERSION = 2

# 같은 시각에 겹칠 때의 순서. 사건 계획 → 설비 → 사건 → 계측값 → 검사
_PLAN, _MACHINE, _INCIDENT, _TELEMETRY, _INSPECTION = -1, 0, 1, 2, 3

LotFor = Callable[[str, int], str]
BadLotFor = Callable[[str, str], str]


def _lot_name(material: str, key: str) -> str:
    digest = hashlib.sha256(f"{material}:{key}".encode()).hexdigest()[:6].upper()
    return f"LOT-{material}-{digest}"


def default_lot_for(material: str, at: int) -> str:
    """자재 LOT 번호. 2주에 한 번 들어온다고 보고 2주마다 번호가 바뀐다.

    실제 LOT는 core의 입고가 만든다. 어디서 받을지는 MQTT를 붙이는 작업(만드는 순서 3번)에서 정한다.
    """
    return _lot_name(material, f"period-{workday_start(at) // (14 * DAY)}")


def default_bad_lot_for(material: str, incident_id: str) -> str:
    """불량 LOT의 번호. 성한 LOT와 같은 모양이라 이름만으로는 알 수 없다."""
    return _lot_name(material, f"incident-{incident_id}")


@dataclass(frozen=True)
class Turn:
    messages: list[Message]
    answers: list[Answer]


class Engine:
    def __init__(
        self,
        factory: Factory,
        seed: int,
        start_at: int,
        *,
        telemetry: bool = True,
        lot_for: LotFor = default_lot_for,
        bad_lot_for: BadLotFor = default_bad_lot_for,
        _snapshot: dict[str, Any] | None = None,
    ) -> None:
        self.factory = factory
        self.telemetry_enabled = telemetry
        self.lot_for = lot_for
        self.bad_lot_for = bad_lot_for
        self._out: list[Message] = []
        self._answers: list[Answer] = []
        behavior = factory.behavior
        self._telemetry_step = int(behavior["telemetry_every_seconds"]) * SECOND
        self._inspection_step = int(behavior["inspection_every_minutes"]) * MINUTE

        if _snapshot is None:
            count = len(factory.machines)
            streams = rngs.spawn(seed, 2 * count + 1)
            self.seed = seed
            self.now = start_at
            self.start_at = start_at
            self.incident_rng = streams[-1]
            self.telemetry_next = ceil_to(start_at, self._telemetry_step)
            self.inspection_next = ceil_to(start_at, self._inspection_step)
            self.plan_next = start_at
            self.planned: list[dict[str, Any]] = []
            self.counters = {"random": 0, "button": 0}
            # 금형(받침대)이 지금 어느 설비에 올라가 있는지
            self.mounted: dict[str, str] = {}
            self.machines = []
            for index, spec in enumerate(factory.machines):
                state = MachineState(code=spec.code, next_at=start_at)
                runner = MachineRunner(self, spec, state, streams[2 * index], streams[2 * index + 1])
                runner.schedule_first_stop()
                self.machines.append(runner)
        else:
            self._load(_snapshot)

    # ───────────── 밖에서 들어오는 것 ─────────────

    def add_work_orders(self, orders: Iterable[WorkOrder]) -> None:
        for order in orders:
            problem = self._problem(order)
            if problem is not None:
                raise ValueError(problem)
            runner = self.machines[self.factory.machine_index(order.machine)]
            runner.add_work_order(order.to_dict(), self.now)

    def replace_work_orders(self, machine: str, orders: Iterable[WorkOrder]) -> list[str]:
        """그 설비의 대기열을 core가 건 새 목록으로 바꾼다(FOL-05).

        찍을 수 없는 작업지시는 빼고 나머지를 받는다. 빠진 것의 까닭을 돌려준다(FOL-06).
        """
        accepted: list[dict[str, Any]] = []
        problems: list[str] = []
        for order in orders:
            problem = self._problem(order)
            if problem is None and order.machine != machine:
                problem = f"{order.no}: {machine}의 목록에 {order.machine}의 작업지시가 있다"
            if problem is None:
                accepted.append(order.to_dict())
            else:
                problems.append(problem)
        self.machines[self.factory.machine_index(machine)].replace_work_orders(accepted, self.now)
        return problems

    def _problem(self, order: WorkOrder) -> str | None:
        tool = self.factory.tools.get(order.tool)
        if tool is None:
            return f"{order.no}: 모르는 금형 {order.tool}"
        if order.qty <= 0:
            return f"{order.no}: 지시 수량은 1 이상이어야 한다"
        if order.machine not in tool.cycle_ms:
            return f"{order.no}: {order.tool}은 {order.machine}에 올릴 수 없다"
        return None

    def inject(self, kind: str, machine: str, at: int, *, minutes: float | None = None) -> str:
        """버튼 사건.

        긴 고장의 길이를 minutes로 정할 수 있다. 정하지 않으면 일어나는 때에 그 설비의 주머니에서 뽑는다.
        누른 시각이 아니라 일어나는 시각에 뽑으므로, 같은 사건을 같은 시각에 넣으면 같은 결과가 나온다.
        """
        if at < self.now:
            raise ValueError("지나간 게임 시각에는 사건을 넣을 수 없다")
        if kind not in self.factory.behavior["incidents"]["kinds"]:
            raise ValueError(f"모르는 사건: {kind}")
        spec = self.factory.machines[self.factory.machine_index(machine)]
        if kind == "BAD_LOT" and spec.kind != INJECTION:
            raise ValueError("불량 LOT는 사출기에만 넣을 수 있다")
        self.counters["button"] += 1
        incident: dict[str, Any] = {
            "id": f"BTN-{self.counters['button']:05d}",
            "source": "BUTTON",
            "kind": kind,
            "machine": machine,
            "at": at,
        }
        if kind == "BAD_LOT":
            incident["bags"] = int(self.factory.behavior["incidents"]["kinds"]["BAD_LOT"]["bags"])
        elif minutes is not None:
            incident["duration_ms"] = round(minutes * MINUTE)
        self._plan(incident)
        return incident["id"]

    # ───────────── 진행 ─────────────

    def advance_to(self, until: int) -> Turn:
        if until < self.now:
            raise ValueError("게임 시계는 뒤로 가지 않는다")
        self._out, self._answers = [], []
        while True:
            key = self._next_key()
            if key is None or key[0] > until:
                break
            at, order, index = key
            if order == _MACHINE:
                self.machines[index].handle(at)
            elif order == _PLAN:
                self._plan_day(at)
            elif order == _INCIDENT:
                self._fire_incident()
            elif order == _TELEMETRY:
                for runner in self.machines:
                    self._out.append(runner.telemetry(at))
                self.telemetry_next = at + self._telemetry_step
            elif order == _INSPECTION:
                for runner in self.machines:
                    runner.flush_inspection(at)
                self.inspection_next = at + self._inspection_step
        self.now = until
        return Turn(self._out, self._answers)

    def _next_key(self) -> tuple[int, int, int] | None:
        keys = [(r.s.next_at, _MACHINE, i) for i, r in enumerate(self.machines) if r.s.next_at is not None]
        keys.append((self.plan_next, _PLAN, 0))
        keys.append((self.inspection_next, _INSPECTION, 0))
        if self.telemetry_enabled:
            keys.append((self.telemetry_next, _TELEMETRY, 0))
        if self.planned:
            keys.append((self.planned[0]["at"], _INCIDENT, 0))
        return min(keys)

    def mount(self, tool: str, machine: str) -> None:
        """금형을 그 설비에 올린다. 다른 설비에 있던 것이면 그 설비에서는 내려간다.

        금형 하나를 두 설비에 같은 시간에 잡지 않는 것은 계획(core)이 지킨다. 시뮬레이터는 받은 대로 찍는다.
        """
        previous = self.mounted.get(tool)
        if previous is not None and previous != machine:
            holder = self.machines[self.factory.machine_index(previous)]
            if holder.s.tool == tool:
                holder.s.tool = None
        for other, where in list(self.mounted.items()):
            if where == machine and other != tool:
                del self.mounted[other]
        self.mounted[tool] = machine

    def emit(self, message: Message) -> None:
        self._out.append(message)

    def answer(self, answer: Answer) -> None:
        self._answers.append(answer)

    # ───────────── 무작위 사건 ─────────────

    def _plan_day(self, at: int) -> None:
        """작업일마다 무작위 사건 1~2건의 시각, 종류, 설비를 미리 정한다.

        설비를 계획할 때 정하므로 버튼 사건이나 설비의 상태가 무작위 사건의 자리를 바꾸지 않는다.
        정한 설비가 그때 돌지 않으면 다시 돌기 시작할 때 일어난다.
        """
        spec = self.factory.behavior["incidents"]
        day_start = workday_start(at)
        low, high = spec["per_day"]
        count = int(self.incident_rng.integers(low, high + 1))
        kinds = list(spec["kinds"])
        weights = [spec["kinds"][k]["weight"] for k in kinds]
        for _ in range(count):
            offset = int(self.incident_rng.integers(0, DAY))
            kind = rngs.choice(self.incident_rng, kinds, weights)
            candidates = [m for m in self.factory.machines if kind != "BAD_LOT" or m.kind == INJECTION]
            machine = rngs.choice(
                self.incident_rng,
                [m.code for m in candidates],
                [spec["machine_weight"][m.volume] for m in candidates],
            )
            self.counters["random"] += 1
            incident = {
                "id": f"RND-{self.counters['random']:05d}",
                "source": "RANDOM",
                "kind": kind,
                "machine": machine,
                "at": day_start + offset,
            }
            if kind == "LONG_BREAKDOWN":
                minutes = rngs.uniform(self.incident_rng, *spec["kinds"][kind]["minutes"])
                incident["duration_ms"] = round(minutes * MINUTE)
                machine_kind = next(m.kind for m in candidates if m.code == machine)
                incident["reason"] = rngs.choice(self.incident_rng, spec["kinds"][kind]["reasons"][machine_kind])
            else:
                incident["bags"] = int(spec["kinds"][kind]["bags"])
            # 엔진을 작업일 중간에 켜면 이미 지난 시각의 사건은 버린다
            if incident["at"] >= at:
                self._plan(incident)
        self.plan_next = day_start + DAY

    def _plan(self, incident: dict[str, Any]) -> None:
        self.planned.append(incident)
        self.planned.sort(key=lambda i: (i["at"], i["id"]))

    def _fire_incident(self) -> None:
        incident = self.planned.pop(0)
        self.machines[self.factory.machine_index(incident["machine"])].receive_incident(incident)

    # ───────────── 꺼내기와 되돌리기 ─────────────

    def snapshot(self) -> dict[str, Any]:
        """이어 갈 상태. JSON으로 바꿀 수 있는 값만 담는다. core가 쥐고 있다가 시뮬레이터가 켜질 때 돌려준다."""
        telemetry_next = self.telemetry_next
        if not self.telemetry_enabled:
            # 계측값을 끄고 돌렸으면 지금 이후의 첫 칸부터 다시 센다
            telemetry_next = ceil_to(self.now + 1, self._telemetry_step)
        return {
            "version": SNAPSHOT_VERSION,
            "fingerprint": self.factory.fingerprint,
            "seed": self.seed,
            "start_at": self.start_at,
            "now": self.now,
            "telemetry_next": telemetry_next,
            "inspection_next": self.inspection_next,
            "plan_next": self.plan_next,
            "planned": copy.deepcopy(self.planned),
            "counters": dict(self.counters),
            "mounted": dict(self.mounted),
            "incident_rng": rngs.dump(self.incident_rng),
            "machines": [runner.dump() for runner in self.machines],
        }

    @classmethod
    def restore(
        cls,
        factory: Factory,
        snapshot: dict[str, Any],
        *,
        telemetry: bool = True,
        lot_for: LotFor = default_lot_for,
        bad_lot_for: BadLotFor = default_bad_lot_for,
    ) -> Engine:
        if snapshot["version"] != SNAPSHOT_VERSION:
            raise ValueError(f"이어 갈 상태의 판이 다르다: {snapshot['version']}")
        if snapshot["fingerprint"] != factory.fingerprint:
            raise ValueError("이어 갈 상태를 만든 기준정보와 지금의 기준정보가 다르다")
        return cls(
            factory,
            snapshot["seed"],
            snapshot["start_at"],
            telemetry=telemetry,
            lot_for=lot_for,
            bad_lot_for=bad_lot_for,
            _snapshot=snapshot,
        )

    def _load(self, snap: dict[str, Any]) -> None:
        self.seed = snap["seed"]
        self.start_at = snap["start_at"]
        self.now = snap["now"]
        self.telemetry_next = snap["telemetry_next"]
        self.inspection_next = snap["inspection_next"]
        self.plan_next = snap["plan_next"]
        self.planned = copy.deepcopy(snap["planned"])
        self.counters = dict(snap["counters"])
        self.mounted = dict(snap["mounted"])
        self.incident_rng = rngs.load(snap["incident_rng"])
        if self.telemetry_next <= self.now:
            self.telemetry_next = ceil_to(self.now + 1, self._telemetry_step)
        self.machines = []
        for spec, data in zip(self.factory.machines, snap["machines"], strict=True):
            state = MachineRunner.load_state(copy.deepcopy(data))
            if state.rng is None or state.telemetry_rng is None:
                raise ValueError(f"{spec.code}: 이어 갈 상태에 난수 상태가 없다")
            runner = MachineRunner(self, spec, state, rngs.load(state.rng), rngs.load(state.telemetry_rng))
            self.machines.append(runner)
