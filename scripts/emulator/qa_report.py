"""Builds the visual-QA report of an emulator run: resumo.txt, contact sheets and index.html.

Input: <out>/steps.tsv written by scenarios.sh, one line per step:
  scenario <TAB> n <TAB> step <TAB> result (OK|FALHOU|PULADO) <TAB> expected text <TAB> text read on screen
and <out>/shots/<scenario>/<NN>-<step>.png, <out>/video/<scenario>-<i>.mp4.
Stdlib only (the runner has no Pillow).
Usage: qa_report.py <out-dir> [title]
"""
import html
import os
import struct
import sys
import zlib

SHEET_MAX_WIDTH = 1600
THUMB_COLS = 6


def parse_steps(text):
    """Ordered {scenario: [step dict]} from steps.tsv text."""
    out = {}
    for line in text.splitlines():
        p = line.split("\t")
        if len(p) < 4:
            continue
        p += [""] * (6 - len(p))
        out.setdefault(p[0], []).append(
            {"n": p[1], "step": p[2], "result": p[3], "expected": p[4], "read": p[5]})
    return out


def mark(result):
    return {"OK": "✓", "FALHOU": "✗"}.get(result, "-")


def resumo(scenarios):
    """Plain text for the QA: step, ✓/✗, text read. Failures first in the header."""
    failed = [(s, st["step"]) for s, steps in scenarios.items() for st in steps if st["result"] == "FALHOU"]
    lines = ["RESULTADO: " + ("TUDO OK" if not failed else "%d passo(s) falharam" % len(failed))]
    for s, step in failed:
        lines.append("  ✗ %s / %s" % (s, step))
    for s, steps in scenarios.items():
        lines.append("")
        lines.append("== %s ==" % s)
        for st in steps:
            row = "%s %s %s" % (mark(st["result"]), st["n"], st["step"])
            if st["expected"]:
                row += " | esperado: %s" % st["expected"]
            if st["read"]:
                row += " | lido: %s" % st["read"]
            lines.append(row)
    return "\n".join(lines) + "\n"


def decode_png(data):
    """(width, height, rows of RGB bytes) for a non-interlaced 8-bit RGB/RGBA PNG."""
    if data[:8] != b"\x89PNG\r\n\x1a\n":
        raise ValueError("not a PNG")
    pos, idat, w = 8, b"", None
    while pos < len(data):
        n, tag = struct.unpack_from(">I4s", data, pos)
        body = data[pos + 8:pos + 8 + n]
        pos += 12 + n
        if tag == b"IHDR":
            w, h, depth, ctype, _, _, inter = struct.unpack(">IIBBBBB", body)
            if depth != 8 or ctype not in (2, 6) or inter:
                raise ValueError("unsupported PNG (need 8-bit RGB/RGBA, not interlaced)")
        elif tag == b"IDAT":
            idat += body
    bpp = 3 if ctype == 2 else 4
    raw, stride = zlib.decompress(idat), w * bpp
    rows, prev = [], bytearray(stride)
    for y in range(h):
        base = y * (stride + 1)
        f, cur = raw[base], bytearray(raw[base + 1:base + 1 + stride])
        for i in range(stride):
            a = cur[i - bpp] if i >= bpp else 0
            b, c = prev[i], (prev[i - bpp] if i >= bpp else 0)
            if f == 1:
                cur[i] = (cur[i] + a) & 255
            elif f == 2:
                cur[i] = (cur[i] + b) & 255
            elif f == 3:
                cur[i] = (cur[i] + (a + b) // 2) & 255
            elif f == 4:
                pa, pb, pc = abs(b - c), abs(a - c), abs(a + b - 2 * c)
                pr = a if pa <= pb and pa <= pc else (b if pb <= pc else c)
                cur[i] = (cur[i] + pr) & 255
        prev = cur
        rows.append(bytes(cur) if bpp == 3 else b"".join(bytes(cur[i:i + 3]) for i in range(0, stride, 4)))
    return w, h, rows


def encode_png(w, h, rows):
    def chunk(tag, d):
        return struct.pack(">I", len(d)) + tag + d + struct.pack(">I", zlib.crc32(tag + d))
    body = b"".join(b"\x00" + r for r in rows)
    return (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 2, 0, 0, 0))
            + chunk(b"IDAT", zlib.compress(body, 6)) + chunk(b"IEND", b""))


