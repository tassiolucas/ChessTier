#!/usr/bin/env python3
"""Local verification for the self-hosted runner files (no network, no Docker).

Run from anywhere:  python infra/spacecloud/runner/verify.py
Checks: DockerMan template, absence of secrets, shell syntax and --dry-run behaviour,
workflow YAML (yamllint / actionlint when installed) and rollback wiring.
"""
import re
import shutil
import subprocess
import sys
import tempfile
import time
import os
import xml.etree.ElementTree as ET
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
WORKFLOWS = ROOT / ".github" / "workflows"
BASH = shutil.which("bash")
failures = []


def check(ok, message):
    print(("ok   " if ok else "FAIL ") + message)
    if not ok:
        failures.append(message)


def run(args, **kw):
    return subprocess.run(args, capture_output=True, text=True, **kw)


def verify_template():
    tree = ET.parse(HERE / "my-chesstier-runner.xml")  # raises if malformed
    root = tree.getroot()
    check(root.tag == "Container", "template is well-formed with <Container> root")
    check(root.findtext("Network") == "spacecloud-net", "network is spacecloud-net")
    check(root.findtext("Privileged") == "false", "container is not privileged")
    extra = root.findtext("ExtraParams") or ""
    for flag in ("--restart=unless-stopped", "--cpus=", "--memory="):
        check(flag in extra, f"ExtraParams has {flag}")
    configs = root.findall("Config")
    paths = {c.get("Target"): (c.text or "") for c in configs if c.get("Type") == "Path"}
    check(set(paths) == {"/home/runner/_work", "/home/runner/.gradle", "/artifacts"}, "three volumes mapped")
    check(all(p.startswith("/mnt/cache/appdata/chesstier-runner/") for p in paths.values()),
          "all host paths live under /mnt/cache/appdata/chesstier-runner/")
    for c in configs:
        if c.get("Type") == "Variable" and c.get("Mask") == "true":
            check((c.text or "").strip() == "", f"masked variable {c.get('Target')} ships empty")


SECRET_PATTERNS = [
    r"ghp_[A-Za-z0-9]{20,}", r"github_pat_[A-Za-z0-9_]{20,}", r"gh[osr]_[A-Za-z0-9]{20,}",
    r"\bA[A-Z0-9]{25,}\b.*token", r"AIza[0-9A-Za-z_-]{30,}", r"-----BEGIN [A-Z ]*PRIVATE KEY-----",
]


def verify_no_secrets():
    files = [p for p in HERE.rglob("*") if p.is_file() and p.name != "verify.py"]
    files += [WORKFLOWS / n for n in ("tests.yml", "android.yml", "runner-smoke.yml")]
    hits = [f"{f.name}: {pat}" for f in files for pat in SECRET_PATTERNS
            if re.search(pat, f.read_text(encoding="utf-8", errors="ignore"))]
    check(not hits, f"no secret-looking strings in {len(files)} files {hits}")


def verify_shell():
    if not BASH:
        print("skip shell checks: bash not found")
        return
    scripts = [HERE / "entrypoint.sh", HERE / "cleanup-artifacts.sh", HERE / "hooks" / "job-completed.sh"]
    for s in scripts:
        check(run([BASH, "-n", str(s)]).returncode == 0, f"bash -n {s.name}")
    if shutil.which("shellcheck"):
        for s in scripts:
            check(run(["shellcheck", str(s)]).returncode == 0, f"shellcheck {s.name}")

    env = {**os.environ, "RUNNER_REPO_URL": "https://github.com/o/r", "RUNNER_TOKEN": "supersecret",
           "RUNNER_DIR": tempfile.gettempdir() + "/nonexistent-runner"}
    r = run([BASH, str(HERE / "entrypoint.sh"), "--dry-run"], env=env)
    check(r.returncode == 0 and "labels=chesstier" in r.stdout, "entrypoint --dry-run succeeds with default label")
    check("supersecret" not in r.stdout + r.stderr, "entrypoint --dry-run masks the token")
    r = run([BASH, str(HERE / "entrypoint.sh"), "--dry-run"], env={**env, "RUNNER_TOKEN": ""})
    check(r.returncode != 0, "entrypoint fails when not registered and no token")
    r = run([BASH, str(HERE / "entrypoint.sh"), "--dry-run"], env={**env, "RUNNER_REPO_URL": "http://evil"})
    check(r.returncode != 0, "entrypoint rejects a non-GitHub repo URL")

    with tempfile.TemporaryDirectory() as tmp:
        old, new = Path(tmp) / "old-run", Path(tmp) / "new-run"
        old.mkdir(); new.mkdir()
        past = time.time() - 20 * 86400
        os.utime(old, (past, past))
        cleanup = [BASH, str(HERE / "cleanup-artifacts.sh"), "--dir", tmp]
        r = run(cleanup + ["--dry-run"])
        check("old-run" in r.stdout and old.exists(), "cleanup --dry-run lists old entry without deleting")
        run(cleanup)
        check(not old.exists() and new.exists(), "cleanup deletes only entries older than 14 days")
        check(run(cleanup + ["--days", "x"]).returncode == 2, "cleanup rejects invalid --days")
    check(run([BASH, str(HERE / "cleanup-artifacts.sh"), "--dir", "/mnt/cache"]).returncode == 2,
          "cleanup refuses unsafe directory")


def verify_workflows():
    import yaml  # PyYAML
    for name in ("tests.yml", "android.yml", "runner-smoke.yml", "sync-board.yml"):
        check(yaml.safe_load((WORKFLOWS / name).read_text(encoding="utf-8")) is not None, f"{name} parses as YAML")
    for name in ("tests.yml", "android.yml"):
        text = (WORKFLOWS / name).read_text(encoding="utf-8")
        check("fromJSON(vars.CI_RUNNER || '\"ubuntu-latest\"')" in text, f"{name} runner is switchable via vars.CI_RUNNER")
    check("[self-hosted, chesstier]" in (WORKFLOWS / "runner-smoke.yml").read_text(encoding="utf-8"),
          "runner-smoke targets [self-hosted, chesstier]")
    check("if: failure()" in (WORKFLOWS / "tests.yml").read_text(encoding="utf-8"),
          "tests.yml uploads artifacts only on failure")
    for tool, args in (("yamllint", ["-d", "{extends: relaxed, rules: {line-length: disable, truthy: disable, new-lines: disable}}"]),
                       ("actionlint", [])):
        exe = shutil.which(tool)
        if not exe:
            print(f"skip {tool}: not installed")
            continue
        files = [str(WORKFLOWS / n) for n in ("tests.yml", "android.yml", "runner-smoke.yml")]
        r = run([exe, *args, *files])
        check(r.returncode == 0, f"{tool} clean {r.stdout[-400:] if r.returncode else ''}")


if __name__ == "__main__":
    verify_template()
    verify_no_secrets()
    verify_shell()
    verify_workflows()
    print(f"\n{len(failures)} failure(s)")
    sys.exit(1 if failures else 0)
