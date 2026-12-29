"""생성 사내 문서를 찍어 core/documents/ 에 쓴다(#215).

사용: uv run --no-project --with pyyaml python -I core/db/document-sources/generate_internal.py .

- 입력은 시뮬레이터의 기준정보(simulator/data/factory.yaml, behavior.yaml)와 docs/domain/master-data.md 다.
  같은 입력이면 같은 문서가 나온다. 무작위를 쓰지 않는다.
- 본문의 틀은 종류마다 한 번 쓰고, 문서마다 그 대상만의 값과 사정을 끼워 넣는다(2026-12-28에 사용자가 정함).
  틀의 항목과 값의 범위는 docs/data/data-reference-documents.md 의 조사를 따른다.
- 결과는 core 가 읽는 공통 모양이다. 맨 위의 앞머리(--- 로 감싼 key: value)와 `## ` 로 시작하는 절.
- 만든 문서 말고 다른 파일이 그 폴더에 남아 있으면 지운다(원본에 없는 문서는 DB 에서도 지워진다).
"""

import pathlib
import re
import sys

import yaml

ROOT = pathlib.Path(sys.argv[1] if len(sys.argv) > 1 else ".")
OUT = ROOT / "core" / "documents"
SOURCE_URL_BASE = "https://github.com/sukangpunch/mini-erp-mes/blob/main"
EFFECTIVE = "2026-12-01"
NOTICE = (
    "> 이 문서는 포트폴리오용 가상 공장의 생성 문서입니다. 회사, 설비, 값은 모두 지어낸 것이며 "
    "실제 회사의 문서가 아닙니다. 값은 수지 메이커의 공개 가공 범위 안에서 고른 참고값입니다."
)

factory = yaml.safe_load((ROOT / "simulator/data/factory.yaml").read_text())
behavior = yaml.safe_load((ROOT / "simulator/data/behavior.yaml").read_text())
master = (ROOT / "docs/domain/master-data.md").read_text()

MACHINES = {m["code"]: m for m in factory["machines"]}
RESINS = factory["resins"]
MOLDS = factory["molds"]
JIGS = factory["jigs"]
DEFECTS = {d["code"]: d for d in factory["defect_types"]}
BACKUP_FACTOR = behavior["backup_cycle_factor"]
STARTUP = behavior["startup_scrap"]
SETUP = behavior["setup_minutes"]
BAG = behavior["bag_kg"]


def stop_reasons(kind: str) -> list[tuple[str, str]]:
    """설비 종류의 정지 사유와 그 길이(짧은, 중간, 긴, 고장)."""
    out = []
    names = {
        "SHORT": "짧은 정지(1~5분)",
        "MID": "중간 정지(5~30분)",
        "LONG": "긴 정지(30분~4시간)",
    }
    for s in behavior["stops"]:
        out += [(r, names[s["class"]]) for r in s["reasons"][kind]]
    out += [
        (r, "고장(1~4시간)")
        for r in behavior["incidents"]["kinds"]["LONG_BREAKDOWN"]["reasons"][kind]
    ]
    return out


# ───────────── 기준정보 문서에서 읽는 것 ─────────────


def parse_products() -> dict[str, dict]:
    """품목 코드 → 제품 이름, 차종. master-data.md 의 완제품과 성형품 표."""
    products = {}
    for line in master.splitlines():
        m = re.match(
            r"\| ([^|]+?) \| (V1(?:, V2)?|V2) \| (`[^|]+`) \| (`[^|]+`) \|", line
        )
        if not m:
            continue
        name = re.sub(r"\s*\(.*\)", "", m.group(1)).strip()
        for code in re.findall(r"`([^`]+)`", m.group(3) + m.group(4)):
            series = re.search(r"(\d)(?:-|$)", code).group(1)
            products[code] = {"name": name, "car": f"V{series}"}
    return products


def parse_yields() -> dict[str, float]:
    """금형 코드 → 예상 수율. master-data.md 의 금형과 받침대 표."""
    yields = {}
    for line in master.splitlines():
        if not line.startswith("| ") or "`M-" not in line:
            continue
        cells = [c.strip() for c in line.strip("|").split("|")]
        for code in re.findall(r"`(M-[^`]+)`", cells[1]):
            yields[code] = float(cells[3])
    return yields


PRODUCTS = parse_products()
YIELDS = parse_yields()
CUSTOMER = {"V1": "A사", "V2": "B사"}
CLIPS = {
    "SM": ("R-CLIP-A", 6),
    "RC": ("R-CLIP-B", 4),
    "BM": ("R-CLIP-A", 5),
    "WA": ("R-CLIP-B", 4),
    "PC": ("R-CLIP-A", 3),
    "GM": ("R-CLIP-A", 2),
}
MB_NAME = {"R-MB-BK": "마스터배치 흑색", "R-MB-GY": "마스터배치 회색"}
RESIN_NAME = {"R-ASA": "ASA", "R-PP": "PP(탈크 충전 착색 컴파운드 기준)"}
# 수지별 건조 시간(시간). ASA 는 메이커 범위 2~4시간의 가운데, PP 컴파운드는 2시간(출처 없음)
DRY_HOURS = {"R-ASA": 3, "R-PP": 2}
# 제품마다 중점 관리 부위와 잘 나는 불량. 제품의 모양에서 Claude 가 정한 기본값이다
FOCUS = {
    "SM": (
        "길고 얇은 몰딩이라 끝단까지 수지가 가야 한다. 끝단의 미성형과 외관 A면의 은줄을 본다",
        ["SHORT_SHOT", "SILVER_STREAK"],
    ),
    "RC": (
        "두꺼운 고정 보스가 있어 뒷면이 꺼지기 쉽다. 보스 뒤의 싱크마크와 파팅라인의 버를 본다",
        ["SINK_MARK", "BURR"],
    ),
    "BM": (
        "2캐비티라 두 캐비티의 충전이 고른지 본다. 늦게 차는 쪽의 미성형을 본다",
        ["SHORT_SHOT", "BURR"],
    ),
    "WA": (
        "곡면이 크고 폭이 넓다. 흐름 끝의 웰드라인과 두꺼운 테두리의 싱크마크를 본다",
        ["WELD_LINE", "SINK_MARK"],
    ),
    "PC": (
        "얇고 작아 사이클이 짧다. 게이트 주변의 은줄과 파팅라인의 버를 본다",
        ["SILVER_STREAK", "BURR"],
    ),
    "GM": (
        "격자 모양이라 흐름이 여러 번 만난다. 격자 교차부의 웰드라인을 본다",
        ["WELD_LINE", "SHORT_SHOT"],
    ),
}


