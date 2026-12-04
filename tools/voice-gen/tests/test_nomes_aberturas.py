import io
import json
import sys
import tempfile
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import catalog_falas as cf  # noqa: E402
import generate_pack as gp  # noqa: E402
import nomes_aberturas as n  # noqa: E402


class NomesAberturasTest(unittest.TestCase):
    """Lote 5 (#759), AC-VOZ-07: o nome falado das 98 aberturas; nada aqui chama a API."""

    @classmethod
    def setUpClass(cls):
        cls.families = n.read_families()
        cls.entries = n.build(cls.families)

    def test_there_are_exactly_110_lines_with_unique_ids_after_the_long_name_clips(self):
        self.assertEqual(len(self.entries), 98)
        ids = [e["id"] for e in self.entries]
        self.assertEqual(len(set(ids)), 98)
        self.assertEqual(ids[0], "NOME.040")
        self.assertEqual(ids[-1], "NOME.137")

    def test_no_line_repeats_a_clip_the_book_already_has(self):
        """QA do PR #766: NOME.040 (Caro-Kann) repetia o NOME.09. Quem tem clipe longo entra em `apelidos`, não aqui."""
        bank = json.loads(n.BANK.read_text(encoding="utf-8"))
        long_clips = {e["id"] for e in bank["eventos"] if e["id"].startswith("NOME.") and int(e["id"].split(".")[1]) < n.FIRST_NUMBER}
        self.assertTrue(set(bank["apelidos"].values()) <= long_clips, "apelido tem de apontar para um clipe longo que existe")
        families = {e["familia"] for e in self.entries}
        self.assertEqual(families & set(bank["apelidos"]), set(), "família com clipe longo não ganha fala curta")
        self.assertEqual(bank["apelidos"]["Defesa Caro-Kann"], "NOME.09")

    def test_text_agrees_with_the_gender_of_the_name(self):
        by = {e["familia"]: e["texto"] for e in self.entries}
        self.assertEqual(by["Defesa Nimzowitsch"], "Essa é a Defesa Nimzowitsch.")
        self.assertEqual(by["Gambito Letão"], "Esse é o Gambito Letão.")
        self.assertEqual(by["Gambito Dinamarquês"], "Esse é o Gambito Dinamarquês.")
        self.assertEqual(by["Pseudo Defesa Índia da Dama"], "Essa é a Pseudo Defesa Índia da Dama.")

    def test_character_count_is_the_one_in_the_inventory(self):
        self.assertEqual(n.estimate(self.entries)["caracteres"], 2668)  # docs/aceite/voz-inventario-tts.md

    def test_bank_section_matches_the_generator_and_nothing_is_ready_before_the_audio_exists(self):
        bank = json.loads(n.BANK.read_text(encoding="utf-8"))["nomes"]
        self.assertEqual([{k: v for k, v in e.items() if k != "pronto"} for e in bank],
                         [{k: v for k, v in e.items() if k != "pronto"} for e in self.entries], "rode nomes_aberturas.py --write")
        self.assertTrue(all(isinstance(e["pronto"], bool) for e in bank))

    def test_generate_pack_plans_the_names_without_calling_anything(self):
        pairs = gp.read_events(n.BANK, "sarah")
        plan = gp.build_events_plan(pairs, "sarah", 1)
        mine = [u for u in plan.utterances if u.line_id.startswith("NOME.") and int(u.line_id.split(".")[1]) >= n.FIRST_NUMBER]
        self.assertEqual(len(mine), 98)
        self.assertTrue(all(u.pack == "sob-demanda" and u.tag == "thoughtful" for u in mine))

    def test_speech_catalog_lists_the_98_names_and_their_characters(self):
        lines = [l for l in cf.build() if l["group"] == "opening-names"]
        self.assertEqual(len(lines), 98)
        self.assertEqual(sum(l["chars"] for l in lines), 2668)


MANIFEST = n.ROOT / "shared/src/jvmTest/resources/fixtures/sarah-manifest-2.json"
CREDIT_CEILING = 3942  # docs/voz/lote5-pendentes.md: 98 falas com a tag `[thoughtful] ` (meta aprovada pelo Dono)


