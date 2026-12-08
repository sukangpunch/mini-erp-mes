"""화이트보드 "mini-erp-mes 아키텍처 네 장"의 그림을 장마다 SVG 한 장으로 그린다.

board.json 은 보드에 있는 카드(상자, 묶음 틀, 글, 선)를 좌표 그대로 옮긴 것이다. 보드의 설명 글과
"펜으로 표시해 주세요" 같은 안내는 문서 쪽에 글로 있으므로 넣지 않았다. 보드를 고치면 board.json 을
고치고 이 스크립트를 다시 돌린다.

    python3 -I docs/design/architecture/render_board.py
"""

import json
import re
from pathlib import Path
from xml.sax.saxutils import escape

HERE = Path(__file__).resolve().parent

# 장마다 보드에서 차지하는 세로 범위
CHAPTERS = {
    "chapter-1": (0, 1100),
    "chapter-2": (1100, 3100),
    "chapter-3": (3100, 4540),
    "chapter-4": (4540, 6400),
}

FONT = "Pretendard, 'Apple SD Gothic Neo', 'Noto Sans KR', 'Malgun Gothic', sans-serif"
SIZES = {"title": 34, "large": 24, "body": 17, "small": 14.5}
LINE = 1.45
PAD = 14
MARGIN = 40
INK = "#2b2b2b"
MUTED = "#666"
COLORS = {
    "white": ("#fafafa", "#b8b8b8"),
    "blue": ("#eaf1fd", "#6f97d8"),
    "yellow": ("#fff7dc", "#d9b54a"),
}


def char_width(ch, size):
    """글자 폭을 어림한다. 한글과 넓은 기호는 글자 크기만큼, 나머지 영문과 숫자는 그 절반 남짓이다."""
    if ord(ch) > 0x2E80 or ch in "→−×÷·":
        return size * 1.0
    if ch in "ilI.,:;|'!() ":
        return size * 0.32
    if ch.isupper() or ch in "mwMW@%":
        return size * 0.68
    return size * 0.56


def wrap(text, size, width):
    """한 줄을 폭에 맞춰 낱말 단위로 꺾는다. 낱말 하나가 폭을 넘으면 글자 단위로 꺾는다."""
    lines, current, used = [], "", 0.0
    for word in re.split(r"(\s+)", text):
        if not word:
            continue
        w = sum(char_width(c, size) for c in word)
        if used + w <= width or not current.strip():
            if w > width and not current.strip():
                for c in word:
                    cw = char_width(c, size)
                    if used + cw > width and current:
                        lines.append(current)
                        current, used = "", 0.0
                    current += c
                    used += cw
                continue
            current += word
            used += w
        else:
            lines.append(current.rstrip())
            current, used = "", 0.0
            # 새 줄에서도 폭을 넘는 낱말은 글자 단위로 꺾는다
            for c in word.lstrip():
                cw = char_width(c, size)
                if used + cw > width and current:
                    lines.append(current)
                    current, used = "", 0.0
                current += c
                used += cw
    if current.strip():
        lines.append(current.rstrip())
    return lines


def runs(line):
    """**굵게**를 나눠 (글, 굵은가)의 목록으로 돌려준다."""
    parts = re.split(r"(\*\*[^*]+\*\*)", line)
    return [(p[2:-2], True) if p.startswith("**") else (p, False) for p in parts if p]


def layout(text, size, width):
    """마크다운 조각(굵게, '- ' 목록)을 꺾인 줄의 목록으로 바꾼다. 줄마다 (들여쓰기, [(글, 굵은가)])."""
    out = []
    for raw in text.split("\n"):
        indent = 0
        if raw.startswith("- "):
            raw = "• " + raw[2:]
            indent = size * 0.9
        # 굵은 표시를 떼고 꺾은 뒤 다시 굵은 구간을 입힌다
        plain = raw.replace("**", "")
        bold = set()
        pos = 0
        for piece, is_bold in runs(raw):
            if is_bold:
                bold.update(range(pos, pos + len(piece)))
            pos += len(piece)
        offset = 0
        for i, line in enumerate(wrap(plain, size, width - indent)):
            start = plain.index(line, offset)
            offset = start + len(line)
            pieces, buf, cur = [], "", None
            for k, ch in enumerate(line):
                b = (start + k) in bold
                if cur is not None and b != cur:
                    pieces.append((buf, cur))
                    buf = ""
                buf += ch
                cur = b
            if buf:
                pieces.append((buf, cur))
            out.append((indent if i else 0, pieces))
    return out


