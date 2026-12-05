"""gate-android.sh e gate_android.py com adb de mentira (sem emulador): o gate só aprova com tudo provado."""
import json
import os
import shutil
import signal
import stat
import subprocess
import tempfile
import unittest

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(HERE, "..", ".."))

# O estado do aparelho de mentira fica em $FAKE_DIR: pid do app (some no force-stop/kill), rotação, log.
FAKE_ADB = r"""#!/usr/bin/env bash
D=$FAKE_DIR; echo "$*" >> "$D/calls"
newpid() { [ -e "$D/pid" ] || echo $((1000 + RANDOM)) > "$D/pid"; }
case "$1" in
  get-state) echo device;;
  uninstall|install) echo Success;;
  pull) case "$3" in *.mp4) [ -e "$D/semvideo" ] && exit 1; printf MP4 > "$4"; exit 0;; esac
        python3 -I -c '
import sys
t=[l.rstrip("\n") for l in open(sys.argv[1])]
n="".join(f"<node text=\"{x}\" content-desc=\"\" bounds=\"[0,{100+i*50}][400,{140+i*50}]\"/>" for i,x in enumerate(t))
open(sys.argv[2],"w").write("<hierarchy>"+n+"</hierarchy>")' "$D/texts" "$4";;
  exec-out) printf 'PNG';;
  logcat) [ "$2" = -c ] || cat "$D/logcat";;
  emu) [ -e "$D/noemu" ] && { echo KO; exit 1; }
       [ "$2 $3" = "sensor status" ] && echo "acceleration: enabled"
       [ "$3" = set ] && [ -e "$D/shake" ] && touch "$D/shaken";;
  shell) shift
    case "$1" in
      pm) echo package:/data/app/x/base.apk;;
      getprop) echo 34;;
      monkey|am) case "$2" in force-stop) rm -f "$D/pid";; kill) [ -e "$D/unkillable" ] || rm -f "$D/pid";; *) newpid;; esac;;
      pidof) [ "$2" = chesstier.app ] && [ -e "$D/pid" ] && cat "$D/pid";;
      settings) [ "$2" = put ] && [ "$4" = user_rotation ] && echo "$5" > "$D/rot"; [ "$2" = get ] && echo null;;
      dumpsys) echo "    mRotation=$(cat "$D/rot" 2>/dev/null || echo 0)";;
      wm) [ "$2" = user-rotation ] && [ "$3" = lock ] && echo "$4" > "$D/rot";;
    esac;;
esac
exit 0
"""
GOOD_LOG = """11-30 10:00:00.000 I/ChessTier/Voice(1): fala owner=sarah ids=PARTIDA.inicio.3 motor=pack pacote=true available=true hasPack=true loadingPack=false motivo=ok
11-30 10:00:00.100 I/ChessTier/Voice(1): play PARTIDA.inicio.3 abc12345
11-30 10:00:01.000 I/ChessTier/Engine(1): analista pronto redes=2
11-30 10:00:02.000 I/ChessTier(1): Análise d=12 +0.30 e2e4 e7e5 g1f3
"""
TEXTS = ["Boas-vindas", "Início", "Lições", "Rua dos Gatos", "Lição 1 de 15", "Academia", "Começar a partida", "Colecionáveis", "Meu progresso",
         "Sem lances ainda", "Ligar o Dev Mode?", "Ligar", "DEV MODE", "Desligar"]


