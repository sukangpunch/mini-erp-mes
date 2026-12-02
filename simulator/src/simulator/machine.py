"""설비 한 대의 상태 머신.

    IDLE ──(작업지시의 시작 시각)──▶ SETUP ──(셋업 끝)──▶ RUNNING ⟲ 사이클
      ▲     (같은 금형이면 셋업을 건너뜀)                    │
      └──── 지시 수량을 다 찍음 / 작업일 끝(06:00) ◀────────┤
                                                         ▼
                                     DOWN ──(고침)──▶ RUNNING (같은 작업지시를 이어 찍음)

설비는 자기 몸의 일만 안다. 작업을 다른 설비로 옮기는 것 같은 판단은 하지 않는다(판단은 core와 에이전트의 일).
고장은 사이클과 사이클 사이에서 시작한다. 사이클 하나(30~60초) 안의 오차는 받아들인다.

상태는 모두 JSON으로 바꿀 수 있는 값으로 들고 다닌다. 그래야 끊었다 이어 갈 때 그대로 꺼내고 되돌릴 수 있다.
"""

import math
from dataclasses import asdict, dataclass, field
from typing import TYPE_CHECKING, Any

import numpy as np

from simulator import rng as rngs
from simulator.gametime import HOUR, MINUTE, workday_end
from simulator.master import ASSEMBLY, INJECTION, Machine, Tool
from simulator.messages import Answer, Charge, Cycle, Inspection, Status, Telemetry

if TYPE_CHECKING:
    from simulator.engine import Engine

INIT = "INIT"
IDLE = "IDLE"
SETUP = "SETUP"
RUNNING = "RUNNING"
DOWN = "DOWN"

_AMBIENT = 25.0
_PROCESS_KEYS = ("injection_pressure", "injection_speed", "filling_time_sec", "cushion")
_TEMP_KEYS = ("barrel_temp", "mold_temp", "hopper_temp")


@dataclass
class MachineState:
    code: str
    status: str = INIT
    # 다음에 이 설비에 일이 일어나는 게임 시각. 없으면 받을 작업지시를 기다린다
    next_at: int | None = None
    queue: list[dict[str, Any]] = field(default_factory=list)
    work_order: dict[str, Any] | None = None
    work_order_end_at: int | None = None
    # 지금 설비에 올라가 있는 금형(받침대)
    tool: str | None = None
    made_cycles: int = 0
    cycle_started_at: int | None = None
    cycle_ms: int | None = None
    # 가동 시간으로 몇 밀리초 더 돌면 저절로 멈추는지
    run_to_stop_ms: int = 0
    startup_left: int = 0
    defect_rate: float = 0.0
    setpoints: dict[str, float] | None = None
    ar_dev: dict[str, float] = field(default_factory=dict)
    pending_defects: dict[str, int] = field(default_factory=dict)
    seq: dict[str, int] = field(default_factory=lambda: {"cycle": 0, "status": 0, "inspection": 0, "charge": 0})
    hopper: dict[str, Any] = field(default_factory=dict)
    # 일어나기를 기다리는 긴 고장과 불량 LOT. 설비가 돌 때 앞에서부터 일어난다
    forced_stops: list[dict[str, Any]] = field(default_factory=list)
    bad_lots: list[dict[str, Any]] = field(default_factory=list)
    active_bad_lot: dict[str, Any] | None = None
    down: dict[str, Any] | None = None
    rng: dict[str, Any] | None = None
    telemetry_rng: dict[str, Any] | None = None


