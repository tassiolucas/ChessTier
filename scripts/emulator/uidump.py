"""Helpers to read a `uiautomator dump` and compute tap coordinates."""
import re
import sys
import xml.etree.ElementTree as ET

_BOUNDS = re.compile(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]")


def _rect(node):
    m = _BOUNDS.match(node.get("bounds", ""))
    return tuple(int(g) for g in m.groups()) if m else None


def find_center(xml, text):
    """Center of the first node whose text or content-desc contains `text`.

    The match ignores case: the UI may render labels in upper case ("INÍCIO").
    """
    needle = text.casefold()
    for node in ET.fromstring(xml).iter("node"):
        label = node.get("text", "") + "\n" + node.get("content-desc", "")
        r = _rect(node)
        if r and needle in label.casefold():
            return ((r[0] + r[2]) // 2, (r[1] + r[3]) // 2)
    return None


def board_rect(xml):
    """Largest roughly square node: the chess board."""
    best, best_w = None, 0
    for node in ET.fromstring(xml).iter("node"):
        r = _rect(node)
        if not r:
            continue
        w, h = r[2] - r[0], r[3] - r[1]
        if w > 0 and abs(w - h) <= 0.04 * w and w > best_w:
            best, best_w = r, w
    return best


def square_center(rect, square):
    """Center of an algebraic square, white at the bottom."""
    x0, y0, x1, y1 = rect
    size = (x1 - x0) / 8
    col, row = ord(square[0]) - ord("a"), 8 - int(square[1])
    return (int(x0 + col * size + size / 2), int(y0 + row * size + size / 2))


if __name__ == "__main__":
    # usage: uidump.py text <xml> <label> | board <xml> | square <xml> <sq>
    cmd, xml = sys.argv[1], open(sys.argv[2], encoding="utf-8").read()
    if cmd == "text":
        res = find_center(xml, sys.argv[3])
    elif cmd == "board":
        res = board_rect(xml)
    else:
        res = square_center(board_rect(xml), sys.argv[3]) if board_rect(xml) else None
    if res is None:
        sys.exit(1)
    print(*res)
