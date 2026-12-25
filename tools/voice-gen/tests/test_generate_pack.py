import io
import json
import shutil
import subprocess
import sys
import tempfile
import unittest
import urllib.error
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))

import generate_pack as gp  # noqa: E402
import spike_elevenlabs as spike  # noqa: E402

SECRET = "sk_super_secret_key_123"
ENV = {spike.ENV_KEY: SECRET}
BANK = {"coach": "sarah", "versao": 1, "frases": {
    "START": {"_": ["Peças no lugar.", "Boa partida, {nome}!", "@warm Mova a {peca} para {casa}.",
                    "{g:Pronta|Pronto}?", "Peças no lugar."]},
    "GAME_OVER": {"vitoria": {"WARM": ["Você [[venceu]]!"], "_": ["O {nome} venceu."]}}}}
# Speakable lines of BANK: three unique (the repeated one counts as duplicate).
TEXTS = ["Peças no lugar.", "Boa partida!", "Você venceu!"]


class FakeClient:
    def __init__(self, fail_at=None, error=None):
        self.texts, self.settings = [], []
        self.fail_at, self.error = fail_at, error

    def tts(self, voice_id, model_id, text, voice_settings=None):
        if self.fail_at is not None and len(self.texts) == self.fail_at:
            raise self.error
        self.texts.append(text)
        self.settings.append(voice_settings)
        return b"raw:" + text.encode("utf-8")


class FakeMedia:
    def finish(self, raw, dest):
        dest.write_bytes(raw)

    def duration_ms(self, path):
        return 1234


class Env:
    """A temp workspace with a bank file and a way to run the CLI with fakes."""

    def __init__(self, test, bank=BANK):
        tmp = tempfile.TemporaryDirectory()
        test.addCleanup(tmp.cleanup)
        self.root = Path(tmp.name)
        self.bank_path = self.root / "bank.json"
        self.set_bank(bank)
        self.out = self.root / "out"
        self.folder = self.out / "sarah" / "1"
        self.sleeps = []

    def set_bank(self, bank):
        self.bank_path.write_text(json.dumps(bank, ensure_ascii=False), encoding="utf-8")

    def run(self, *args, env=ENV, client=None, voice=("--voice-id", "v1", "--model", "m1")):
        out, err = io.StringIO(), io.StringIO()
        services = gp.Services(make_client=lambda key: client, media=FakeMedia(), sleep=self.sleeps.append)
        argv = ["sarah", "--bank", str(self.bank_path), "--out", str(self.out),
                "--voice-file", str(self.root / "none.json"), *voice, *args]
        code = gp.main(argv, env=env, services=services, out=out, err=err)
        return code, out.getvalue(), err.getvalue()

    def manifest(self):
        return json.loads((self.folder / "manifest.json").read_text(encoding="utf-8"))


class PlanTest(unittest.TestCase):
    def test_hash_is_sha256_of_coach_version_and_clean_text(self):
        self.assertEqual(gp.speech_hash("sarah", 1, "Boa partida!"),
                         "c016c561956900daa92b5201ae6ff4c065d959af27e6a4a38a8b350f6ccd086b")
        self.assertNotEqual(gp.speech_hash("sarah", 2, "Boa partida!"), gp.speech_hash("sarah", 1, "Boa partida!"))

    def test_plan_classifies_and_dedupes(self):
        _, phrases = gp.load_bank(Env(self).bank_path)
        plan = gp.build_plan(phrases, "sarah", 1)
        self.assertEqual((plan.total, plan.outside, plan.duplicates), (7, 3, 1))
        self.assertEqual([u.text for u in plan.utterances], TEXTS)
        self.assertEqual((plan.count(gp.KIND_NO_SLOT), plan.count(gp.KIND_VOCATIVE_FREE)), (2, 1))

    def test_only_filters_by_intent_case_insensitive(self):
        _, phrases = gp.load_bank(Env(self).bank_path)
        self.assertEqual([u.text for u in gp.build_plan(phrases, "sarah", 1, "game_over").utterances], ["Você venceu!"])
        with self.assertRaises(spike.SpikeError):
            gp.build_plan(phrases, "sarah", 1, "NOPE")