def family(code: str) -> str:
    return re.search(r"-(SM|RC|BM|WA|PC|GM)\d", code).group(1)


def side(code: str) -> str:
    return " 좌" if code.endswith("LH") else " 우" if code.endswith("RH") else ""


def item_title(item: str) -> str:
    p = PRODUCTS[item]
    return f"{p['name']} {p['car']}{side(item)}"


def front(**fields) -> str:
    lines = ["---"] + [f"{k}: {v}" for k, v in fields.items()] + ["---", "", NOTICE, ""]
    return "\n".join(lines)


def molds_on(machine: str) -> list[tuple[str, str]]:
    out = []
    for m in MOLDS + JIGS:
        if machine in m["primary"]:
            out.append((m["code"], "주 설비"))
        elif machine in m["backup"]:
            out.append((m["code"], "보조 설비"))
    return out


def defect_name(code: str) -> str:
    return DEFECTS[code]["name"]


# ───────────── 설비 관리 기준서 ─────────────

INJECTION_CAUSE = {
    "취출 걸림": (
        "이형 불량, 과한 보압으로 제품이 금형에 붙음",
        "제품을 빼고 이젝터와 이형 상태를 본다. 반복되면 보압과 냉각 시간을 조정한다",
    ),
    "센서 오류": (
        "근접 센서의 오염, 배선 단선",
        "센서를 청소하고 입력 신호를 확인한다. 안 되면 교체한다",
    ),
    "금형 이물 제거": (
        "잔여 수지, 게이트 칩",
        "형개 상태에서 전원을 잠그고 제거한다. 재가동 뒤 초물을 다시 본다",
    ),
    "히터 온도 이상": (
        "열전대의 위치나 접촉 불량, SSR 고장",
        "실측 온도와 설정 온도를 비교하고 열전대를 다시 단다",
    ),
    "노즐 막힘": (
        "노즐 온도가 낮음, 이물, 탄화물",
        "노즐 온도를 확인하고 퍼지한다. 안 되면 노즐을 분해해 청소한다",
    ),
    "취출 로봇 오류": (
        "흡착 실패, 원점 이탈",
        "진공과 흡착 패드를 확인하고 원점으로 되돌린다",
    ),
    "유압 이상": (
        "작동유 온도가 높음, 압력 저하",
        "오일 쿨러의 냉각수와 릴리프 밸브를 확인한다. 작동유 온도는 40~50℃가 적정이고 55℃를 넘으면 쿨러를 점검한다",
    ),
    "금형 냉각수 누수": (
        "호스, 커플러, O링의 노후",
        "온조기를 끄고 커플러를 교체한다. 금형면을 말린 뒤 재가동한다",
    ),
    "스크류 이상": (
        "계량 불량, 역류 방지 링 마모",
        "쿠션이 흔들리는지 본다. 스크류를 빼서 점검한다",
    ),
    "유압 펌프 고장": (
        "캐비테이션, 마모",
        "유면과 흡입 필터를 확인한다. 펌프를 교체한다",
    ),
    "히터 밴드 단선": (
        "수명, 과열",
        "해당 구간의 온도가 늦게 오르는 것으로 찾는다. 밴드를 교체한다",
    ),
    "형체 실린더 누유": ("패킹 마모", "누유량을 기록하고 패킹을 교체한다"),
}
ASSEMBLY_CAUSE = {
    "클립 공급 걸림": (
        "공급기의 정렬 불량, 변형된 클립",
        "걸린 클립을 빼고 공급기의 진동을 조정한다. 변형 클립이 많으면 그 클립 LOT 를 따로 둔다",
    ),
    "받침대 센서 오류": (
        "센서 위치 틀어짐, 오염",
        "센서를 청소하고 위치를 다시 맞춘다",
    ),
    "부품 정렬 불량": (
        "성형품의 휨, 받침대 핀 마모",
        "성형품 치수를 확인하고 핀을 교체한다",
    ),
    "체결 공구 이상": (
        "공구 끝 마모, 스트로크 이탈",
        "공구를 점검하고 기준 시편으로 체결을 확인한다",
    ),
    "컨베이어 정지": (
        "과부하, 벨트 걸림",
        "걸림을 없애고 모터의 과부하 계전기를 되돌린다",
    ),
    "비전 검사기 오류": (
        "조명이나 렌즈 오염, 기준 이미지 틀어짐",
        "청소하고 기준 샘플로 다시 맞춘다",
    ),
    "체결 공구 교체": ("정기 교체 주기가 됨", "교체한 뒤 초물의 체결을 확인한다"),
    "받침대 파손": ("충격, 피로 균열", "예비 받침대로 바꾸고 수리를 맡긴다"),
    "공압 라인 누설": ("피팅이나 튜브 손상", "새는 곳을 찾아 교체하고 압력을 확인한다"),
    "체결 로봇 고장": (
        "서보 알람, 원점 이탈",
        "알람 코드를 확인하고 원점으로 되돌린다. 안 되면 보전을 부른다",
    ),
    "공압 실린더 고장": ("패킹 마모, 속도 조절 불량", "실린더를 교체한다"),
    "제어반 이상": ("PLC 나 전원 이상, 과열", "전원을 끊고 점검한다. 보전을 부른다"),
}


