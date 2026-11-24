"""Helpers to read a `uiautomator dump` and compute tap coordinates."""
import re
import sys
import xml.etree.ElementTree as ET

_BOUNDS = re.compile(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]")


class EmptyDump(ValueError):
    """The `uiautomator dump` left an empty or truncated ui.xml (it fails now and then)."""


def _root(xml):
    if not xml.strip():
        raise EmptyDump("ui.xml vazio")
    try:
        return ET.fromstring(xml)
    except ET.ParseError as e:
        raise EmptyDump(f"ui.xml inválido: {e}") from e


def is_valid(xml):
    """True when `xml` parses and holds a hierarchy (a failed dump is empty or truncated)."""
    try:
        return _root(xml).tag == "hierarchy"
    except EmptyDump:
        return False


def _rect(node):
    m = _BOUNDS.match(node.get("bounds", ""))
    return tuple(int(g) for g in m.groups()) if m else None


def find_center(xml, text, exact=False, lowest=False):
    """Center of the first node whose text or content-desc contains `text`.

    The match ignores case: the UI may render labels in upper case ("INÍCIO").
    With `exact`, the whole text or content-desc must equal `text`.
    With `lowest`, the match lowest on screen wins (the tab bar, not a title with the same word).
    """
    needle = text.casefold()
    best = None
    for node in _root(xml).iter("node"):
        r = _rect(node)
        if not r:
            continue
        fields = (node.get("text", ""), node.get("content-desc", ""))
        if exact:
            hit = any(f.casefold() == needle for f in fields)
        else:
            hit = needle in "\n".join(fields).casefold()
        if hit:
            c = ((r[0] + r[2]) // 2, (r[1] + r[3]) // 2)
            if not lowest:
                return c
            if best is None or c[1] > best[1]:
                best = c
    return best


def texts(xml):
    """Sorted unique texts and content-descs on screen (to detect UI changes)."""
    out = set()
    for node in _root(xml).iter("node"):
        for k in ("text", "content-desc"):
            if node.get(k):
                out.add(node.get(k))
    return sorted(out)


def has_squares(xml):
    """True when all 64 square names (a1..h8) are exposed as content-desc."""
    names = {n.get("content-desc") for n in _root(xml).iter("node")}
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
    nodes = [_rect(n) for n in _root(xml).iter("node")]
    nodes = [r for r in nodes if r]
    screen_w = max((r[2] for r in nodes), default=0)
    best, best_w = None, 0
    for r in nodes:
        w, h = r[2] - r[0], r[3] - r[1]
        if w > 0 and abs(w - h) <= 0.04 * w and w > best_w and w >= min_frac * screen_w:
            best, best_w = r, w
    return best


def square_center(rect, square, flip=False):
    """Center of an algebraic square: white at the bottom, or black at the bottom when `flip`."""
    x0, y0, x1, y1 = rect
    size = (x1 - x0) / 8
    col, row = ord(square[0]) - ord("a"), 8 - int(square[1])
    if flip:
        col, row = 7 - col, 7 - row
    return (int(x0 + col * size + size / 2), int(y0 + row * size + size / 2))


# Default board theme (dark squares). The free-play board is a Canvas without accessibility nodes,
# so it is located on the screenshot instead of the uiautomator tree.
BOARD_DARK = (181, 136, 99)


def _raw_info(raw):
    import struct
    w, h = struct.unpack_from("<II", raw, 0)
    header = len(raw) - w * h * 4
    if header < 8 or header > 64:
        raise ValueError("not a raw screencap")
    return w, h, header


def dark_fraction(raw, step=8, limit=24):
    """Share (0..1) of sampled pixels of a raw `screencap` whose R, G and B are all below `limit`: 1.0 is a black screen."""
    w, h, header = _raw_info(raw)
    dark = total = 0
    for y in range(0, h, step):
        for x in range(0, w, step):
            i = header + (y * w + x) * 4
            total += 1
            dark += raw[i] < limit and raw[i + 1] < limit and raw[i + 2] < limit
    return dark / total


def find_board_pixels(raw, tol=6, step=4, min_frac=0.6):
    """Bounding box (x0, y0, x1, y1) of the dark squares in a raw screencap, or None.

    a1 and h8 are dark, so the box of the dark squares is the whole board. The box must be
    roughly square and at least `min_frac` of the screen width, otherwise it is not a board.
    """
    w, h, header = _raw_info(raw)
    r0, g0, b0 = BOARD_DARK
    # Per sampled row: x of the dark pixels. A board row has 4 dark squares (about half the width
    # of the board); rows with only a few hits (an avatar with similar colors) are ignored.
    hits = {}
    for y in range(0, h, step):
        row = header + y * w * 4
        xs = [x for x in range(0, w, step)
              if abs(raw[row + x * 4] - r0) <= tol and abs(raw[row + x * 4 + 1] - g0) <= tol
              and abs(raw[row + x * 4 + 2] - b0) <= tol]
        if len(xs) * step >= min_frac * w * 0.25:
            hits[y] = xs
    x_min, y_min, x_max, y_max = w, h, -1, -1
    for y, xs in hits.items():
        x_min, x_max = min(x_min, xs[0]), max(x_max, xs[-1])
        y_min, y_max = min(y_min, y), max(y_max, y)
    if x_max < 0:
        return None
    bw, bh = x_max - x_min + step, y_max - y_min + step
    if bw < min_frac * w or abs(bw - bh) > 0.06 * bw:
        return None
    return (x_min, y_min, x_min + bw, y_min + bh)


def thumbnail_png(raw, step=3):
    """Downscaled (nearest neighbour) PNG of a raw screencap, stdlib only."""
    import struct
    import zlib
    w, h, header = _raw_info(raw)
    tw, th = w // step, h // step
    rows = bytearray()
    for y in range(th):
        rows.append(0)
        base = header + y * step * w * 4
        for x in range(tw):
            i = base + x * step * 4
            rows += raw[i:i + 3]

    def chunk(tag, data):
        body = tag + data
        return struct.pack(">I", len(data)) + body + struct.pack(">I", zlib.crc32(body))

    return (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", tw, th, 8, 2, 0, 0, 0))
            + chunk(b"IDAT", zlib.compress(bytes(rows), 9)) + chunk(b"IEND", b""))


if __name__ == "__main__":
    # usage: uidump.py text|exact|low <xml> <label> | board <xml> [min_frac] | square <xml> <sq>
    #        | squares <xml> | texts <xml> | boardpx <raw> | squarepx <x0> <y0> <x1> <y1> <sq> [flip] | thumb <raw> <png> | digest <raw> <x0> <y0> <x1> <y1>
    cmd = sys.argv[1]
    if cmd == "boardpx":
        rect = find_board_pixels(open(sys.argv[2], "rb").read())
        if rect is None:
            sys.exit(1)
        print(*rect)
        sys.exit(0)
    if cmd == "squarepx":  # squarepx <x0> <y0> <x1> <y1> <square>
        print(*square_center(tuple(int(v) for v in sys.argv[2:6]), sys.argv[6], flip=len(sys.argv) > 7 and sys.argv[7] == "flip"))
        sys.exit(0)
    if cmd == "thumb":
        open(sys.argv[3], "wb").write(thumbnail_png(open(sys.argv[2], "rb").read()))
        sys.exit(0)
    if cmd == "dark":
        print("%.3f" % dark_fraction(open(sys.argv[2], "rb").read()))
        sys.exit(0)
    if cmd == "digest":
        print(region_digest(open(sys.argv[2], "rb").read(), tuple(int(v) for v in sys.argv[3:7])))
        sys.exit(0)
    xml = open(sys.argv[2], encoding="utf-8").read()
    if cmd == "valid":
        sys.exit(0 if is_valid(xml) else 3)
    try:
        _root(xml)
    except EmptyDump as e:
        print(f"uidump: {e}", file=sys.stderr)
        sys.exit(3)  # not 1: "text not found" is a different answer from "no dump to look at"
    if cmd in ("text", "exact", "low"):
        res = find_center(xml, sys.argv[3], exact=cmd == "exact", lowest=cmd == "low")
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