class DryRunTest(unittest.TestCase):
    def test_reports_counts_split_by_kind_without_key_or_api(self):
        env, client = Env(self), FakeClient()
        code, out, err = env.run("--dry-run", env={}, client=client, voice=())
        self.assertEqual(code, 0, err)
        for expected in ("Falas no banco: 7", "(a) sem slot, pré-geráveis: 2", "(b) só vocativo {nome}, versão sem nome: 1",
                         "fora do pacote (peça, casa, título...): 3", "Novas a gerar: 3",
                         f"Caracteres a gastar: {sum(len(t) for t in TEXTS)}", "Aviso:"):
            self.assertIn(expected, out)
        self.assertEqual(client.texts, [])
        self.assertFalse(env.out.exists())

    def test_without_yes_behaves_like_dry_run(self):
        env, client = Env(self), FakeClient()
        code, out, _ = env.run(env={}, client=client)
        self.assertEqual(code, 0)
        self.assertIn("--yes", out)
        self.assertEqual(client.texts, [])

    def test_real_lia_bank(self):
        out, err = io.StringIO(), io.StringIO()
        code = gp.main(["sarah", "--dry-run", "--out", tempfile.gettempdir() + "/never_created_pack",
                        "--voice-file", "nope.json"], env={}, out=out, err=err)
        self.assertEqual(code, 0, err.getvalue())
        self.assertRegex(out.getvalue(), r"Falas no banco: \d{3,}")  # o banco da Lia cresce; a contagem exata não é o que o teste prova
        self.assertNotIn("Traceback", err.getvalue())


class CoachIdRuleTest(unittest.TestCase):
    def reject(self, coach_id):
        out, err = io.StringIO(), io.StringIO()
        code = gp.main([coach_id, "--dry-run"], env={}, out=out, err=err)
        self.assertEqual(code, 2, coach_id)
        self.assertIn("coachId inválido", err.getvalue())
        self.assertNotIn("Traceback", err.getvalue())

    def test_rejects_ids_outside_lowercase_alnum_dash(self):
        for bad in ["Lia", "a_b", "a/b", "..", "a b", "lía", "a.b", "x*", "lia\n"]:
            self.reject(bad)

    def test_accepts_valid_ids(self):
        for good in ["sarah", "sarah", "coach-2", "a1"]:
            self.assertTrue(gp.COACH_ID_PATTERN.fullmatch(good), good)


class GenerationTest(unittest.TestCase):
    def test_generates_files_and_manifest(self):
        env, client = Env(self), FakeClient()
        code, out, err = env.run("--yes", client=client)
        self.assertEqual(code, 0, err)
        self.assertEqual(client.texts, TEXTS)
        manifest = env.manifest()
        self.assertEqual((manifest["schema"], manifest["coachId"], manifest["voiceVersion"]), (1, "sarah", 1))
        self.assertIn("generatedAt", manifest)
        digest = gp.speech_hash("sarah", 1, "Boa partida!")
        entry = manifest["lines"][digest]
        self.assertEqual((entry["text"], entry["intent"], entry["key"], entry["kind"], entry["durationMs"], entry["model"]),
                         ("Boa partida!", "START", "_", "vocative_free", 1234, "m1"))
        self.assertEqual(entry["bytes"], (env.folder / f"{digest}.mp3").stat().st_size)
        self.assertIn("createdAt", entry)
        self.assertEqual(sorted(p.name for p in env.folder.glob("*.tmp*")), [])

    def test_second_run_generates_nothing(self):
        env = Env(self)
        env.run("--yes", client=FakeClient())
        again = FakeClient()
        code, out, _ = env.run("--yes", client=again)
        self.assertEqual((code, again.texts), (0, []))
        self.assertIn("Novas a gerar: 0", out)

    def test_changing_one_line_regenerates_only_it(self):
        env = Env(self)
        env.run("--yes", client=FakeClient())
        changed = json.loads(json.dumps(BANK))
        changed["frases"]["START"]["_"][0] = "Tudo pronto."
        changed["frases"]["START"]["_"][4] = "Tudo pronto."
        env.set_bank(changed)
        client = FakeClient()
        env.run("--yes", client=client)
        self.assertEqual(client.texts, ["Tudo pronto."])

    def test_new_voice_version_regenerates_everything_in_a_new_folder(self):
        env = Env(self)
        env.run("--yes", client=FakeClient())
        client = FakeClient()
        env.run("--yes", "--voice-version", "2", client=client)
        self.assertEqual(client.texts, TEXTS)
        self.assertTrue((env.out / "sarah" / "2" / "manifest.json").exists())
        self.assertTrue((env.out / "sarah" / "1" / "manifest.json").exists())

    def test_truncated_mp3_is_regenerated(self):
        env = Env(self)
        env.run("--yes", client=FakeClient())
        victim = env.folder / f"{gp.speech_hash('sarah', 1, 'Boa partida!')}.mp3"
        victim.write_bytes(b"x")
        client = FakeClient()
        env.run("--yes", client=client)
        self.assertEqual(client.texts, ["Boa partida!"])

    def test_limit_and_only(self):
        env, client = Env(self), FakeClient()
        env.run("--yes", "--limit", "1", client=client)
        self.assertEqual(client.texts, TEXTS[:1])
        client = FakeClient()
        env.run("--yes", "--only", "GAME_OVER", client=client)
        self.assertEqual(client.texts, ["Você venceu!"])

    def test_voice_settings_are_forwarded(self):
        env, client = Env(self), FakeClient()
        record = env.root / "voice.json"
        record.write_text(json.dumps({"coach": "sarah", "voice_id": "vr", "model_id": "mr",
                                      "voice_settings": {"stability": 0.5}}), encoding="utf-8")
        code, _, err = env.run("--yes", "--voice-file", str(record), client=client, voice=())
        self.assertEqual(code, 0, err)
        self.assertEqual(client.settings[0], {"stability": 0.5})
        self.assertEqual(env.manifest()["lines"][gp.speech_hash("sarah", 1, "Boa partida!")]["model"], "mr")


