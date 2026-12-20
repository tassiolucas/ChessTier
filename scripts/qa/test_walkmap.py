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
# Fake adb: logs every call; serves canned screens. Knobs (env): FAKE_CRASH=app|other, FAKE_ANR=always|once|other,
# FAKE_NOPID=1 (processo morto), FAKE_UI2/FAKE_UI_AFTER_SWIPES (a 2ª tela aparece depois de N swipes),
# FAKE_LAG=s (dorme s segundos em cada chamada: simula host carregado).
echo "$*" >> "$FAKE_LOG"
[ -n "${FAKE_LAG:-}" ] && sleep "$FAKE_LAG"
case "$1 $2" in
  "pull -q")
    if [ -n "${FAKE_EMPTY_FIRST:-}" ] && [ ! -e "$FAKE_LOG.empty" ]; then : > "$4"; touch "$FAKE_LOG.empty"
    elif [ -n "${FAKE_UI_AFTER_SWIPES:-}" ] && [ "$(grep -c '^shell input swipe' "$FAKE_LOG")" -ge "$FAKE_UI_AFTER_SWIPES" ]; then cp "$FAKE_UI2" "$4"
    elif [ -n "${FAKE_UI_AFTER_TAPS:-}" ] && [ "$(grep -c '^shell input tap' "$FAKE_LOG")" -ge "$FAKE_UI_AFTER_TAPS" ] \
         && { [ -z "${FAKE_UI2_ONCE:-}" ] || [ ! -e "$FAKE_LOG.once" ]; }; then cp "$FAKE_UI2" "$4"; touch "$FAKE_LOG.once"
    else cp "$FAKE_UI" "$4"; fi;;
  "shell settings") [ "$3" = get ] && { [ "$5" = hide_error_dialogs ] && echo null || echo 1.0; };;
  "shell pidof") [ -z "${FAKE_NOPID:-}" ] && echo 1234;;
  "exec-out screencap") printf 'PNG';;
esac
case "$*" in
  "logcat -b crash -d")
    case "${FAKE_CRASH:-}" in
      app) printf 'E AndroidRuntime: FATAL EXCEPTION: main\nE AndroidRuntime: Process: chesstier.app, PID: 99\n';;
      other) printf 'E AndroidRuntime: FATAL EXCEPTION: main\nE AndroidRuntime: Process: com.android.commands.uiautomator, PID: 7\n';;
    esac;;
  "logcat -d")
    n=$(grep -c '^logcat -c$' "$FAKE_LOG")
    case "${FAKE_ANR:-}" in
      always) echo "E ActivityManager: ANR in chesstier.app (chesstier.app/app.chesstier.MainActivity)";;
      once) [ "$n" -le 1 ] && echo "E ActivityManager: ANR in chesstier.app (chesstier.app/app.chesstier.MainActivity)";;
      other) echo "E ActivityManager: ANR in com.other.app (com.other.app/.Main)";;
    esac;;
