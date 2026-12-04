"""Server-side QA folder (mounted at /qa on the kvm runners): publish, prune, clean, promo.

Layout: <root>/pr-<n>/<run_id>/  |  <root>/branch-<name>/<run_id>/  |  <root>/main/<date>-<run_id>/  |  <root>/promo/<versionName>/
Root defaults to /qa (env QA_ROOT overrides it, used by the tests). Nothing outside the root is touched,
except the optional promo target in QA_PROMO_DIR (the "Vídeos promo" folder) when it is mounted.
Usage: qa_store.py publish <out> pr <n> <run> | publish <out> main <date> <run> | publish <out> branch <name> <run> | clean-pr <n> | prune-main [keep] | promo <versionName>
"""
import os
import re
import shutil
import sys

KEEP_MAIN = 5


class QaError(Exception):
    pass


def root():
    r = os.environ.get("QA_ROOT", "/qa")
    if not os.path.isdir(r) or not os.access(r, os.W_OK):
        raise QaError("%s is missing or not writable: the server QA folder is not mounted on this runner "
                      "(the runner needs the kvm label and the /qa mount)" % r)
    return r


def _num(v, what):
    if not re.fullmatch(r"[0-9]+", v):
        raise QaError("%s must be numeric: %r" % (what, v))
    return v


def branch_slug(name):
    """Folder-safe branch name (feat/x -> feat-x). `main` is refused: it has its own, pruned, folder."""
    slug = re.sub(r"[^0-9A-Za-z._-]+", "-", name).strip(".-")
    if not slug or name == "main":
        raise QaError("bad branch name for a branch folder: %r" % name)
    return slug


def run_dir(kind, a, run):
    _num(run, "run id")
    if kind == "pr":
        return "pr-%s/%s" % (_num(a, "PR number"), run)
    if kind == "branch":
        return "branch-%s/%s" % (branch_slug(a), run)
    if kind != "main":
        raise QaError("unknown kind: %r" % kind)
    if not re.fullmatch(r"\d{4}-\d{2}-\d{2}", a):
        raise QaError("date must be YYYY-MM-DD: %r" % a)
    return "main/%s-%s" % (a, run)


def _newest_first(parent):
    if not os.path.isdir(parent):
        return []
    return sorted((os.path.join(parent, d) for d in os.listdir(parent)),
                  key=lambda p: (os.path.getmtime(p), p), reverse=True)


def prune_main(r, keep=KEEP_MAIN):
    for old in _newest_first(os.path.join(r, "main"))[keep:]:
        shutil.rmtree(old)


def publish(out, kind, a, run):
    r = root()
    dest = os.path.join(r, run_dir(kind, a, run))
    if os.path.isdir(dest):
        shutil.rmtree(dest)
    shutil.copytree(out, dest, ignore=shutil.ignore_patterns("raw.bin", "ui.xml", "small.png", ".stop"))
    if kind in ("pr", "branch"):  # a re-run of the same PR/branch replaces older runs: only the latest is useful
        for old in _newest_first(os.path.dirname(dest))[1:]:
            shutil.rmtree(old)
    else:
        prune_main(r)
    return dest


def clean_pr(n):
    p = os.path.join(root(), "pr-%s" % _num(n, "PR number"))
    existed = os.path.isdir(p)
    shutil.rmtree(p, ignore_errors=True)
    return existed


def _videos_dir(runs):
    """Videos folder of the newest main run that has one (`videos/` from gate-android.sh, `video/` from the emulator
    walk). A newer run without videos (e.g. an old gate) does not block the promo (#826)."""
    for run in runs:
        for name in ("videos", "video"):
            d = os.path.join(run, name)
            if os.path.isdir(d) and any(f.lower().endswith((".mp4", ".webm", ".mkv")) for f in os.listdir(d)):
                return d
    return None


def promo(version):
    """Copies the videos of the newest main run to the promo folder (never deleted by cleanups)."""
    if not re.fullmatch(r"[0-9A-Za-z._-]+", version):
        raise QaError("bad versionName: %r" % version)
    r = root()
    runs = _newest_first(os.path.join(r, "main"))
    if not runs:
        raise QaError("no main run in %s/main to take videos from" % r)
    vids = _videos_dir(runs)
    if not vids:
        raise QaError("newest main run %s has no videos" % runs[0])
    # The "Vídeos promo" folder sits next to the QA folder on the server; use it only when it is mounted.
    outer = os.environ.get("QA_PROMO_DIR", os.path.join(os.path.dirname(r.rstrip("/")) or "/", "Vídeos promo"))
    base = outer if os.path.isdir(outer) and os.access(outer, os.W_OK) else os.path.join(r, "promo")
    dest = os.path.join(base, version)
    shutil.copytree(vids, dest, dirs_exist_ok=True)
    return dest


def main(argv):
    cmd, args = argv[0], argv[1:]
    if cmd == "publish":
        print(publish(args[0], args[1], args[2], args[3]))
    elif cmd == "clean-pr":
        print("removed" if clean_pr(args[0]) else "nothing to remove")
    elif cmd == "prune-main":
        prune_main(root(), int(args[0]) if args else KEEP_MAIN)
    elif cmd == "promo":
        print(promo(args[0]))
    else:
        raise QaError("unknown command %s" % cmd)


if __name__ == "__main__":
    try:
        main(sys.argv[1:])
    except QaError as err:
        print("::error::%s" % err)
        sys.exit(1)