class InterruptionTest(unittest.TestCase):
    def test_crash_midway_keeps_valid_manifest_and_resumes(self):
        env = Env(self)
        with self.assertRaises(RuntimeError):
            env.run("--yes", client=FakeClient(fail_at=2, error=RuntimeError("boom")))
        self.assertEqual(len(env.manifest()["lines"]), 2)
        self.assertEqual(sorted(p.name for p in env.folder.glob("*.tmp*")), [])
        client = FakeClient()
        code, _, _ = env.run("--yes", client=client)
        self.assertEqual((code, client.texts), (0, TEXTS[2:]))
        self.assertEqual(len(env.manifest()["lines"]), 3)

    def test_atomic_write_never_leaves_temp_file(self):
        env = Env(self)
        target = env.root / "m.json"
        gp.write_atomic(target, b"{}")
        gp.write_atomic(target, b'{"a":1}')
        self.assertEqual(sorted(p.name for p in env.root.glob("m.json*")), ["m.json"])
        self.assertEqual(target.read_bytes(), b'{"a":1}')

    def test_damaged_or_foreign_manifest_is_an_error_not_overwritten(self):
        env = Env(self)
        env.folder.mkdir(parents=True)
        path = env.folder / "manifest.json"
        for content in ("{not json", json.dumps({"schema": 2, "coachId": "sarah", "voiceVersion": 1, "lines": {}}),
                        json.dumps({"schema": 1, "coachId": "outra", "voiceVersion": 1, "lines": {}}), "[]"):
            path.write_text(content, encoding="utf-8")
            client = FakeClient()
            code, _, err = env.run("--yes", client=client)
            self.assertEqual(code, 2, content)
            self.assertNotIn("Traceback", err)
            self.assertEqual((client.texts, path.read_text(encoding="utf-8")), ([], content))


class FailureTest(unittest.TestCase):
    def api_error(self, status):
        return spike.ApiError(f"HTTP {status}", status)

    def test_exhausted_credits_stop_and_keep_what_was_generated(self):
        for status in (401, 402, 429):
            with self.subTest(status=status):
                env = Env(self)
                client = FakeClient(fail_at=1, error=self.api_error(status))
                code, out, err = env.run("--yes", client=client)
                self.assertEqual(code, 3)
                self.assertIn("parou", err)
                self.assertNotIn("Traceback", err)
                self.assertEqual(len(env.manifest()["lines"]), 1)
                self.assertEqual(env.sleeps, [])  # no retry on these statuses

    def test_server_errors_are_retried_with_backoff_then_succeed(self):
        env = Env(self)
        attempts = {"n": 0}

        class Flaky(FakeClient):
            def tts(self, *args, **kwargs):
                attempts["n"] += 1
                if attempts["n"] <= 2:
                    raise spike.ApiError("HTTP 503", 503)
                return super().tts(*args, **kwargs)

        code, _, err = env.run("--yes", "--limit", "1", client=Flaky())
        self.assertEqual((code, attempts["n"], len(env.sleeps)), (0, 3, 2))

    def test_retries_are_limited(self):
        env = Env(self)
        client = FakeClient(fail_at=0, error=spike.ApiError("rede", None))
        code, _, err = env.run("--yes", client=client)
        self.assertEqual(code, 2)
        self.assertEqual(len(env.sleeps), gp.MAX_ATTEMPTS - 1)

    def test_client_errors_are_not_retried(self):
        env = Env(self)
        code, _, _ = env.run("--yes", client=FakeClient(fail_at=0, error=spike.ApiError("HTTP 422", 422)))
        self.assertEqual((code, env.sleeps), (2, []))

    def test_real_run_without_key_fails_cleanly(self):
        env, client = Env(self), FakeClient()
        code, _, err = env.run("--yes", env={}, client=client)
        self.assertEqual(code, 2)
        self.assertIn(spike.ENV_KEY, err)
        self.assertNotIn("Traceback", err)
        self.assertEqual(client.texts, [])

    def test_real_run_without_voice_asks_for_flags(self):
        env, client = Env(self), FakeClient()
        code, _, err = env.run("--yes", client=client, voice=())
        self.assertEqual(code, 2)
        self.assertIn("--voice-id", err)
        self.assertIn("--model", err)

    def test_bad_arguments_and_foreign_bank(self):
        env = Env(self)
        for args in (("--limit", "0"), ("--voice-version", "0")):
            self.assertEqual(env.run(*args, "--dry-run")[0], 2)
        env.set_bank({**BANK, "coach": "outra"})
        self.assertEqual(env.run("--dry-run")[0], 2)

    def test_secret_never_reaches_output_or_files(self):
        env = Env(self)
        client = FakeClient(fail_at=1, error=self.api_error(402))
        _, out, err = env.run("--yes", client=client)
        self.assertNotIn(SECRET, out + err)
        for path in env.root.rglob("*"):
            if path.is_file():
                self.assertNotIn(SECRET.encode(), path.read_bytes())

    def test_http_error_is_typed_with_status_and_redacted(self):
        def fake_urlopen(request, timeout=None):
            raise urllib.error.HTTPError(request.full_url, 402, "no", {}, io.BytesIO(f"x {SECRET}".encode()))

        with self.assertRaises(spike.ApiError) as ctx:
            spike.ElevenLabsClient(SECRET, urlopen=fake_urlopen).tts("v", "m", "oi", {"stability": 1})
        self.assertEqual(ctx.exception.status, 402)
        self.assertNotIn(SECRET, str(ctx.exception))