class MachineRunner:
    def __init__(
        self,
        engine: Engine,
        spec: Machine,
        state: MachineState,
        rng: np.random.Generator,
        telemetry_rng: np.random.Generator,
    ) -> None:
        self.engine = engine
        self.spec = spec
        self.s = state
        self.rng = rng
        self.trng = telemetry_rng
        self.behavior = engine.factory.behavior

    # ───────────── 꺼내기와 되돌리기 ─────────────

    def dump(self) -> dict[str, Any]:
        self.s.rng = rngs.dump(self.rng)
        self.s.telemetry_rng = rngs.dump(self.trng)
        return asdict(self.s)

    @staticmethod
    def load_state(data: dict[str, Any]) -> MachineState:
        return MachineState(**data)

    # ───────────── 밖에서 들어오는 것 ─────────────

    def add_work_order(self, order: dict[str, Any], now: int) -> None:
        # 같은 작업지시를 다시 받으면(MQTT의 retained를 다시 받는 경우) 한 번만 찍는다
        current = self.s.work_order["no"] if self.s.work_order else None
        if order["no"] == current or any(o["no"] == order["no"] for o in self.s.queue):
            return
        self.s.queue.append(order)
        self.s.queue.sort(key=lambda o: (o["start_at"], o["no"]))
        if self.s.status == IDLE:
            first = self.s.queue[0]["start_at"]
            wake = max(now, first)
            if self.s.next_at is None or wake < self.s.next_at:
                self.s.next_at = wake

    def schedule_first_stop(self) -> None:
        self.s.run_to_stop_ms = self._draw_run_to_stop()

    # ───────────── 상태 머신 ─────────────

    def handle(self, now: int) -> None:
        status = self.s.status
        if status == INIT:
            self._set_status(now, IDLE)
            self._next_or_idle(now)
        elif status == IDLE:
            self._next_or_idle(now)
        elif status == SETUP:
            self.s.tool = self.s.work_order["tool"]
            self.engine.mount(self.s.tool, self.s.code)
            self.s.startup_left = int(self.behavior["startup_scrap"]["cycles"])
            self._start_running(now)
        elif status == RUNNING:
            self._cycle_end(now)
        elif status == DOWN:
            self._repaired(now)
        else:
            raise RuntimeError(f"{self.s.code}: 모르는 상태 {status}")

    def _next_or_idle(self, now: int) -> None:
        # 작업일이 이미 끝난 작업지시는 찍지 않고 건너뛴다. core는 사이클이 없는 것으로 알게 된다
        while self.s.queue and workday_end(self.s.queue[0]["start_at"]) <= now:
            self.s.queue.pop(0)
        if self.s.queue and self.s.queue[0]["start_at"] <= now:
            self._begin(self.s.queue.pop(0), now)
            return
        self._set_status(now, IDLE)
        self.s.next_at = self.s.queue[0]["start_at"] if self.s.queue else None

    def _begin(self, order: dict[str, Any], now: int) -> None:
        tool = self._tool(order["tool"])
        self.s.work_order = order
        self.s.work_order_end_at = workday_end(order["start_at"])
        self.s.made_cycles = 0
        self.s.pending_defects = {}
        self.s.defect_rate = self._draw_defect_rate()
        self.s.setpoints = self._draw_setpoints(tool)
        self.s.ar_dev = {key: 0.0 for key in self.behavior["process"]["ar1"]}
        # 금형이 다른 설비로 옮겨 갔다 돌아오면 다시 올려야 한다
        mounted_here = self.s.tool == tool.code and self.engine.mounted.get(tool.code) == self.s.code
        if not mounted_here:
            low, high = self.behavior["setup_minutes"][self.spec.kind]
            self._set_status(now, SETUP)
            self.s.next_at = now + round(rngs.uniform(self.rng, low, high) * MINUTE)
        else:
            self._start_running(now)

    def _start_running(self, now: int) -> None:
        if now >= self.s.work_order_end_at:
            self._finish_work_order(now)
            return
        self._set_status(now, RUNNING)
        self._start_cycle(now)

    def _start_cycle(self, now: int) -> None:
        tool = self._tool(self.s.work_order["tool"])
        cycle_ms = self._draw_cycle_ms(tool)
        # 작업일을 넘기는 사이클은 시작하지 않는다. 작업지시는 그 작업일에서 끝난다(RES-05).
        # 06:00:00.000은 다음 작업일의 첫 순간이므로 거기서 끝나는 사이클도 시작하지 않는다
        if now + cycle_ms >= self.s.work_order_end_at:
            self._finish_work_order(now)
            return
        if tool.kind == INJECTION:
            self._feed_material(now, tool)
        self.s.cycle_started_at = now
        self.s.cycle_ms = cycle_ms
        self.s.next_at = now + cycle_ms

    def _cycle_end(self, now: int) -> None:
        tool = self._tool(self.s.work_order["tool"])
        self.s.made_cycles += 1
        traced = self._draw_defects(tool)
        values = self._cycle_values(tool, traced) if tool.kind == INJECTION else None
        self.engine.emit(
            Cycle(
                machine=self.s.code,
                seq=self._next_seq("cycle"),
                at=now,
                work_order=self.s.work_order["no"],
                cycle_time_ms=self.s.cycle_ms,
                values=values,
            )
        )
        self.s.run_to_stop_ms -= self.s.cycle_ms
        self.s.cycle_started_at = None
        if self.s.made_cycles * tool.cavity >= self.s.work_order["qty"]:
            self._finish_work_order(now)
        elif self.s.forced_stops:
            self._go_down(now, self.s.forced_stops.pop(0))
        elif self.s.run_to_stop_ms <= 0:
            self._go_down(now, None)
        else:
            self._start_cycle(now)

    def _go_down(self, now: int, forced: dict[str, Any] | None) -> None:
        if forced is None:
            classes = self.behavior["stops"]
            chosen = rngs.choice(self.rng, classes, [c["rate_per_running_hour"] for c in classes])
            low, high = chosen["minutes"]
            duration = round(rngs.uniform(self.rng, low, high) * MINUTE)
            reason = rngs.choice(self.rng, chosen["reasons"][self.spec.kind])
            answer_id = f"{self.s.code}-STOP-{self.s.seq['status'] + 1:06d}"
            kind, source, detail = "ROUTINE_STOP", "ROUTINE", {"class": chosen["class"], "reason": reason}
        else:
            spec = self.behavior["incidents"]["kinds"]["LONG_BREAKDOWN"]
            # 버튼 사건은 일어나는 때에 그 설비의 주머니에서 크기를 뽑는다. 누른 시각과 관계없이 같은 결과가 나온다
            if "duration_ms" not in forced:
                low, high = spec["minutes"]
                forced["duration_ms"] = round(rngs.uniform(self.rng, low, high) * MINUTE)
            if "reason" not in forced:
                forced["reason"] = rngs.choice(self.rng, spec["reasons"][self.spec.kind])
            duration, reason = forced["duration_ms"], forced["reason"]
            answer_id, kind, source = forced["id"], "LONG_BREAKDOWN", forced["source"]
            detail = {"reason": reason, "requested_at": forced["at"]}
        self._set_status(now, DOWN, reason)
        self.s.down = {"duration_ms": duration}
        self.s.next_at = now + duration
        self.engine.answer(
            Answer(
                id=answer_id,
                kind=kind,
                source=source,
                machine=self.s.code,
                started_at=now,
                ended_at=now + duration,
                work_order=self.s.work_order["no"],
                detail=detail,
            )
        )

    def _repaired(self, now: int) -> None:
        after = int(self.behavior["startup_scrap"]["after_stop_minutes"]) * MINUTE
        if self.s.down["duration_ms"] >= after and self.spec.kind == INJECTION:
            self.s.startup_left = int(self.behavior["startup_scrap"]["cycles"])
        self.s.down = None
        self.s.run_to_stop_ms = self._draw_run_to_stop()
        # 고친 뒤에는 같은 작업지시를 이어 찍는다. 작업일이 이미 끝났으면 만든 만큼으로 끝난다(RES-05, RES-09)
        self._start_running(now)

    def _finish_work_order(self, now: int) -> None:
        self.flush_inspection(now)
        self.s.work_order = None
        self.s.work_order_end_at = None
        self.s.cycle_started_at = None
        self.s.cycle_ms = None
        self._next_or_idle(now)

    def _set_status(self, now: int, status: str, reason: str | None = None) -> None:
        if status == self.s.status and reason is None:
            return
        self.s.status = status
        self.engine.emit(
            Status(machine=self.s.code, seq=self._next_seq("status"), at=now, status=status, reason=reason)
        )

    # ───────────── 검사와 계측값 ─────────────

    def flush_inspection(self, now: int) -> None:
        if not self.s.pending_defects or self.s.work_order is None:
            return
        self.engine.emit(
            Inspection(
                machine=self.s.code,
                seq=self._next_seq("inspection"),
                at=now,
                work_order=self.s.work_order["no"],
                counts=dict(sorted(self.s.pending_defects.items())),
            )
        )
        self.s.pending_defects = {}

    def telemetry(self, now: int) -> Telemetry:
        progress = None
        if self.s.status == RUNNING and self.s.cycle_started_at is not None:
            progress = round((now - self.s.cycle_started_at) / self.s.cycle_ms, 3)
        values = None
        if self.spec.kind == INJECTION:
            values = {}
            for key in _TEMP_KEYS:
                base = self.s.setpoints[key] if self.s.setpoints else _AMBIENT
                values[key] = round(base + float(self.trng.normal(0.0, 0.3)), 2)
            pressure = 0.0
            if progress is not None and self.s.setpoints:
                fill_share = self.s.setpoints["filling_time_sec"] * 1_000 / self.s.cycle_ms
                peak = self.s.setpoints["injection_pressure"]
                if progress < fill_share:
                    pressure = peak * (0.5 + 0.5 * progress / fill_share)
                elif progress < fill_share * 2:
                    pressure = peak * 0.35
                pressure += float(self.trng.normal(0.0, 0.5))
            values["injection_pressure"] = round(max(pressure, 0.0), 2)
        return Telemetry(machine=self.s.code, at=now, status=self.s.status, progress=progress, values=values)

    # ───────────── 사건이 설비에 닿을 때 ─────────────

    def receive_incident(self, incident: dict[str, Any]) -> None:
        if incident["kind"] == "LONG_BREAKDOWN":
            self.s.forced_stops.append(incident)
        elif incident["kind"] == "BAD_LOT":
            self.s.bad_lots.append(incident)
        else:
            raise ValueError(f"모르는 사건: {incident['kind']}")

    # ───────────── 자재 ─────────────

    def _feed_material(self, now: int, tool: Tool) -> None:
        bags = self.behavior["bag_kg"]
        self._feed_one(now, "resin", tool.resin.material, tool.resin.kg * tool.cavity, float(bags["resin"]))
        self._feed_one(
            now, "masterbatch", tool.masterbatch.material, tool.masterbatch.kg * tool.cavity, float(bags["masterbatch"])
        )

    def _feed_one(self, now: int, slot: str, material: str, need: float, bag: float) -> None:
        hopper = self.s.hopper.setdefault(slot, {"material": None, "kg": 0.0, "lot": None})
        if hopper["material"] != material:
            # 다른 수지로 바꾸면 통을 비운다. 버린 양은 장부에 없다(factory-flow.md의 한계)
            if slot == "resin":
                self._end_bad_lot(now)
            hopper.update(material=material, kg=0.0, lot=None)
        while hopper["kg"] < need:
            lot = self._next_lot(now, slot, material)
            hopper["kg"] += bag
            hopper["lot"] = lot
            self.engine.emit(
                Charge(machine=self.s.code, seq=self._next_seq("charge"), at=now, material=material, lot=lot, kg=bag)
            )
        hopper["kg"] = round(hopper["kg"] - need, 6)

    def _next_lot(self, now: int, slot: str, material: str) -> str:
        if slot == "resin":
            active = self.s.active_bad_lot
            if active is None and self.s.bad_lots:
                active = self.s.bad_lots.pop(0)
                active.update(started_at=now, bags_left=int(active["bags"]), material=material, work_orders=[])
                # 이름은 성한 LOT와 같은 모양이다. 덜 말랐다는 것은 정답지에만 적는다
                active["lot"] = self.engine.bad_lot_for(material, active["id"])
                self.s.active_bad_lot = active
            if active is not None:
                if active["bags_left"] > 0:
                    active["bags_left"] -= 1
                    return active["lot"]
                # 덜 마른 포대를 다 쓰고 성한 포대를 붓는 순간 불량 LOT가 끝난다
                self._end_bad_lot(now)
        return self.engine.lot_for(material, now)

    def _end_bad_lot(self, now: int) -> None:
        active = self.s.active_bad_lot
        if active is None:
            return
        self.s.active_bad_lot = None
        self.engine.answer(
            Answer(
                id=active["id"],
                kind="BAD_LOT",
                source=active["source"],
                machine=self.s.code,
                started_at=active["started_at"],
                ended_at=now,
                work_order=active["work_orders"][0] if active["work_orders"] else None,
                detail={
                    "lot": active["lot"],
                    "material": active["material"],
                    "bags": active["bags"],
                    "work_orders": list(active["work_orders"]),
                },
            )
        )

    def _bad_lot_in_hopper(self) -> bool:
        active = self.s.active_bad_lot
        hopper = self.s.hopper.get("resin")
        return active is not None and hopper is not None and hopper["lot"] == active["lot"]

    # ───────────── 뽑기 ─────────────

    def _draw_run_to_stop(self) -> int:
        total = sum(c["rate_per_running_hour"] for c in self.behavior["stops"])
        return max(1, round(float(self.rng.exponential(HOUR / total))))

    def _draw_defect_rate(self) -> float:
        spec = self.behavior["defect_rate"][self.spec.kind]
        if spec["median"] <= 0:
            return 0.0
        value = float(self.rng.lognormal(math.log(spec["median"]), spec["sigma"]))
        return min(value, float(spec["max"]))

    def _draw_setpoints(self, tool: Tool) -> dict[str, float] | None:
        if tool.kind != INJECTION:
            return None
        cv = float(self.behavior["process"]["run_offset_cv"])
        base = dict(self.engine.factory.resins[tool.resin.material])
        base.update(tool.process)
        return {key: round(value * (1.0 + cv * float(self.rng.normal())), 3) for key, value in base.items()}

    def _draw_cycle_ms(self, tool: Tool) -> int:
        spec = self.behavior["cycle_time"]
        base = tool.cycle_ms[self.s.code]
        value = base * (1.0 + float(spec["noise_cv"]) * float(self.rng.normal()))
        point = float(self.rng.random())
        running = 0.0
        for tail in spec["tail"]:
            running += float(tail["p"])
            if point < running:
                value += rngs.uniform(self.rng, *tail["add_s"]) * 1_000
                break
        return max(1, round(value))

    def _draw_defects(self, tool: Tool) -> bool:
        """이 사이클에서 나온 불량을 센다. 흔적이 남는 불량이 있었으면 True."""
        if tool.kind == ASSEMBLY and self.s.defect_rate <= 0:
            return False
        factory = self.engine.factory
        startup = self.s.startup_left > 0 and tool.kind == INJECTION
        bad_lot = self._bad_lot_in_hopper()
        if bad_lot and self.s.work_order["no"] not in self.s.active_bad_lot["work_orders"]:
            # 정답지에는 그 수지로 실제로 찍은 작업지시를 적는다
            self.s.active_bad_lot["work_orders"].append(self.s.work_order["no"])
        bad_rate = float(self.behavior["incidents"]["kinds"]["BAD_LOT"]["silver_streak_rate"])
        startup_p = float(self.behavior["startup_scrap"]["probability"])
        ordinary = [d for d in factory.defect_types if not d.startup]
        traced = False
        for _ in range(tool.cavity):
            code = None
            if startup and float(self.rng.random()) < startup_p:
                code = factory.startup_defect
            elif bad_lot and float(self.rng.random()) < bad_rate:
                code = "SILVER_STREAK"
            elif self.s.defect_rate > 0 and float(self.rng.random()) < self.s.defect_rate:
                code = rngs.choice(self.rng, [d.code for d in ordinary], [d.weight for d in ordinary])
            if code is None:
                continue
            self.s.pending_defects[code] = self.s.pending_defects.get(code, 0) + 1
            traced = traced or any(d.trace for d in factory.defect_types if d.code == code)
        if startup:
            self.s.startup_left -= 1
        return traced

    def _cycle_values(self, tool: Tool, traced: bool) -> dict[str, float]:
        process = self.behavior["process"]
        cv = process["noise_cv"]
        ar1 = process["ar1"]
        shift = process["defect_shift_sd"] if traced else {}
        values: dict[str, float] = {}
        for key in (*_TEMP_KEYS, *_PROCESS_KEYS):
            setpoint = self.s.setpoints[key]
            sd = setpoint * float(cv[key])
            if key in ar1:
                a = float(ar1[key])
                dev = a * self.s.ar_dev[key] + math.sqrt(1.0 - a * a) * sd * float(self.rng.normal())
                self.s.ar_dev[key] = dev
            else:
                dev = sd * float(self.rng.normal())
            values[key] = round(setpoint + dev + float(shift.get(key, 0.0)) * sd, 2)
        return values

    # ───────────── 그 밖 ─────────────

    def _tool(self, code: str) -> Tool:
        return self.engine.factory.tools[code]

    def _next_seq(self, kind: str) -> int:
        self.s.seq[kind] += 1
        return self.s.seq[kind]
