"""법령 넷의 지금 시행 중인 판을 받아 공통 모양의 마크다운으로 core/documents/law/ 에 쓴다(#215).

사용: python3 -I core/db/document-sources/fetch_laws.py .

- 국가법령정보 공동활용 Open API 를 쓴다. 인증키(OC)는 core/db/document-sources/law-local.yml 의 `oc:` 에서 읽고,
  화면과 결과 파일 어디에도 남기지 않는다. 이 파일은 .gitignore 에 들어 있다.
- 지금 시행 중인 판만 둔다(2026-12-27에 사용자가 정함). 시행일 목록(target=eflaw)에서 현행연혁코드가 '현행'인 판의
  법령일련번호(MST)로 본문 XML 을 받는다. 그 판에서 시행일이 오늘보다 늦은 조문은 앞 판의 조문으로 바꾼다.
- 조문 하나가 절(`## `) 하나다. 장, 절 제목(전문)은 다음 조문들의 첫 줄에 붙인다. 삭제된 조문과 부칙은 넣지 않는다.
  항 끝의 개정 표시(<개정 2018.3.20> 같은 것)는 법령 본문이 아니라 편집 표시라 지운다.
- 호출은 법령마다 목록 한 번과 본문 한 번이다. 짧은 시간에 몰아 부르지 않는다.
"""

import pathlib
import re
import sys
import time
import urllib.parse
import urllib.request
import xml.etree.ElementTree as ET
from datetime import date

ROOT = pathlib.Path(sys.argv[1] if len(sys.argv) > 1 else ".")
OUT = ROOT / "core" / "documents" / "law"
KEY_FILE = ROOT / "core" / "db" / "document-sources" / "law-local.yml"
API = "https://www.law.go.kr/DRF"

# (문서 코드, 법령 이름). 코드는 주소와 파일 이름에 쓰려고 영어로 짓는다
LAWS = [
    ("LAW-OSH-ACT", "산업안전보건법"),
    ("LAW-OSH-STANDARDS-RULE", "산업안전보건기준에 관한 규칙"),
    ("LAW-LABOR-STANDARDS-ACT", "근로기준법"),
    ("LAW-SUBCONTRACT-ACT", "하도급거래 공정화에 관한 법률"),
]
EDIT_MARK = re.compile(r"\s*<(?:개정|신설|전문개정|본조신설|제목개정|종전)[^>]*>")


def oc() -> str:
    m = re.search(r"^oc:\s*(\S+)", KEY_FILE.read_text(), re.MULTILINE)
    if not m or m.group(1).startswith("여기에"):
        sys.exit(f"{KEY_FILE} 에 oc 값이 없습니다")
    return m.group(1)


def get(path: str, **params) -> bytes:
    url = f"{API}/{path}?" + urllib.parse.urlencode(
        {"OC": oc(), "type": "XML", **params}
    )
    with urllib.request.urlopen(url, timeout=60) as r:
        body = r.read()
    time.sleep(1)
    return body


def versions(name: str) -> list[tuple[str, str, str]]:
    """시행일 목록의 (현행연혁코드, MST, 시행일). 같은 법령의 판만."""
    root = ET.fromstring(get("lawSearch.do", target="eflaw", query=name, display=100))
    return [
        (
            law.findtext("현행연혁코드"),
            law.findtext("법령일련번호"),
            law.findtext("시행일자"),
        )
        for law in root.iter("law")
        if law.findtext("법령명한글") == name
    ]


def article_no(unit: ET.Element) -> str:
    return f"{unit.findtext('조문번호')}-{unit.findtext('조문가지번호') or '0'}"


