"""터미널 현황판이 받은 시계와 사건으로 설비 20대의 지금을 맞게 그리는지 본다. 브로커와 실제 시계 없이 돌린다."""

import json

from simulator.shell.board import Board
from tests.helpers import kst

REAL = kst("2026-12-05T10:00")


def _clock(paused: bool) -> bytes:
    return json.dumps(
        {"base_real": "2026-12-05T10:00:00.000", "base_game": "2027-02-14T06:00:00.000", "speed": 288, "paused": paused}
    ).encode()


def _event(**fields: object) -> bytes:
    return json.dumps(fields, ensure_ascii=False).encode()


def _row(screen: str, machine: str) -> str:
    return next(line for line in screen.splitlines() if line.startswith(machine + " "))


def test_시계를_받기_전에는_기다린다고_보인다(factory):
    board = Board(factory)

    screen = board.render(REAL)

    assert "시계를 기다리는 중" in screen
    assert screen.count("\n") >= 20


def test_흐르는_시계는_지금_게임_시각과_배속을_보인다(factory):
    board = Board(factory)
    board.receive("factory/clock", _clock(paused=False))

    # 실제 5분 = 게임 하루
    screen = board.render(REAL + 300_000)

    assert "2027-02-15 06:00:00" in screen
    assert "흐름" in screen
    assert "288" in screen


def test_멈춘_시계는_멈춘_시각에_머물고_멈춤이라고_보인다(factory):
    board = Board(factory)
    board.receive("factory/clock", _clock(paused=True))

    screen = board.render(REAL + 300_000)

    assert "2027-02-14 06:00:00" in screen
    assert "멈춤" in screen


def test_상태와_사이클로_설비의_줄을_채운다(factory):
    board = Board(factory)
    board.receive(
        "factory/eq01/status",
        _event(equipment="eq01", seq=1, at="2027-02-14T06:37:40.010", status="RUNNING", reason=None),
    )
    for seq in (1, 2, 3):
        board.receive(
            "factory/eq01/cycle",
            _event(
                equipment="eq01",
                seq=seq,
                at=f"2027-02-14T06:3{seq}:00.000",
                work_order="WO-20270214-000001",
                cycle_time_ms=55000,
                values=None,
            ),
        )
    board.receive(
        "factory/eq02/status",
        _event(equipment="eq02", seq=1, at="2027-02-14T06:40:00.000", status="DOWN", reason="히터 밴드 단선"),
    )

    screen = board.render(REAL)

    eq01 = _row(screen, "eq01")
    assert "RUNNING" in eq01
    assert "WO-20270214-000001" in eq01
    assert " 3 " in eq01
    eq02 = _row(screen, "eq02")
    assert "DOWN" in eq02
    assert "히터 밴드 단선" in eq02


def test_다시_돌면_멈춘_사유를_지운다(factory):
    board = Board(factory)
    down = _event(equipment="eq02", seq=1, at="2027-02-14T06:40:00.000", status="DOWN", reason="취출 걸림")
    running = _event(equipment="eq02", seq=2, at="2027-02-14T07:40:00.000", status="RUNNING", reason=None)
    board.receive("factory/eq02/status", down)
    board.receive("factory/eq02/status", running)

    assert "취출 걸림" not in _row(board.render(REAL), "eq02")


def test_종류별로_받은_사건의_수를_센다(factory):
    board = Board(factory)
    board.receive("factory/eq01/inspection", _event(equipment="eq01", seq=1, at="2027-02-14T07:00:00.000"))
    board.receive("factory/eq01/charge", _event(equipment="eq01", seq=1, at="2027-02-14T06:37:40.010"))
    board.receive("factory/eq01/charge", _event(equipment="eq01", seq=2, at="2027-02-14T06:37:40.010"))

    screen = board.render(REAL)

    assert "검사 1" in screen
    assert "투입 2" in screen


def test_읽을_수_없는_메시지는_세기만_하고_버린다(factory):
    board = Board(factory)
    board.receive("factory/eq01/status", b"not json")
    board.receive("factory/eq99/status", _event(equipment="eq99", seq=1, at="2027-02-14T06:00:00.000", status="IDLE"))

    assert "버림 2" in board.render(REAL)


def test_늦게_온_옛_사건은_마지막_시각을_되돌리지_않는다(factory):
    board = Board(factory)
    later = _event(equipment="eq01", seq=2, at="2027-02-14T10:00:05.000", status="DOWN", reason="취출 걸림")
    earlier = _event(
        equipment="eq01", seq=7, at="2027-02-14T10:00:02.000", work_order="WO-1", cycle_time_ms=55000, values=None
    )
    board.receive("factory/eq01/status", later)
    board.receive("factory/eq01/cycle", earlier)

    assert "10:00:05" in _row(board.render(REAL), "eq01")
