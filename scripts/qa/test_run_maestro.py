"""run-maestro.sh com adb e maestro de mentira: prints com nome estável, contagem no resumo vigia por logcat, crash só do app e paisagem travada (#678)."""
import os
import shutil
import stat
import subprocess
import tempfile
import time
import unittest

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(HERE, "..", ".."))

FAKE_ADB = r"""#!/usr/bin/env bash
echo "$*" >> "$FAKE_LOG"
case "$1 $2" in
  "get-state "*) echo device;;
  "shell pm") echo "Scheme: chesstier-debug";;
  "shell settings") [ "$3" = get ] && echo 1;;
  "shell monkey") touch "$FAKE_LOG.fg";;  # o app foi para a frente
  # FAKE_LAUNCHER_LOCK: o launcher (retrato travado) está na frente até o runner abrir o app
  # FAKE_WIN_ROT / FAKE_DISP_ROT: rotação vista pelo dumpsys window (janela em foco) e pelo dumpsys display (tela); ambos caem em FAKE_ROT.
  # FAKE_ROT_AFTER=N: a rotação só "pega" a partir da N-ésima consulta (emulador lento); antes disso tudo mostra retrato.
  "shell dumpsys") n=$(( $(cat "$FAKE_LOG.polls" 2>/dev/null || echo 0) + 1 )); echo $n > "$FAKE_LOG.polls"
    rot=${FAKE_ROT:-1}; [ "$n" -le "${FAKE_ROT_AFTER:-0}" ] && rot=0
    if [ "$3" = display ]; then echo "    mBaseDisplayInfo=DisplayInfo{\"Built-in Screen\", real 1080 x 2400, rotation ${FAKE_DISP_ROT:-$rot}, density 420}"
    elif [ -n "${FAKE_LAUNCHER_LOCK:-}" ] && [ ! -e "$FAKE_LOG.fg" ]; then echo "    mRotation=0"; else echo "    mRotation=${FAKE_WIN_ROT:-$rot}"; fi;;  # Android 14: sem SurfaceOrientation no dumpsys input
  "logcat -d") [ -n "${FAKE_LOGCAT:-}" ] && cat "$FAKE_LOGCAT";;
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
  [ "$s" = "${FAKE_SKIP:-}" ] || python3 -I -c 'import struct,sys;open(sys.argv[1],"wb").write(b"\x89PNG\r\n\x1a\n"+struct.pack(">I",13)+b"IHDR"+struct.pack(">II",int(sys.argv[2]),int(sys.argv[3])))' "$d/screenshot-$s-1732.png" "${FAKE_W:-1080}" "${FAKE_H:-2400}"
done
exit ${FAKE_RC:-0}
"""
FAKE_PREP = "#!/usr/bin/env bash\necho chamado >> \"$FAKE_LOG.prep\"\n[ -n \"${PREP_RC:-}\" ] && echo 'PREPARO FALHOU: teste' && exit \"$PREP_RC\"\nexit 0\n"
YAML = "appId: chesstier.app\n---\n- clearState\n- takeScreenshot: demo-01-abertura\n- takeScreenshot: demo-02-fim\n"


