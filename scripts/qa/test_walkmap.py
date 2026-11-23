import json
import os
import shutil
import stat
import subprocess
import tempfile
import unittest

import walkmap

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(HERE, "..", ".."))
MAP = os.path.join(ROOT, "docs", "qa", "mapa-de-telas.json")
TABS = ["Início", "Jogo livre", "Lições", "Academia", "Colecionáveis"]


class RealMapTest(unittest.TestCase):
    def setUp(self):
        self.m = walkmap.load(MAP)

    def test_map_is_valid(self):
        self.assertEqual(walkmap.validate(self.m, ROOT), [])

    def test_covers_every_tab_of_the_app(self):
        self.assertEqual(self.m["abas"], TABS)
        for tab in TABS:
            self.assertTrue([t for t in self.m["telas"] if t["aba"] == tab], tab)

    def test_every_deeplink_is_documented_in_launch_target(self):
        src = open(os.path.join(ROOT, "shared/src/commonMain/kotlin/app/chesstier/navigation/LaunchTarget.kt"), encoding="utf-8").read()
        for t in self.m["telas"]:
            if t["dev"]:
                head = t["dev"].split("/")[0]
                self.assertIn(head, src, t["id"])


class ExpectRequiredTest(unittest.TestCase):
    def test_every_non_manual_screen_has_a_real_expect(self):
        m = walkmap.load(MAP)
        for t in m["telas"]:
            if not t.get("manual"):
                self.assertTrue([e for e in t["expect"] if e.strip() not in ("", "-")], t["id"])

    def test_validate_rejects_empty_expect_on_non_manual(self):
        base = {"abas": ["A"], "telas": [{"id": "x", "aba": "A", "dev": "home", "origem": "#1", "ref": []}]}
        for ex in ([], ["-"], [" "]):
            base["telas"][0]["expect"] = ex
            self.assertIn("sem expect", "\n".join(walkmap.validate(base, ".")))
        base["telas"][0]["expect"] = ["Início"]
        self.assertEqual(walkmap.validate(base, "."), [])
        base["telas"][0].update(expect=[], manual=True)
        self.assertEqual(walkmap.validate(base, "."), [])


class MarkdownInStepTest(unittest.TestCase):
    def test_md_lists_every_screen_and_the_right_counts(self):
        m = walkmap.load(MAP)
        md = open(os.path.join(ROOT, "docs", "qa", "mapa-de-telas.md"), encoding="utf-8").read()
        for t in m["telas"]:
            self.assertIn("(`%s`)" % t["id"], md, t["id"])
            if t["dev"]:
                self.assertIn("`%s`" % t["dev"], md, t["id"])
        self.assertIn("**%d**" % len(m["telas"]), md)
        self.assertIn("**%d** abrem por deeplink" % sum(1 for t in m["telas"] if t["dev"]), md)


class ValidateTest(unittest.TestCase):
    def test_reports_each_kind_of_problem(self):
        m = {"abas": ["A", "B"], "telas": [
            {"id": "x", "aba": "A", "dev": "home", "origem": "#1", "ref": ["nao/existe.png"]},
            {"id": "x", "aba": "Z", "origem": ""},
        ]}
        errs = "\n".join(walkmap.validate(m, "/nonexistent"))
        for needle in ("id repetido", "aba desconhecida", "sem deeplink nem passos", "não existe", "sem issue", "aba sem nenhuma tela: B"):
            self.assertIn(needle, errs)


class ReportTest(unittest.TestCase):
    def test_report_marks_failures_and_copies_references(self):
        with tempfile.TemporaryDirectory() as d:
            ref = os.path.join(d, "ref.png"); open(ref, "wb").write(b"png")
            out = os.path.join(d, "out"); os.makedirs(os.path.join(out, "shots"))
            open(os.path.join(out, "shots", "a.png"), "wb").write(b"png")
            m = {"abas": ["A"], "telas": [
                {"id": "a", "nome": "Tela A", "aba": "A", "dev": "home", "ref": ["ref.png"], "origem": "#1"},
                {"id": "b", "nome": "Tela B", "aba": "A", "manual": True, "origem": "#2"}]}
            counts = walkmap.report(m, {"a": ("CRASH", "FATAL"), "b": ("MANUAL", "")}, out, d)
            self.assertEqual(counts, {"CRASH": 1, "MANUAL": 1})
            html = open(os.path.join(out, "report.html"), encoding="utf-8").read()
            self.assertIn("shots/a.png", html); self.assertIn("ref/a.png", html); self.assertIn("class='bad'", html)
            self.assertTrue(os.path.isfile(os.path.join(out, "ref", "a.png")))
            self.assertIn("| a | A | CRASH | FATAL |", open(os.path.join(out, "report.md"), encoding="utf-8").read())


FAKE_ADB = r"""#!/usr/bin/env bash
# Fake adb: logs every call; serves canned screens.
echo "$*" >> "$FAKE_LOG"
case "$1 $2" in
  "pull -q") if [ -n "${FAKE_EMPTY_FIRST:-}" ] && [ ! -e "$FAKE_LOG.empty" ]; then : > "$4"; touch "$FAKE_LOG.empty"; else cp "$FAKE_UI" "$4"; fi;;
  "shell settings") [ "$3" = get ] && { [ "$5" = hide_error_dialogs ] && echo null || echo 1.0; };;
  "exec-out screencap") printf 'PNG';;
  "logcat -b") [ -n "${FAKE_CRASH:-}" ] && echo "FATAL EXCEPTION: main";;
esac
exit 0
"""
UI_XML = """<?xml version='1.0' encoding='UTF-8' standalone='yes' ?><hierarchy rotation="0">
<node text="Início" content-desc="" bounds="[0,2200][270,2400]" />
<node text="Colecionáveis" content-desc="" bounds="[800,2200][1080,2400]" /></hierarchy>"""


