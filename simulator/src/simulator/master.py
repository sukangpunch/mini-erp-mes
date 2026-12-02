"""기준정보(factory.yaml)와 설비의 흔들림(behavior.yaml)을 읽는다."""

import hashlib
from dataclasses import dataclass
from pathlib import Path
from typing import Any

import yaml

DATA_DIR = Path(__file__).resolve().parents[2] / "data"

INJECTION = "INJECTION"
ASSEMBLY = "ASSEMBLY"


@dataclass(frozen=True)
class Machine:
    code: str
    kind: str
    line: str
    volume: str
    tonnage: int | None = None


@dataclass(frozen=True)
class Material:
    material: str
    kg: float


@dataclass(frozen=True)
class Tool:
    """금형이나 조립 받침대. 작업지시는 이 코드로 무엇을 찍을지 알려 준다."""

    code: str
    kind: str
    item: str
    cavity: int
    cycle_ms: dict[str, int]
    # 주 설비. 보조 설비는 cycle_ms에만 있다
    primary: str
    resin: Material | None = None
    masterbatch: Material | None = None
    process: dict[str, float] | None = None


@dataclass(frozen=True)
class DefectType:
    code: str
    name: str
    weight: float
    trace: bool
    startup: bool


@dataclass(frozen=True)
class Factory:
    machines: tuple[Machine, ...]
    tools: dict[str, Tool]
    resins: dict[str, dict[str, float]]
    defect_types: tuple[DefectType, ...]
    behavior: dict[str, Any]
    fingerprint: str

    def machine_index(self, code: str) -> int:
        for index, machine in enumerate(self.machines):
            if machine.code == code:
                return index
        raise KeyError(f"모르는 설비: {code}")

    @property
    def startup_defect(self) -> str:
        return next(d.code for d in self.defect_types if d.startup)


def load_factory(data_dir: Path = DATA_DIR) -> Factory:
    factory_text = (data_dir / "factory.yaml").read_text(encoding="utf-8")
    behavior_text = (data_dir / "behavior.yaml").read_text(encoding="utf-8")
    raw = yaml.safe_load(factory_text)
    behavior = yaml.safe_load(behavior_text)
    backup_factor = float(behavior["backup_cycle_factor"])

    machines = tuple(
        Machine(code=m["code"], kind=m["kind"], line=m["line"], volume=m["volume"], tonnage=m.get("tonnage"))
        for m in raw["machines"]
    )

    def cycle_table(entry: dict[str, Any]) -> dict[str, int]:
        base = float(entry["cycle_s"]) * 1_000
        table = {code: round(base) for code in entry["primary"]}
        table.update({code: round(base * backup_factor) for code in entry["backup"]})
        return table

    tools: dict[str, Tool] = {}
    for m in raw["molds"]:
        tools[m["code"]] = Tool(
            code=m["code"],
            kind=INJECTION,
            item=m["item"],
            cavity=int(m["cavity"]),
            cycle_ms=cycle_table(m),
            primary=m["primary"][0],
            resin=Material(**m["resin"]),
            masterbatch=Material(**m["masterbatch"]),
            process={k: float(v) for k, v in m["process"].items()},
        )
    for j in raw["jigs"]:
        tools[j["code"]] = Tool(
            code=j["code"], kind=ASSEMBLY, item=j["item"], cavity=1, cycle_ms=cycle_table(j), primary=j["primary"][0]
        )

    defect_types = tuple(
        DefectType(
            code=d["code"],
            name=d["name"],
            weight=float(d["weight"]),
            trace=bool(d["trace"]),
            startup=bool(d.get("startup", False)),
        )
        for d in raw["defect_types"]
    )

    # 이어 갈 상태가 다른 기준정보로 되살아나지 않게 두 파일의 지문을 함께 저장한다
    fingerprint = hashlib.sha256((factory_text + behavior_text).encode("utf-8")).hexdigest()[:16]
    return Factory(
        machines=machines,
        tools=tools,
        resins=raw["resins"],
        defect_types=defect_types,
        behavior=behavior,
        fingerprint=fingerprint,
    )