class RunMaestroTest(unittest.TestCase):
    def run_runner(self, flow="demo", **env_extra):
        d = tempfile.mkdtemp(); self.addCleanup(shutil.rmtree, d)
        repo = os.path.join(d, "repo"); os.makedirs(os.path.join(repo, "scripts", "qa")); os.makedirs(os.path.join(repo, "scripts", "emulator")); os.makedirs(os.path.join(repo, ".maestro"))
        shutil.copy(os.path.join(HERE, "run-maestro.sh"), os.path.join(repo, "scripts", "qa"))
        shutil.copy(os.path.join(HERE, "voice_check.py"), os.path.join(repo, "scripts", "qa"))
        with open(os.path.join(repo, "scripts", "qa", "prepara-motor.sh"), "w") as f: f.write(FAKE_PREP)
        open(os.path.join(repo, ".maestro", flow + ".yaml"), "w").write(env_extra.pop("YAML_TEXT", YAML))
        bindir = os.path.join(d, "bin"); os.makedirs(bindir)
        for name, body in (("adb", FAKE_ADB), ("maestro", FAKE_MAESTRO)):
            p = os.path.join(bindir, name); open(p, "w").write(body); os.chmod(p, os.stat(p).st_mode | stat.S_IEXEC)
        home = os.path.join(d, "home"); os.makedirs(home)
        env = dict(os.environ, PATH=bindir + os.pathsep + os.environ["PATH"], HOME=home, FAKE_LOG=os.path.join(d, "adb.log"),
                   FAKE_LOGCAT=os.path.join(d, "logcat.txt"))
        if "FAKE_LOGCAT_TEXT" in env_extra: open(env["FAKE_LOGCAT"], "w").write(env_extra.pop("FAKE_LOGCAT_TEXT"))
        env.update(env_extra)
        out = os.path.join(d, "out")
        p = subprocess.run(["bash", os.path.join(repo, "scripts", "qa", "run-maestro.sh"), "--no-install", "-o", out], env=env, capture_output=True, text=True)
        log = open(env["FAKE_LOG"]).read() if os.path.exists(env["FAKE_LOG"]) else ""
        return p, out, log

    def test_engine_net_is_prepared_before_the_flow_AC_REV_01_839(self):
        # AC-REV-01 / #839: a revisão ao vivo precisa da rede do Stockfish; o runner a prepara antes dos roteiros.
        p, out, _ = self.run_runner()
        self.assertEqual(p.returncode, 0, p.stdout + p.stderr)
        self.assertTrue(os.path.exists(os.path.join(os.path.dirname(out), "adb.log.prep")), "prepara-motor.sh não foi chamado")

    def test_engine_prep_failure_only_warns_AC_REV_01_839(self):
        p, out, _ = self.run_runner(PREP_RC="1")
        self.assertEqual(p.returncode, 0, p.stdout + p.stderr)
        self.assertIn("AVISO: prepara-motor.sh falhou", p.stderr)
        self.assertIn("PREPARO FALHOU", open(os.path.join(out, "prepara-motor.txt")).read())

    def test_engine_prep_can_be_skipped_839(self):
        p, out, _ = self.run_runner(PREP_MOTOR="0")
        self.assertEqual(p.returncode, 0, p.stdout + p.stderr)
        self.assertFalse(os.path.exists(os.path.join(os.path.dirname(out), "adb.log.prep")))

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

    # AC (reteste #678): o vigia de ANR rodava `uiautomator dump` a cada 3 s e colidia com o Maestro.
    def test_runner_never_calls_uiautomator(self):
        p, _, log = self.run_runner()
        self.assertEqual(p.returncode, 0, p.stdout + p.stderr)
        self.assertNotIn("uiautomator", log)
        self.assertNotIn("uiautomator", open(os.path.join(HERE, "run-maestro.sh")).read().replace("uiautomator dump colidia", "").split("set -u")[1])

    def test_error_dialogs_are_hidden_during_the_suite_and_restored(self):
        _, _, log = self.run_runner()
        lines = [l for l in log.splitlines() if "hide_error_dialogs" in l]
        self.assertIn("shell settings put global hide_error_dialogs 1", lines)
        self.assertTrue(lines[-1].startswith("shell settings put global hide_error_dialogs"), lines)  # restaurado ao fim

    def test_a_fatal_of_another_process_is_not_an_app_crash(self):
        fatal_uia = "E/AndroidRuntime( 99): FATAL EXCEPTION: main\nE/AndroidRuntime( 99): Process: uiautomator, PID: 99\nE/AndroidRuntime( 99): java.lang.IllegalStateException: UiAutomationService already registered!\n"
        p, out, _ = self.run_runner(FAKE_LOGCAT_TEXT=fatal_uia)
        self.assertEqual(p.returncode, 0, p.stdout + p.stderr)
        self.assertIn("| demo | PASSOU |", open(os.path.join(out, "resumo.md")).read())

    def test_a_fatal_of_the_app_fails(self):
        fatal = "E/AndroidRuntime(123): FATAL EXCEPTION: main\nE/AndroidRuntime(123): Process: chesstier.app, PID: 123\n"
        p, out, _ = self.run_runner(FAKE_LOGCAT_TEXT=fatal)
        self.assertEqual(p.returncode, 1)
        self.assertIn("crash de chesstier.app", open(os.path.join(out, "demo", "maestro.log")).read())

    def test_system_ui_anr_is_counted_but_does_not_fail(self):
        p, out, _ = self.run_runner(FAKE_LOGCAT_TEXT="E/ActivityManager( 1): ANR in com.android.systemui\n")
        self.assertEqual(p.returncode, 0, p.stdout + p.stderr)
        self.assertIn("anrs=1", open(os.path.join(out, "demo", "resultado.txt")).read())

    def test_app_anr_fails(self):
        p, _, _ = self.run_runner(FAKE_LOGCAT_TEXT="E/ActivityManager( 1): ANR in chesstier.app (chesstier.app/.MainActivity)\n")
        self.assertEqual(p.returncode, 1)

    # AC (reteste #678): paisagem-fonte13 saía 1080x2400 (retrato).
    def test_landscape_flow_locks_rotation_and_requires_wide_prints(self):
        p, _, log = self.run_runner(flow="paisagem-demo", FAKE_W="2400", FAKE_H="1080")
        self.assertEqual(p.returncode, 0, p.stdout + p.stderr)
        self.assertIn("shell settings put system accelerometer_rotation 0", log)

    def test_landscape_flow_fails_on_portrait_prints(self):
        p, out, _ = self.run_runner(flow="paisagem-demo", FAKE_W="1080", FAKE_H="2400")
        self.assertEqual(p.returncode, 1)
        self.assertIn("print em retrato", open(os.path.join(out, "paisagem-demo", "maestro.log")).read())

    def test_rotation_is_checked_by_mrotation_of_dumpsys_window(self):
        p, _, log = self.run_runner(flow="paisagem-demo", FAKE_W="2400", FAKE_H="1080")
        self.assertIn("shell dumpsys window", log)
        self.assertNotIn("dumpsys input", log)

    def test_landscape_flow_fails_when_rotation_does_not_apply(self):
        p, out, _ = self.run_runner(flow="paisagem-demo", FAKE_ROT="0", FAKE_W="2400", FAKE_H="1080", ROT_WAIT_S="1", ROT_POLL_S="0.2")
        self.assertEqual(p.returncode, 1)
        self.assertIn("rotação em paisagem não aplicou", open(os.path.join(out, "paisagem-demo", "maestro.log")).read())

    # AC-LAY-01 (QA #784): sozinho, o roteiro começa no launcher (mRotation=0 apesar de user_rotation=1); o runner tem de pôr o app na frente antes de conferir.
    def test_ac_lay_01_landscape_check_brings_the_app_to_the_front_first(self):
        p, out, log = self.run_runner(flow="paisagem-demo", FAKE_LAUNCHER_LOCK="1", FAKE_W="2400", FAKE_H="1080")
        self.assertEqual(p.returncode, 0, p.stdout + p.stderr)
        self.assertIn("shell monkey -p chesstier.app", log)
        self.assertNotIn("rotação em paisagem não aplicou", open(os.path.join(out, "paisagem-demo", "maestro.log")).read())

    def test_portrait_flow_does_not_require_wide_prints(self):
        p, _, log = self.run_runner()
        self.assertEqual(p.returncode, 0, p.stdout + p.stderr)
        self.assertIn("shell wm user-rotation lock 0", log)

    # #791: a rotação vai por `wm user-rotation lock/free` (como o gate-android.sh, #823), nunca por `settings put system user_rotation`.
    def test_791_landscape_uses_wm_user_rotation_lock_and_frees_it_at_the_end(self):
        p, _, log = self.run_runner(flow="paisagem-demo", FAKE_W="2400", FAKE_H="1080")
        self.assertEqual(p.returncode, 0, p.stdout + p.stderr)
        lines = log.splitlines()
        self.assertIn("shell wm user-rotation lock 1", lines)
        self.assertNotIn("shell settings put system user_rotation 1", lines)
        self.assertIn("shell wm user-rotation free", lines)
        self.assertGreater(len(lines) - 1 - lines[::-1].index("shell wm user-rotation free"), lines.index("shell wm user-rotation lock 1"), "o free vem depois do lock")

    def test_791_the_rotation_check_accepts_mrotation_1_or_3_only_as_a_whole_value(self):
        # mRotation=10 (lixo) não vale como paisagem: o gate-android.sh usa o mesmo `( |$)`.
        p, out, _ = self.run_runner(flow="paisagem-demo", FAKE_ROT="10", FAKE_W="2400", FAKE_H="1080", ROT_WAIT_S="1", ROT_POLL_S="0.2")
        self.assertEqual(p.returncode, 1)

    # AC-LAY-01 / #791: a pré-checagem esperava só o mRotation da JANELA em foco (às vezes 0 com a tela já em paisagem e o Maestro 7/7 em paisagem).
    # A rotação aplicada é a da TELA: o dumpsys display também vale.
    def test_791_ac_lay_01_display_rotation_counts_when_the_focused_window_still_says_portrait(self):
        p, out, _ = self.run_runner(flow="paisagem-demo", FAKE_WIN_ROT="0", FAKE_DISP_ROT="1", FAKE_W="2400", FAKE_H="1080", ROT_WAIT_S="3")
        self.assertEqual(p.returncode, 0, p.stdout + p.stderr)
        self.assertNotIn("rotação em paisagem não aplicou", open(os.path.join(out, "paisagem-demo", "maestro.log")).read())

    # AC-LAY-01 / #791: espera pela rotação aplicada, não por tempo fixo: pega na 4ª consulta, o runner segue assim que vê e não desiste antes do prazo.
    def test_791_ac_lay_01_waits_for_the_applied_rotation_and_proceeds_as_soon_as_it_is_seen(self):
        p, out, log = self.run_runner(flow="paisagem-demo", FAKE_ROT_AFTER="6", FAKE_W="2400", FAKE_H="1080", ROT_WAIT_S="30", ROT_POLL_S="0.1")
        self.assertEqual(p.returncode, 0, p.stdout + p.stderr)
        self.assertNotIn("rotação em paisagem não aplicou", open(os.path.join(out, "paisagem-demo", "maestro.log")).read())

    def test_791_ac_lay_01_gives_up_only_after_the_deadline(self):
        t0 = time.monotonic()
        p, out, _ = self.run_runner(flow="paisagem-demo", FAKE_ROT="0", FAKE_W="2400", FAKE_H="1080", ROT_WAIT_S="1", ROT_POLL_S="0.2")
        self.assertEqual(p.returncode, 1)
        self.assertLess(time.monotonic() - t0, 15, "o prazo da espera é ROT_WAIT_S, não 30 s fixos")
        self.assertIn("rotação em paisagem não aplicou", open(os.path.join(out, "paisagem-demo", "maestro.log")).read())

    # AC-VOZ-01 / AC-VOZ-07: a linha `# voz:` do roteiro liga a checagem do logcat; fala da Sarah pelo TTS reprova o roteiro.
    VOZ_YAML = "# voz: sem-tts-sarah min-fala-sarah=1\n" + YAML
    SARAH_TTS = "11-27 12:00:00.000 I/ChessTier/Voice( 1): fala owner=sarah ids=PARTIDA.inicio.1 motor=tts pacote=true available=true hasPack=true motivo=x\n"

    def test_ac_voz_01_sarah_tts_in_the_log_fails_the_script(self):
        p, out, _ = self.run_runner(YAML_TEXT=self.VOZ_YAML, FAKE_LOGCAT_TEXT=self.SARAH_TTS)
        self.assertEqual(p.returncode, 1, p.stdout + p.stderr)
        self.assertIn("VOZ FALHOU: sem-tts-sarah", open(os.path.join(out, "demo", "maestro.log")).read())
        self.assertIn("voz=FALHOU", open(os.path.join(out, "demo", "resultado.txt")).read())

    def test_ac_voz_01_sarah_pack_in_the_log_passes_the_script(self):
        ok = self.SARAH_TTS.replace("motor=tts", "motor=pack")
        p, out, _ = self.run_runner(YAML_TEXT=self.VOZ_YAML, FAKE_LOGCAT_TEXT=ok)
        self.assertEqual(p.returncode, 0, p.stdout + p.stderr)
        # a coluna "Segundos" é o relógio da execução (0 ou 1 conforme o instante): fora da asserção (flaky)
        self.assertRegex(open(os.path.join(out, "resumo.md")).read(), r"\| demo \| PASSOU \| 2/2 \| 1 \| \d+ \| 0 \| OK \|")

    def test_a_script_without_voice_line_is_not_checked(self):
        p, out, _ = self.run_runner(FAKE_LOGCAT_TEXT=self.SARAH_TTS)
        self.assertEqual(p.returncode, 0, p.stdout + p.stderr)
        self.assertIn("voz=-", open(os.path.join(out, "demo", "resultado.txt")).read())


if __name__ == "__main__":
    unittest.main()
