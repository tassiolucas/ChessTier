import os, unittest
from engine_check import parse_score, is_decisive, DECISIVE_CP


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


if __name__ == "__main__":
    unittest.main()
