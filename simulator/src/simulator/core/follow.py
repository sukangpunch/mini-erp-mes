"""core가 건 게임 시계와 작업지시 목록을 따라 찍는다(FOL-01 ~ FOL-06).

시나리오는 docs/domain/scenarios/simulator-follow-clock.md 에 있다. 이 모듈은 실제 시계를 읽지 않는다. 바깥(shell)이
지금 실제 시각을 건네면 어디까지 찍을지 계산해 엔진을 진행한다. 그래서 브로커 없이 시험할 수 있고, 같은 입력이면
같은 결과가 나온다. 실제 시각도 게임 시각처럼 epoch 밀리초다.
"""

import json
from dataclasses import dataclass

from simulator.core.engine import Engine, Turn
from simulator.core.gametime import next_time_of_day, parse_kst, parse_time_of_day, workday_end
from simulator.core.master import Factory
from simulator.core.orders import WorkOrder


@dataclass(frozen=True)
class GameClock:
    """`factory/clock`의 한 줄. 게임 시각 = base_game + (지금 실제 시각 - base_real) x speed."""

    base_real: int
    base_game: int
    speed: int
    paused: bool

    def game_at(self, real_now: int) -> int:
        if self.paused:
            return self.base_game
        # 서버의 시계가 맞춰지며 잠깐 뒤로 가도 기준보다 이르지 않게 한다(core의 GameTimeCalculator와 같다)
        return self.base_game + max(0, real_now - self.base_real) * self.speed


# core가 밀리초로 끊어 적은 시각의 오차를 되돌리기로 보지 않을 만큼의 게임 시간(1초)
RESET_TOLERANCE = 1000


@dataclass(frozen=True)
class OrderList:
    """`factory/{설비}/order`의 한 장. 그 설비가 찍을 끝나지 않은 작업지시와 찍어도 되는 마지막 시각."""

    machine: str
    published_at: int
    valid_until: int
    orders: tuple[WorkOrder, ...]


def parse_clock(payload: bytes) -> GameClock:
    data = json.loads(payload)
    return GameClock(
        base_real=parse_kst(data["base_real"]),
        base_game=parse_kst(data["base_game"]),
        speed=int(data["speed"]),
        paused=bool(data["paused"]),
    )


def parse_order_list(payload: bytes) -> OrderList:
    """계약의 칸을 엔진의 이름으로 옮긴다.

    item과 end_at은 찍는 데 쓰지 않는다. 설비는 금형으로 찍고, 끝은 수량과 작업일이 정한다.
    """
    data = json.loads(payload)
    machine = data["equipment"]
    orders = tuple(
        WorkOrder(
            no=o["work_order"],
            machine=machine,
            tool=o["mold"],
            qty=int(o["qty"]),
            start_at=parse_kst(o["start_at"]),
        )
        for o in data["orders"]
    )
    return OrderList(machine, parse_kst(data["published_at"]), parse_kst(data["valid_until"]), orders)


