import io
import json
import sys
import tempfile
import unittest
import urllib.request
from datetime import date
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))

import choose_voice  # noqa: E402
import spike_elevenlabs as spike  # noqa: E402

SECRET = "sk_super_secret_key_123"
LINES = [spike.Line("a", "Olá, Tássio."), spike.Line("b", "Bora jogar.")]


class FakeClient:
    def __init__(self):
        self.calls = []

    def design_voice(self, description):
        self.calls.append("design")
        return "gen1"

    def create_voice(self, name, description, generated_voice_id):
        self.calls.append("create")
        return f"voice-{name}"

    def search_shared_voices(self):
        self.calls.append("search")
        return [{"voice_id": f"s{i}", "public_owner_id": "o", "name": f"Voz {i}", "locale": "pt-BR",
                 "description": "calma"} for i in range(6)]

    def add_shared_voice(self, owner, voice_id, name):
        self.calls.append("add")
        return f"lib-{voice_id}"

    def tts(self, voice_id, model_id, text):
        self.calls.append("tts")
        return b"mp3"


class FakeMedia:
    def __init__(self):
        self.joined = []

    def finish(self, raw, dest):
        dest.write_bytes(raw)

    def silence(self, seconds, dest):
        dest.write_bytes(b"gap")

    def join(self, files, dest):
        self.joined = list(files)
        dest.write_bytes(b"all")


def run(argv, env=None, client=None, media=None):
    out, err = io.StringIO(), io.StringIO()
    services = spike.Services(make_client=lambda key: client, media=media or FakeMedia())
    code = spike.main(argv, env=env or {}, services=services, out=out, err=err)
    return code, out.getvalue(), err.getvalue()


class TextAndCostTest(unittest.TestCase):
    def test_normalize_strips_mood_prefix_and_markers(self):
        self.assertEqual(spike.normalize_text("@funny Que [[garfo]], hein."), "Que garfo, hein.")

    def test_slot_in_line_is_rejected(self):
        with self.assertRaises(spike.SpikeError):
            spike.parse_lines([{"id": "x", "text": "Oi {nome}"}])

    def test_bundled_lines_are_clean_and_ten(self):
        lines = spike.load_lines(spike.HERE / "spike_lines.json")
        self.assertEqual(len(lines), 10)
        for line in lines:
            self.assertNotIn("[[", line.text)
            self.assertNotIn("@", line.text)

    def test_cost_is_text_times_candidates_times_models(self):
        cands = spike.build_candidates()
        cost = spike.estimate_cost(LINES, cands, ("m1", "m2"))
        self.assertEqual(cost.characters, spike.count_chars(LINES) * 7 * 2)
        self.assertEqual(cost.calls, 7 * 2 * 2)


class CandidatesTest(unittest.TestCase):
    def test_default_has_three_designs_and_four_library(self):
        cands = spike.build_candidates()
        self.assertEqual([c.kind for c in cands], ["design"] * 3 + ["library"] * 4)

    def test_limit_and_only(self):
        self.assertEqual(len(spike.build_candidates(limit=2)), 2)
        self.assertEqual([c.id for c in spike.build_candidates(only="design-2")], ["design-2"])
        with self.assertRaises(spike.SpikeError):
            spike.build_candidates(only="nope")
        with self.assertRaises(spike.SpikeError):
            spike.build_candidates(limit=0)

    def test_library_pick_keeps_brazilian_and_dedupes(self):
        voices = [
            {"voice_id": "1", "public_owner_id": "o", "locale": "pt-PT"},
            {"voice_id": "2", "public_owner_id": "o", "locale": "pt-BR"},
            {"voice_id": "2", "public_owner_id": "o", "locale": "pt-BR"},
            {"voice_id": "3", "public_owner_id": "o", "accent": "Brazilian"},
        ]
        self.assertEqual([v["voice_id"] for v in spike.pick_library_voices(voices, 4)], ["2", "3"])


