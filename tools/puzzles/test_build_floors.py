import unittest
import build_floors as b

COLS = ["PuzzleId", "FEN", "Moves", "Rating", "RatingDeviation", "Popularity", "NbPlays", "Themes", "GameUrl", "OpeningTags"]


def row(pid, rating, themes, pop=90, plays=900, dev=80, opening=""):
    return dict(zip(COLS, [pid, "fen", "e2e4 e7e5", str(rating), str(dev), str(pop), str(plays), themes, "", opening]))


class SelectTest(unittest.TestCase):
    def ids(self, rows, floor=1):
        return sorted(r[0] for r in b.select(rows, floor))

    def test_keeps_only_the_floor_band_theme_and_length(self):
        rows = [row("ok", 500, "mateIn1 oneMove"), row("low", 399, "mateIn1 oneMove"), row("high", 801, "mateIn1 oneMove"),
                row("theme", 500, "fork oneMove"), row("long", 500, "mateIn1 long")]
        self.assertEqual(["ok"], self.ids(rows))

    def test_quality_filter(self):
        rows = [row("pop", 500, "mateIn1 oneMove", pop=79), row("plays", 500, "mateIn1 oneMove", plays=499),
                row("dev", 500, "mateIn1 oneMove", dev=91), row("ok", 500, "mateIn1 oneMove", pop=80, plays=500, dev=90)]
        self.assertEqual(["ok"], self.ids(rows))

    def test_opening_tags_match_themes_on_floor_2(self):
        rows = [row("it", 700, "short", opening="Italian_Game"), row("none", 700, "short")]
        self.assertEqual(["it"], self.ids(rows, 2))

    def test_caps_per_theme_deterministically(self):
        rows = [row(f"p{i}", 500, "mateIn1 oneMove") for i in range(b.PER_THEME + 50)]
        first = self.ids(rows)
        self.assertEqual(b.PER_THEME, len(first))
        self.assertEqual(first, self.ids(list(reversed(rows))))

    def test_render_sorts_by_rating_and_appends_built_positions(self):
        text = b.render(1, [("b", "f", "m m", 600, ["mateIn1"]), ("a", "f", "m m", 450, ["promotion"])])
        lines = text.splitlines()
        self.assertEqual("#floor\t1\t400\t800", lines[0])
        ids = [l.split("\t")[0] for l in lines[1:]]
        self.assertEqual(sorted(ids, key=lambda i: int(next(l for l in lines[1:] if l.startswith(i + "\t")).split("\t")[3])), ids)
        self.assertIn("c-queen-mate", ids)
        self.assertTrue(next(l for l in lines if l.startswith("a\t")).endswith("\t1"))
        self.assertTrue(next(l for l in lines if l.startswith("c-queen-mate")).endswith("\t0"))


class FloorTableTest(unittest.TestCase):
    def test_all_twelve_floors_follow_the_curriculum_table(self):
        self.assertEqual(list(range(1, 13)), sorted(b.FLOORS))
        for fl, (lo, hi, themes, lengths) in b.FLOORS.items():
            self.assertLess(lo, hi, fl)
            self.assertTrue(themes and lengths, fl)
        self.assertEqual((800, 1200), b.FLOORS[3][:2])
        self.assertEqual({"short"}, b.FLOORS[3][3])
        self.assertEqual({"long", "veryLong"}, b.FLOORS[8][3])
        self.assertIn("superGM", b.FLOORS[12][2])
        self.assertEqual(2700, b.FLOORS[12][0])

    def test_built_positions_cover_the_missing_endgames(self):
        ids = {p[0] for fl in b.FLOORS for p in b.constructed(fl)}
        self.assertLessEqual({"c-lucena", "c-philidor", "c-queen-vs-rook", "c-bishop-knight-mate"}, ids)


if __name__ == "__main__":
    unittest.main()


class ThemeRulesTest(unittest.TestCase):
    def test_override_widens_band_and_length_for_one_theme_only(self):
        rows = [row("wide", 1300, "exposedKing short", dev=10), row("other", 1300, "crushing short")]
        self.assertEqual(["wide"], self.ids(rows, 3))
        self.assertEqual((800, 1400), b.rule(3, "exposedKing")[:2])
        self.assertEqual((800, 1200), b.rule(3, "crushing")[:2])

    def test_pack_band_is_the_union_of_the_floor_and_widened_bands(self):
        self.assertEqual((800, 1400), b.pack_band(3))
        self.assertEqual((2200, 3500), (min(2200, b.pack_band(12)[0]), b.pack_band(12)[1]))
        self.assertEqual((1400, 1800), b.pack_band(6))

    def test_mate_in_4_is_accepted_at_floor_6_although_it_is_very_long(self):
        rows = [row("m4", 1500, "mateIn4 veryLong"), row("plain", 1500, "sacrifice veryLong")]
        self.assertEqual(["m4"], self.ids(rows, 6))

    def ids(self, rows, floor):
        return sorted(r[0] for r in b.select(rows, floor))
