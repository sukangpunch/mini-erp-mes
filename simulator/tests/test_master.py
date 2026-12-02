"""factory.yaml이 원본(docs/domain/master-data.md)의 표와 어긋나지 않는지 확인한다."""

import re
from pathlib import Path

MASTER_DOC = Path(__file__).resolve().parents[2] / "docs" / "domain" / "master-data.md"


def _doc() -> str:
    return MASTER_DOC.read_text(encoding="utf-8")


def test_설비_20대가_문서와_같다(factory):
    codes = [m.code for m in factory.machines]
    assert codes == [f"eq{i:02d}" for i in range(1, 15)] + [f"as{i:02d}" for i in range(1, 7)]
    tonnage = {m.code: m.tonnage for m in factory.machines if m.tonnage}
    assert tonnage["eq01"] == 850
    assert tonnage["eq09"] == 450
    assert tonnage["eq14"] == 350


def test_금형_코드와_표준_사이클_타임이_문서와_같다(factory):
    rows = [line for line in _doc().splitlines() if line.startswith("| ") and "`M-" in line]
    assert rows, "문서에서 금형 표를 찾지 못했다"
    seen = set()
    for row in rows:
        codes = re.findall(r"`(M-[A-Z0-9-]+)`", row)
        seconds = int(re.search(r"\|\s*(\d+)초\s*\|\s*$", row).group(1))
        cavity = int(row.split("|")[3])
        for code in codes:
            tool = factory.tools[code]
            primary_ms = min(tool.cycle_ms.values())
            assert primary_ms == seconds * 1_000, code
            assert tool.cavity == cavity, code
            seen.add(code)
    molds = {code for code, tool in factory.tools.items() if tool.kind == "INJECTION"}
    assert molds == seen


def test_완제품마다_받침대가_하나씩_있다(factory):
    finished = set(re.findall(r"`(F-[A-Z0-9-]+)`", _doc()))
    jigs = {tool.item for tool in factory.tools.values() if tool.kind == "ASSEMBLY"}
    assert jigs == finished
    assert all(tool.code == f"J-{tool.item}" for tool in factory.tools.values() if tool.kind == "ASSEMBLY")


def test_보조_설비는_사이클_타임이_10퍼센트_길다(factory):
    tool = factory.tools["M-SM1-LH"]
    assert tool.cycle_ms == {"eq01": 55_000, "eq03": 60_500}


def test_금형은_형체력이_맞는_설비에만_올라간다(factory):
    need = {"SM": 650, "WA": 650, "RC": 650, "BM": 450, "PC": 350, "GM": 350}
    tonnage = {m.code: m.tonnage for m in factory.machines}
    for tool in factory.tools.values():
        if tool.kind != "INJECTION":
            continue
        for machine in tool.cycle_ms:
            assert tonnage[machine] >= need[tool.code[2:4]], (tool.code, machine)