def equipment_manual(code: str) -> str:
    m = MACHINES[code]
    injection = m["kind"] == "INJECTION"
    kind_ko = "사출성형기" if injection else "조립기"
    causes = INJECTION_CAUSE if injection else ASSEMBLY_CAUSE
    carried = molds_on(code)
    setup = SETUP["INJECTION" if injection else "ASSEMBLY"]
    out = [
        front(
            document_code=f"MAN-{code}",
            document_type="EQUIPMENT_MANUAL",
            title=f"{code} {kind_ko} 설비 관리 기준서",
            effective_date=EFFECTIVE,
            equipment_code=code,
        )
    ]
    out.append(f"# {code} {kind_ko} 설비 관리 기준서\n")
    out.append("## 1. 개요와 사양\n")
    spec = [f"- 설비 번호: {code}", f"- 라인: {m['line']}", f"- 종류: {kind_ko}"]
    if injection:
        spec.append(f"- 형체력: {m['tonnage']}톤")
    if code in ("eq13", "eq14"):
        spec.append(
            "- 용도: 새 금형의 시운전과 시험에 쓰는 예비 설비라 평소에는 거의 돌지 않는다. 오래 쉰 뒤 가동할 때는 일상 점검을 빠짐없이 한다"
        )
    out.append("\n".join(spec) + "\n")
    label = "금형" if injection else "받침대"
    rows = (
        "\n".join(f"| {c} | {role} |" for c, role in carried)
        or f"| (정해진 {label} 없음) | |"
    )
    out.append(
        f"이 설비에 올리는 {label}:\n\n| {label} | 이 설비의 역할 |\n| --- | --- |\n{rows}\n"
    )
    if any(role == "보조 설비" for _, role in carried):
        out.append(
            f"보조 설비로 올릴 때는 사이클 타임이 주 설비보다 {round((BACKUP_FACTOR - 1) * 100)}% 길다. "
            "보조 설비로 옮기는 것은 4M 변경점(설비)이므로 4M 변경점 관리 절차(PRC-4M-CHANGE)에 따라 기록하고 초물을 확인한다.\n"
        )
    out.append("## 2. 안전\n")
    if injection:
        out.append(
            "- 안전문(게이트가드)은 닫지 않으면 기계가 움직이지 않는 연동 구조여야 한다. 연동 장치를 떼거나 무효로 하지 않는다(산업안전보건기준에 관한 규칙 제121조)\n"
            "- 가열 실린더의 히터와 노즐 충전부에는 방호 덮개와 절연 캡을 단다\n"
            "- 금형 사이에 손을 넣지 않는다. 금형을 바꾸거나 이물을 뺄 때는 운전을 멈추고 전원에 잠금장치와 '작업 중' 표지를 단다\n"
            "- 보호구: 내열장갑, 보안경, 안전화\n"
        )
    else:
        out.append(
            "- 체결부와 받침대 사이에 손이 끼지 않게 양손 조작 버튼과 광전 센서를 유지한다. 센서를 우회하지 않는다\n"
            "- 공압을 쓰는 설비라 정비 전에는 공기를 차단하고 남은 압력을 뺀다\n"
            "- 정비할 때는 운전을 멈추고 전원에 잠금장치와 '작업 중' 표지를 단다\n"
            "- 보호구: 코팅장갑, 보안경, 안전화\n"
        )
    out.append("## 3. 일상 점검(시업 점검)\n")
    if injection:
        out.append(
            "| 항목 | 기준 |\n| --- | --- |\n"
            "| 안전문 연동 | 문을 열면 멈춘다 |\n| 비상정지 버튼 | 누르면 멈춘다 |\n"
            "| 작동유 온도 | 40~50℃. 55℃를 넘으면 오일 쿨러 점검 |\n| 작동유 양과 누유 | 유면계 기준선 안, 누유 없음 |\n"
            "| 실린더 구간 온도 | 설정값 ±5℃ 안 |\n| 냉각수(온조기, 오일 쿨러) | 흐름 있음, 누수 없음 |\n"
            "| 노즐 | 끝에서 새지 않음 |\n| 취출 로봇 | 원점 정상, 흡착 정상 |\n| 금형 고정 볼트 | 풀림 없음 |\n"
        )
    else:
        out.append(
            "| 항목 | 기준 |\n| --- | --- |\n"
            "| 공압 | 0.5~0.6MPa, 필터의 물 빼기 |\n| 받침대 센서 | 성형품을 놓으면 감지 |\n"
            "| 클립 공급기 | 막힘 없음 |\n| 체결 공구 끝 | 마모 없음 |\n"
            "| 비전 검사기 | 기준 샘플을 합격으로 판정 |\n| 비상정지 버튼 | 누르면 멈춘다 |\n"
        )
    out.append("## 4. 정기 점검\n")
    out.append(
        "- 매주: 작동유 양과 필터 상태\n- 매월: 윤활, 필터 청소\n- 매년: 작동유 분석과 교환, 히터 절연 저항\n"
        if injection
        else "- 매주: 공압 필터와 윤활기\n- 매월: 체결 공구 끝의 교체 여부, 받침대 핀 마모\n- 매년: 공압 실린더 패킹, 제어반 청소\n"
    )
    out.append("## 5. 정지 사유와 조치\n")
    out.append(
        "설비는 불량을 판정하지 않는다. 불량은 검사 결과로 따로 기록한다. 아래는 설비가 멈출 때 띄우는 정지 사유다.\n"
    )
    rows = "\n".join(
        f"| {r} | {length} | {causes[r][0]} | {causes[r][1]} |"
        for r, length in stop_reasons(m["kind"])
    )
    out.append(
        f"| 정지 사유 | 흔한 길이 | 원인 후보 | 조치 |\n| --- | --- | --- | --- |\n{rows}\n"
    )
    out.append(
        f"30분 넘게 멈춘 뒤 다시 돌릴 때는 처음 {STARTUP['cycles']}샷을 초기허용불량으로 버리고 초물을 확인한다.\n"
    )
    out.append(f"## 6. {label} 교체(셋업)\n")
    if injection:
        out.append(
            f"교체에는 보통 {setup[0]}~{setup[1]}분이 걸린다.\n\n"
            "1. 남은 수지를 퍼지하고 형개한다\n2. 운전을 멈추고 전원에 잠금장치와 표지를 단다\n"
            "3. 냉각수를 잠그고 금형 안의 물을 뺀다\n4. 금형을 크레인으로 내리고 새 금형을 올려 클램프로 고정한다\n"
            "5. 냉각수를 잇고 새지 않는지 본다\n6. 형두께를 맞추고 저압 형보호를 설정한다\n"
            f"7. 시사출한 뒤 처음 {STARTUP['cycles']}샷은 초기허용불량으로 버리고 초물 검사 합격 뒤 양산한다\n"
        )
    else:
        out.append(
            f"교체에는 보통 {setup[0]}~{setup[1]}분이 걸린다.\n\n"
            "1. 운전을 멈추고 공압을 차단한다\n2. 받침대를 풀어 내리고 새 받침대를 올려 위치 핀에 맞춘다\n"
            "3. 받침대 센서가 성형품을 감지하는지 본다\n4. 클립 공급기의 클립 품번이 작업표준서와 같은지 본다\n"
            "5. 초물 하나를 체결해 체결 상태와 외관을 확인한다\n"
        )
    out.append("## 7. 비상 정지와 복귀\n")
    out.append(
        "비상정지 → 원인 제거 → 해제 → 원점 복귀 → 초물 확인의 순서로 되돌린다. 원인을 모르면 보전을 부르고 설비를 다시 돌리지 않는다.\n"
    )
    return "\n".join(out)


