"""Helpers to read a `uiautomator dump` and compute tap coordinates."""
import re
import sys
import xml.etree.ElementTree as ET

_BOUNDS = re.compile(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]")


def _rect(node):
    m = _BOUNDS.match(node.get("bounds", ""))
    return tuple(int(g) for g in m.groups()) if m else None


def find_center(xml, text, exact=False):
    """Center of the first node whose text or content-desc contains `text`.

    The match ignores case: the UI may render labels in upper case ("INÍCIO").
    With `exact`, the whole text or content-desc must equal `text`.
    """
    needle = text.casefold()
    for node in ET.fromstring(xml).iter("node"):
        r = _rect(node)
        if not r:
            continue
        fields = (node.get("text", ""), node.get("content-desc", ""))
        if exact:
            hit = any(f.casefold() == needle for f in fields)
        else:
            hit = needle in "\n".join(fields).casefold()
        if hit:
            return ((r[0] + r[2]) // 2, (r[1] + r[3]) // 2)
    return None


def texts(xml):
    """Sorted unique texts and content-descs on screen (to detect UI changes)."""
    out = set()
    for node in ET.fromstring(xml).iter("node"):
        for k in ("text", "content-desc"):
            if node.get(k):
                out.add(node.get(k))
    return sorted(out)


def has_squares(xml):
    """True when all 64 square names (a1..h8) are exposed as content-desc."""
    names = {n.get("content-desc") for n in ET.fromstring(xml).iter("node")}
    return all(f"{f}{r}" in names for f in "abcdefgh" for r in "12345678")


def region_digest(raw, rect):
    """MD5 of a rectangle of a raw `screencap` (RGBA; header = w, h, [format, ...])."""
    import hashlib
    import struct
    w, h = struct.unpack_from("<II", raw, 0)
    header = len(raw) - w * h * 4
    if header < 8 or header > 64:
        raise ValueError("not a raw screencap")
    x0, y0, x1, y1 = rect
    md5 = hashlib.md5()
    for y in range(max(y0, 0), min(y1, h)):
        start = header + (y * w + max(x0, 0)) * 4
        md5.update(raw[start:start + (min(x1, w) - max(x0, 0)) * 4])
    return md5.hexdigest()


def board_rect(xml, min_frac=0.0):
    """Largest roughly square node: the chess board.

    `min_frac` rejects squares narrower than that fraction of the screen width, so a
    card or an icon on a non-board screen is not mistaken for the board.
    """
    nodes = [_rect(n) for n in ET.fromstring(xml).iter("node")]
    nodes = [r for r in nodes if r]
    screen_w = max((r[2] for r in nodes), default=0)
    best, best_w = None, 0
    for r in nodes:
        w, h = r[2] - r[0], r[3] - r[1]
        if w > 0 and abs(w - h) <= 0.04 * w and w > best_w and w >= min_frac * screen_w:
            best, best_w = r, w
    return best


def square_center(rect, square):
    """Center of an algebraic square, white at the bottom."""
    x0, y0, x1, y1 = rect
    size = (x1 - x0) / 8
    col, row = ord(square[0]) - ord("a"), 8 - int(square[1])
    return (int(x0 + col * size + size / 2), int(y0 + row * size + size / 2))


if __name__ == "__main__":
    # usage: uidump.py text|exact <xml> <label> | board <xml> [min_frac] | square <xml> <sq>
    #        | squares <xml> | texts <xml> | digest <raw> <x0> <y0> <x1> <y1>
    cmd = sys.argv[1]
    if cmd == "digest":
        print(region_digest(open(sys.argv[2], "rb").read(), tuple(int(v) for v in sys.argv[3:7])))
        sys.exit(0)
    xml = open(sys.argv[2], encoding="utf-8").read()
    if cmd in ("text", "exact"):
        res = find_center(xml, sys.argv[3], exact=cmd == "exact")
    elif cmd == "board":
        res = board_rect(xml, float(sys.argv[3]) if len(sys.argv) > 3 else 0.0)
    elif cmd == "squares":
        res = () if has_squares(xml) else None
    elif cmd == "texts":
        res = texts(xml)
    else:
        rect = board_rect(xml, 0.6)
        res = square_center(rect, sys.argv[3]) if rect else None
    if res is None:
        sys.exit(1)
    if cmd == "texts":
        print("\n".join(res))
    else:
        print(*res)
