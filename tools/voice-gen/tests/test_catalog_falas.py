import sys
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import catalog_falas as c  # noqa: E402


class CatalogTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.lines = c.build()

    def test_ids_are_unique_and_every_line_has_text(self):
        ids = [l["id"] for l in self.lines]
        self.assertEqual(len(ids), len(set(ids)))
        self.assertTrue(all(l["text"].strip() and l["frequency"] in {"alta", "média", "baixa"} for l in self.lines))

    def test_summary_matches_lines(self):
        real = [l for l in self.lines if l["kind"] == "line"]
        s = c.summarize(self.lines)["total"]
        self.assertEqual(s["falas"], len(real))
        self.assertEqual(s["caracteres"], sum(l["chars"] for l in real))

    def test_tutor_table_plus_npcs_closes_total(self):
        s = c.summarize(self.lines)
        self.assertEqual(sum(a["falas"] for a in s["por_tutor"].values()) + s["npcs_total"]["falas"], s["total"]["falas"])
        self.assertEqual(sum(a["caracteres"] for a in s["por_tutor"].values()) + s["npcs_total"]["caracteres"], s["total"]["caracteres"])

    def test_game_over_resume_line_is_cataloged(self):
        self.assertTrue(any("Última partida terminada" in l["text"] for l in self.lines))

    def test_dynamic_lines_never_in_a_pack(self):
        for l in self.lines:
            if l["kind"] == "line" and l["dynamic"]:
                self.assertEqual(l["pack"], "dinamica")


if __name__ == "__main__":
    unittest.main()