# ───────────── 작업표준서 ─────────────


def injection_standard(m: dict) -> str:
    code = m["code"]
    item = m["item"]
    fam = family(code)
    resin = m["resin"]["material"]
    temps = RESINS[resin]
    barrel = temps["barrel_temp"]
    p = m["process"]
    y = YIELDS[code]
    focus, defects = FOCUS[fam]
    title = f"{item_title(item)} 사출 작업표준서"
    out = [
        front(
            document_code=f"SOP-{code}",
            document_type="WORK_STANDARD",
            title=title,
            effective_date=EFFECTIVE,
            mold_code=code,
        )
    ]
    out.append(f"# {title}\n")
    out.append("## 1. 적용 범위\n")
    out.append(
        f"| 칸 | 값 |\n| --- | --- |\n| 문서 번호 | SOP-{code} |\n| 개정 | 0 ({EFFECTIVE} 제정) |\n"
        f"| 품번 | {item} |\n| 품명 | {item_title(item)} 성형품 |\n| 차종과 고객 | {PRODUCTS[item]['car']}, {CUSTOMER[PRODUCTS[item]['car']]} |\n"
        f"| 공정 | 사출 |\n| 금형 | {code}, 캐비티 {m['cavity']} |\n"
        f"| 설비 | 주 설비 {', '.join(m['primary'])}"
        + (f", 보조 설비 {', '.join(m['backup'])}" if m["backup"] else "")
        + " |\n"
        f"| 원재료 | {RESIN_NAME[resin]} {m['resin']['kg']}kg, {MB_NAME[m['masterbatch']['material']]} {m['masterbatch']['kg']}kg (한 샷의 캐비티 하나당) |\n"
    )
    out.append("## 2. 중점 관리 부위\n")
    out.append(
        f"{focus}. 잘 나는 불량은 {', '.join(defect_name(d) for d in defects)}이다. 조치는 불량 조치 가이드({', '.join('DG-' + d for d in defects)})를 따른다.\n"
    )
    out.append("## 3. 작업 순서\n")
    out.append(
        f"1. 시업 점검을 한다(설비 관리 기준서의 일상 점검)\n2. 원료 건조를 확인한다. 호퍼 건조 온도 {temps['hopper_temp']:.0f}℃, {DRY_HOURS[resin]}시간 이상\n"
        f"3. 금형 온도가 {temps['mold_temp']:.0f}℃ ±5℃에 들었는지 확인한다\n"
        f"4. 처음 {STARTUP['cycles']}샷을 초기허용불량으로 버리고 초물을 검사해 합격하면 양산한다\n"
        "5. 취출한 뒤 게이트를 처리하고 외관을 검사한다\n6. 정해진 수량을 담고 식별표(품번, 작업지시, 시각)를 붙인다\n"
        f"7. 수지는 {BAG['resin']:.0f}kg 포대, 마스터배치는 {BAG['masterbatch']:.0f}kg 단위로 붓고 부을 때마다 LOT 번호를 투입 기록에 남긴다\n"
    )
    out.append("## 4. 성형 조건\n")
    backup_cycle = round(m["cycle_s"] * BACKUP_FACTOR, 1)
    out.append(
        "| 묶음 | 항목 | 설정값 | 관리 범위 |\n| --- | --- | --- | --- |\n"
        f"| 건조 | 호퍼 건조 온도 | {temps['hopper_temp']:.0f}℃ | ±5℃ |\n| 건조 | 건조 시간 | {DRY_HOURS[resin]}시간 | 이상 |\n"
        f"| 실린더 온도 | 노즐 | {barrel:.0f}℃ | ±5℃ |\n| 실린더 온도 | 전 | {barrel + 5:.0f}℃ | ±5℃ |\n"
        f"| 실린더 온도 | 중 | {barrel - 5:.0f}℃ | ±5℃ |\n| 실린더 온도 | 후 | {barrel - 20:.0f}℃ | ±5℃ |\n"
        f"| 금형 | 금형 온도 | {temps['mold_temp']:.0f}℃ | ±5℃ |\n"
        f"| 사출 | 사출 압력 | {p['injection_pressure']:.0f}bar | ±5% |\n| 사출 | 사출 속도 | {p['injection_speed']:.0f}mm/s | ±5% |\n"
        f"| 감시 | 충전 시간 | {p['filling_time_sec']:.2f}초 | ±5% |\n| 감시 | 쿠션 | {p['cushion']:.0f}mm | ±1mm |\n"
        f"| 시간 | 사이클 타임(주 설비) | {m['cycle_s']}초 | |\n"
        + (
            f"| 시간 | 사이클 타임(보조 설비) | {backup_cycle}초 | |\n"
            if m["backup"]
            else ""
        )
    )
    out.append(
        "설비의 공정값 기록에서 배럴 온도는 노즐, 금형 온도는 금형, 호퍼 온도는 건조 온도와 견준다. 충전 시간이 길어지고 사출 속도가 떨어지면 미성형과 은줄의 징후다.\n"
    )
    out.append("## 5. 품질 확인\n")
    out.append(
        "| 구분 | 언제 | 수량 | 항목 |\n| --- | --- | --- | --- |\n"
        "| 초물 | 시업, 금형 교체, 30분 넘은 정지 뒤 | 1샷 | 외관(미성형, 은줄, 버, 싱크마크, 웰드라인), 색 |\n"
        "| 중물 | 매 시 정각 | 5개 | 외관 |\n| 종물 | 작업지시 끝 | 1샷 | 외관, 색 |\n"
    )
    out.append(
        f"이 금형의 예상 수율은 {y:.2f}이다. 예상 불량률은 {1 - y:.0%}이고, 작업지시의 불량률이 이를 넘으면 품질 이상 처리 절차(PRC-QUALITY-ANOMALY)를 시작한다.\n"
    )
    out.append("## 6. 착색 관리\n")
    out.append(
        f"{MB_NAME[m['masterbatch']['material']]}을 수지의 2% 비율로 넣는다. 한도 견본과 색을 견주고, 마스터배치 LOT 를 바꾼 뒤 첫 샷의 색을 확인한다. 외관 A면 부품이라 분쇄재(재생재)는 쓰지 않는다.\n"
    )
    out.append("## 7. 이상 시 조치\n")
    out.append(
        "멈춤 → 반장에게 보고 → 이상이 시작된 시각 전후의 제품 격리 → 조치 → 재가동할 때 초물 재검사의 순서로 한다. 한 번의 검사에서 같은 불량이 3개 이상이면 바로 설비를 멈춘다.\n"
    )
    out.append("## 8. 안전\n")
    out.append(
        "내열장갑, 보안경, 안전화를 쓴다. 금형 사이에 손을 넣지 않고 안전문 연동 장치를 무효로 하지 않는다.\n"
    )
    return "\n".join(out)