class WalkScriptTest(unittest.TestCase):
    def run_walk(self, *args, crash=False, empty_first=False):
        d = tempfile.mkdtemp(); self.addCleanup(shutil.rmtree, d)
        bindir = os.path.join(d, "bin"); os.makedirs(bindir)
        adb = os.path.join(bindir, "adb"); open(adb, "w").write(FAKE_ADB); os.chmod(adb, os.stat(adb).st_mode | stat.S_IEXEC)
        ui = os.path.join(d, "ui.xml"); open(ui, "w", encoding="utf-8").write(UI_XML)
        env = dict(os.environ, PATH=bindir + os.pathsep + os.environ["PATH"], FAKE_LOG=os.path.join(d, "adb.log"),
                   FAKE_UI=ui, WALK_SETTLE="0", WALK_EXPECT_S="2", WALK_ESPERA_MAX="2", FLOW_S="2")
        if crash:
            env["FAKE_CRASH"] = "1"
        if empty_first:
            env["FAKE_EMPTY_FIRST"] = "1"
        out = os.path.join(d, "out")
        p = subprocess.run(["bash", os.path.join(HERE, "walk.sh"), "-o", out, *args], env=env, capture_output=True, text=True)
        return p, out, open(env["FAKE_LOG"]).read() if os.path.exists(env["FAKE_LOG"]) else ""

    def test_syntax(self):
        self.assertEqual(subprocess.run(["bash", "-n", os.path.join(HERE, "walk.sh")]).returncode, 0)

    def test_validate_and_list_need_no_adb(self):
        p = subprocess.run(["bash", os.path.join(HERE, "walk.sh"), "--validate"], capture_output=True, text=True)
        self.assertEqual(p.returncode, 0, p.stdout + p.stderr)
        p = subprocess.run(["bash", os.path.join(HERE, "walk.sh"), "--list", "--only", "collectibles"], capture_output=True, text=True)
        self.assertTrue(p.stdout.startswith("collectibles\tcollectibles\t0"), p.stdout)

    def test_walk_one_screen_opens_its_deeplink_and_reports_ok(self):
        p, out, log = self.run_walk("--only", "collectibles")
        self.assertEqual(p.returncode, 0, p.stdout + p.stderr)
        self.assertIn("chesstier-debug://open/collectibles", log)
        self.assertIn("collectibles\tOK", open(os.path.join(out, "results.tsv"), encoding="utf-8").read())
        self.assertTrue(os.path.isfile(os.path.join(out, "shots", "collectibles.png")))
        self.assertTrue(os.path.isfile(os.path.join(out, "report.html")))

    def test_missing_expected_text_fails_the_walk(self):
        p, out, _ = self.run_walk("--only", "intro-video")  # expects "Pular", not on the fake screen
        self.assertNotEqual(p.returncode, 0)
        self.assertIn("intro-video\tFALHOU\ttexto ausente: Pular", open(os.path.join(out, "results.tsv"), encoding="utf-8").read())

    def test_crash_in_logcat_fails_the_walk(self):
        p, out, _ = self.run_walk("--only", "home", crash=True)
        self.assertNotEqual(p.returncode, 0)
        self.assertIn("home\tCRASH", open(os.path.join(out, "results.tsv"), encoding="utf-8").read())

    def test_settings_are_restored_at_the_end(self):
        p, _, log = self.run_walk("--only", "collectibles")
        self.assertEqual(p.returncode, 0, p.stdout + p.stderr)
        lines = log.splitlines()
        self.assertIn("shell settings put global hide_error_dialogs 1", lines)
        self.assertIn("shell settings put global window_animation_scale 0", lines)
        self.assertEqual(lines[-1 - lines[::-1].index("shell settings delete global hide_error_dialogs")], "shell settings delete global hide_error_dialogs")
        self.assertGreater(len(lines) - 1 - lines[::-1].index("shell settings put global animator_duration_scale 1.0"), lines.index("shell settings put global animator_duration_scale 0"))

    def test_settings_are_restored_when_the_walk_fails(self):
        p, _, log = self.run_walk("--only", "intro-video")
        self.assertNotEqual(p.returncode, 0)
        self.assertIn("shell settings delete global hide_error_dialogs", log)

    def test_empty_ui_dump_is_retried(self):
        p, out, _ = self.run_walk("--only", "collectibles", empty_first=True)
        self.assertEqual(p.returncode, 0, p.stdout + p.stderr)
        self.assertNotIn("ParseError", p.stderr + p.stdout)
        self.assertIn("collectibles\tOK", open(os.path.join(out, "results.tsv"), encoding="utf-8").read())

    def test_flows_never_pass_on_a_screen_that_did_not_change(self):
        for tela in ("free-match", "play-lesson", "tactics-daily"):
            p, out, log = self.run_walk("--only", tela)
            self.assertNotEqual(p.returncode, 0, tela)
            self.assertIn(tela + "\tFALHOU", open(os.path.join(out, "results.tsv"), encoding="utf-8").read())
            self.assertNotIn("input tap 540", log)  # nada de coordenada fixa

    def test_manual_screens_are_marked_not_walked(self):
        p, out, _ = self.run_walk("--only", "collectible-detail")
        self.assertEqual(p.returncode, 0, p.stdout + p.stderr)
        self.assertIn("collectible-detail\tMANUAL", open(os.path.join(out, "results.tsv"), encoding="utf-8").read())


if __name__ == "__main__":
    unittest.main()