class IdFilterTest(unittest.TestCase):
    """Lote 5 (#637/#759), AC-VOZ-07: `--eventos --ids NOME.040-NOME.137` gera só as 98 e cabe nos 3.942 créditos. Sem API, sem chave."""

    def run_cli(self, *extra):
        out, err = io.StringIO(), io.StringIO()
        code = gp.main(["sarah", "--eventos", "--dry-run", "--voice-id", "v", "--model", "m", "--voice-file", "/nonexistent.json",
                        "--out", tempfile.mkdtemp(), "--voice-version", "2", *extra], env={}, out=out, err=err)
        return code, out.getvalue(), err.getvalue()

    def test_range_keeps_only_the_98_names_and_the_cost_fits_the_ceiling(self):
        code, out, err = self.run_cli("--ids", "NOME.040-NOME.137", "--max-chars", str(CREDIT_CEILING))
        self.assertEqual((code, err), (0, ""), out)
        self.assertIn("MP3 únicos: 98", out)
        self.assertIn("pacote sob-demanda: 98 falas, 2668 caracteres falados, 3942 enviados (com tag)", out)
        self.assertIn("pacote base: 0 falas", out)
        self.assertIn(f"Caracteres a gastar (enviados, com tag, só o que não está no cache): {CREDIT_CEILING}", out)

    def test_plan_ids_are_exactly_nome_040_to_137(self):
        pairs = gp.read_events(n.BANK, "sarah") + [(gp.GREETING_ID, gp.GREETING)]
        plan = gp.select_ids(gp.build_events_plan(pairs, "sarah", 2), ["NOME.040-NOME.137"])
        self.assertEqual([u.line_id for u in plan.utterances], [f"NOME.{i:03d}" for i in range(40, 138)])
        self.assertLessEqual(sum(len(gp.sent_text(u)) for u in plan.utterances), CREDIT_CEILING)

    def test_max_chars_aborts_before_any_call_when_the_plan_is_dearer(self):
        code, _, err = self.run_cli("--ids", "NOME.040-NOME.137", "--max-chars", str(CREDIT_CEILING - 1))
        self.assertEqual(code, gp.EXIT_ERROR)
        self.assertIn("3942 caracteres", err)

    def test_without_the_filter_the_whole_catalog_is_planned_so_the_cap_matters(self):
        code, _, err = self.run_cli("--max-chars", str(CREDIT_CEILING))
        self.assertEqual(code, gp.EXIT_ERROR, "o catálogo inteiro passa do teto; sem --ids o --max-chars barra")

    def test_unknown_inverted_and_empty_selections_fail_before_spending(self):
        for bad in ("NOME.040-NOME.999", "NOME.137-NOME.040", "NOME.0400", ","):
            code, _, err = self.run_cli("--ids", bad)
            self.assertEqual(code, gp.EXIT_ERROR, bad)
            self.assertIn("--ids", err)

    def test_ids_file_accepts_ranges_singles_and_comments(self):
        with tempfile.TemporaryDirectory() as tmp:
            path = Path(tmp) / "ids.txt"
            path.write_text("# lote 5\nNOME.040-NOME.042  # três\nNOME.137\n\n", encoding="utf-8")
            code, out, err = self.run_cli("--ids-file", str(path))
        self.assertEqual((code, err), (0, ""))
        self.assertIn("MP3 únicos: 4", out)

    def test_filter_flags_are_rejected_outside_the_eventos_mode(self):
        err = io.StringIO()
        code = gp.main(["sarah", "--dry-run", "--ids", "NOME.040"], env={}, out=io.StringIO(), err=err)
        self.assertEqual(code, gp.EXIT_ERROR)
        self.assertIn("--eventos", err.getvalue())