def assembly_standard(j: dict) -> str:
    code = j["code"]
    item = j["item"]
    semi = "S-" + item[2:]
    clip, n = CLIPS[family(code)]
    clip_name = "고정 클립 A" if clip.endswith("A") else "고정 클립 B"
    title = f"{item_title(item)} 조립 작업표준서"
    out = [
        front(
            document_code=f"SOP-{code}",
            document_type="WORK_STANDARD",
            title=title,
            effective_date=EFFECTIVE,
            mold_code=code,
        )
    ]
    out.append(f"# {title}\n")
    out.append("## 1. 적용 범위\n")
    out.append(
        f"| 칸 | 값 |\n| --- | --- |\n| 문서 번호 | SOP-{code} |\n| 개정 | 0 ({EFFECTIVE} 제정) |\n"
        f"| 품번 | {item} |\n| 품명 | {item_title(item)} |\n| 차종과 고객 | {PRODUCTS[item]['car']}, {CUSTOMER[PRODUCTS[item]['car']]} |\n"
        f"| 공정 | 조립(클립 체결) |\n| 받침대 | {code} |\n"
        f"| 설비 | 주 설비 {', '.join(j['primary'])}"
        + (f", 보조 설비 {', '.join(j['backup'])}" if j["backup"] else "")
        + " |\n"
        f"| 사이클 타임 | {j['cycle_s']}초 |\n"
    )
    out.append("## 2. 부품\n")
    out.append(
        f"| 부품 | 품번 | 수량 |\n| --- | --- | --- |\n| 성형품 | {semi} | 1 |\n| {clip_name} | {clip} | {n} |\n"
    )
    out.append("## 3. 작업 순서\n")
    out.append(
        f"1. 성형품의 외관(미성형, 은줄, 버)을 확인한다\n2. 성형품을 받침대에 놓고 센서가 감지하는지 본다\n"
        f"3. 클립 {n}개를 1번부터 {n}번까지 정한 순서로 체결한다\n4. 체결 상태를 눈과 손으로 확인하고 비전 검사기의 판정을 본다\n"
        "5. 외관을 검사하고 포장한다\n"
    )
    out.append("## 4. 체결 확인 기준\n")
    out.append(
        f"클립 {n}개가 모두 들뜸 없이 끝까지 들어가야 한다. 빠짐 하중은 고객 도면의 기준을 따르고, 교대마다 한 개를 뽑아 당김 시험을 한다.\n"
    )
    out.append("## 5. 외관 검사\n")
    out.append(
        "찍힘, 긁힘, 체결부의 백화(하얗게 변함), 클립 깨짐을 본다. 성형품 쪽 불량을 찾으면 그 성형품의 사출 작업지시와 함께 검사 결과에 적는다.\n"
    )
    out.append("## 6. 이상 시 조치와 안전\n")
    out.append(
        "클립이 공급되지 않거나 체결이 계속 실패하면 멈추고 반장에게 보고한다. 끼임에 주의하고, 정비 전에는 공압을 차단하고 남은 압력을 뺀다. 코팅장갑과 보안경을 쓴다.\n"
    )
    return "\n".join(out)


# ───────────── 불량 조치 가이드 ─────────────

