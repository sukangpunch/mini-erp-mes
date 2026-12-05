"""게임 시각.

시각은 1970-01-01 00:00 UTC부터의 밀리초 정수로 다룬다. 소수로 더해 가면 7개월 동안 오차가 쌓이기 때문이다.
사람이 읽는 시각은 늘 한국 시간(+09:00)이다.

작업일은 06시부터 다음 날 06시까지다. 새벽 3시는 전날 작업일에 속한다.
"""

from datetime import UTC, datetime, timedelta, timezone

SECOND = 1_000
MINUTE = 60 * SECOND
HOUR = 60 * MINUTE
DAY = 24 * HOUR

KST = timezone(timedelta(hours=9), "KST")
_KST_OFFSET = 9 * HOUR
_WORKDAY_START = 6 * HOUR
_EPOCH = datetime(1970, 1, 1, tzinfo=UTC)


def parse_kst(text: str) -> int:
    """ISO 시각을 밀리초로 바꾼다. 시간대가 없으면 한국 시간으로 본다."""
    value = datetime.fromisoformat(text)
    if value.tzinfo is None:
        value = value.replace(tzinfo=KST)
    delta = value - _EPOCH
    return delta.days * DAY + delta.seconds * SECOND + delta.microseconds // 1_000


def format_kst(at: int) -> str:
    """밀리초를 한국 시간의 ISO 글자로 바꾼다. 예: 2026-12-02T06:00:00.000+09:00"""
    return (_EPOCH + timedelta(milliseconds=at)).astimezone(KST).isoformat(timespec="milliseconds")


def format_game(at: int) -> str:
    """MQTT 계약의 시각 글자. 한국 시간이지만 +09:00을 붙이지 않는다. 예: 2026-12-02T06:00:00.000"""
    return (_EPOCH + timedelta(milliseconds=at)).astimezone(KST).replace(tzinfo=None).isoformat(timespec="milliseconds")


def workday_start(at: int) -> int:
    """그 시각이 속한 작업일의 시작(06:00)."""
    local = at + _KST_OFFSET
    return ((local - _WORKDAY_START) // DAY) * DAY + _WORKDAY_START - _KST_OFFSET


def workday_end(at: int) -> int:
    """그 시각이 속한 작업일의 끝(다음 날 06:00)."""
    return workday_start(at) + DAY


def next_time_of_day(at: int, time_of_day: int) -> int:
    """at 뒤에 처음 오는 그 시각(한국 시간). time_of_day는 자정부터의 밀리초다. at과 같으면 다음 날이다."""
    local = at + _KST_OFFSET
    candidate = (local // DAY) * DAY + time_of_day
    if candidate <= local:
        candidate += DAY
    return candidate - _KST_OFFSET


def parse_time_of_day(text: str) -> int:
    """하루 안의 시각(예: 05:00)을 자정부터의 밀리초로 바꾼다."""
    hours, minutes = text.split(":")
    return int(hours) * HOUR + int(minutes) * MINUTE


def ceil_to(at: int, step: int) -> int:
    """at 이상인 step의 배수 가운데 가장 작은 것. 한국 시간은 UTC와 정시가 같아 정시 맞춤에도 쓴다."""
    return -(-at // step) * step