def text_svg(x, y, lines, size, anchor="start"):
    parts = []
    for i, (indent, pieces) in enumerate(lines):
        spans = "".join(
            f'<tspan font-weight="{700 if b else 400}">{escape(t)}</tspan>' for t, b in pieces
        )
        parts.append(
            f'<text x="{x + indent:.1f}" y="{y + i * size * LINE:.1f}" font-size="{size}" '
            f'text-anchor="{anchor}" xml:space="preserve">{spans}</text>'
        )
    return "\n".join(parts)


def box(el):
    return el["x"], el["y"], el["w"], el["h"]


def side_point(el, side):
    x, y, w, h = box(el)
    return {
        "left": (x, y + h / 2),
        "right": (x + w, y + h / 2),
        "top": (x + w / 2, y),
        "bottom": (x + w / 2, y + h),
    }[side]


def route(a, b, fs, ts, bends):
    """선이 지나는 점들. 보드처럼 가로와 세로로만 꺾는다."""
    if bends:
        # ["v", n]: 출발 상자 가운데에서 세로로 n 만큼 떨어진 높이를 지나 도착 상자로 간다
        _, dy = bends
        ax, ay, aw, ah = box(a)
        bx, by, bw, bh = box(b)
        level = ay + ah / 2 + dy
        start = (ax + aw / 2, ay if dy < 0 else ay + ah)
        end = (bx + bw / 2, by if dy < 0 else by + bh)
        return [start, (start[0], level), (end[0], level), end]
    p, q = side_point(a, fs), side_point(b, ts)
    horizontal = ("left", "right")
    if fs in horizontal and ts in horizontal:
        mx = (p[0] + q[0]) / 2
        return [p, (mx, p[1]), (mx, q[1]), q] if abs(p[1] - q[1]) > 1 else [p, q]
    if fs not in horizontal and ts not in horizontal:
        my = (p[1] + q[1]) / 2
        return [p, (p[0], my), (q[0], my), q] if abs(p[0] - q[0]) > 1 else [p, q]
    if fs in horizontal:
        return [p, (q[0], p[1]), q]
    return [p, (p[0], q[1]), q]


def arrow_svg(el, by_id):
    a, b = by_id[el["from"]], by_id[el["to"]]
    pts = route(a, b, el.get("fromSide"), el.get("toSide"), el.get("bends"))
    d = "M " + " L ".join(f"{x:.1f} {y:.1f}" for x, y in pts)
    dash = ' stroke-dasharray="7 6"' if el.get("dash") else ""
    start = ' marker-start="url(#head-start)"' if el.get("head") == "both" else ""
    out = [f'<path d="{d}" fill="none" stroke="{INK}" stroke-width="1.6"{dash}{start} marker-end="url(#head)"/>']
    label = el.get("label")
    if label:
        # 가장 긴 토막의 가운데에 글을 놓는다
        seg = max(zip(pts, pts[1:]), key=lambda s: abs(s[0][0] - s[1][0]) + abs(s[0][1] - s[1][1]))
        cx, cy = (seg[0][0] + seg[1][0]) / 2, (seg[0][1] + seg[1][1]) / 2
        size = SIZES["small"]
        lines = layout(label, size, 240)
        widest = max(sum(char_width(c, size) for t, _ in p for c in t) for _, p in lines)
        h = len(lines) * size * LINE
        out.append(
            f'<rect x="{cx - widest / 2 - 6:.1f}" y="{cy - h / 2 - 3:.1f}" width="{widest + 12:.1f}" '
            f'height="{h + 6:.1f}" rx="4" fill="#fff" opacity="0.95"/>'
        )
        out.append(f'<g fill="{MUTED}">' + text_svg(cx, cy - h / 2 + size * 1.05, lines, size, "middle") + "</g>")
    return "\n".join(out)


def shape_svg(el):
    x, y, w, h = box(el)
    fill, stroke = ("#fff", INK) if not el.get("hollow") else ("none", INK)
    dash = ' stroke-dasharray="6 5"' if el.get("hollow") else ""
    out = []
    if el.get("kind") == "database":
        ry = 14
        out.append(
            f'<path d="M {x} {y + ry} A {w / 2} {ry} 0 0 1 {x + w} {y + ry} L {x + w} {y + h - ry} '
            f'A {w / 2} {ry} 0 0 1 {x} {y + h - ry} Z" fill="{fill}" stroke="{stroke}" stroke-width="1.4"/>'
        )
        out.append(
            f'<path d="M {x} {y + ry} A {w / 2} {ry} 0 0 0 {x + w} {y + ry}" fill="none" stroke="{stroke}" stroke-width="1.4"/>'
        )
        top = y + ry * 2
        inner_h = h - ry * 3
    else:
        out.append(
            f'<rect x="{x}" y="{y}" width="{w}" height="{h}" rx="10" fill="{fill}" stroke="{stroke}" stroke-width="1.4"{dash}/>'
        )
        top, inner_h = y, h
    size = SIZES[el.get("size", "body")]
    left = el.get("textAlign") == "left"
    lines = layout(el["text"], size, w - PAD * 2)
    block = len(lines) * size * LINE
    if block > inner_h - PAD:
        print(f"  {el['id']}: 글이 상자보다 깁니다 ({block:.0f} > {inner_h - PAD:.0f})")
    first = top + max(PAD, (inner_h - block) / 2) + size * 1.0
    if left:
        out.append(f'<g fill="{INK}">' + text_svg(x + PAD, first, lines, size) + "</g>")
    else:
        out.append(f'<g fill="{INK}">' + text_svg(x + w / 2, first, lines, size, "middle") + "</g>")
    return "\n".join(out)