GUIDE = {
    "SHORT_SHOT": {
        "alias": "쇼트, 쇼트숏",
        "what": "수지가 캐비티를 다 채우지 못해 제품의 끝이나 얇은 부위가 비어 있다.",
        "4m": [
            ("재료", "점도가 높음, 다른 수지가 섞여 노즐이 막힘"),
            ("금형", "게이트와 런너가 좁음, 벤트 부족"),
            ("성형 조건", "수지와 금형 온도가 낮음, 계량이 모자람, 속도 전환이 이름"),
            ("설비", "체크링 마모로 역류해 실제 충전량이 줄어듦, 노즐 막힘"),
        ],
        "order": [
            "쿠션이 0에 가까운지 본다(계량 부족이나 역류)",
            "충전 시간과 사출 속도가 평소와 다른지 본다",
            "배럴 온도와 금형 온도가 설정값 안인지 본다",
            "노즐과 게이트에 막힘이 없는지 본다",
        ],
        "fix": "수지 온도와 금형 온도를 5℃씩 올린다. 계량을 늘린다. 사출 속도와 전환 위치를 조정한다.",
        "trace": "미성형이 난 샷은 충전 시간이 길어지고 사출 속도가 떨어지는 흔적이 공정값에 남는다.",
    },
    "SILVER_STREAK": {
        "alias": "실버, 실버 스트릭, 스플레이",
        "what": "흐름 방향으로 은백색 줄이 보인다. 외관 A면이면 불합격이다.",
        "4m": [
            ("재료", "흡습한 수지(건조 부족), 다른 수지 혼입"),
            ("금형", "벤트 부족, 게이트가 작아 전단이 큼"),
            (
                "성형 조건",
                "실린더 온도가 높거나 체류가 길어 수지가 분해됨, 사출 속도가 빨라 공기가 갇힘",
            ),
            ("설비", "건조기 고장, 호퍼 체류 시간 부족"),
        ],
        "order": [
            "줄의 자리와 모양을 본다. 게이트 근처에 매 샷 같은 자리면 수분, 갈색이면 열분해, 충전 끝에 자리가 바뀌면 갇힌 공기다",
            "건조 온도(호퍼 온도)와 건조 시간을 확인한다. 설정만 믿지 말고 수분계로 잰다",
            "불량이 시작된 시각에 부은 수지 LOT 를 자재 투입 기록에서 찾는다",
            "같은 LOT 를 쓴 다른 설비에도 같은 시간대에 은줄이 났는지 본다. 여럿이면 재료(LOT), 한 대뿐이면 그 설비나 건조기 쪽이다",
            "LOT 가 의심되면 그 LOT 를 보류하고 공급사 성적서와 남은 원료의 수분을 확인한다",
        ],
        "fix": "건조를 다시 확인하고 의심 LOT 를 다른 LOT 로 바꾼다. 분해가 의심되면 실린더 온도를 5℃씩 내리고 체류를 줄인다. 공기가 의심되면 사출 속도를 낮춘다.",
        "trace": "은줄이 난 샷은 충전 시간이 길어지고 사출 속도가 떨어지는 흔적이 공정값에 남는다. 배럴 온도는 그대로인 경우가 많다.",
    },
    "BURR": {
        "alias": "버, 플래시, 바리",
        "what": "파팅라인이나 이젝터 핀 둘레로 얇은 수지가 넘친다.",
        "4m": [
            ("재료", "점도가 낮음"),
            ("금형", "파팅라인의 어긋남과 마모, 벤트가 너무 깊음"),
            ("성형 조건", "사출 압력과 보압이 높음, 수지 온도가 높음"),
            ("설비", "형체력 부족, 금형판 평행도"),
        ],
        "order": [
            "버가 난 자리가 파팅라인인지 핀 둘레인지 본다",
            "사출 압력과 보압이 설정값보다 높지 않은지 본다",
            "금형의 파팅면에 이물이나 마모가 없는지 본다",
        ],
        "fix": "사출 압력과 보압을 5%씩 낮추고 수지 온도를 내린다. 형체력을 확인한다. 금형 마모면 금형 수리를 맡긴다.",
        "trace": "버는 공정값에 뚜렷한 흔적을 남기지 않는 경우가 많다. 외관 검사로 찾는다.",
    },
    "SINK_MARK": {
        "alias": "싱크, 수축, 히케",
        "what": "두꺼운 부위(보스, 리브)의 뒷면이 움푹 꺼진다.",
        "4m": [
            ("재료", "수축률이 큰 재료"),
            ("금형", "리브와 보스가 두꺼움, 게이트가 작음, 냉각 부족"),
            ("성형 조건", "보압과 보압 시간이 모자람, 금형 온도가 높음"),
            ("설비", "쿠션이 0이면 보압이 전달되지 않음"),
        ],
        "order": [
            "꺼진 자리가 두꺼운 부위의 뒷면인지 본다",
            "쿠션이 남아 있는지 본다",
            "보압과 보압 시간, 금형 온도를 확인한다",
        ],
        "fix": "보압과 보압 시간을 늘리고 금형 온도를 5℃씩 내린다. 쿠션이 없으면 계량을 늘린다.",
        "trace": "싱크마크는 공정값에 뚜렷한 흔적을 남기지 않는 경우가 많다. 외관 검사로 찾는다.",
    },
    "WELD_LINE": {
        "alias": "웰드, 웰드라인",
        "what": "두 흐름이 만난 자리에 선이 보인다. 그 자리는 강도도 떨어진다.",
        "4m": [
            ("재료", "점도가 높음"),
            ("금형", "게이트 위치, 구멍과 격자 같은 분할 형상, 합류부의 벤트 부족"),
            ("성형 조건", "수지와 금형 온도가 낮음, 사출 속도가 느림"),
            ("설비", "특별한 원인이 드묾"),
        ],
        "order": [
            "선이 늘 같은 자리(흐름이 만나는 곳)에 나는지 본다",
            "수지 온도와 금형 온도가 설정값 안인지 본다",
            "합류부의 벤트가 막히지 않았는지 본다",
        ],
        "fix": "수지와 금형 온도를 5℃씩 올리고 사출 속도를 높인다. 계속되면 게이트를 옮겨 선을 보이지 않는 면으로 보내는 금형 수정을 검토한다.",
        "trace": "웰드라인은 공정값에 뚜렷한 흔적을 남기지 않는 경우가 많다. 외관 검사로 찾는다.",
    },
    "STARTUP_SCRAP": {
        "alias": "초기 폐기, 시사출 폐기",
        "what": "금형 교체나 긴 정지 뒤에 공정이 안정되기 전에 찍은 샷이라 버리는 것이다. 공정 불량과 따로 센다.",
        "4m": [
            ("재료", "실린더에 오래 머문 수지의 열분해(변색, 은줄)"),
            ("금형", "금형 온도가 아직 오르지 않음"),
            ("성형 조건", "정지 시간에 비해 퍼지가 모자람"),
            ("설비", "노즐 흘림, 히터가 아직 안정되지 않음"),
        ],
        "order": [
            "금형 교체 직후인지, 30분 넘게 멈춘 뒤인지 확인한다",
            "금형 온도와 배럴 온도가 설정값에 들었는지 본다",
            "퍼지를 충분히 했는지 본다",
        ],
        "fix": f"정지 시간에 비례해 퍼지하고, 처음 {STARTUP['cycles']}샷은 버린다. 초물 검사에 합격한 뒤 양산한다. 초기허용불량은 품질 이상 판단의 불량률에 넣지 않는다.",
        "trace": "초기허용불량은 금형 교체와 긴 정지 직후의 몇 샷에 몰린다.",
    },
}


