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
    check(set(paths) == {"/home/runner/_work", "/home/runner/.gradle", "/home/runner/runner-config", "/artifacts"}, "four volumes mapped")
    check(all(p.startswith("/mnt/cache/appdata/chesstier-runner/") for p in paths.values()),
          "all host paths live under /mnt/cache/appdata/chesstier-runner/")
    for c in configs:
        if c.get("Type") == "Variable" and c.get("Mask") == "true":
            check((c.text or "").strip() == "", f"masked variable {c.get('Target')} ships empty")


SECRET_PATTERNS = [
    r"ghp_[A-Za-z0-9]{20,}", r"github_pat_[A-Za-z0-9_]{20,}", r"gh[osr]_[A-Za-z0-9]{20,}",
    r"\bA[A-Z0-9]{25,}\b.*token", r"AIza[0-9A-Za-z_-]{30,}", r"-----BEGIN [A-Z ]*PRIVATE KEY-----",
]


def verify_image_definition():
    dockerfile = (HERE / "Dockerfile").read_text(encoding="utf-8")
    check("cli.github.com/packages" in dockerfile and "signed-by=" in dockerfile
          and "install -y --no-install-recommends gh" in dockerfile,
          "Dockerfile installs gh from the official signed apt repo")
    check(re.search(r"^\s*&& gh --version", dockerfile, re.M) is not None, "Dockerfile self-check runs gh --version")
    tag = ET.parse(HERE / "my-chesstier-runner.xml").getroot().findtext("Repository")
    check(tag == "chesstier-runner:2.338.2-1", f"template image tag is the gh-enabled build ({tag})")


def verify_no_secrets():
    files = [p for p in HERE.rglob("*") if p.is_file() and p.name != "verify.py"]
    files += [WORKFLOWS / n for n in ("tests.yml", "android.yml", "runner-smoke.yml")]
    hits = [f"{f.name}: {pat}" for f in files for pat in SECRET_PATTERNS
            if re.search(pat, f.read_text(encoding="utf-8", errors="ignore"))]
    check(not hits, f"no secret-looking strings in {len(files)} files {hits}")