class GateAndroidTest(unittest.TestCase):
    def run_gate(self, logcat=GOOD_LOG, lean=False, texts=TEXTS, noemu=False, unkillable=False, semvideo=False, extra=(), env_extra=None):
        d = tempfile.mkdtemp(); self.addCleanup(shutil.rmtree, d)
        fake = os.path.join(d, "fake"); os.makedirs(fake)
        open(os.path.join(fake, "logcat"), "w").write(logcat)
        open(os.path.join(fake, "texts"), "w").write("\n".join(texts) + "\n")
        for flag, on in (("noemu", noemu), ("unkillable", unkillable), ("semvideo", semvideo)):
            if on: open(os.path.join(fake, flag), "w").close()
        bindir = os.path.join(d, "bin"); os.makedirs(bindir)
        p = os.path.join(bindir, "adb"); open(p, "w").write(FAKE_ADB); os.chmod(p, os.stat(p).st_mode | stat.S_IEXEC)
        apk = os.path.join(d, "app.apk")
        if lean:
            import zipfile
            with zipfile.ZipFile(apk, "w") as z: z.writestr("assets/engines/lean-stockfish", "lean")
        else: open(apk, "wb").write(b"apk")
        out = os.path.join(d, "out")
        env = dict(os.environ, PATH=bindir + os.pathsep + os.environ["PATH"], FAKE_DIR=fake, GATE_PACK_WAIT_S="0", GATE_VOZ_WAIT_S="4",
                   GATE_EXPECT_S="4", GATE_ANALISE_WAIT_S="2", GATE_PREP_MOTOR="0",
                   **{"GATE_LOCK": os.path.join(d, "emulador.lock"), "GATE_LOCK_WAIT_S": "1", **(env_extra or {})})
        # Sem capture_output/pipe: um filho em segundo plano (screenrecord, sleep) herdando o pipe fazia o communicate() esperar para sempre
        # na qabox, mesmo depois do timeout. Saída em arquivo e grupo de processos morto inteiro no timeout.
        cmd = ["bash", os.path.join(HERE, "gate-android.sh"), "-a", apk, "-o", out, "--sha", "abc123", *extra]
        with open(os.path.join(d, "stdout"), "w") as fo, open(os.path.join(d, "stderr"), "w") as fe:
            proc = subprocess.Popen(cmd, env=env, stdout=fo, stderr=fe, stdin=subprocess.DEVNULL, start_new_session=True)
            try:
                proc.wait(timeout=240)
            except subprocess.TimeoutExpired:
                os.killpg(proc.pid, signal.SIGKILL); proc.wait()
                self.fail("gate-android.sh passou de 240 s (grupo de processos morto)")
        with open(os.path.join(d, "stdout")) as fo, open(os.path.join(d, "stderr")) as fe:
            r = subprocess.CompletedProcess(cmd, proc.returncode, fo.read(), fe.read())
        self.calls = open(os.path.join(fake, "calls")).read().splitlines() if os.path.exists(os.path.join(fake, "calls")) else []
        vp = os.path.join(out, "videos", "telas.mp4")
        self.video_bytes = open(vp, "rb").read() if os.path.exists(vp) else None
        if not os.path.exists(os.path.join(out, "resultado.json")): return r, None, {}
        res = json.load(open(os.path.join(out, "resultado.json")))
        return r, res, {c["id"]: c for c in res["casos"]}

    def test_gate_records_a_short_video_of_the_main_screens_into_videos_826(self):
        # #826 (infra de release, promo da Play; sem id AC- no livro, o critério é o do issue): o gate curto grava
        # ~30 s das telas principais e deixa em videos/telas.mp4.
        r, res, casos = self.run_gate()
        self.assertTrue(any(c.startswith("shell screenrecord --time-limit 30 ") for c in self.calls), self.calls)
        self.assertTrue(any(c.startswith("shell pkill -2 screenrecord") for c in self.calls), self.calls)
        self.assertIn("videos/telas.mp4", casos["GATE-telas"]["evidencia"])
        self.assertEqual(self.video_bytes, b"MP4")

    def test_video_failure_does_not_fail_the_gate_826(self):
        r, res, casos = self.run_gate(semvideo=True)
        self.assertEqual(r.returncode, 0, r.stdout + r.stderr)
        self.assertIn("sem vídeo das telas", r.stderr)
        self.assertFalse(self.video_bytes)

    def test_syntax_and_help(self):
        subprocess.run(["bash", "-n", os.path.join(HERE, "gate-android.sh")], check=True)
        self.assertEqual(subprocess.run(["bash", os.path.join(HERE, "gate-android.sh"), "-h"], capture_output=True).returncode, 0)

    def test_everything_proved_is_approved(self):
        r, res, c = self.run_gate(extra=())
        # sem 'shake' no fake o sensor não dispara nada, mas o texto da pergunta está na tela falsa: o caso passa pela UI
        self.assertEqual(r.returncode, 0, r.stdout + r.stderr)
        self.assertEqual(res["veredito"], "aprovado")
        self.assertEqual(res["sha"], "abc123")
        for i in ("GATE-instalar", "GATE-abrir", "GATE-telas", "AC-VOZ-01", "AC-VOZ-04", "AC-VOZ-11", "GATE-sair-e-voltar", "GATE-girar",
                  "GATE-processo-morto", "AC-DEV-01", "GATE-analise", "GATE-logcat"):
            self.assertEqual(c[i]["resultado"], "ok", f"{i}: {c[i]}")

    def test_sarah_by_tts_fails_voice_cases_not_the_rest(self):
        # AC-VOZ-01: 'fala owner=sarah ... motor=tts' reprova o gate
        r, res, c = self.run_gate(logcat=GOOD_LOG.replace("motor=pack", "motor=tts"))
        self.assertEqual(r.returncode, 1)
        self.assertEqual(c["AC-VOZ-01"]["resultado"], "falha")
        self.assertEqual(c["AC-VOZ-11"]["resultado"], "falha")
        self.assertEqual(c["GATE-girar"]["resultado"], "ok")

    def test_gate_fails_when_analysis_is_not_available_AC_REV_01(self):
        # #839: sem o analista pronto no logcat o gate reprova e diz o motivo (rede não baixada / sem Wi-Fi / sem sinal)
        no_engine = GOOD_LOG.replace("analista pronto redes=2", "rede aguardando wifi stockfish/nn-b1a57edbea57 (Opções)").replace("ChessTier/Engine(1): ", "ChessTier/Engine(1): ")
        r, res, c = self.run_gate(logcat=no_engine)
        self.assertEqual(c["GATE-analise"]["resultado"], "falha"); self.assertIn("wifi", c["GATE-analise"]["nota"])
        self.assertEqual(r.returncode, 1); self.assertEqual(c["GATE-girar"]["resultado"], "ok")
        r, res, c = self.run_gate(logcat=GOOD_LOG.replace("I/ChessTier/Engine(1): analista pronto redes=2\n", ""))
        self.assertEqual(c["GATE-analise"]["resultado"], "falha"); self.assertIn("nenhum sinal", c["GATE-analise"]["nota"])
        self.assertIn("review/last", " ".join(self.calls))

    def test_gate_analise_plays_a_real_game_instead_of_the_lastGame_seed_AC_REV_01(self):
        # AC-REV-01 (achado do gate v15, rc-20261204c): `review/last?lastGame=1` grava a partida pronta e abre a revisão sem acionar o analista
        # (ele roda durante a partida). O GATE-analise tem de provocar a análise de verdade: partida pelo atalho `moves=`, em processo novo.
        r, res, c = self.run_gate()
        urls = [x for x in self.calls if "chesstier-debug://" in x]
        self.assertFalse(any("lastGame" in u for u in urls), urls)
        self.assertTrue(any("free-match" in u and "moves=" in u and "d8h4" in u for u in urls), urls)
        self.assertEqual(c["GATE-analise"]["resultado"], "ok")

    def test_gate_analise_full_stockfish_apk_accepts_redes_0_AC_REV_01(self):
        # APK debug com Stockfish completo: 'analista pronto redes=0' com análise funcionando é aprovado (MINR=0)
        log = GOOD_LOG.replace("redes=2", "redes=0")
        r, res, c = self.run_gate(logcat=log)
        self.assertEqual(c["GATE-analise"]["resultado"], "ok", c["GATE-analise"])

    def test_gate_analise_lean_apk_requires_2_nets_and_says_why_AC_REV_01(self):
        log = GOOD_LOG.replace("redes=2", "redes=0")
        r, res, c = self.run_gate(logcat=log, lean=True)
        self.assertEqual(c["GATE-analise"]["resultado"], "falha")
        self.assertIn("redes=0", c["GATE-analise"]["nota"]); self.assertIn("mínimo 2", c["GATE-analise"]["nota"])
        r, res, c = self.run_gate(lean=True)  # redes=2 no lean passa
        self.assertEqual(c["GATE-analise"]["resultado"], "ok")

    def test_gate_analise_fails_when_engine_is_ready_but_nothing_was_analysed_AC_REV_01(self):
        r, res, c = self.run_gate(logcat=GOOD_LOG.replace("Análise d=12", "x"))
        self.assertEqual(c["GATE-analise"]["resultado"], "falha"); self.assertIn("Análise d=", c["GATE-analise"]["nota"])

    def test_silent_sarah_fails(self):
        r, res, c = self.run_gate(logcat="")
        self.assertEqual(c["AC-VOZ-01"]["resultado"], "falha")
        self.assertIn("min-fala-sarah", c["AC-VOZ-01"]["nota"])

    def test_fatal_of_the_app_fails_but_other_process_does_not(self):
        fatal = lambda proc: ("E/AndroidRuntime(9): FATAL EXCEPTION: main\nE/AndroidRuntime(9): Process: %s, PID: 9\n"
                              "E/AndroidRuntime(9): java.lang.NullPointerException\n" % proc)
        r, res, c = self.run_gate(logcat=GOOD_LOG + fatal("chesstier.app"))
        self.assertEqual(c["GATE-logcat"]["resultado"], "falha")
        self.assertEqual(r.returncode, 1)
        r, res, c = self.run_gate(logcat=GOOD_LOG + fatal("com.android.uiautomator"))
        self.assertEqual(c["GATE-logcat"]["resultado"], "ok")

    def test_anr_of_the_app_fails(self):
        r, res, c = self.run_gate(logcat=GOOD_LOG + "E/ActivityManager(1): ANR in chesstier.app (chesstier.app/.MainActivity)\n")
        self.assertEqual(c["GATE-logcat"]["resultado"], "falha")
        r, res, c = self.run_gate(logcat=GOOD_LOG + "E/ActivityManager(1): ANR in com.android.phone\n")
        self.assertEqual(c["GATE-logcat"]["resultado"], "ok")

    def test_shake_without_emulator_console_is_not_tested_and_blocks(self):
        r, res, c = self.run_gate(noemu=True)
        self.assertEqual(c["AC-DEV-01"]["resultado"], "nao_testado")
        self.assertEqual(r.returncode, 3)
        self.assertEqual(res["veredito"], "reprovado")

    def test_shake_that_does_not_open_the_prompt_fails(self):
        r, res, c = self.run_gate(texts=[t for t in TEXTS if t != "Ligar o Dev Mode?"])
        self.assertEqual(c["AC-DEV-01"]["resultado"], "falha")

    def test_missing_welcome_fails_and_stops_the_rest(self):
        r, res, c = self.run_gate(texts=["Início"])
        self.assertEqual(c["GATE-abrir"]["resultado"], "falha")
        self.assertEqual(c["GATE-telas"]["resultado"], "nao_testado")
        self.assertEqual(r.returncode, 1)

    def test_force_stop_fallback_is_recorded(self):
        r, res, c = self.run_gate(unkillable=True)
        self.assertEqual(c["GATE-processo-morto"]["resultado"], "ok")
        self.assertIn("force-stop", c["GATE-processo-morto"]["nota"])

    def test_total_timeout_leaves_the_rest_not_tested(self):
        r, res, c = self.run_gate(extra=("--total-timeout", "0"))
        self.assertTrue(all(x["resultado"] == "nao_testado" for x in res["casos"] if x["id"] != "GATE-logcat"), res["casos"])
        self.assertEqual(res["veredito"], "reprovado")

    # Correções da 1ª execução real na qabox-reg (gate v12). Rastreio: AC-VOZ-01 (fala gravada da Sarah), AC-DEV-01 (shake), GATE-girar.
    def test_deeplink_is_quoted_and_free_match_has_tutor_sarah_AC_VOZ_01(self):
        # sem aspas o shell do aparelho corta a URL no primeiro & (coach/tutor/games... se perdem)
        self.run_gate()
        links = [c for c in self.calls if "-d " in c and "free-match" in c]
        self.assertTrue(links, self.calls)
        for c in links:
            self.assertIn("-d 'chesstier-debug://open/free-match?", c)
            self.assertIn("&tutor=sarah&", c)

    def test_app_is_force_stopped_before_the_voice_deeplink_and_reopened_by_icon_AC_VOZ_01(self):
        self.run_gate()
        idx = [i for i, c in enumerate(self.calls) if "free-match" in c and "moves=" not in c]  # o do GATE-analise (moves=) é outro passo
        self.assertEqual(len(idx), 2, self.calls)  # um para a fala, outro para voltar à partida
        fs = "shell am force-stop chesstier.app"
        self.assertEqual(self.calls[idx[0] - 1], fs, "force-stop logo antes do deeplink da fala")
        entre = self.calls[idx[0] + 1:idx[1]]  # depois da fala: força parada e reabre pelo ícone antes de voltar à partida
        self.assertIn(fs, entre)
        self.assertTrue(any(c.startswith("shell monkey") for c in entre[entre.index(fs):]), "reabrir pelo ícone antes do 2º deeplink")

    def test_rotation_uses_wm_user_rotation_and_frees_it_at_exit_GATE_girar(self):
        r, res, c = self.run_gate()
        wm = [x for x in self.calls if x.startswith("shell wm user-rotation")]
        self.assertEqual(wm[:2], ["shell wm user-rotation lock 1", "shell wm user-rotation lock 0"], wm)
        self.assertEqual(wm[-1], "shell wm user-rotation free")
        self.assertEqual(c["GATE-girar"]["resultado"], "ok")

    def test_logcat_clear_covers_all_buffers(self):
        self.run_gate()
        clears = [x for x in self.calls if x.startswith("logcat") and " -c" in x]
        self.assertTrue(clears and all("-b all" in x for x in clears), clears)

    def test_second_gate_on_the_same_emulator_waits_and_gives_up_with_2(self):
        import fcntl
        lock = tempfile.mktemp(suffix=".lock")
        with open(lock, "w") as f:
            fcntl.flock(f, fcntl.LOCK_EX)  # outro cliente adb segurando o emulador
            r, res, c = self.run_gate(env_extra={"GATE_LOCK": lock, "GATE_LOCK_WAIT_S": "1"})
        self.assertEqual(r.returncode, 2, r.stdout + r.stderr)
        self.assertIn("outro gate está usando o emulador", r.stderr)
        self.assertEqual(self.calls.count("shell am force-stop chesstier.app"), 0, "não mexeu no aparelho")
        os.unlink(lock)


class ReportTest(unittest.TestCase):
    def test_verdict_rules(self):
        import importlib.util
        spec = importlib.util.spec_from_file_location("gate_android", os.path.join(HERE, "gate_android.py"))
        m = importlib.util.module_from_spec(spec); spec.loader.exec_module(m)
        mk = lambda *rs: [{"id": f"c{i}", "resultado": r} for i, r in enumerate(rs)]
        self.assertEqual(m.veredito(mk("ok", "ok"))[::2], ("aprovado", 0))
        self.assertEqual(m.veredito(mk("ok", "nao_testado"))[::2], ("reprovado", 3))
        self.assertEqual(m.veredito(mk("falha", "nao_testado"))[::2], ("reprovado", 1))
        self.assertEqual(m.veredito([])[::2], ("reprovado", 1))


if __name__ == "__main__":
    unittest.main()
