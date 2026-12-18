"""명령줄. run은 MQTT 없이 엔진을 돌려 JSONL로 남기고, follow는 core의 시계를 따라 찍어 MQTT로 보낸다.

    uv run simulator run --seed 42 --start 2026-05-01T06:00 --days 1 --out out/

작업지시를 주지 않으면 엔진을 시험하려고 만든 단순한 작업지시(orders.demo_orders)를 쓴다.
"""

import argparse
import json
import logging
import os
import signal
import time
from collections import Counter
from pathlib import Path

from simulator.core.engine import Engine
from simulator.core.follow import Follower
from simulator.core.gametime import DAY, HOUR, parse_kst
from simulator.core.master import load_factory
from simulator.core.orders import WorkOrder, demo_orders
from simulator.shell import board
from simulator.shell.broker import Broker, topics
from simulator.shell.follow_loop import FollowLoop, real_now_ms
from simulator.shell.sinks import JsonlSink, MqttSink


def _run(args: argparse.Namespace) -> None:
    factory = load_factory()
    start = parse_kst(args.start)
    if args.orders:
        raw = json.loads(Path(args.orders).read_text(encoding="utf-8"))
        orders = [
            WorkOrder(
                no=o["no"], machine=o["machine"], tool=o["tool"], qty=int(o["qty"]), start_at=parse_kst(o["start_at"])
            )
            for o in raw
        ]
    else:
        orders = demo_orders(factory, start, args.days)

    out = Path(args.out)
    out.mkdir(parents=True, exist_ok=True)
    engine = Engine(factory, args.seed, start, telemetry=not args.no_telemetry)
    engine.add_work_orders(orders)
    sink = JsonlSink(out / "messages.jsonl", out / "answers.jsonl")
    kinds: Counter[str] = Counter()
    answers = 0
    began = time.perf_counter()
    end = start + args.days * DAY
    at = start
    # 한 시간씩 돌린다. 차례를 어떻게 자르든 결과는 같다
    while at < end:
        at = min(at + HOUR, end)
        turn = engine.advance_to(at)
        sink.write(turn.messages, turn.answers)
        kinds.update(m.kind for m in turn.messages)
        answers += len(turn.answers)
    sink.close()
    (out / "snapshot.json").write_text(json.dumps(engine.snapshot(), ensure_ascii=False), encoding="utf-8")
    elapsed = time.perf_counter() - began
    print(f"게임 {args.days}일을 {elapsed:.2f}초에 만들었다. 메시지 {sum(kinds.values()):,}개, 정답지 {answers}줄")
    for kind, count in sorted(kinds.items()):
        print(f"  {kind}: {count:,}")


def _broker(client_id: str, subscriptions: list[str]) -> Broker:
    username = os.environ.get("RABBITMQ_USER")
    password = os.environ.get("RABBITMQ_PASSWORD")
    if not username or not password:
        raise SystemExit(
            "RABBITMQ_USER, RABBITMQ_PASSWORD 환경 변수가 없다. "
            "로컬은 infra/docker-compose.local.yml 의 계정과 같게 넣는다"
        )
    return Broker(
        host=os.environ.get("RABBITMQ_HOST", "localhost"),
        port=int(os.environ.get("RABBITMQ_MQTT_PORT", "1883")),
        username=username,
        password=password,
        client_id=client_id,
        subscriptions=subscriptions,
    )


def _follow(args: argparse.Namespace) -> None:
    logging.basicConfig(level=logging.INFO, format="%(asctime)s %(levelname)s %(name)s: %(message)s")
    factory = load_factory()
    broker = _broker(args.client_id, topics([m.code for m in factory.machines]))

    # 다시 뜨거나 처음 상태로 되돌리면 처음부터 다시 찍으므로 앞의 정답지를 덮지 않게 그때마다 폴더를 따로 둔다
    def answers_path() -> Path:
        # 같은 초에 두 번 되돌려도 앞의 정답지를 덮지 않게 밀리초까지 붙인다
        now = time.time()
        stamp = time.strftime("run-%Y%m%d-%H%M%S", time.localtime(now))
        return Path(args.out) / f"{stamp}-{int(now * 1000) % 1000:03d}" / "answers.jsonl"

    # 받기와 보내기는 같은 연결(클라이언트 하나)로 한다
    sink = MqttSink(broker, answers_path())
    loop = FollowLoop(
        Follower(factory, args.seed, telemetry=args.telemetry),
        broker.drain,
        sink,
        on_reset=lambda: sink.reopen(answers_path()),
    )
    # 컨테이너를 멈출 때(SIGTERM)도 Ctrl+C처럼 바퀴를 끝내고 닫는다
    signal.signal(signal.SIGTERM, lambda *_: loop.stopped.set())
    broker.start()
    try:
        loop.run()
    except KeyboardInterrupt:
        pass
    finally:
        broker.stop()
        sink.close()


def _watch(args: argparse.Namespace) -> None:
    # 화면을 다시 그리므로 연결 기록은 경고만 남긴다
    logging.basicConfig(level=logging.WARNING, format="%(levelname)s %(name)s: %(message)s")
    view = board.Board(load_factory())
    broker = _broker(args.client_id, board.topics())
    broker.start()
    try:
        while True:
            for item in broker.drain():
                view.receive(item.topic, item.payload)
            print(board.CLEAR + view.render(real_now_ms()), flush=True)
            time.sleep(1)
    except KeyboardInterrupt:
        pass
    finally:
        broker.stop()


def main() -> None:
    parser = argparse.ArgumentParser(prog="simulator", description="가상 공장의 시뮬레이터")
    commands = parser.add_subparsers(dest="command", required=True)
    run = commands.add_parser("run", help="엔진을 돌려 JSONL로 남긴다")
    run.add_argument("--seed", type=int, default=42)
    run.add_argument("--start", default="2026-05-01T06:00", help="게임 시각의 시작(한국 시간)")
    run.add_argument("--days", type=int, default=1)
    run.add_argument("--orders", help="작업지시 JSON 파일. 없으면 시험용 작업지시를 쓴다")
    run.add_argument("--out", default="out")
    run.add_argument("--no-telemetry", action="store_true", help="계측값을 만들지 않는다. 사건은 그대로다")
    run.set_defaults(func=_run)
    follow = commands.add_parser("follow", help="core가 건 시계와 작업지시 목록을 받아 따라 찍고 MQTT로 보낸다")
    # 시드는 서버 설정으로만 바꾼다. 같은 시드면 처음으로 되돌린 뒤 같은 수주에 똑같이 돈다
    # (RST-05, 2026-12-09에 사용자가 정함)
    follow.add_argument("--seed", type=int, default=int(os.environ.get("SIMULATOR_SEED", "42")))
    follow.add_argument("--out", default="out")
    follow.add_argument("--client-id", default="simulator")
    # 배속 60에서 계측값은 1초에 약 120개다. core가 아직 받지 않으므로 기본으로 끈다. 사건은 그대로다
    follow.add_argument("--telemetry", action="store_true", help="계측값도 만들어 QoS 0으로 보낸다")
    follow.set_defaults(func=_follow)
    watch = commands.add_parser("watch", help="설비 20대의 지금을 터미널에 보여 준다 (개발 도구)")
    # 시뮬레이터(simulator)와 같은 이름으로 붙으면 브로커가 앞의 연결을 끊는다
    watch.add_argument("--client-id", default="watch")
    watch.set_defaults(func=_watch)
    args = parser.parse_args()
    args.func(args)


if __name__ == "__main__":
    main()