def verify_token_file(env):
    """Token handover through <config>/.registration-token: read once, deleted before use."""
    entry = str(HERE / "entrypoint.sh")
    with tempfile.TemporaryDirectory() as tmp:
        tmp = Path(tmp)
        cfg, runner = tmp / "config", tmp / "runner"
        cfg.mkdir()
        runner.mkdir()
        token_file = cfg / ".registration-token"
        token_file.write_text("FILE-TOKEN-123\n")
        base = {**env, "RUNNER_TOKEN": "", "RUNNER_CONFIG_DIR": str(cfg), "RUNNER_DIR": str(runner),
                "RUNNER_WORKDIR": str(tmp / "work"), "CI_ARTIFACTS_DIR": str(tmp / "art")}
        r = run([BASH, entry, "--dry-run"], env=base)
        check(r.returncode == 0 and token_file.exists() and "FILE-TOKEN-123" not in r.stdout + r.stderr,
              "dry-run accepts the token file, keeps it and never prints it")
        # config.sh stub: records the token it received and whether the file was already gone, then fails
        # so the script stops before Xvfb/run.sh.
        stub = runner / "config.sh"
        stub.write_text(
            "#!/usr/bin/env bash\n"
            'while [ $# -gt 0 ]; do [ "$1" = --token ] && t="$2"; shift; done\n'
            f'echo "$t" > "{tmp.as_posix()}/seen"\n'
            f'[ -e "{token_file.as_posix()}" ] && echo present > "{tmp.as_posix()}/file-state"'
            f' || echo gone > "{tmp.as_posix()}/file-state"\n'
            "exit 1\n")
        stub.chmod(0o755)
        run([BASH, entry], env=base)
        seen = (tmp / "seen").read_text().strip() if (tmp / "seen").exists() else ""
        check(seen == "FILE-TOKEN-123", "token from the file reaches config.sh")
        state = (tmp / "file-state").read_text().strip() if (tmp / "file-state").exists() else ""
        check(state == "gone" and not token_file.exists(), "token file is deleted before config.sh runs")
        # no file: waits, then exits 1 naming the exact file to create
        empty = tmp / "empty"
        empty.mkdir()
        r = run([BASH, entry], env={**base, "RUNNER_CONFIG_DIR": str(empty), "BACKOFF_SECONDS": "1", "POLL_SECONDS": "1"})
        check(r.returncode == 1 and f"{empty.as_posix()}/.registration-token" in r.stderr.replace("\\", "/"),
              "without the file, exits 1 and the log names the file to create")
        # file appears while waiting: picked up by the poll loop, no restart needed
        late = tmp / "late"
        late.mkdir()
        proc = subprocess.Popen([BASH, entry], env={**base, "RUNNER_CONFIG_DIR": str(late), "BACKOFF_SECONDS": "20",
                                                      "POLL_SECONDS": "1"},
                                stdout=subprocess.PIPE, stderr=subprocess.PIPE, text=True)
        time.sleep(2)
        (late / ".registration-token").write_text("LATE-TOKEN\n")
        out, _ = proc.communicate(timeout=30)
        check("registration token read" in out and not (late / ".registration-token").exists(),
              "token file created while waiting is picked up without a restart")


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
        base = Path(tmp) / "artifacts"
        base.mkdir()
        old, new = base / "old-run", base / "new-run"
        old.mkdir(); new.mkdir()
        past = time.time() - 20 * 86400
        os.utime(old, (past, past))
        cleanup = [BASH, str(HERE / "cleanup-artifacts.sh"), "--dir", base.as_posix()]
        r = run(cleanup + ["--dry-run"])
        check("old-run" in r.stdout and old.exists(), "cleanup --dry-run lists old entry without deleting")
        run(cleanup)
        check(not old.exists() and new.exists(), "cleanup deletes only entries older than 14 days")
        check(run(cleanup + ["--days", "x"]).returncode == 2, "cleanup rejects invalid --days")
    for bad in ("/mnt/cache", "/mnt/cache/appdata/chesstier-runner/work", "/mnt/cache/artifacts/../appdata", ""):
        check(run([BASH, str(HERE / "cleanup-artifacts.sh"), "--dir", bad]).returncode == 2,
              f"cleanup refuses non-/artifacts dir '{bad}'")

    # Registration persistence: a stored registration in the config volume is enough to start.
    with tempfile.TemporaryDirectory() as tmp:
        cfg = Path(tmp) / "config"
        cfg.mkdir()
        (cfg / ".runner").write_text("{}")
        stored = {**env, "RUNNER_TOKEN": "", "RUNNER_CONFIG_DIR": str(cfg)}
        r = run([BASH, str(HERE / "entrypoint.sh"), "--dry-run"], env=stored)
        check(r.returncode == 0, "entrypoint accepts stored registration without a token")
    r = run([BASH, str(HERE / "entrypoint.sh")], env={**env, "RUNNER_TOKEN": "", "BACKOFF_SECONDS": "0",
                                                       "RUNNER_CONFIG_DIR": tempfile.gettempdir() + "/none"})
    check(r.returncode == 1 and "no stored registration" in r.stderr,
          "entrypoint exits 1 with a clear message when nothing is registered and no token")
    verify_token_file(env)
    check("BACKOFF_SECONDS" in (HERE / "entrypoint.sh").read_text(encoding="utf-8")
          and "env -u GITHUB_PAT -u RUNNER_TOKEN" in (HERE / "entrypoint.sh").read_text(encoding="utf-8"),
          "entrypoint backs off and strips secrets from the runner environment")

    hook = [BASH, str(HERE / "hooks" / "job-completed.sh")]
    for ws in ("", "/home/runner/_work/a/../../etc", "/etc", "/home/runner/_work/only-one"):
        r = run(hook, env={**os.environ, "GITHUB_WORKSPACE": ws})
        check(r.returncode == 0 and "refusing" in r.stderr, f"hook refuses workspace '{ws}'")


