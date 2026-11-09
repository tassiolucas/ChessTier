"""Geometry check of migrated texts: scene JSON vs. what Penpot actually holds.

For every board of a page: same characters, same count, Penpot height within +-20% of
the scene height, and no pair of text shapes overlapping >30% of the smaller one's
area unless that pair overlaps in the scene too.

Usage: python check_penpot_text.py [--page SLUG ...] [--limit N]
"""
import argparse, json, os, sys
import penpot_mcp as mcp

HERE = os.path.dirname(os.path.abspath(__file__))
SLUGS = ["tabuleiros-ds", "chess-tier-design-system", "tela-de-jogo"]

READ_JS = """
const page = penpot.currentFile.pages.find(p => p.name === %s);
await penpot.openPage(page);
const out = {};
for (const b of penpot.currentPage.findShapes()) {
  if (b.type !== "board" || b.getPluginData("migrated") !== "1") continue;
  const id = b.getPluginData("artboardId");
  out[id] = (b.children || []).filter(c => c.type === "text").map(t =>
    [t.characters, +(t.x - b.x).toFixed(1), +(t.y - b.y).toFixed(1), +t.width.toFixed(1), +t.height.toFixed(1)]);
}
return out;
"""


def area_overlap(a, b):
    w = min(a[0] + a[2], b[0] + b[2]) - max(a[0], b[0])
    h = min(a[1] + a[3], b[1] + b[3]) - max(a[1], b[1])
    if w <= 0 or h <= 0:
        return 0.0
    return w * h / max(1e-6, min(a[2] * a[3], b[2] * b[3]))


def overlapping_pairs(boxes):
    return {(i, j) for i in range(len(boxes)) for j in range(i + 1, len(boxes)) if area_overlap(boxes[i], boxes[j]) > 0.3}


def check_page(sid, slug, limit):
    scene = json.load(open(os.path.join(HERE, "out", slug + ".json"), encoding="utf-8"))
    out = mcp.call_tool(sid, "execute_code", {"code": READ_JS % json.dumps(scene["page"])})
    live = json.loads(out)["result"]
    stats = {"boards": 0, "texts": 0, "violations": 0}
    problems = []
    for ab in scene["artboards"]:
        texts = [n for n in ab["nodes"] if n["type"] == "text"]
        got = live.get(ab["id"])
        stats["boards"] += 1
        if got is None or len(got) != len(texts):
            problems.append((ab["id"], "count", len(texts), None if got is None else len(got)))
            continue
        src_boxes = [(n["x"], n["y"], n["w"], n["h"]) for n in texts]
        pp_boxes = [(g[1], g[2], g[3], g[4]) for g in got]
        src_ov = overlapping_pairs(src_boxes)
        for i, (n, g) in enumerate(zip(texts, got)):
            stats["texts"] += 1
            want = "".join(r["text"] for r in n["runs"])
            if g[0].replace("\u2028", "\n") != want:
                problems.append((ab["id"], "chars", want[:50], g[0][:50]))
            if n["h"] and abs(g[4] - n["h"]) > 0.2 * n["h"]:
                problems.append((ab["id"], "height", want[:40], n["h"], g[4]))
        for i, j in overlapping_pairs(pp_boxes) - src_ov:
            problems.append((ab["id"], "overlap", "".join(r["text"] for r in texts[i]["runs"])[:30], "".join(r["text"] for r in texts[j]["runs"])[:30]))
    stats["violations"] = len(problems)
    print(slug, stats)
    for p in problems[:limit]:
        print("  ", *p)
    return stats


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--page", nargs="*", default=SLUGS)
    ap.add_argument("--limit", type=int, default=40)
    a = ap.parse_args()
    sid = mcp.open_session()
    total = [check_page(sid, s, a.limit) for s in a.page]
    print("TOTAL", {k: sum(t[k] for t in total) for k in total[0]})
    return 1 if any(t["violations"] for t in total) else 0


if __name__ == "__main__":
    sys.exit(main())
