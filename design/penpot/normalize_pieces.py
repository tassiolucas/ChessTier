"""Normalize black chess piece sizes in Penpot scene files.

For every artboard holding a 4-row piece grid, each black piece is paired with the
white piece of the same type (same column) and rescaled so that its visible
(alpha) bounding-box height matches the white one, bottom-aligned and centered
on the white piece's horizontal center.

Reads out/<slug>.orig.json (written by extract.mjs), always writes
out/<slug>.json plus new PNGs in out/img. Idempotent.

Usage: python normalize_pieces.py [--dry-run] [--page SLUG ...]
"""
import argparse, hashlib, json, os, shutil, sys
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "out")
TOLERANCE_PX = 1          # black and white pieces must end up with the same solid height (at 2x)
ALPHA_MIN = 10            # any visible pixel (used to keep the soft halo inside the tile)
CORE_MIN = 200            # solid body of the piece: ignores drop-shadow / halo baked in by the CSS filter
SLUGS = ["tabuleiros-ds", "chess-tier-design-system", "tela-de-jogo"]
LABELS = {6: ["K", "Q", "R", "B", "N", "P"], 8: ["R", "N", "B", "Q", "K", "B", "N", "R"]}


def alpha_bbox(im, threshold=CORE_MIN):
    mask = im.getchannel("A").point(lambda v: 255 if v > threshold else 0)
    return mask.getbbox()


def luminance(im):
    """Mean RGB of mostly-opaque pixels; used only to tell which row of a pair is white."""
    small = im.resize((33, 33))
    px = [p for p in small.get_flattened_data() if p[3] > 128]
    return sum(sum(p[:3]) for p in px) / (3 * len(px)) if px else 0.0


def load(file):
    return Image.open(os.path.join(OUT, file)).convert("RGBA")


def piece_grid(artboard):
    """Return (rows, cols) of square piece tiles, or None when layout is not a 4-row grid."""
    imgs = [n for n in artboard["nodes"] if n["type"] == "image" and n["w"] == n["h"]]
    sizes = {}
    for n in imgs:
        sizes[n["w"]] = sizes.get(n["w"], 0) + 1
    if not sizes:
        return None
    tile = max(sizes, key=sizes.get)
    tiles = [n for n in imgs if n["w"] == tile]
    if len(tiles) not in (24, 32):
        return None
    ys = sorted({round(n["y"]) for n in tiles})
    xs = sorted({round(n["x"]) for n in tiles})
    if len(ys) != 4 or len(xs) not in (6, 8) or len(tiles) != 4 * len(xs):
        return None
    rows = [sorted((n for n in tiles if round(n["y"]) == y), key=lambda n: n["x"]) for y in ys]
    return rows


def pairs_of(rows):
    """Yield (white_row, black_row) index pairs; None if colors don't fit the layout."""
    cols = len(rows[0])
    layout = [(0, 1), (2, 3)] if cols == 6 else [(0, 3), (1, 2)]
    lum = [sum(luminance(load(n["file"])) for n in r) / len(r) for r in rows]
    out = []
    for a, b in layout:
        if abs(lum[a] - lum[b]) < 15:
            return None
        out.append((a, b) if lum[a] > lum[b] else (b, a))
    return out


def fit_black(black_im, white_bb, black_bb):
    """Scale the whole black tile so its solid body matches the white one, bottom-aligned and centered."""
    wh, bh = white_bb[3] - white_bb[1], black_bb[3] - black_bb[1]
    scale = wh / bh
    big = black_im.resize((round(black_im.width * scale), round(black_im.height * scale)), Image.LANCZOS)
    core = alpha_bbox(big)
    dx = round((white_bb[0] + white_bb[2]) / 2 - (core[0] + core[2]) / 2)
    dy = white_bb[3] - core[3]
    canvas = Image.new("RGBA", black_im.size, (0, 0, 0, 0))
    canvas.paste(big, (dx, dy))
    # reject when the visible (halo included) art would be clipped by the tile
    vis = alpha_bbox(big, ALPHA_MIN)
    if vis[0] + dx < 0 or vis[2] + dx > black_im.width or vis[1] + dy < 0 or vis[3] + dy > black_im.height:
        return None
    return canvas


