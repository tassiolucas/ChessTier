#!/usr/bin/env python3
"""Raffi art -> app drawables (AC-AUL-40 / AC-AUL-41, #890).

Input: the new Raffi set (PNG, one generation: light skin, archer/fisher clothes), e.g. /work/arte-raffi/.
Output: WebP files with the names the app already uses (raffi_*.webp, badge_raffi_*.webp) in composeResources/drawable.

 1. raffi_bust.png and raffi_bust_hd.png come with a baked background (taupe): it is cut out (flood from the border) so they are cut-outs like the Sarah's.
 2. Reactions, bust, bust HD and profile are reframed to the Sarah's pixel size and framing: the crop window (zoom + offset) is searched so that the margins,
    the opaque fill and the centroid match the Sarah's file of the same kind (the same measures TutorArtFramingTest checks).
 3. Full body and badges are copied as they came (already the app's size).

Usage: python3 scripts/arte/raffi_reenquadrar.py <dir-with-new-png> <drawable-dir>   (needs Pillow and numpy)
"""
import sys, os, itertools
import numpy as np
from PIL import Image, ImageFilter
from scipy import ndimage  # noqa: E402  (flood / components)

SRC, DRAW = sys.argv[1], sys.argv[2]
EXPR = "neutral welcoming worried scared surprised celebrating confident challenging angry thinking".split()


def load(p):
    return Image.open(p).convert("RGBA")


def sarah(kind):
    for ext in ("webp", "png"):
        p = os.path.join(DRAW, f"sarah_{kind}.{ext}")
        if os.path.exists(p):
            return load(p)
    raise SystemExit(f"missing sarah_{kind}")


def stats(a):  # a: bool mask HxW
    h, w = a.shape
    ys, xs = np.nonzero(a)
    return np.array([xs.min() / w, ys.min() / h, 1 - (xs.max() + 1) / w, 1 - (ys.max() + 1) / h, a.mean(), xs.mean() / w, ys.mean() / h])


def remove_bg(im, tol=26):
    """Cut the baked background: pixels near the border color, connected to the border (or in big enclosed pockets)."""
    a = np.array(im).astype(float)
    h, w, _ = a.shape
    opaque = a[:, :, 3] > 200
    ys, xs = np.nonzero(opaque)
    border = np.concatenate([a[ys.min() + 2, xs.min():xs.max(), :3], a[ys.max() - 2, xs.min():xs.max(), :3], a[ys.min():ys.max(), xs.min() + 2, :3], a[ys.min():ys.max(), xs.max() - 2, :3]])
    bg = np.median(border, axis=0)
    near = (np.abs(a[:, :, :3] - bg).max(axis=2) < tol) | (a[:, :, 3] < 16)
    lab, n = ndimage.label(near)
    keep = np.zeros(n + 1, bool)
    edge = set(lab[0, :]) | set(lab[-1, :]) | set(lab[:, 0]) | set(lab[:, -1])
    sizes = ndimage.sum(near, lab, range(n + 1))
    for i in range(1, n + 1):
        if i in edge or sizes[i] > 400:
            keep[i] = True
    kill = keep[lab] & near
    alpha = np.where(kill, 0, 255).astype(np.uint8)
    alpha = ndimage.binary_opening(alpha > 0, iterations=1)  # drop specks
    m = Image.fromarray((alpha * 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(0.7))
    m = m.point(lambda v: 0 if v < 70 else min(255, int((v - 70) * 255 / 150)))
    out = im.copy()
    out.putalpha(m)
    return out


def window(im, x0, y0, ww, ow, oh):
    """Crop (x0,y0,ww wide, aspect ow:oh) from im (padding with transparency if outside) and resample to ow x oh."""
    wh = ww * oh / ow
    box = (x0, y0, x0 + ww, y0 + wh)
    return im.transform((ow, oh), Image.EXTENT, box, resample=Image.BICUBIC)


def search(im, target, ow, oh, anchor_top=True):
    """Grid search of (zoom, x0, y0) minimizing the distance between the output's stats and the target's."""
    sw, sh = im.size
    al = np.array(im)[:, :, 3] > 16
    ys, xs = np.nonzero(al)
    cx0 = (xs.min() + xs.max()) / 2
    best = None
    lw, lh = max(ow // 4, 16), max(oh // 4, 16)
    small = im.resize((max(sw // 2, 1), max(sh // 2, 1)), Image.BILINEAR)
    for ww in np.linspace(sw * 0.45, sw * 1.0, 40):
        wh = ww * oh / ow
        for dx in np.linspace(-0.25, 0.25, 7):
            x0 = cx0 - ww / 2 + dx * ww
            for y0 in np.linspace(ys.min() - 0.06 * wh, ys.min() + 0.10 * wh, 6):
                t = window(small, x0 / 2, y0 / 2, ww / 2, lw, lh)
                m = np.array(t)[:, :, 3] > 16
                if m.sum() < 10:
                    continue
                s = stats(m)
                d = (np.abs(s - target) * np.array([1, 3, 1, 3, 1.5, 2, 2])).sum()
                if best is None or d < best[0]:
                    best = (d, x0, y0, ww, s)
    return best


def reaction(src, ref_zoom=4.5):
    """All ten reactions share ONE zoom (the Sarah's reactions are one fixed frame): head and shoulders keep the same scale in every expression."""
    ref = sarah("neutral")
    ow, oh = ref.size
    ww = ow / ref_zoom
    ys, xs = np.nonzero(np.array(src)[:, :, 3] > 16)
    x0 = (src.width - ww) / 2
    return window(src, x0, ys.min(), ww, ow, oh).filter(ImageFilter.UnsharpMask(radius=1.2, percent=60, threshold=2))


def finish(im, name, q=90):
    path = os.path.join(DRAW, name)
    im.save(path, "WEBP", quality=q, method=6)
    print("wrote", name, im.size, os.path.getsize(path))


def reframe(src, kind, q=90):
    ref = sarah(kind)
    tgt = stats(np.array(ref)[:, :, 3] > 16)
    ow, oh = ref.size
    d, x0, y0, ww, s = search(src, tgt, ow, oh)
    out = window(src, x0, y0, ww, ow, oh)
    out = out.filter(ImageFilter.UnsharpMask(radius=1.2, percent=60, threshold=2)) if ww < ow else out
    print(f"{kind:12s} zoom {ow / ww:.2f} dist {d:.3f}", np.round(s, 3), "target", np.round(tgt, 3))
    return out, q


if __name__ == "__main__":
    for e in EXPR:
        finish(reaction(load(os.path.join(SRC, f"raffi_{e}.png"))), f"raffi_{e}.webp", 90)
    hd = remove_bg(load(os.path.join(SRC, "raffi_bust_hd.png")))
    out, _ = reframe(hd, "bust_hd"); finish(out, "raffi_bust_hd.webp", 84)
    out, _ = reframe(hd, "bust"); finish(out, "raffi_bust.webp", 90)
    out, _ = reframe(load(os.path.join(SRC, "raffi_profile.png")), "profile"); finish(out, "raffi_profile.webp", 90)
    for n in ("raffi_full_body", "badge_raffi_small", "badge_raffi_reward"):
        finish(load(os.path.join(SRC, n + ".png")), n + ".webp", 90)