def defect_guide(code: str) -> str:
    g = GUIDE[code]
    name = defect_name(code)
    title = f"{name} 불량 조치 가이드"
    out = [
        front(
            document_code=f"DG-{code}",
            document_type="DEFECT_GUIDE",
            title=title,
            effective_date=EFFECTIVE,
            defect_type_code=code,
        )
    ]
    out.append(f"# {title}\n")
    out.append("## 1. 정의\n")
    out.append(f"{g['what']} 별칭: {g['alias']}.\n")
    out.append("## 2. 판정 조건\n")
    out.append(
        "조명 80~120 lux 아래에서 30cm 거리, 45° 각도로 면마다 5초 동안 본다. 판정이 애매하면 한도 견본과 견준다.\n"
    )
    out.append("## 3. 원인(4M)\n")
    out.append(
        "| 구분 | 원인 후보 |\n| --- | --- |\n"
        + "\n".join(f"| {a} | {b} |" for a, b in g["4m"])
        + "\n"
    )
    out.append("## 4. 먼저 확인할 순서\n")
    out.append("\n".join(f"{i}. {s}" for i, s in enumerate(g["order"], 1)) + "\n")
    out.append(f"{g['trace']}\n")
    out.append("## 5. 조건 조치\n")
    out.append(
        f"{g['fix']} 한 번에 한 가지 조건만 바꾸고 결과를 본 뒤 다음으로 간다. 조건을 바꾸면 작업표준서의 성형 조건과 다른 것이므로 4M 변경점(방법)으로 기록한다.\n"
    )
    out.append("## 6. 재발 방지와 보고\n")
    out.append(
        "원인을 찾으면 작업표준서나 설비 점검 항목을 고친다. 작업지시의 불량률이 그 금형의 예상 불량률을 넘거나, 한 번의 검사에서 같은 불량이 3개 이상이면 품질 이상 처리 절차(PRC-QUALITY-ANOMALY)로 넘긴다.\n"
    )
    return "\n".join(out)


# ───────────── 사내 절차 ─────────────


def procedure_4m() -> str:
    title = "4M 변경점 관리 절차"
    out = [
        front(
            document_code="PRC-4M-CHANGE",
            document_type="PROCEDURE",
            title=title,
            effective_date=EFFECTIVE,
        )
    ]
    out.append(f"# {title}\n")
    out.append("## 1. 목적과 적용 범위\n")
    out.append(
        "사람(Man), 설비(Machine), 재료(Material), 방법(Method)이 바뀔 때 기록하고 확인해, 품질 문제가 생겼을 때 영향 범위와 원인을 기록으로 좁힐 수 있게 한다. 사출과 조립의 모든 공정에 적용한다. IATF 16949 의 변경 관리(8.5.6)를 따른다.\n"
    )
    out.append("## 2. 책임\n")
    out.append(
        "- 생산: 변경을 신청하고 관리판에 기록한다\n- 품질: 접수하고 초물을 확인한다. 고객 신고 대상인지 판단한다\n- 생산기술: 설비와 금형의 변경을 검토한다\n"
    )
    out.append("## 3. 4M 변경 대상\n")
    out.append(
        "| 구분 | 예 | 처리 |\n| --- | --- | --- |\n"
        "| 사람 | 인정 범위 안의 교대, 휴가 대체 | 사내 기록 |\n| 사람 | 처음 그 공정을 맡는 작업자 | 사내 기록, 교육 확인, 초물 확인 |\n"
        "| 설비 | 금형을 주 설비에서 보조 설비로 옮김 | 사내 기록, 초물 확인. 미리 승인받은 보조 설비가 아니면 고객 신고 |\n"
        "| 설비 | 고장 수리 뒤 재가동, 30분 넘은 정지 뒤 재가동 | 사내 기록, 초물 확인 |\n"
        "| 재료 | 같은 공급사의 다른 LOT | 사내 기록(LOT 추적) |\n| 재료 | 공급사, 등급, 조성의 변경 | 고객 신고와 승인 |\n"
        "| 방법 | 성형 조건을 작업표준서의 관리 범위 밖으로 바꿈 | 사내 기록, 초물 확인, 표준 개정 검토 |\n"
        "| 방법 | 한도 견본, 검사 방법의 변경 | 사내 기록, 필요하면 고객 신고 |\n"
    )
    out.append("## 4. 사내 변경 절차\n")
    out.append(
        "1. 변경이 생기면 생산이 변경 내용을 신청한다(계획한 변경과 고장 같은 뜻밖의 변경 모두)\n2. 품질이 접수해 변경 관리 대장에 적고 위험을 검토한다\n"
        "3. 변경 뒤 첫 제품은 품질이 확인하고 결과를 적는다\n4. 변경이 굳으면 작업표준서와 관련 문서를 개정한다\n"
    )
    out.append("## 5. 고객 신고\n")
    out.append(
        "고객 신고 대상이면 미리 신청하고 승인받은 뒤 변경한다. 승인 전에는 변경한 조건으로 양산품을 내보내지 않는다.\n"
    )
    out.append("## 6. 초물 검증과 초기 관리\n")
    out.append(
        "변경 뒤 첫 제품은 초물 검사를 하고, 변경한 작업일 동안은 중물 검사를 두 배로 늘린다. 이상이 없으면 다음 작업일부터 평소대로 돌아간다.\n"
    )
    out.append("## 7. 관리판과 기록\n")
    out.append(
        "공정 옆 관리판에 날짜, 교대, 4M 구분, 변경 내용, 조치, 확인 결과, 확인자를 적는다. 변경이 없는 날도 '없음'으로 적는다. 교대할 때 앞 교대의 변경점을 전한다. 기록은 3년 보관한다.\n"
    )
    return "\n".join(out)


