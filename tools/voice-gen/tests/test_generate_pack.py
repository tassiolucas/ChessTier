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
BANK = {"coach": "lia", "versao": 1, "frases": {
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
        self.folder = self.out / "lia" / "1"
        self.sleeps = []

    def set_bank(self, bank):
        self.bank_path.write_text(json.dumps(bank, ensure_ascii=False), encoding="utf-8")

    def run(self, *args, env=ENV, client=None, voice=("--voice-id", "v1", "--model", "m1")):
        out, err = io.StringIO(), io.StringIO()
        services = gp.Services(make_client=lambda key: client, media=FakeMedia(), sleep=self.sleeps.append)
        argv = ["lia", "--bank", str(self.bank_path), "--out", str(self.out),
                "--voice-file", str(self.root / "none.json"), *voice, *args]
        code = gp.main(argv, env=env, services=services, out=out, err=err)
        return code, out.getvalue(), err.getvalue()

    def manifest(self):
        return json.loads((self.folder / "manifest.json").read_text(encoding="utf-8"))


class PlanTest(unittest.TestCase):
    def test_hash_is_sha256_of_coach_version_and_clean_text(self):
        self.assertEqual(gp.speech_hash("lia", 1, "Boa partida!"),
                         "6555fc3300a5a90dc52cb1713233ca5bbe09a956da9e17efc340f955e263ef8f")
        self.assertNotEqual(gp.speech_hash("lia", 2, "Boa partida!"), gp.speech_hash("lia", 1, "Boa partida!"))

    def test_plan_classifies_and_dedupes(self):
        _, phrases = gp.load_bank(Env(self).bank_path)
        plan = gp.build_plan(phrases, "lia", 1)
        self.assertEqual((plan.total, plan.outside, plan.duplicates), (7, 3, 1))
        self.assertEqual([u.text for u in plan.utterances], TEXTS)
        self.assertEqual((plan.count(gp.KIND_NO_SLOT), plan.count(gp.KIND_VOCATIVE_FREE)), (2, 1))

    def test_only_filters_by_intent_case_insensitive(self):
        _, phrases = gp.load_bank(Env(self).bank_path)
        self.assertEqual([u.text for u in gp.build_plan(phrases, "lia", 1, "game_over").utterances], ["Você venceu!"])
        with self.assertRaises(spike.SpikeError):
            gp.build_plan(phrases, "lia", 1, "NOPE")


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
        code = gp.main(["lia", "--dry-run", "--out", tempfile.gettempdir() + "/never_created_pack",
                        "--voice-file", "nope.json"], env={}, out=out, err=err)
        self.assertEqual(code, 0, err.getvalue())
        self.assertIn("Falas no banco: 508", out.getvalue())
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
        for good in ["lia", "phael", "coach-2", "a1"]:
            self.assertTrue(gp.COACH_ID_PATTERN.fullmatch(good), good)


class GenerationTest(unittest.TestCase):
    def test_generates_files_and_manifest(self):
        env, client = Env(self), FakeClient()
        code, out, err = env.run("--yes", client=client)
        self.assertEqual(code, 0, err)
        self.assertEqual(client.texts, TEXTS)
        manifest = env.manifest()
        self.assertEqual((manifest["schema"], manifest["coachId"], manifest["voiceVersion"]), (1, "lia", 1))
        self.assertIn("generatedAt", manifest)
        digest = gp.speech_hash("lia", 1, "Boa partida!")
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
        self.assertTrue((env.out / "lia" / "2" / "manifest.json").exists())
        self.assertTrue((env.out / "lia" / "1" / "manifest.json").exists())

    def test_truncated_mp3_is_regenerated(self):
        env = Env(self)
        env.run("--yes", client=FakeClient())
        victim = env.folder / f"{gp.speech_hash('lia', 1, 'Boa partida!')}.mp3"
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
        record.write_text(json.dumps({"coach": "lia", "voice_id": "vr", "model_id": "mr",
                                      "voice_settings": {"stability": 0.5}}), encoding="utf-8")
        code, _, err = env.run("--yes", "--voice-file", str(record), client=client, voice=())
        self.assertEqual(code, 0, err)
        self.assertEqual(client.settings[0], {"stability": 0.5})
        self.assertEqual(env.manifest()["lines"][gp.speech_hash("lia", 1, "Boa partida!")]["model"], "mr")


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
        for content in ("{not json", json.dumps({"schema": 2, "coachId": "lia", "voiceVersion": 1, "lines": {}}),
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


if __name__ == "__main__":
    unittest.main()