def container_svg(el):
    x, y, w, h = box(el)
    fill, stroke = COLORS[el.get("color", "white")]
    return (
        f'<rect x="{x}" y="{y}" width="{w}" height="{h}" rx="14" fill="{fill}" stroke="{stroke}" stroke-width="1.4"/>\n'
        f'<text x="{x + 6}" y="{y - 9}" font-size="{SIZES["body"]}" font-weight="700" fill="{MUTED}">{escape(el["text"])}</text>'
    )


def free_text_svg(el):
    size = SIZES[el.get("size", "body")]
    lines = layout(el["text"], size, el.get("wrap", 2000))
    return f'<g fill="{INK}">' + text_svg(el["x"], el["y"] + size, lines, size) + "</g>"


def bounds(elements, by_id):
    xs, ys = [], []
    for el in elements:
        if el["type"] == "arrow":
            for x, y in route(by_id[el["from"]], by_id[el["to"]], el.get("fromSide"), el.get("toSide"), el.get("bends")):
                xs.append(x)
                ys.append(y)
        elif el["type"] == "text":
            size = SIZES[el.get("size", "body")]
            # 그릴 때와 같이 꺾은 줄로 잰다. 한 줄로 재면 아래쪽 줄이 그림 밖으로 잘린다
            lines = layout(el["text"], size, el.get("wrap", 2000))
            widest = max((indent + sum(char_width(c, size) for t, _ in pieces for c in t) for indent, pieces in lines), default=0)
            xs += [el["x"], el["x"] + widest]
            ys += [el["y"], el["y"] + max(len(lines), 1) * size * LINE]
        else:
            xs += [el["x"], el["x"] + el["w"]]
            ys += [el["y"] - (SIZES["body"] * 2 if el["type"] == "container" else 0), el["y"] + el["h"]]
    return min(xs), min(ys), max(xs), max(ys)


def render(elements, by_id):
    x0, y0, x1, y1 = bounds(elements, by_id)
    x0, y0 = x0 - MARGIN, y0 - MARGIN
    w, h = x1 - x0 + MARGIN, y1 - y0 + MARGIN
    order = {"container": 0, "shape": 1, "text": 1, "arrow": 2}
    body = []
    for el in sorted(elements, key=lambda e: order[e["type"]]):
        if el["type"] == "container":
            body.append(container_svg(el))
        elif el["type"] == "shape":
            body.append(shape_svg(el))
        elif el["type"] == "text":
            body.append(free_text_svg(el))
        else:
            body.append(arrow_svg(el, by_id))
    head = (
        '<defs>'
        f'<marker id="head" viewBox="0 0 10 10" refX="9" refY="5" markerWidth="8" markerHeight="8" orient="auto">'
        f'<path d="M 0 0 L 10 5 L 0 10 z" fill="{INK}"/></marker>'
        f'<marker id="head-start" viewBox="0 0 10 10" refX="1" refY="5" markerWidth="8" markerHeight="8" orient="auto">'
        f'<path d="M 10 0 L 0 5 L 10 10 z" fill="{INK}"/></marker>'
        '</defs>'
    )
    return (
        f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="{x0:.0f} {y0:.0f} {w:.0f} {h:.0f}" '
        f'width="{w:.0f}" height="{h:.0f}" font-family="{FONT}">\n'
        f'<rect x="{x0:.0f}" y="{y0:.0f}" width="{w:.0f}" height="{h:.0f}" fill="#fff"/>\n'
        f"{head}\n" + "\n".join(body) + "\n</svg>\n"
    )


def main():
    elements = json.loads((HERE / "board.json").read_text(encoding="utf-8"))
    by_id = {el["id"]: el for el in elements}

    def top(el):
        return by_id[el["from"]]["y"] if el["type"] == "arrow" else el["y"]

    for name, (lo, hi) in CHAPTERS.items():
        part = [el for el in elements if lo <= top(el) < hi]
        (HERE / f"{name}.svg").write_text(render(part, by_id), encoding="utf-8")
        print(f"{name}.svg: 요소 {len(part)}개")


if __name__ == "__main__":
    main()
