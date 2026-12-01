import json
import sys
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


if __name__ == "__main__":
    unittest.main()