class CheckPackTest(unittest.TestCase):
    """Conferência do áudio gerado (#637, AC-VOZ-07/08): duração, volume e manifest, sem ffmpeg nem API (a medição é injetada)."""

    @classmethod
    def setUpClass(cls):
        cls.entries = n.build(n.read_families())

    def make_pack(self, *, drop_existing=False, durations=None):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        folder = Path(tmp.name)
        lines = {} if drop_existing else json.loads(n.EXISTING_MANIFEST.read_text(encoding="utf-8"))["lines"]
        for e in self.entries:
            digest = n.vt_hash(e["texto"])
            (folder / f"{digest}.mp3").write_bytes(b"x" * 10)
            (folder / f"{digest}.json").write_text("{}", encoding="utf-8")
            lines[digest] = {"id": e["id"], "durationMs": (durations or {}).get(e["id"], 2000), "bytes": 10,
                             "alignment": f"{digest}.json", "model": "eleven_v4"}
        (folder / "manifest.json").write_text(json.dumps({"coachId": "sarah", "voiceVersion": 2, "lines": lines}), encoding="utf-8")
        return folder

    def test_good_pack_passes_and_reports_the_ranges(self):
        problems, rows = n.check_pack(self.make_pack(), self.entries, measure=lambda mp3: (-19.4, -3.2))
        self.assertEqual(problems, [])
        self.assertEqual(len(rows), 98)
        self.assertIn("98 falas medidas", n.summarize(rows))

    def test_manifest_without_the_659_published_lines_is_refused(self):
        problems, _ = n.check_pack(self.make_pack(drop_existing=True), self.entries, measure=lambda mp3: (-19.0, -3.0))
        self.assertTrue(any("NÃO publique" in p for p in problems), problems)

    def test_wrong_duration_volume_and_peak_are_reported_per_line(self):
        folder = self.make_pack(durations={"NOME.040": 300})
        readings = iter([(-30.0, -3.0), (-19.0, 0.0)] + [(-19.0, -3.0)] * 96)
        problems, _ = n.check_pack(folder, self.entries, measure=lambda mp3: next(readings))
        self.assertEqual(len(problems), 3, problems)
        self.assertTrue(any("NOME.040" in p and "duração" in p for p in problems))
        self.assertTrue(any("NOME.040" in p and "volume" in p for p in problems))
        self.assertTrue(any("NOME.041" in p and "pico" in p for p in problems))

    def test_missing_clip_is_reported(self):
        folder = self.make_pack()
        (folder / f"{n.vt_hash(self.entries[0]['texto'])}.mp3").unlink()
        problems, _ = n.check_pack(folder, self.entries, measure=lambda mp3: (-19.0, -3.0))
        self.assertTrue(any("NOME.040" in p and "MP3 ausente" in p for p in problems))

    def test_mark_ready_sets_only_the_given_lines(self):
        with tempfile.TemporaryDirectory() as tmp:
            path = Path(tmp) / "bank.json"
            path.write_text(json.dumps({"nomes": [dict(e) for e in self.entries[:3]], "outra": 1}), encoding="utf-8")
            n.mark_ready(self.entries[:2], path)
            marked = {e["id"]: e["pronto"] for e in json.loads(path.read_text(encoding="utf-8"))["nomes"]}
        self.assertEqual(marked, {"NOME.040": True, "NOME.041": True, "NOME.042": False})

    def test_loudness_is_read_from_the_last_ebur128_summary(self):
        stderr = ("[Parsed_ebur128_0 @ 0x1] t: 0.4 TARGET:-23 LUFS M: -20.1 S: -70.0 I: -25.0 LUFS LRA: 0.0 LU FTPK: -4.0 dBFS TPK: -4.0 dBFS\n"
                  "[Parsed_ebur128_0 @ 0x1] Summary:\n\n  Integrated loudness:\n    I:         -19.2 LUFS\n    Threshold: -29.3 LUFS\n\n"
                  "  Loudness range:\n    LRA:   1.0 LU\n\n  True peak:\n    Peak:       -3.4 dBFS\n")
        fake = type("R", (), {"stderr": stderr})()
        original = n.subprocess.run
        n.subprocess.run = lambda *a, **k: fake
        self.addCleanup(setattr, n.subprocess, "run", original)
        self.assertEqual(n.measure_loudness(Path("x.mp3")), (-19.2, -3.4))


class OpeningNamesAudioReadyTest(unittest.TestCase):
    """AC-VOZ-07 / AC-VOZ-08: nenhuma fala de abertura pode ficar sem áudio. `pronto=false` reprova.

    VERMELHO de propósito até o áudio ser gerado e publicado (#637): o commit que marca `pronto=true` (com o manifest) o deixa verde.
    """

    def test_no_opening_name_line_is_marked_not_ready(self):
        bank = json.loads(n.BANK.read_text(encoding="utf-8"))
        not_ready = [e["id"] for e in bank["nomes"] if e.get("pronto") is not True]
        self.assertEqual(not_ready, [], f"{len(not_ready)} falas de abertura sem áudio pronto (AC-VOZ-07/08), ex.: {not_ready[:3]}")

    def test_every_line_marked_ready_has_its_clip_in_the_sarah_manifest(self):
        """A marca `pronto=true` não pode mentir: o clipe (id, texto, hash da versão 2) tem de estar no manifest do repositório."""
        bank = json.loads(n.BANK.read_text(encoding="utf-8"))
        ready = [e for e in bank["nomes"] if e.get("pronto") is True]
        if not ready:
            self.skipTest("nenhuma fala marcada pronta ainda")
        manifest = json.loads(MANIFEST.read_text(encoding="utf-8"))
        self.assertEqual((manifest["coachId"], manifest["voiceVersion"]), ("sarah", 2))
        for e in ready:
            text = gp.vt_clean(e["texto"])
            entry = manifest["lines"].get(gp.speech_hash("sarah", 2, text))
            self.assertIsNotNone(entry, f"{e['id']} marcada pronta, mas sem clipe no manifest")
            self.assertEqual((entry["id"], entry["text"]), (e["id"], text))


if __name__ == "__main__":
    unittest.main()