def procedure_quality() -> str:
    title = "품질 이상 처리 절차"
    out = [
        front(
            document_code="PRC-QUALITY-ANOMALY",
            document_type="PROCEDURE",
            title=title,
            effective_date=EFFECTIVE,
        )
    ]
    out.append(f"# {title}\n")
    out.append("## 1. 목적과 적용 범위\n")
    out.append(
        "품질 이상이 생겼을 때 부적합품이 다음 공정과 고객으로 흘러가지 않게 막고, 원인을 찾아 재발을 막는다. 사출과 조립의 모든 공정에 적용한다.\n"
    )
    out.append("## 2. 이상 판단 기준\n")
    out.append(
        "- 작업지시의 불량률이 그 금형의 예상 불량률(1 − 예상 수율)을 넘으면 품질 이상이다. 예상 수율은 금형마다 작업표준서에 있다(예: 0.97 이면 3%)\n"
        "- 한 번의 검사에서 같은 불량이 3개 이상이면 바로 설비를 멈추고 반장과 품질을 부른다\n"
        "- 초기허용불량은 불량률에 넣지 않는다\n"
        "- 고객 불만이나 출하된 불량은 1건이라도 품질 이상이다\n"
    )
    out.append("## 3. 보고와 라인 정지\n")
    out.append(
        "발견한 사람이 반장에게 알리고 반장이 품질에 알린다. 같은 불량이 몰려 나오면 설비를 멈춘다. 품질이 재가동을 허락하기 전에는 다시 돌리지 않는다.\n"
    )
    out.append("## 4. 격리와 식별\n")
    out.append(
        "이상이 시작된 시각부터 마지막으로 확인한 양품 시점 뒤까지의 제품에 보류 표시를 붙이고 따로 둔다. 시스템에서도 출하를 막는다.\n"
    )
    out.append("## 5. 영향 범위 확정\n")
    out.append(
        "불량이 시작된 시각과 그 시각에 부은 원료 LOT 를 자재 투입 기록에서 찾는다. 같은 LOT 를 쓴 다른 설비와 작업지시도 함께 본다. 설비의 정지와 셋업 기록, 공정값의 변화를 같은 시각에 맞춰 본다.\n"
    )
    out.append("## 6. 선별과 처분\n")
    out.append(
        "보류한 제품을 전수 선별한다. 불합격품은 폐기하고, 재작업이나 수리가 필요하면 고객 승인을 받는다. 이미 출하했으면 고객에게 알린다.\n"
    )
    out.append("## 7. 원인 분석과 대책\n")
    out.append(
        "발생 원인과 유출 원인을 나눠 5Why 로 찾는다. 4M(사람, 설비, 재료, 방법)으로 펼쳐 본다. 불량 유형별 원인과 조치는 불량 조치 가이드(DG-)를 따른다.\n"
    )
    out.append("## 8. 유효성 확인과 해제\n")
    out.append(
        "대책 뒤 같은 품목의 작업지시 3개가 연속으로 예상 불량률 안에 들면 보류를 풀고 끝낸다.\n"
    )
    out.append("## 9. 8D 보고서\n")
    out.append(
        "고객에게 영향이 있거나 같은 이상이 다시 나면 8D 보고서를 쓴다. D1 팀, D2 문제 정의, D3 임시 조치, D4 근본 원인, D5 대책 선정, D6 실행과 검증, D7 재발 방지, D8 종결의 순서다.\n"
    )
    out.append("## 10. 재발 방지와 기록\n")
    out.append(
        "같은 원인이 날 수 있는 다른 품목과 설비에도 대책을 넓힌다. 작업표준서, 점검 항목, 변경점 기록을 고친다. 기록은 3년 보관한다.\n"
    )
    return "\n".join(out)


# ───────────── 쓰기 ─────────────


def write_all() -> None:
    docs: dict[pathlib.Path, str] = {}
    for code in MACHINES:
        docs[OUT / "equipment-manual" / f"MAN-{code}.md"] = equipment_manual(code)
    for m in MOLDS:
        docs[OUT / "work-standard" / f"SOP-{m['code']}.md"] = injection_standard(m)
    for j in JIGS:
        docs[OUT / "work-standard" / f"SOP-{j['code']}.md"] = assembly_standard(j)
    for code in DEFECTS:
        docs[OUT / "defect-guide" / f"DG-{code}.md"] = defect_guide(code)
    docs[OUT / "procedure" / "PRC-4M-CHANGE.md"] = procedure_4m()
    docs[OUT / "procedure" / "PRC-QUALITY-ANOMALY.md"] = procedure_quality()

    for folder in ("equipment-manual", "work-standard", "defect-guide", "procedure"):
        (OUT / folder).mkdir(parents=True, exist_ok=True)
        for old in (OUT / folder).glob("*.md"):
            if old not in docs:
                old.unlink()
    for path, text in docs.items():
        # 출처는 공개 저장소의 이 파일이다. 에이전트가 답에 다는 주소다
        url = f"{SOURCE_URL_BASE}/{path.relative_to(ROOT).as_posix()}"
        text = text.replace("\n---\n", f"\nsource_url: {url}\n---\n", 1)
        path.write_text(text.rstrip() + "\n")
    print(f"{len(docs)} documents → {OUT}")


if __name__ == "__main__":
    write_all()