class CliTest(unittest.TestCase):
    def test_dry_run_needs_no_key_and_calls_nothing(self):
        client = FakeClient()
        code, out, err = run(["--dry-run"], env={}, client=client)
        self.assertEqual(code, 0)
        self.assertIn("caracteres", out)
        self.assertEqual(client.calls, [])

    def test_without_yes_only_shows_plan(self):
        client = FakeClient()
        code, out, _ = run([], env={spike.ENV_KEY: SECRET}, client=client)
        self.assertEqual(code, 0)
        self.assertIn("--yes", out)
        self.assertEqual(client.calls, [])

    def test_missing_key_gives_clear_message_without_traceback(self):
        client = FakeClient()
        code, out, err = run(["--yes"], env={}, client=client)
        self.assertNotEqual(code, 0)
        self.assertIn(spike.ENV_KEY, err)
        self.assertNotIn("Traceback", err)
        self.assertEqual(client.calls, [])

    def test_real_run_with_fake_client_builds_numbered_listing(self):
        with tempfile.TemporaryDirectory() as tmp:
            client, media = FakeClient(), FakeMedia()
            code, out, err = run(["--yes", "--out", tmp], env={spike.ENV_KEY: SECRET}, client=client, media=media)
            self.assertEqual(code, 0, err)
            entries = json.loads((Path(tmp) / "lista.json").read_text(encoding="utf-8"))
            self.assertEqual(len(entries), 14)  # 7 candidates x 2 models
            self.assertEqual([e["number"] for e in entries], list(range(1, 15)))
            self.assertEqual(client.calls.count("tts"), 14 * 10)
            self.assertEqual(len(list((Path(tmp) / entries[0]["dir"]).glob("*.mp3"))), 10)
            self.assertTrue((Path(tmp) / "_todas.mp3").exists())
            self.assertTrue((Path(tmp) / "lista.md").read_text(encoding="utf-8").startswith("# Candidatas"))
            self.assertNotIn(SECRET, out + err)
            for path in Path(tmp).rglob("*"):
                if path.is_file() and path.suffix in {".json", ".md"}:
                    self.assertNotIn(SECRET, path.read_text(encoding="utf-8"))

    def test_rerun_does_not_spend_again(self):
        with tempfile.TemporaryDirectory() as tmp:
            args = ["--yes", "--only", "design-1", "--out", tmp]
            first = FakeClient()
            run(args, env={spike.ENV_KEY: SECRET}, client=first)
            second = FakeClient()
            run(args, env={spike.ENV_KEY: SECRET}, client=second)
            self.assertEqual(second.calls, [])


class HttpClientTest(unittest.TestCase):
    def test_key_goes_only_in_header_and_http_error_is_redacted(self):
        seen = {}

        def fake_urlopen(request, timeout=None):
            seen["url"] = request.full_url
            seen["key"] = request.get_header("Xi-api-key")
            raise urllib.error.HTTPError(request.full_url, 401, "no", {}, io.BytesIO(f"bad key {SECRET}".encode()))

        client = spike.ElevenLabsClient(SECRET, urlopen=fake_urlopen)
        with self.assertRaises(spike.SpikeError) as ctx:
            client.tts("v1", "m", "oi")
        self.assertEqual(seen["key"], SECRET)
        self.assertNotIn(SECRET, seen["url"])
        self.assertNotIn(SECRET, str(ctx.exception))
        self.assertIn("401", str(ctx.exception))


class ChooseVoiceTest(unittest.TestCase):
    def test_writes_record_without_secret(self):
        with tempfile.TemporaryDirectory() as tmp:
            tmp = Path(tmp)
            entries = [{"number": 3, "voice_id": "vx", "model_id": "m", "kind": "design", "label": "calmo",
                        "description": "d", "voice_settings": None, "output_format": "mp3_44100_128"}]
            (tmp / "lista.json").write_text(json.dumps(entries), encoding="utf-8")
            out = tmp / "phael-voice.json"
            code = choose_voice.main(["3", "--dir", str(tmp), "--out", str(out)], today=date(2026, 11, 6))
            self.assertEqual(code, 0)
            record = json.loads(out.read_text(encoding="utf-8"))
            self.assertEqual((record["voice_id"], record["model_id"], record["chosen_at"]), ("vx", "m", "2026-11-06"))

    def test_unknown_number_fails_cleanly(self):
        with tempfile.TemporaryDirectory() as tmp:
            (Path(tmp) / "lista.json").write_text("[]", encoding="utf-8")
            err = io.StringIO()
            code = choose_voice.main(["9", "--dir", tmp, "--out", str(Path(tmp) / "o.json")], err=err)
            self.assertNotEqual(code, 0)
            self.assertIn("9", err.getvalue())


if __name__ == "__main__":
    unittest.main()