def contact_sheet(pngs, cols=THUMB_COLS, max_width=SHEET_MAX_WIDTH, gap=4):
    """One PNG with all screenshots as a grid, at most `max_width` px wide. None for no input."""
    imgs = [decode_png(p) for p in pngs]
    if not imgs:
        return None
    cols = min(cols, len(imgs))
    tw = (max_width - gap * (cols + 1)) // cols
    th = tw * imgs[0][1] // imgs[0][0]
    nrows = -(-len(imgs) // cols)
    W, H = cols * tw + gap * (cols + 1), nrows * th + gap * (nrows + 1)
    canvas = [bytearray(b"\x40" * (W * 3)) for _ in range(H)]
    for k, (w, h, rows) in enumerate(imgs):
        ox, oy = gap + (k % cols) * (tw + gap), gap + (k // cols) * (th + gap)
        for y in range(th):
            src = rows[min(h - 1, y * h // th)]
            line = canvas[oy + y]
            for x in range(tw):
                sx = min(w - 1, x * w // tw) * 3
                line[(ox + x) * 3:(ox + x) * 3 + 3] = src[sx:sx + 3]
    return encode_png(W, H, [bytes(r) for r in canvas])


def index_html(scenarios, files, title):
    """Static page. `files(scenario)` -> (shots, videos) relative paths."""
    e = html.escape
    parts = ["<!doctype html><meta charset=utf-8><title>%s</title>" % e(title),
             "<style>body{font:14px sans-serif;margin:1em}img{width:160px;margin:2px;border:1px solid #888}"
             ".bad{color:#b00}.ok{color:#080}video{width:240px}</style>",
             "<h1>%s</h1><p><a href=resumo.txt>resumo.txt</a></p>" % e(title)]
    for s, steps in scenarios.items():
        shots, videos = files(s)
        bad = any(st["result"] == "FALHOU" for st in steps)
        parts.append("<h2 class=%s>%s %s</h2>" % ("bad" if bad else "ok", "✗" if bad else "✓", e(s)))
        if shots:
            parts.append("<p><a href=\"contact-%s.png\">folha de contato</a></p>" % e(s))
        parts.append("<ul>")
        for st in steps:
            parts.append("<li class=%s>%s %s %s<br><small>%s</small></li>" % (
                "ok" if st["result"] == "OK" else "bad", mark(st["result"]), st["n"], e(st["step"]),
                e(st["read"][:200])))
        parts.append("</ul>")
        parts.extend("<a href=\"%s\"><img src=\"%s\" loading=lazy></a>" % (e(p), e(p)) for p in shots)
        parts.extend("<p><video controls preload=none src=\"%s\"></video> %s</p>" % (e(v), e(v)) for v in videos)
    return "\n".join(parts) + "\n"


def _read_bytes(path):
    with open(path, "rb") as f:
        return f.read()


def build(out, title="Emulador QA"):
    with open(os.path.join(out, "steps.tsv"), encoding="utf-8", errors="replace") as f:
        scenarios = parse_steps(f.read())

    def files(s):
        sd, vd = os.path.join(out, "shots", s), os.path.join(out, "video")
        shots = sorted("shots/%s/%s" % (s, n) for n in os.listdir(sd)) if os.path.isdir(sd) else []
        videos = sorted("video/%s" % n for n in os.listdir(vd) if n.startswith(s + "-")) if os.path.isdir(vd) else []
        return shots, videos

    for s in scenarios:
        shots, _ = files(s)
        try:
            sheet = contact_sheet([_read_bytes(os.path.join(out, p)) for p in shots])
        except (ValueError, zlib.error) as err:
            print("contact sheet of %s skipped: %s" % (s, err))
            sheet = None
        if sheet:
            with open(os.path.join(out, "contact-%s.png" % s), "wb") as f:
                f.write(sheet)
    with open(os.path.join(out, "resumo.txt"), "w", encoding="utf-8") as f:
        f.write(resumo(scenarios))
    with open(os.path.join(out, "index.html"), "w", encoding="utf-8") as f:
        f.write(index_html(scenarios, files, title))
    return scenarios


if __name__ == "__main__":
    build(sys.argv[1], sys.argv[2] if len(sys.argv) > 2 else "Emulador QA")