def in_force_units(
    name: str, today: str
) -> tuple[str, str, list[ET.Element], ET.Element, str]:
    """지금 시행 중인 조문들.

    현행 판이라도 조문마다 시행일이 다를 수 있다(일부 조문만 먼저 시행). 본문 조회는 판 단위라서,
    현행 판의 조문 가운데 시행일이 오늘보다 늦은 것은 바로 앞의 판(시행일이 오늘 이전인 다른 판)에서 가져온다.
    """
    vs = versions(name)
    current = next((v for v in vs if v[0] == "현행"), None)
    if not current:
        sys.exit(f"{name} 의 현행 판을 찾지 못했습니다")
    _, mst, effective = current
    root = ET.fromstring(get("lawService.do", target="law", MST=mst))
    units = root.find("조문").findall("조문단위")
    later = [
        u
        for u in units
        if (u.findtext("조문시행일자") or "0") > today
        and u.findtext("조문여부") == "조문"
    ]
    note = ""
    if later:
        prev = max((v for v in vs if v[1] != mst and v[2] <= today), key=lambda v: v[2])
        prev_units = {
            article_no(u): u
            for u in ET.fromstring(get("lawService.do", target="law", MST=prev[1]))
            .find("조문")
            .findall("조문단위")
            if u.findtext("조문여부") == "조문"
        }
        # 앞 판에 없는 조문은 새로 생겨 아직 시행 전이므로 넣지 않는다
        units = [
            prev_units[article_no(u)] if u in later else u
            for u in units
            if u not in later or article_no(u) in prev_units
        ]
        note = f" 시행 전인 조문 {len(later)}개는 앞 판(법령일련번호 {prev[1]}, {prev[2][:4]}-{prev[2][4:6]}-{prev[2][6:]} 시행)의 조문을 넣었습니다."
        print(
            f"  {name}: 시행 전 조문 {len(later)}개는 앞 판(MST {prev[1]}, {prev[2]} 시행)에서 가져옴"
        )
    return mst, effective, units, root, note


def clean(text: str | None) -> str:
    return EDIT_MARK.sub("", (text or "").strip())


def article_text(unit: ET.Element) -> list[str]:
    lines = []
    head = clean(unit.findtext("조문내용"))
    for para in unit.findall("항"):
        body = clean(para.findtext("항내용"))
        if body:
            lines.append(body)
        for item in para.findall("호"):
            lines.append(clean(item.findtext("호내용")))
            lines += [
                "  " + clean(sub.findtext("목내용")) for sub in item.findall("목")
            ]
    if not lines:
        # 항이 없는 조문은 조문내용이 곧 본문이다. 제목 부분은 절 이름에 있으므로 떼어 낸다
        lines.append(re.sub(r"^제\d+조(?:의\d+)?\([^)]*\)\s*", "", head))
    return [l for l in lines if l]


def to_markdown(
    code: str,
    name: str,
    mst: str,
    effective: str,
    units: list[ET.Element],
    root: ET.Element,
    note: str = "",
) -> str:
    info = root.find("기본정보")
    date = f"{effective[:4]}-{effective[4:6]}-{effective[6:]}"
    out = [
        "---",
        f"document_code: {code}",
        "document_type: LAW",
        f"title: {name}",
        f"effective_date: {date}",
        f"source_url: https://www.law.go.kr/법령/{urllib.parse.quote(name)}",
        "---",
        "",
        (
            f"> 국가법령정보센터의 현행 법령입니다. {info.findtext('법종구분')} 제{info.findtext('공포번호')}호, "
            f"{date} 시행. 법령일련번호 {mst}. 개정 표시는 지웠고 부칙은 넣지 않았습니다.{note}"
        ),
        "",
        f"# {name}",
        "",
    ]
    chapter = ""
    for unit in units:
        if unit.findtext("조문여부") == "전문":
            chapter = clean(unit.findtext("조문내용"))
            continue
        head = clean(unit.findtext("조문내용"))
        if (
            not head
            or re.search(r"^제\d+조(?:의\d+)?\s*삭제", head)
            or "삭제" == clean(unit.findtext("조문제목"))
        ):
            continue
        label = re.match(r"^(제\d+조(?:의\d+)?(?:\([^)]*\))?)", head)
        title = label.group(1) if label else head[:40]
        body = article_text(unit)
        if body == [""] or not body:
            continue
        out.append(f"## {title}")
        out.append("")
        if chapter:
            out.append(f"[{chapter}]")
            out.append("")
        out += [l for l in body]
        out.append("")
    return "\n".join(out).rstrip() + "\n"


def main() -> None:
    OUT.mkdir(parents=True, exist_ok=True)
    today = date.today().strftime("%Y%m%d")
    keep = set()
    for code, name in LAWS:
        mst, effective, units, root, note = in_force_units(name, today)
        text = to_markdown(code, name, mst, effective, units, root, note)
        path = OUT / f"{code}.md"
        path.write_text(text)
        keep.add(path)
        print(
            f"{code}: {name} 시행 {effective}, 조문 {text.count(chr(10) + '## ')}개, {len(text)}자"
        )
    for old in OUT.glob("*.md"):
        if old not in keep:
            old.unlink()


if __name__ == "__main__":
    main()
