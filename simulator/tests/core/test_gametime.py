from simulator.core.gametime import DAY, HOUR, format_game, format_kst, workday_end, workday_start
from tests.helpers import kst


def test_새벽_3시는_전날_작업일에_속한다():
    assert workday_start(kst("2026-12-03T03:00")) == kst("2026-12-02T06:00")
    assert workday_end(kst("2026-12-03T03:00")) == kst("2026-12-03T06:00")


def test_06시_정각은_새_작업일의_시작이다():
    assert workday_start(kst("2026-12-03T06:00")) == kst("2026-12-03T06:00")
    assert workday_start(kst("2026-12-03T05:59:59.999")) == kst("2026-12-02T06:00")


def test_작업일은_24시간이다():
    at = kst("2026-12-02T13:17:05.250")
    assert workday_end(at) - workday_start(at) == DAY


def test_한국_시간_글자로_왕복한다():
    at = kst("2026-12-02T06:00:00.123")
    assert format_kst(at) == "2026-12-02T06:00:00.123+09:00"
    assert kst(format_kst(at + 5 * HOUR)) == at + 5 * HOUR


def test_게임_시각_글자는_시간대를_붙이지_않는다():
    at = kst("2026-07-03T14:05:12.418")
    assert format_game(at) == "2026-07-03T14:05:12.418"
    assert format_game(kst("2026-07-03T14:20")) == "2026-07-03T14:20:00.000"
    assert kst(format_game(at)) == at