esac
exit 0
"""
UI_XML = """<?xml version='1.0' encoding='UTF-8' standalone='yes' ?><hierarchy rotation="0">
<node text="Início" content-desc="" bounds="[0,2200][270,2400]" />
<node text="Iniciar Lições" content-desc="" bounds="[40,900][1040,1040]" />
<node text="Ir para a Academia" content-desc="" bounds="[40,1080][1040,1220]" />
<node text="Iniciar Jogo Livre" content-desc="" bounds="[40,1260][1040,1400]" />
<node text="Colecionáveis" content-desc="" bounds="[800,2200][1080,2400]" /></hierarchy>"""
UI_DIALOG = """<?xml version='1.0' encoding='UTF-8' standalone='yes' ?><hierarchy rotation="0">
<node text="ChessTier isn't responding" content-desc="" bounds="[100,900][980,1000]" />
<node text="Início" content-desc="" bounds="[0,2200][270,2400]" /></hierarchy>"""
UI_TRAIL_TOP = """<?xml version='1.0' encoding='UTF-8' standalone='yes' ?><hierarchy rotation="0">
<node text="Rua dos Gatos" content-desc="" bounds="[0,100][1080,200]" />
<node text="Termine com mate" content-desc="" bounds="[0,400][1080,600]" /></hierarchy>"""
UI_TRAIL_FIRST_STEPS = """<?xml version='1.0' encoding='UTF-8' standalone='yes' ?><hierarchy rotation="0">
<node text="Rua dos Gatos" content-desc="" bounds="[0,100][1080,200]" />
<node text="Como andam torre, bispo e dama" content-desc="" bounds="[0,300][1080,380]" />
<node text="Primeiros passos" content-desc="" bounds="[0,400][700,600]" />
<node text="Jogar" content-desc="" bounds="[760,440][1040,560]" /></hierarchy>"""
UI_TRAIL_FIRST_STEPS_EDGE = UI_TRAIL_FIRST_STEPS.replace("[0,400][700,600]", "[0,2330][700,2470]")
UI_INTRO = """<?xml version='1.0' encoding='UTF-8' standalone='yes' ?><hierarchy rotation="0">
<node text="Vamos do zero." content-desc="" bounds="[0,400][1080,600]" /></hierarchy>"""


class WalkScriptTest(unittest.TestCase):
    def run_walk(self, *args, crash=None, empty_first=False, ui=UI_XML, **extra):
        d = tempfile.mkdtemp(); self.addCleanup(shutil.rmtree, d)
        bindir = os.path.join(d, "bin"); os.makedirs(bindir)
        adb = os.path.join(bindir, "adb"); open(adb, "w").write(FAKE_ADB); os.chmod(adb, os.stat(adb).st_mode | stat.S_IEXEC)
        uip = os.path.join(d, "ui.xml"); open(uip, "w", encoding="utf-8").write(ui)
        env = dict(os.environ, PATH=bindir + os.pathsep + os.environ["PATH"], FAKE_LOG=os.path.join(d, "adb.log"),
                   FAKE_UI=uip, WALK_SETTLE="0", WALK_EXPECT_S="2", WALK_ESPERA_MAX="2", FLOW_S="2", WALK_RETRY_WAIT="0")
        if crash:
            env["FAKE_CRASH"] = crash
        if empty_first:
            env["FAKE_EMPTY_FIRST"] = "1"
        env.update(extra)
        if "ui2" in extra:
            ui2 = os.path.join(d, "ui2.xml"); open(ui2, "w", encoding="utf-8").write(env.pop("ui2")); env["FAKE_UI2"] = ui2
        out = os.path.join(d, "out")
        p = subprocess.run(["bash", os.path.join(HERE, "walk.sh"), "-o", out, *args], env=env, capture_output=True, text=True)
        return p, out, open(env["FAKE_LOG"]).read() if os.path.exists(env["FAKE_LOG"]) else ""

    def results(self, out):
        return open(os.path.join(out, "results.tsv"), encoding="utf-8").read()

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

    def test_intro_video_walk_taps_the_screen_until_the_transparent_pular_shows(self):  # #638
        ui_pular = UI_XML.replace("</hierarchy>", '<node text="Pular" content-desc="" bounds="[800,100][1000,200]" /></hierarchy>')
        p, out, log = self.run_walk("--only", "intro-video", ui=UI_XML, ui2=ui_pular, FAKE_UI_AFTER_TAPS="2", WALK_EXPECT_S="20", WALK_ESPERA_MAX="20")
        self.assertEqual(p.returncode, 0, p.stdout + p.stderr)
        self.assertIn("input tap 540 1200", log)  # centro da tela (1080x2400 padrão), nunca coordenada de botão
        self.assertIn("intro-video\tOK", self.results(out))

    def test_intro_video_pular_that_hides_right_after_being_seen_still_passes(self):  # #661: os controles somem em ~3s
        ui_pular = UI_XML.replace("</hierarchy>", '<node text="Pular" content-desc="" bounds="[800,100][1000,200]" /></hierarchy>')
        p, out, _ = self.run_walk("--only", "intro-video", ui=UI_XML, ui2=ui_pular, FAKE_UI_AFTER_TAPS="2", FAKE_UI2_ONCE="1", WALK_EXPECT_S="20", WALK_ESPERA_MAX="20")
        self.assertEqual(p.returncode, 0, p.stdout + p.stderr)
        self.assertIn("intro-video\tOK", self.results(out))

    def test_crash_in_logcat_fails_the_walk(self):
        p, out, _ = self.run_walk("--only", "home", crash="app")
        self.assertNotEqual(p.returncode, 0)
        self.assertIn("home\tCRASH\tFATAL EXCEPTION", self.results(out))
        self.assertTrue(os.path.isfile(os.path.join(out, "shots", "home.png")))
        self.assertTrue(os.path.isfile(os.path.join(out, "logcat-home.txt")))

    def test_fatal_exception_of_another_process_is_not_a_crash(self):  # ex.: o NPE do próprio uiautomator dump
        p, out, _ = self.run_walk("--only", "home", crash="other")
        self.assertEqual(p.returncode, 0, p.stdout + p.stderr)
        self.assertIn("home\tOK", self.results(out))

    def test_anr_of_another_app_is_ignored(self):
        p, out, _ = self.run_walk("--only", "home", FAKE_ANR="other")
        self.assertEqual(p.returncode, 0, p.stdout + p.stderr)
        self.assertIn("home\tOK", self.results(out))

    def test_dead_process_is_a_crash_with_its_own_screenshot(self):
        p, out, _ = self.run_walk("--only", "home", FAKE_NOPID="1")
        self.assertNotEqual(p.returncode, 0)
        self.assertIn("home\tCRASH\tprocesso chesstier.app morreu", self.results(out))
        self.assertTrue(os.path.isfile(os.path.join(out, "shots", "home.png")))

    def test_anr_dialog_is_kept_as_the_screenshot_and_marks_anr(self):
        p, out, log = self.run_walk("--only", "home", ui=UI_DIALOG, WALK_RETRY_WAIT="0")
        self.assertNotEqual(p.returncode, 0)
        self.assertIn("home\tANR", self.results(out))
        self.assertTrue(os.path.isfile(os.path.join(out, "shots", "home.png")))
        self.assertTrue(os.path.isfile(os.path.join(out, "shots", "home.ui.xml")))
        self.assertIn("isn't responding", open(os.path.join(out, "shots", "home.ui.xml"), encoding="utf-8").read())
        self.assertIn("hide_error_dialogs 0", log)  # o diálogo precisa aparecer para ser fotografado

    def test_cold_start_anr_is_retried_once_and_fails_if_it_repeats(self):
        p, out, log = self.run_walk("--only", "home", FAKE_ANR="always")
        self.assertNotEqual(p.returncode, 0)
        self.assertIn("home\tANR\tANR nas 2 tentativas", self.results(out))
        self.assertEqual(log.count("chesstier-debug://open/home"), 2)
        self.assertTrue(os.path.isfile(os.path.join(out, "shots", "home.anr1.png")))

    def test_cold_start_anr_that_passes_on_retry_is_ok_but_recorded(self):
        p, out, log = self.run_walk("--only", "home", FAKE_ANR="once")
        self.assertEqual(p.returncode, 0, p.stdout + p.stderr)
        self.assertEqual(log.count("chesstier-debug://open/home"), 2)
        self.assertIn("home\tOK\t[ANR recuperado] ANR no cold start na 1ª tentativa", self.results(out))
        self.assertIn("ANR no cold start recuperado na 2ª tentativa: 1 (home)", open(os.path.join(out, "report.md"), encoding="utf-8").read())

    def test_screen_timeout_cuts_a_stuck_screen(self):
        # Prova que o limite da TELA corta antes do limite global de espera (WALK_EXPECT_S), sem relógio de parede:
        # host carregado deixa cada chamada lenta (o teste já falhou com 27 s e 24 s), mas não aumenta QUANTAS
        # voltas de dump o walk dá. Cortado em 1 s: poucas voltas (a carga só as reduz). Sem corte, o walk
        # insistiria até WALK_EXPECT_S e daria dezenas de voltas.
        p, out, log = self.run_walk("--only", "intro-video", "--screen-timeout", "1", WALK_EXPECT_S="120")
        self.assertNotEqual(p.returncode, 0)
        self.assertIn("limite de 1s da tela", self.results(out))
        self.assertLessEqual(log.count("uiautomator dump"), 5, "a tela não foi cortada pelo limite de tela\n" + log)

    def test_total_timeout_leaves_the_rest_not_run_and_fails(self):
        p, out, _ = self.run_walk("--total-timeout", "2", WALK_SETTLE="3")
        self.assertNotEqual(p.returncode, 0)
        self.assertIn("NAO-RODOU\tlimite total de 2s", self.results(out))

    def test_timeouts_must_be_numbers(self):
        p, _, _ = self.run_walk("--only", "home", "--screen-timeout", "abc")
        self.assertEqual(p.returncode, 2)

    def test_play_lesson_scrolls_to_first_steps_and_taps_its_jogar_not_lesson_1(self):
        p, out, log = self.run_walk("--only", "play-lesson", ui=UI_TRAIL_TOP, ui2=UI_TRAIL_FIRST_STEPS, FAKE_UI_AFTER_SWIPES="2")
        lines = log.splitlines()
        swipes = [i for i, l in enumerate(lines) if l.startswith("shell input swipe")]
        taps = [i for i, l in enumerate(lines) if l.startswith("shell input tap")]
        self.assertEqual(len(swipes), 2, log)
        self.assertTrue(taps and taps[0] > swipes[-1], "tocou antes de rolar até Primeiros passos")
        self.assertIn("input tap 900 500", log)  # centro do botão "Jogar" da linha Primeiros passos
        self.assertNotIn("input tap 540 340", log)  # a Lição 1 está bloqueada: nunca tocar nela
        self.assertNotIn("play-lesson\tOK", self.results(out))  # a tela não muda no fake: não pode dar falso-OK

    def test_play_lesson_passes_only_when_the_intro_vamos_do_zero_opens(self):
        p, out, log = self.run_walk("--only", "play-lesson", ui=UI_TRAIL_FIRST_STEPS, ui2=UI_INTRO, FAKE_UI_AFTER_TAPS="1", WALK_LESSON1_AFTER_SKIP="0")
        self.assertEqual(p.returncode, 0, p.stdout + p.stderr)
        self.assertIn("input tap 900 500", log)
        self.assertIn("play-lesson\tOK", self.results(out))

    def test_play_lesson_fails_when_the_intro_repeats_sarahs_presentation(self):
        # AC-TUT-12: a intro "Vamos do zero." não pode trazer o banner "Oi! Eu sou a Sarah…"
        banner = UI_INTRO.replace("</hierarchy>", '<node text="Oi! Eu sou a Sarah. Aqui a gente começa devagar" content-desc="" bounds="[0,700][1080,800]" /></hierarchy>')
        p, out, log = self.run_walk("--only", "play-lesson", ui=UI_TRAIL_FIRST_STEPS, ui2=banner, FAKE_UI_AFTER_TAPS="1")
        self.assertNotIn("play-lesson\tOK", self.results(out))

    def test_play_lesson_keeps_scrolling_while_first_steps_is_only_peeking_at_the_edge(self):
        # r4 do #594: a linha aparecia cortada na borda; o toque no centro (y>2400) caía fora da tela
        p, out, log = self.run_walk("--only", "play-lesson", ui=UI_TRAIL_FIRST_STEPS_EDGE, ui2=UI_TRAIL_FIRST_STEPS, FAKE_UI_AFTER_SWIPES="3")
        lines = log.splitlines()
        swipes = [i for i, l in enumerate(lines) if l.startswith("shell input swipe")]
        taps = [i for i, l in enumerate(lines) if l.startswith("shell input tap")]
        self.assertGreaterEqual(len(swipes), 3, log)
        self.assertNotIn("input tap 540 2400", log)
        self.assertTrue(taps and taps[0] > swipes[2], "tocou na linha cortada na borda")
        self.assertIn("input tap 900 500", log)

    def test_settings_are_restored_at_the_end(self):
        p, _, log = self.run_walk("--only", "collectibles")
        self.assertEqual(p.returncode, 0, p.stdout + p.stderr)
        lines = log.splitlines()
        self.assertIn("shell settings put global hide_error_dialogs 0", lines)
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