@unittest.skipUnless(shutil.which("ffmpeg") and shutil.which("ffprobe"), "ffmpeg/ffprobe not installed")
class RealFfmpegTest(unittest.TestCase):
    def test_final_format_is_mono_24k_96k(self):
        with tempfile.TemporaryDirectory() as tmp:
            raw, final = Path(tmp) / "raw.mp3", Path(tmp) / "final.mp3"
            subprocess.run(["ffmpeg", "-loglevel", "error", "-f", "lavfi", "-i", "sine=f=440:d=2",
                            "-ac", "2", "-ar", "44100", "-b:a", "128k", str(raw)], check=True)
            media = gp.PackMedia()
            media.finish(raw.read_bytes(), final)
            probe = subprocess.run(["ffprobe", "-v", "error", "-select_streams", "a:0", "-show_entries",
                                    "stream=channels,sample_rate,bit_rate", "-of", "json", str(final)],
                                   check=True, capture_output=True, text=True)
            stream = json.loads(probe.stdout)["streams"][0]
            self.assertEqual((stream["channels"], stream["sample_rate"]), (1, "24000"))
            self.assertAlmostEqual(int(stream["bit_rate"]), 96000, delta=8000)
            self.assertAlmostEqual(media.duration_ms(final), 2000, delta=400)


# ------------------------------------------- treatment B (#652, AC-VOZ-09)

TREATMENT_B = ("highpass=f=70,equalizer=f=250:t=q:w=1.0:g=2,equalizer=f=3500:t=q:w=1.2:g=-3,deesser=i=0.7,"
               "highshelf=f=5000:g=-7,lowpass=f=7000,loudnorm=I=-19:TP=-3:LRA=11")


class TreatmentBTest(unittest.TestCase):
    def test_ac_voz_09_pack_filter_is_exactly_treatment_b(self):
        self.assertEqual(gp.MP3_FILTER, TREATMENT_B)

    def test_ac_voz_09_pack_media_sends_treatment_b_to_ffmpeg(self):
        calls = []
        media = gp.PackMedia()
        media._run = lambda *args: calls.append(args)
        media.finish(b"raw", Path("out.mp3"))
        args = calls[0]
        self.assertEqual(args[args.index("-af") + 1], TREATMENT_B)
        self.assertEqual(args[args.index("-ar") + 1], "24000")
        self.assertEqual(args[args.index("-b:a") + 1], "96k")

    def test_offline_reprocesses_the_cache_without_any_api_call_or_key(self):
        env = EventsEnv(self)
        env.run_events("--yes", client=TimedClient())          # fills the API cache
        shutil.rmtree(env.folder)                              # new version = new folder, same raw audio
        code, out, err = env.run_events("--yes", "--offline", client=None, env={})
        self.assertEqual((code, err), (0, ""))
        self.assertEqual(len(env.manifest()["lines"]), 19)

    def test_offline_with_a_line_missing_from_the_cache_fails_before_generating_anything(self):
        env = EventsEnv(self)
        env.run_events("--yes", "--limit", "3", client=TimedClient())
        shutil.rmtree(env.folder)
        code, out, err = env.run_events("--yes", "--offline", client=None, env={})
        self.assertEqual(code, gp.EXIT_ERROR)
        self.assertIn("sem áudio bruto", err)
        self.assertFalse(env.folder.exists() and any(env.folder.glob("*.mp3")))


