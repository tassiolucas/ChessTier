import os, random, unittest
import build_bank
from engine_check import Engine, parse_score, is_decisive, DECISIVE_CP

ASSET = os.path.join(os.path.dirname(__file__), "..", "..", "composeApp", "src", "commonMain", "composeResources", "files", "puzzles", "puzzles.tsv")
STOCKFISH = os.environ.get("STOCKFISH_PATH")


def sample(n, seed=7):
    """Fixed sample of the committed asset: (id, fen, moves, rating, themes) rows."""
    with open(ASSET, encoding="utf-8") as f:
        rows = [l.rstrip("\n").split("\t") for l in f]
    random.Random(seed).shuffle(rows)
    return [(i, fen, mv, int(r), th.split()) for i, fen, mv, r, th in rows[:n]]


class ScoreTest(unittest.TestCase):
    def test_parse_cp_and_mate(self):
        self.assertEqual(parse_score("info depth 12 seldepth 14 multipv 1 score cp -412 nodes 9 pv e2e4"), ("cp", -412))
        self.assertEqual(parse_score("info depth 3 score mate -2 nodes 9 pv e2e4"), ("mate", -2))
        self.assertIsNone(parse_score("info string NNUE evaluation using nn.nnue"))

    def test_decisive_for_the_solver(self):
        self.assertTrue(is_decisive(("mate", 0)))  # opponent is already mated
        self.assertTrue(is_decisive(("mate", -3)))  # opponent gets mated
        self.assertTrue(is_decisive(("cp", -DECISIVE_CP)))
        self.assertFalse(is_decisive(("cp", -DECISIVE_CP + 1)))
        self.assertFalse(is_decisive(("cp", 250)))
        self.assertFalse(is_decisive(("mate", 2)))  # opponent mates the solver
        self.assertFalse(is_decisive(None))


@unittest.skipUnless(STOCKFISH, "set STOCKFISH_PATH to run the engine tests")
class IndependenceTest(unittest.TestCase):
    def scores(self, rows, fresh_each):
        engine = None if fresh_each else Engine(STOCKFISH)
        out = {}
        for r in rows:
            e = Engine(STOCKFISH) if fresh_each else engine
            out[r[0]] = e.score_after(r[1], r[2])
            if fresh_each:
                e.close()
        if engine:
            engine.close()
        return out

    def test_score_does_not_depend_on_previous_puzzles(self):
        rows = sample(40)
        clean = self.scores(rows, fresh_each=True)
        self.assertEqual(clean, self.scores(rows, fresh_each=False))  # A then B == B alone
        self.assertEqual(clean, self.scores(rows[::-1], fresh_each=False))  # any order

    def test_same_sample_gives_same_set_whatever_the_workers(self):
        rows = sample(120)
        build_bank.PER_CELL = 12
        a = build_bank.select(list(rows), STOCKFISH, workers=1)
        b = build_bank.select(list(reversed(rows)), STOCKFISH, workers=5)
        self.assertEqual(a, b)


if __name__ == "__main__":
    unittest.main()