def process(slug, dry, check_dir):
    path = os.path.join(OUT, slug + ".json")
    orig = os.path.join(OUT, slug + ".orig.json")
    scene = json.load(open(orig, encoding="utf-8"))
    cache, report, skipped, changed = {}, [], [], False
    for ab in scene["artboards"]:
        rows = piece_grid(ab)
        if rows is None:
            if any(n["type"] == "image" for n in ab["nodes"]):
                skipped.append((slug, ab["id"], "no 4-row piece grid"))
            continue
        pr = pairs_of(rows)
        if pr is None:
            skipped.append((slug, ab["id"], "ambiguous white/black rows"))
            continue
        labels = LABELS[len(rows[0])]
        before_files = [n["file"] for r in rows for n in r]
        for wi, bi in pr:
            for col, (wn, bn) in enumerate(zip(rows[wi], rows[bi])):
                wim, bim = load(wn["file"]), load(bn["file"])
                wbb, bbb = alpha_bbox(wim), alpha_bbox(bim)
                wh, bh = wbb[3] - wbb[1], bbb[3] - bbb[1]
                after = bh
                if abs(wh - bh) > TOLERANCE_PX:
                    key = (bn["file"], wn["file"])
                    if key not in cache:
                        new = fit_black(bim, wbb, bbb)
                        if new is None:
                            skipped.append((slug, ab["id"], f"col {col}: scaled piece exceeds tile"))
                            cache[key] = None
                        else:
                            nb = alpha_bbox(new)
                            cache[key] = (new, nb[3] - nb[1])
                    if cache[key]:
                        new, after = cache[key]
                        h = hashlib.sha1(new.tobytes() + b"norm").hexdigest()
                        rel = f"img/{h}.png"
                        if not dry:
                            new.save(os.path.join(OUT, rel))
                        bn["file"] = rel
                        changed = True
                assert abs(wh - after) <= TOLERANCE_PX or after == bh, (ab["id"], col)
                if after != bh and abs(wh - after) > TOLERANCE_PX:
                    raise AssertionError(f"{slug}/{ab['id']} col {col}: {wh} vs {after}")
                report.append((ab["id"], labels[col] if len(rows[0]) == 6 or {wi, bi} == {0, 3} else "P", wh, bh, after))
        if check_dir and slug == "tabuleiros-ds" and ab["id"] == "4a":
            after_files = [n["file"] for r in rows for n in r]
            side_by_side(before_files, after_files, check_dir)
    if not dry:
        json.dump(scene, open(path, "w", encoding="utf-8"), ensure_ascii=False)
    return report, skipped


def side_by_side(before, after, check_dir):
    os.makedirs(check_dir, exist_ok=True)
    tile, cols = 132, 6
    sheet = Image.new("RGBA", (2 * cols * tile + 20, 4 * tile), (200, 200, 200, 255))
    for k, files in enumerate((before, after)):
        for i, f in enumerate(files):
            x = k * (cols * tile + 20) + (i % cols) * tile
            sheet.alpha_composite(load(f), (x, (i // cols) * tile))
    sheet.convert("RGB").save(os.path.join(check_dir, "4a-pieces.png"))


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--dry-run", action="store_true")
    ap.add_argument("--page", nargs="*", default=SLUGS)
    args = ap.parse_args()
    check = None if args.dry_run else os.path.join(OUT, "check")
    for slug in args.page:
        report, skipped = process(slug, args.dry_run, check)
        print(f"== {slug}")
        print("artboard piece white_h black_h -> after   (all pairs; * = rescaled)")
        for ab, piece, wh, bh, af in report:
            print(f"{ab:>6} {piece:>5} {wh:>7} {bh:>7} -> {af} {'*' if af != bh else ''}")
        print("boards processed:", " ".join(sorted({r[0] for r in report})))
        print(f"pairs={len(report)} changed={sum(1 for r in report if r[4] != r[3])}")
        for s in skipped:
            print("SKIPPED", *s)


if __name__ == "__main__":
    sys.exit(main())