# Banco de tutor (#583, orçamento em docs/voz/tutores-orcamento.md): só 'licoes' + 'bordoes', sem 'eventos', sem spec.
# Não há id AC-… no livro de aceite para a ferramenta de voz (é infraestrutura de geração); o critério é o do Dono no pedido:
# 74 falas por tutor (62 lições + 12 bordões), mesmo plano/cache/--ids/--max-chars do lote 5, voice_id "pendente" só barra a geração real.
def tutor_bank(coach="raffi"):
    licoes = [{"id": f"LICAO.l01_{m}.1", "texto": t} for m, t in (
        ("abertura", "Hoje vamos ver o garfo."), ("acerto", "Isso mesmo."), ("ajuda", "Quase. Olhe com calma."),
        ("dica", "Olhe o salto do cavalo."), ("fechamento", "Bom trabalho."))]
    licoes.append({"id": "LICAO.geral_dica.1", "texto": "Procure a peça solta."})
    licoes.append({"id": "LICAO.geral_revisao.1", "texto": "Vamos rever."})
    bordoes = [{"id": f"BORDAO.{g}.{n}", "texto": f"{g} {n}.", "tag": tag}
               for g, tag in (("acerto", "playful"), ("alerta", "concerned"), ("calma", "calm")) for n in range(1, 5)]
    return {"coach": coach, "frases": {}, "licoes": licoes, "bordoes": bordoes}


