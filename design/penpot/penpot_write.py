"""Recreate scene JSON files as Penpot boards + build the ChessTier library.

Usage (from this folder):
  python penpot_write.py --library                       # colors + typographies (idempotent)
  python penpot_write.py sample/scene.json --no-reuse    # one scene file
  python penpot_write.py --all                           # every out/*.json
  options: --page <slug> (file stem), --only <artboard-id>, --dry-run, --max-bytes N
"""
import argparse, base64, glob, json, mimetypes, os, sys, unicodedata
import penpot_mcp as mcp

HERE = os.path.dirname(os.path.abspath(__file__))
RUNTIME = open(os.path.join(HERE, "runtime.js"), encoding="utf-8").read()
MAX_BYTES = 70_000  # node JSON per call; the server rejects bodies above ~100KB (HTTP 413)
B64_PART = 60_000


def js_lit(obj):
    return json.dumps(obj, ensure_ascii=False).replace("\u2028", "\u2028").replace("\u2029", "\u2029")


class Runner:
    def __init__(self, dry):
        self.dry, self.sid, self.calls, self.max_sent = dry, None, 0, 0

    def run(self, body):
        code = RUNTIME + "\n" + body
        self.max_sent = max(self.max_sent, len(code.encode("utf-8")))
        self.calls += 1
        if self.dry:
            return {}
        self.sid = self.sid or mcp.open_session()
        out = mcp.call_tool(self.sid, "execute_code", {"code": code})
        data = json.loads(out)
        if data.get("result") is None and "error" in out.lower():
            raise RuntimeError(out[:500])
        return data.get("result") or {}


def batches(nodes, limit):
    cur, size = [], 0
    for n in nodes:
        s = len(json.dumps(n, ensure_ascii=False).encode("utf-8")) + 1
        if cur and size + s > limit:
            yield cur
            cur, size = [], 0
        cur.append(n); size += s
    yield cur


def upload_images(runner, base, nodes, done):
    for n in nodes:
        f = n.get("file") if n["type"] == "image" else None
        if not f or f in done:
            continue
        mime = mimetypes.guess_type(f)[0] or "image/png"
        b64 = base64.b64encode(open(os.path.join(base, f), "rb").read()).decode()
        for i in range(0, len(b64), B64_PART):
            runner.run(f"return appendB64({js_lit(f)}, {js_lit(b64[i:i + B64_PART])}, {js_lit(i == 0)});")
        runner.run(f"return await uploadImage({js_lit(f)}, {js_lit(mime)});")
        done.add(f)


def migrate_scene(runner, path, only, reuse, max_bytes):
    scene = json.load(open(path, encoding="utf-8"))
    base, uploaded, seen, stats = os.path.dirname(path), set(), set(), {"boards": 0, "nodes": 0, "errors": 0, "calls": 0}
    for ab in scene["artboards"]:
        if only and ab["id"] != only:
            continue
        sec = ab.get("section")
        first_of_section = sec and sec not in seen
        seen.add(sec)
        upload_images(runner, base, ab["nodes"], uploaded)
        head = {k: ab[k] for k in ("id", "label", "x", "y", "w", "h", "bg")}
        head.update(page=scene["page"], reuseFirst=reuse)
        if first_of_section:
            head["sectionLabel"] = {"text": sec}
        for i, chunk in enumerate(batches(ab["nodes"], max_bytes)):
            job = dict(head, create=(i == 0), nodes=chunk)
            if i:
                job.pop("sectionLabel", None)
            res = runner.run(f"return await buildBatch({js_lit(job)});")
            stats["nodes"] += len(chunk); stats["errors"] += res.get("errorCount", 0)
            if res.get("errors"):
                print("  errors:", ab["id"], res["errors"])
        stats["boards"] += 1
    stats["calls"] = runner.calls
    return stats


def library_spec():
    lib = json.load(open(os.path.join(HERE, "library.json"), encoding="utf-8"))
    colors = [{"path": r[0], "name": r[1], "color": r[2], "opacity": r[3] if len(r) > 3 else 1} for r in lib["colors"]]
    for who, hexes in lib["characters"].items():
        colors += [{"path": f"Personagens/{who}", "name": v, "color": h, "opacity": 1} for v, h in zip(lib["variants"], hexes)]
    typos = [{"name": t[0], "family": t[1], "weight": t[2], "size": t[3], "lineHeight": t[4],
              "letterSpacing": round(t[3] * t[5], 3), "upper": len(t) > 6} for t in lib["typos"]]
    return {"colors": colors, "typos": typos}


def slug(s):
    s = unicodedata.normalize("NFKD", s).encode("ascii", "ignore").decode().lower()
    return "".join(c if c.isalnum() else "-" for c in s).strip("-")


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("scenes", nargs="*")
    ap.add_argument("--all", action="store_true")
    ap.add_argument("--library", action="store_true")
    ap.add_argument("--page"); ap.add_argument("--only")
    ap.add_argument("--dry-run", action="store_true")
    ap.add_argument("--no-reuse", action="store_true", help="never rename the empty 'Page 1'")
    ap.add_argument("--max-bytes", type=int, default=MAX_BYTES)
    a = ap.parse_args()
    runner = Runner(a.dry_run)
    if a.library:
        spec = library_spec()
        print("library", {"colors": len(spec["colors"]), "typos": len(spec["typos"])},
              runner.run(f"return ensureLibrary({js_lit(spec)});") or "(dry-run)")
    files = list(a.scenes)
    if a.all or a.page:
        files += sorted(f for f in glob.glob(os.path.join(HERE, "out", "*.json")) if not f.endswith(".orig.json"))
    for f in files:
        if a.page and slug(os.path.splitext(os.path.basename(f))[0]) != slug(a.page):
            continue
        print(os.path.basename(f), migrate_scene(runner, f, a.only, not a.no_reuse, a.max_bytes))
    print("calls", runner.calls, "max payload bytes", runner.max_sent)


if __name__ == "__main__":
    main()