class Follower:
    """받은 시계와 목록으로 엔진을 어디까지 진행할지 정하는 감독관."""

    def __init__(self, factory: Factory, seed: int, *, telemetry: bool = True) -> None:
        self.factory = factory
        self.seed = seed
        self.telemetry = telemetry
        self.clock: GameClock | None = None
        self.engine: Engine | None = None
        self._plan_at = parse_time_of_day(str(factory.behavior["core_plan_at"]))
        # 처음 상태로 되돌린 횟수. 바깥(shell)이 보고 정답지를 새 파일로 바꾼다(RST-08)
        self.resets = 0
        self._first_bound = 0
        self._valid_until: dict[str, int] = {}
        self._published_at: dict[str, int] = {}
        # 목록을 적용하려고 바퀴 밖에서 먼저 찍은 것. 다음 step이 함께 내보낸다
        self._earlier: list[Turn] = []
        # 시계보다 먼저 온 목록. 엔진은 시계를 받아야 만들 수 있다
        self._waiting: list[OrderList] = []

    def on_clock(self, clock: GameClock) -> list[str]:
        # core는 멈추고 켤 때 기준 게임 시각을 그 순간의 게임 시각으로 둔다.
        # 그보다 이른 것은 처음 상태로 되돌린 것뿐이다(RST-08)
        # 두 시각 모두 core의 실제 시계로 계산하므로 시뮬레이터의 시계가 어긋나도 잘못 보지 않는다
        if self.clock is not None and clock.base_game < self.clock.game_at(clock.base_real) - RESET_TOLERANCE:
            self._forget()
        self.clock = clock
        if self.engine is not None:
            return []
        # 처음 받은 시계의 기준 게임 시각이 공장이 문을 연 시각이다. 늦게 떠도 거기서부터 찍는다(FOL-01)
        self.engine = Engine(self.factory, self.seed, clock.base_game, telemetry=self.telemetry)
        # 첫 목록 전에는 첫 계획이 만들 작업지시가 시작할 수 있는 때(첫 계획 뒤의 06:00)까지만 찍는다(FOL-03)
        # core는 시작한 시각과 같은 경계의 계획도 돌리므로(JobBoundaryCalculator) 1밀리초 앞에서 찾는다
        self._first_bound = workday_end(next_time_of_day(clock.base_game - 1, self._plan_at))
        problems: list[str] = []
        for order_list in self._waiting:
            problems.extend(self.on_order_list(order_list))
        self._waiting = []
        return problems

    def _forget(self) -> None:
        """엔진과 받은 목록을 버린다. 다음 시계에서 같은 시드로 엔진을 처음부터 다시 만든다(RST-05)."""
        self.resets += 1
        self.engine = None
        self._first_bound = 0
        self._valid_until = {}
        self._published_at = {}
        self._earlier = []
        self._waiting = []

    def on_order_list(self, order_list: OrderList) -> list[str]:
        """목록을 받는다. 찍을 수 없어 뺀 작업지시의 까닭을 돌려준다(FOL-06)."""
        known = {m.code for m in self.factory.machines}
        if order_list.machine not in known:
            return [f"모르는 설비의 목록: {order_list.machine}"]
        if self.engine is None:
            self._waiting.append(order_list)
            return []
        # 앞서 받은 것보다 옛 계획의 목록이면 버린다. 마지막 시각이 줄어들거나 끝난 계획으로 돌아가지 않게 한다
        if order_list.published_at < self._published_at.get(order_list.machine, order_list.published_at):
            return [f"{order_list.machine}: 앞서 받은 것보다 옛 목록을 버렸다"]
        # 계약대로 published_at부터 적용한다. 엔진이 그보다 앞이면 앞 목록으로 거기까지 먼저 찍는다.
        # 그래야 바퀴가 늦어도 결과가 같다
        apply_at = min(order_list.published_at, self.bound())
        if self.engine.now < apply_at:
            self._earlier.append(self.engine.advance_to(apply_at))
        self._published_at[order_list.machine] = order_list.published_at
        self._valid_until[order_list.machine] = order_list.valid_until
        return self.engine.replace_work_orders(order_list.machine, order_list.orders)

    def missing_lists(self) -> list[str]:
        """목록을 받기 시작했는데 아직 하나도 받지 못한 설비. 그 설비 때문에 공장 전체가 첫 06:00에서 멈춘다(FOL-04)."""
        if not self._valid_until:
            return []
        return [m.code for m in self.factory.machines if m.code not in self._valid_until]

    def bound(self) -> int:
        """찍어도 되는 마지막 게임 시각. 엔진은 20대를 한 시각으로 진행하므로 가장 이른 것을 따른다(FOL-04)."""
        return min(self._valid_until.get(m.code, self._first_bound) for m in self.factory.machines)

    def step(self, real_now: int) -> Turn | None:
        """지금 실제 시각까지 찍는다. 시계를 아직 받지 못했으면 찍지 않는다(FOL-02)."""
        if self.clock is None or self.engine is None:
            return None
        target = min(self.clock.game_at(real_now), self.bound())
        turn = self.engine.advance_to(max(target, self.engine.now))
        # 목록을 적용하려고 먼저 찍은 것을 앞에 붙여 시각 순서대로 내보낸다
        earlier, self._earlier = self._earlier, []
        return Turn(
            [m for t in earlier for m in t.messages] + turn.messages,
            [a for t in earlier for a in t.answers] + turn.answers,
        )