class TutorBankTest(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.root = Path(tmp.name)
        self.bank = self.root / "raffi.json"
        self.bank.write_text(json.dumps(tutor_bank(), ensure_ascii=False), encoding="utf-8")

    def run_cli(self, *args, voice=None, client=None, env=ENV):
        voice_file = self.root / "raffi-voice.json"
        if voice is not None:
            voice_file.write_text(json.dumps(voice), encoding="utf-8")
        out, err = io.StringIO(), io.StringIO()
        services = gp.Services(make_client=lambda key: client, media=FakeMedia(), sleep=lambda s: None)
        argv = ["raffi", "--eventos", "--bank", str(self.bank), "--out", str(self.root / "out"),
                "--voice-file", str(voice_file), *args]
        return gp.main(argv, env=env, services=services, out=out, err=err), out.getvalue(), err.getvalue()

    def test_tutor_plan_has_lessons_and_bordoes_with_the_bank_tags(self):
        plan = gp.build_events_plan(gp.read_events(self.bank, "raffi"), "raffi", 1)
        self.assertEqual(len(plan.utterances), 7 + 12)
        tags = {u.line_id: u.tag for u in plan.utterances}
        self.assertEqual(tags["BORDAO.acerto.1"], "playful")
        self.assertEqual(tags["LICAO.l01_dica.1"], "thoughtful")
        self.assertEqual(tags["LICAO.geral_dica.1"], "thoughtful")
        self.assertEqual({u.pack for u in plan.utterances}, {"base"})

    def test_dica_has_a_lesson_tag(self):
        self.assertEqual(gp.LESSON_TAGS["dica"], "thoughtful")

    def test_dry_run_reports_the_tutor_budget_with_pending_voice(self):
        code, out, err = self.run_cli("--dry-run", voice={"coach": "raffi", "voice_id": "pendente", "model_id": "eleven_v4"},
                                      client=None, env={})
        self.assertEqual(code, 0, err)
        plan = gp.build_events_plan(gp.read_events(self.bank, "raffi"), "raffi", 1)
        spoken = sum(len(u.text) for u in plan.utterances)
        self.assertIn(f"Orçamento do tutor raffi: 19 falas, {spoken} caracteres falados, "
                      f"{sum(len(gp.sent_text(u)) for u in plan.utterances)} enviados (com tag)", out)
        self.assertIn("pendente", out)
        self.assertIn("Nada foi gasto.", out)

    def test_pending_voice_blocks_the_real_generation_before_any_call(self):
        client = TimedClient()
        code, out, err = self.run_cli("--yes", voice={"coach": "raffi", "voice_id": "pendente", "model_id": "eleven_v4"}, client=client)
        self.assertEqual(code, gp.EXIT_ERROR)
        self.assertIn("pendente", err)
        self.assertEqual(client.sent, [])
        self.assertFalse((self.root / "out" / "raffi" / "1" / "manifest.json").exists())

    def test_ids_and_max_chars_work_on_a_tutor_bank(self):
        code, out, _ = self.run_cli("--dry-run", "--ids", "BORDAO.acerto.1-BORDAO.acerto.4", client=None, env={})
        self.assertEqual(code, 0)
        self.assertIn("MP3 únicos: 4", out)
        code, _, err = self.run_cli("--dry-run", "--max-chars", "10", client=None, env={})
        self.assertEqual(code, gp.EXIT_ERROR)
        self.assertIn("--max-chars 10", err)

    def test_real_generation_with_a_real_voice_uses_cache_and_tags(self):
        client = TimedClient()
        voice = {"coach": "raffi", "voice_id": "v1", "model_id": "m1"}
        code, _, err = self.run_cli("--yes", voice=voice, client=client)
        self.assertEqual(code, 0, err)
        self.assertEqual(len(client.sent), 19)
        self.assertIn("[thoughtful] Olhe o salto do cavalo.", client.sent)
        self.assertIn("[playful] acerto 1.", client.sent)

    def test_bank_without_eventos_licoes_or_bordoes_still_fails(self):
        self.bank.write_text(json.dumps({"coach": "raffi", "frases": {}}), encoding="utf-8")
        code, _, err = self.run_cli("--dry-run", client=None, env={})
        self.assertEqual(code, gp.EXIT_ERROR)

    def test_real_tutor_banks_have_74_lines_each(self):
        for coach in ("raffi", "carol", "roberto"):
            bank = gp.default_bank_path(coach)
            plan = gp.build_events_plan(gp.read_events(bank, coach), coach, 1)
            self.assertEqual(len(plan.utterances), 74, coach)


if __name__ == "__main__":
    unittest.main()


# ------------------------------------------------------------ eventos mode (#580)

SPEC = """
| Tutor | Tema | Acerto | Alerta | Calma | Car. |
|---|---|---|---|---|---:|
| Sarah (andar 1) | Gatos | A1. · A2. · A3. · A4. | B1. · B2. · B3. · B4. | C1. · C2. · C3. · C4. | 20 |
| Sarah (coach) | Nerd | X. · X. · X. · X. | X. · X. · X. · X. | X. · X. · X. · X. | 1 |
"""
EVENTS_BANK = {"coach": "sarah", "frases": {}, "eventos": [
    {"id": "ALERTA.mate1.1", "texto": "Cuidado com o [[mate]]."},
    {"id": "TATICA.garfo.1", "texto": "Que garfo."},
    {"id": "PLANO.setima.1", "texto": "A sétima fileira é ótima."},
    {"id": "REV.licao.1", "texto": "Revise o que passou."},
    {"id": "FIM.vitoria_mate.1", "texto": "Mate dado."},
    {"id": "ESTADO.pior.1", "texto": "Calma, não acabou."},
]}


class TimedClient:
    """Fake /with-timestamps: the alignment covers exactly the text it received."""

    def __init__(self, fail_at=None, error=None):
        self.sent, self.fail_at, self.error = [], fail_at, error

    def tts_with_timestamps(self, voice_id, model_id, text, voice_settings=None):
        if self.fail_at is not None and len(self.sent) == self.fail_at:
            raise self.error
        self.sent.append(text)
        n = len(text)
        return {"audio_base64": "cmF3OnR4dA==",
                "alignment": {"characters": list(text),
                              "character_start_times_seconds": [i * 0.05 for i in range(n)],
                              "character_end_times_seconds": [(i + 1) * 0.05 for i in range(n)]}}


class EventsEnv(Env):
    def __init__(self, test):
        super().__init__(test, EVENTS_BANK)
        self.spec = self.root / "spec.md"
        self.spec.write_text(SPEC, encoding="utf-8")
        self.folder = self.out / "sarah" / "1"

    def run_events(self, *args, client=None, env=ENV):
        out, err = io.StringIO(), io.StringIO()
        services = gp.Services(make_client=lambda key: client, media=FakeMedia(), sleep=self.sleeps.append)
        argv = ["sarah", "--eventos", "--bank", str(self.bank_path), "--spec", str(self.spec), "--out", str(self.out),
                "--voice-file", str(self.root / "none.json"), "--voice-id", "v1", "--model", "m1", *args]
        code = gp.main(argv, env=env, services=services, out=out, err=err)
        return code, out.getvalue(), err.getvalue()


class EventsTest(unittest.TestCase):
    def test_dry_run_counts_chars_with_tags_and_splits_packs_without_network_or_key(self):
        env = EventsEnv(self)
        code, out, _ = env.run_events("--dry-run", client=None, env={})
        self.assertEqual(code, 0)
        # 6 events + greeting + 12 bordões; PLANO and REV are on demand, the rest is base.
        self.assertIn("MP3 únicos: 19", out)
        self.assertIn("pacote base: 17 falas", out)
        self.assertIn("pacote sob-demanda: 2 falas", out)
        self.assertIn("Nada foi gasto.", out)
        self.assertFalse(env.folder.exists())
        spoken = [t for _, t in gp.read_events(env.bank_path, "sarah")]
        self.assertEqual(len(spoken), 6)

    def test_lessons_are_read_tagged_and_go_to_the_base_pack(self):
        env = EventsEnv(self)
        env.set_bank({**EVENTS_BANK, "licoes": [
            {"id": "LICAO.l01_abertura.1", "texto": "Hoje vamos ver a torre."},
            {"id": "LICAO.l01_acerto.1", "texto": "Isso mesmo."},
            {"id": "LICAO.l01_ajuda.1", "texto": "Quase. Olhe com calma."},
            {"id": "LICAO.l01_fechamento.1", "texto": "Bom trabalho."},
            {"id": "LICAO.l15_revisao.1", "texto": "Vamos rever tudo."}]})
        code, out, _ = env.run_events("--dry-run", client=None, env={})
        self.assertEqual(code, 0)
        self.assertIn("MP3 únicos: 24", out)  # 19 from the events bank + 5 lessons
        self.assertIn("pacote base: 22 falas", out)
        self.assertIn("pacote sob-demanda: 2 falas", out)
        client = TimedClient()
        code, _, _ = env.run_events("--yes", "--limit", "40", client=client)
        self.assertEqual(code, 0)
        self.assertEqual(len(client.sent), 24)
        self.assertIn("[happy] Isso mesmo.", client.sent)
        self.assertIn("[calm] Quase. Olhe com calma.", client.sent)
        self.assertIn("[warm] Bom trabalho.", client.sent)
        self.assertIn("[thoughtful] Vamos rever tudo.", client.sent)
        manifest = json.loads((env.folder / "manifest.json").read_text(encoding="utf-8"))["lines"]
        lessons = [e for e in manifest.values() if e["id"].startswith("LICAO.")]
        self.assertEqual({e["pack"] for e in lessons}, {"base"})
        self.assertTrue(all(e["alignment"] for e in lessons))
        # second run: the 19 old lines and the lessons are all done, nothing is sent again
        again = TimedClient()
        env.run_events("--yes", client=again)
        self.assertEqual(again.sent, [])

    def test_lesson_hash_is_the_same_scheme_and_unknown_lesson_kind_fails(self):
        self.assertEqual(gp.speech_hash("sarah", 1, "Isso mesmo."), gp.build_events_plan(
            [("LICAO.l01_acerto.1", "Isso mesmo.")], "sarah", 1).utterances[0].hash)
        with self.assertRaises(gp.SpikeError):
            gp.tag_for("LICAO.l01_xyz.1")

    def test_duplicate_id_between_eventos_and_licoes_fails(self):
        env = EventsEnv(self)
        env.set_bank({**EVENTS_BANK, "licoes": [{"id": "TATICA.garfo.1", "texto": "Outra."}]})
        code, _, err = env.run_events("--dry-run")
        self.assertEqual(code, gp.EXIT_ERROR)
        self.assertIn("repetidos", err)

    def test_tag_and_pack_by_family(self):
        self.assertEqual(gp.tag_for("ALERTA.mate1.2"), "concerned")
        self.assertEqual(gp.tag_for("FIM.vitoria_mate.2"), "happy")
        self.assertEqual(gp.tag_for("FIM.derrota.1"), "warm")
        self.assertEqual(gp.tag_for("DICA_FASE.final.1"), "thoughtful")
        self.assertEqual(gp.tag_for("BORDAO.calma.3"), "calm")
        self.assertEqual(gp.tag_for("REV.resultado.vit.1"), "happy")
        with self.assertRaises(spike.SpikeError):
            gp.tag_for("XYZ.1")
        self.assertEqual(gp.frequency_for("PLANO.setima.1"), "baixa")
        self.assertEqual(gp.frequency_for("ESTADO.pior.1"), "média")

    def test_generates_mp3_alignment_json_and_manifest_with_two_packs(self):
        env = EventsEnv(self)
        client = TimedClient()
        code, out, _ = env.run_events("--yes", client=client)
        self.assertEqual(code, 0)
        self.assertEqual(len(client.sent), 19)
        self.assertIn("[concerned] Cuidado com o mate.", client.sent)
        self.assertIn("[warm] Olá! Eu sou a Sarah, da Rua dos Gatos. Vamos jogar com calma?", client.sent)
        manifest = env.manifest()
        self.assertEqual(len(manifest["lines"]), 19)
        self.assertEqual(len(manifest["packs"]["base"]) + len(manifest["packs"]["sob-demanda"]), 19)
        h = gp.speech_hash("sarah", 1, "Cuidado com o mate.")
        self.assertIn(h, manifest["packs"]["base"])
        self.assertEqual(manifest["lines"][h]["alignment"], f"{h}.json")
        self.assertTrue((env.folder / f"{h}.mp3").is_file())
        alignment = json.loads((env.folder / f"{h}.json").read_text(encoding="utf-8"))
        self.assertEqual(alignment["text"], "Cuidado com o mate.")
        self.assertTrue(alignment["alignmentMatchesSentText"])
        self.assertAlmostEqual(alignment["tagSpanSeconds"], 0.05 * len("[concerned] "), places=3)
        self.assertEqual([w["w"] for w in alignment["words"]], ["Cuidado", "com", "o", "mate."])
        self.assertEqual(alignment["durationMs"], 1234)

    def test_hash_ignores_the_tag(self):
        env = EventsEnv(self)
        plan = gp.build_events_plan([("TATICA.garfo.1", "Que garfo.")], "sarah", 1)
        self.assertEqual(plan.utterances[0].hash, gp.speech_hash("sarah", 1, "Que garfo."))
        self.assertEqual(gp.sent_text(plan.utterances[0]), "[excited] Que garfo.")

    def test_limit_error_stops_keeps_progress_and_resume_skips_done_and_cached(self):
        env = EventsEnv(self)
        limited = urllib.error.HTTPError("u", 429, "limit", {}, io.BytesIO(b"{}"))
        first = TimedClient(fail_at=5, error=spike.ApiError("limite", 429))
        code, out, err = env.run_events("--yes", client=first)
        self.assertEqual(code, gp.EXIT_STOPPED)
        self.assertEqual(len(env.manifest()["lines"]), 5)
        second = TimedClient()
        code, out, _ = env.run_events("--yes", client=second)
        self.assertEqual(code, 0)
        self.assertEqual(len(second.sent), 14)  # only what was missing
        self.assertEqual(len(env.manifest()["lines"]), 19)

    def test_api_cache_prevents_a_second_paid_call_after_a_media_failure(self):
        env = EventsEnv(self)

        class BrokenMedia(FakeMedia):
            def finish(self, raw, dest):
                raise spike.SpikeError("ffmpeg falhou")

        client = TimedClient()
        services = gp.Services(make_client=lambda key: client, media=BrokenMedia(), sleep=lambda s: None)
        argv = ["sarah", "--eventos", "--bank", str(env.bank_path), "--spec", str(env.spec), "--out", str(env.out),
                "--voice-file", str(env.root / "none.json"), "--voice-id", "v1", "--model", "m1", "--yes", "--limit", "1"]
        code = gp.main(argv, env=ENV, services=services, out=io.StringIO(), err=io.StringIO())
        self.assertEqual(code, gp.EXIT_ERROR)
        self.assertEqual(len(client.sent), 1)
        again = TimedClient()
        code, out, _ = env.run_events("--yes", "--limit", "1", client=again)
        self.assertEqual(again.sent, [])  # served from the cache, no new charge
        self.assertEqual(code, 0)

    def test_dry_run_reports_cached_lines_as_free(self):
        env = EventsEnv(self)
        env.run_events("--yes", "--limit", "2", client=TimedClient())
        shutil.rmtree(env.folder)  # lost output, API cache kept
        code, out, _ = env.run_events("--dry-run")
        self.assertIn("(2 já no cache da API, sem custo)", out)

    def test_spec_without_the_tutor_row_or_wrong_count_fails(self):
        with self.assertRaises(spike.SpikeError):
            gp.parse_spec_bordoes(SPEC, "Raffi")
        with self.assertRaises(spike.SpikeError):
            gp.parse_spec_bordoes(SPEC.replace("A4. ", "", 1).replace(" · A4.", ""), "Sarah")

    def test_bank_of_another_coach_or_without_eventos_fails(self):
        env = EventsEnv(self)
        env.set_bank({"coach": "outra", "frases": {}, "eventos": []})
        code, _, err = env.run_events("--dry-run")
        self.assertEqual(code, gp.EXIT_ERROR)
        env.set_bank({"coach": "sarah", "frases": {}})
        code, _, err = env.run_events("--dry-run")
        self.assertEqual(code, gp.EXIT_ERROR)
        self.assertIn("eventos", err)

    def test_real_sarah_catalog_and_spec_plan(self):
        pairs = gp.read_events(gp.default_bank_path("sarah"), "sarah")
        groups = gp.parse_spec_bordoes(gp.SPEC_PATH.read_text(encoding="utf-8"), "Sarah")
        self.assertEqual({k: len(v) for k, v in groups.items()}, {"acerto": 4, "alerta": 4, "calma": 4})
        pairs += [(gp.GREETING_ID, gp.GREETING)]
        pairs += [(f"BORDAO.{g}.{n}", t) for g in gp.BORDAO_GROUPS for n, t in enumerate(groups[g], 1)]
        # A conta vem do catálogo, não de um número fixo (o fixo ficou velho duas vezes: #580, #802).
        catalog = json.loads(gp.default_bank_path("sarah").read_text(encoding="utf-8"))
        in_catalog = sum(len(catalog.get(sec, [])) for sec in ("eventos", "licoes", "falas", "nomes"))
        plan = gp.build_events_plan(pairs, "sarah", 1)
        self.assertEqual(len(plan.utterances), in_catalog + 1 + len(gp.BORDAO_GROUPS) * 4)  # + saudação + 3 grupos x 4 bordões, sem duplicata
        # AC-TUT-12: a apresentação aposentada não volta; AC-VOZ-19 (#949): a abertura do tutorial do zero (PASSOS.intro_zero.1) está no catálogo, para gerar o MP3
        ids = {p[0] for p in pairs}
        self.assertNotIn("PASSOS.intro.1", ids)
        self.assertIn("PASSOS.intro_zero.1", ids)
        self.assertEqual(plan.duplicates, 0)
        lessons = [u for u in plan.utterances if u.line_id.startswith("LICAO.")]
        self.assertEqual(len(lessons), 53)
        self.assertEqual({u.pack for u in lessons}, {"base"})
        self.assertEqual(sum(1 for u in plan.utterances if u.pack == "base"), len(plan.utterances) - sum(
            1 for u in plan.utterances if u.pack == "sob-demanda"))