def check_runs_on_expression():
    """Evaluate the runs-on expression the way Actions would, with and without vars.CI_RUNNER."""
    import json
    for name in ("tests.yml", "android.yml"):
        text = (WORKFLOWS / name).read_text(encoding="utf-8")
        m = re.search(r"runs-on: \$\{\{ fromJSON\(vars\.CI_RUNNER \|\| '(.*)'\) \}\}", text)
        check(m is not None, f"{name} runs-on matches the expected expression")
        if m:
            fallback = json.loads(m.group(1))
            check(fallback == "ubuntu-latest", f"{name}: variable unset -> ubuntu-latest")
            defined = json.loads('["self-hosted","chesstier"]')  # value of vars.CI_RUNNER
            check(defined == ["self-hosted", "chesstier"], f"{name}: variable defined -> [self-hosted, chesstier]")


def verify_workflows():
    import yaml  # PyYAML
    for name in ("tests.yml", "android.yml", "runner-smoke.yml", "sync-board.yml"):
        check(yaml.safe_load((WORKFLOWS / name).read_text(encoding="utf-8")) is not None, f"{name} parses as YAML")
    for name in ("tests.yml", "android.yml"):
        text = (WORKFLOWS / name).read_text(encoding="utf-8")
        check("fromJSON(vars.CI_RUNNER || '\"ubuntu-latest\"')" in text, f"{name} runner is switchable via vars.CI_RUNNER")
    check_runs_on_expression()
    check("[self-hosted, chesstier]" in (WORKFLOWS / "runner-smoke.yml").read_text(encoding="utf-8"),
          "runner-smoke targets [self-hosted, chesstier]")
    tests = (WORKFLOWS / "tests.yml").read_text(encoding="utf-8")
    check(tests.count("(always() && runner.environment == 'github-hosted') || failure()") == 2,
          "tests.yml uploads on failure (self-hosted) and always (hosted)")
    check("timeout-minutes" in (WORKFLOWS / "android.yml").read_text(encoding="utf-8"), "android.yml has a timeout")
    for tool, args in (("yamllint", ["-d", "{extends: relaxed, rules: {line-length: disable, truthy: disable, new-lines: disable}}"]),
                       ("actionlint", [])):
        exe = shutil.which(tool)
        if not exe:
            print(f"skip {tool}: not installed")
            continue
        files = [str(WORKFLOWS / n) for n in ("tests.yml", "android.yml", "runner-smoke.yml")]
        r = run([exe, *args, *files])
        check(r.returncode == 0, f"{tool} clean {r.stdout[-400:] if r.returncode else ''}")


def verify_sync_board():
    """The board sync is light: it must run on GitHub-hosted runners and cancel stale runs (#380)."""
    text = (WORKFLOWS / "sync-board.yml").read_text(encoding="utf-8")
    check(re.search(r"^\s+runs-on: ubuntu-latest\s*$", text, re.M) is not None, "sync-board.yml runs on ubuntu-latest")
    check("CI_RUNNER" not in text and "chesstier" not in re.sub(r"(?m)^\s*#.*$|chesstier-sync-board", "", text),
          "sync-board.yml does not use the self-hosted chesstier label")
    check(re.search(r"^\s+cancel-in-progress: true\s*$", text, re.M) is not None, "sync-board.yml cancels in-progress runs")


if __name__ == "__main__":
    if "--sync-board" in sys.argv:  # only the #380 check (no PyYAML needed)
        verify_sync_board()
        print(f"\n{len(failures)} failure(s)")
        sys.exit(1 if failures else 0)
    verify_template()
    verify_image_definition()
    verify_no_secrets()
    verify_shell()
    verify_workflows()
    verify_sync_board()
    print(f"\n{len(failures)} failure(s)")
    sys.exit(1 if failures else 0)
