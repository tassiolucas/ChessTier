"""run-maestro.sh com adb e maestro de mentira: prints com nome estável, contagem no resumo e tratamento do ANR (#678)."""
import os
import shutil
import stat
import subprocess
import tempfile
import unittest

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(HERE, "..", ".."))

FAKE_ADB = r"""#!/usr/bin/env bash
echo "$*" >> "$FAKE_LOG"
case "$1 $2" in
  "get-state "*) echo device;;
  "shell pm") echo "Scheme: chesstier-debug";;
  "shell settings") [ "$3" = get ] && echo 1;;
  "pull -q") cp "${FAKE_UI}" "$4";;
esac
exit 0
"""
# O Maestro de mentira grava os prints onde o de verdade grava: ~/.maestro/tests/<ts>/<roteiro>/takeScreenshot/<nome>.png.
FAKE_MAESTRO = r"""#!/usr/bin/env bash
if [ "$1" = test ] && [ "$2" = --help ]; then echo "  --test-output-dir"; exit 0; fi
yaml=${@: -1}; n=$(basename "$yaml" .yaml)
[ -n "${FAKE_SLOW:-}" ] && sleep "$FAKE_SLOW"
d="$HOME/.maestro/tests/2026-11-27_120000/$n/takeScreenshot"; mkdir -p "$d"
for s in $(sed -n 's/^[[:space:]]*-[[:space:]]*takeScreenshot:[[:space:]]*\([^[:space:]#]*\).*/\1/p' "$yaml"); do
  [ "$s" = "${FAKE_SKIP:-}" ] || printf 'PNG' > "$d/screenshot-$s-1732.png"
done
exit ${FAKE_RC:-0}
"""
UI_ANR = """<?xml version='1.0' encoding='UTF-8' standalone='yes' ?><hierarchy rotation="0">
<node text="System UI isn't responding" content-desc="" bounds="[100,900][980,1000]" />
<node text="Close app" content-desc="" bounds="[100,1100][980,1200]" />
<node text="Wait" content-desc="" bounds="[100,1300][980,1400]" /></hierarchy>"""
UI_PLAIN = """<?xml version='1.0' encoding='UTF-8' standalone='yes' ?><hierarchy rotation="0">
<node text="Wait for it" content-desc="" bounds="[0,0][10,10]" /></hierarchy>"""

YAML = "appId: chesstier.app\n---\n- clearState\n- takeScreenshot: demo-01-abertura\n- takeScreenshot: demo-02-fim\n"


class RunMaestroTest(unittest.TestCase):
    def run_runner(self, ui=UI_PLAIN, **env_extra):
        d = tempfile.mkdtemp(); self.addCleanup(shutil.rmtree, d)
        repo = os.path.join(d, "repo"); os.makedirs(os.path.join(repo, "scripts", "qa")); os.makedirs(os.path.join(repo, "scripts", "emulator")); os.makedirs(os.path.join(repo, ".maestro"))
        shutil.copy(os.path.join(HERE, "run-maestro.sh"), os.path.join(repo, "scripts", "qa"))
        shutil.copy(os.path.join(ROOT, "scripts", "emulator", "uidump.py"), os.path.join(repo, "scripts", "emulator"))
        open(os.path.join(repo, ".maestro", "demo.yaml"), "w").write(YAML)
        bindir = os.path.join(d, "bin"); os.makedirs(bindir)
        for name, body in (("adb", FAKE_ADB), ("maestro", FAKE_MAESTRO)):
            p = os.path.join(bindir, name); open(p, "w").write(body); os.chmod(p, os.stat(p).st_mode | stat.S_IEXEC)
        uip = os.path.join(d, "ui.xml"); open(uip, "w", encoding="utf-8").write(ui)
        home = os.path.join(d, "home"); os.makedirs(home)
        env = dict(os.environ, PATH=bindir + os.pathsep + os.environ["PATH"], HOME=home, FAKE_LOG=os.path.join(d, "adb.log"),
                   FAKE_UI=uip, ANR_POLL="0.2")
        env.update(env_extra)
        out = os.path.join(d, "out")
        p = subprocess.run(["bash", os.path.join(repo, "scripts", "qa", "run-maestro.sh"), "--no-install", "-o", out], env=env, capture_output=True, text=True)
        log = open(env["FAKE_LOG"]).read() if os.path.exists(env["FAKE_LOG"]) else ""
        return p, out, log

    def test_syntax(self):
        self.assertEqual(subprocess.run(["bash", "-n", os.path.join(HERE, "run-maestro.sh")]).returncode, 0)

    def test_prints_are_copied_with_the_takescreenshot_name_and_counted(self):
        p, out, _ = self.run_runner()
        self.assertEqual(p.returncode, 0, p.stdout + p.stderr)
        self.assertEqual(sorted(os.listdir(os.path.join(out, "demo", "prints"))), ["demo-01-abertura.png", "demo-02-fim.png"])
        resumo = open(os.path.join(out, "resumo.md")).read()
        self.assertIn("| demo | PASSOU | 2/2 |", resumo)
        self.assertIn("prints=2\nesperados=2", open(os.path.join(out, "demo", "resultado.txt")).read())

    def test_a_missing_print_fails_even_when_maestro_passed(self):  # AC: 0 prints e PASSOU foi o achado do QA
        p, out, _ = self.run_runner(FAKE_SKIP="demo-02-fim")
        self.assertEqual(p.returncode, 1)
        self.assertIn("| demo | FALHOU | 1/2 |", open(os.path.join(out, "resumo.md")).read())
        self.assertIn("prints: 1 de 2 esperados", open(os.path.join(out, "demo", "maestro.log")).read())

    def test_maestro_failure_fails_the_script(self):
        p, out, _ = self.run_runner(FAKE_RC="1")
        self.assertEqual(p.returncode, 1)
        self.assertIn("| demo | FALHOU | 2/2 |", open(os.path.join(out, "resumo.md")).read())

    def test_system_ui_anr_gets_a_tap_on_wait_before_and_during_the_script(self):
        p, out, log = self.run_runner(ui=UI_ANR, FAKE_SLOW="1")
        self.assertEqual(p.returncode, 0, p.stdout + p.stderr)
        taps = [l for l in log.splitlines() if l.startswith("shell input tap")]
        self.assertTrue(taps, log)
        self.assertTrue(all(l == "shell input tap 540 1350" for l in taps), taps)  # centro do botão Wait, não o de "Close app"
        self.assertGreaterEqual(len(taps), 2)  # antes do roteiro e pelo menos uma vez durante
        with open(os.path.join(out, "demo", "resultado.txt")) as f:
            self.assertRegex(f.read(), r"anrs=[1-9]")

    def test_no_dialog_no_tap(self):
        _, _, log = self.run_runner(ui=UI_PLAIN)
        self.assertNotIn("shell input tap", log)


if __name__ == "__main__":
    unittest.main()
