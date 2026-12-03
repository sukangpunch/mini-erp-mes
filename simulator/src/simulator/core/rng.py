"""난수 주머니.

시드 하나에서 주머니를 여럿으로 나눈다. 설비마다 사건용과 계측값용을 따로 두고, 무작위 사건의 일정용을 하나 둔다.
한 설비가 숫자를 더 꺼내도 다른 설비의 주머니는 밀리지 않는다. 그래서 버튼으로 eq07에 사건을 넣어도 eq01은 그대로다.

주머니의 상태는 JSON으로 꺼내고 되돌릴 수 있다. 128비트 숫자는 Kotlin 쪽에서 깨지지 않게 16진 글자로 담는다.
"""

from typing import Any

import numpy as np


def spawn(seed: int, count: int) -> list[np.random.Generator]:
    children = np.random.SeedSequence(seed).spawn(count)
    return [np.random.Generator(np.random.PCG64(child)) for child in children]


def dump(generator: np.random.Generator) -> dict[str, Any]:
    state = generator.bit_generator.state
    return {
        "state": format(state["state"]["state"], "x"),
        "inc": format(state["state"]["inc"], "x"),
        "has_uint32": state["has_uint32"],
        "uinteger": state["uinteger"],
    }


def load(data: dict[str, Any]) -> np.random.Generator:
    generator = np.random.Generator(np.random.PCG64())
    generator.bit_generator.state = {
        "bit_generator": "PCG64",
        "state": {"state": int(data["state"], 16), "inc": int(data["inc"], 16)},
        "has_uint32": data["has_uint32"],
        "uinteger": data["uinteger"],
    }
    return generator


def uniform(generator: np.random.Generator, low: float, high: float) -> float:
    return float(generator.uniform(low, high))


def choice(generator: np.random.Generator, options: list[Any], weights: list[float] | None = None) -> Any:
    """가중치대로 하나를 고른다. numpy의 choice는 목록을 배열로 바꾸므로 순번만 뽑는다."""
    if weights is None:
        return options[int(generator.integers(len(options)))]
    total = sum(weights)
    point = float(generator.random()) * total
    running = 0.0
    last = None
    for option, weight in zip(options, weights, strict=True):
        if weight <= 0:
            continue
        last = option
        running += weight
        if point < running:
            return option
    # 소수의 덧셈 오차로 끝까지 온 경우. 가중치가 0인 것은 고르지 않는다
    return last
