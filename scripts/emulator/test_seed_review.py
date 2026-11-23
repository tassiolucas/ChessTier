import os
import tempfile
import unittest
import xml.etree.ElementTree as ET

import json
import seed_review

ROWS = [
    "#floor\t1\t400\t800\n",
    "a1\t3r3k/p4ppp/1p3b2/8/6Q1/7R/1P4PP/2Br3K w - - 1 28\tg4d1 d8d1\t403\tmateIn1\t1\n",
    "a2\t3r3k/p4ppp/1p3b2/8/6Q1/7R/1P4PP/2Br3K w - - 1 28\tg4d1 d8d1\t403\tmateIn1\t1\n",  # same player from-square (d8)
    "b1\t3r3k/p4ppp/1p3b2/8/6Q1/7R/1P4PP/2Br3K b - - 1 28\th8g8 h3h8\t403\tmateIn1\t1\n",  # black to move
    "c1\t3r3k/p4ppp/1p3b2/8/6Q1/7R/1P4PP/2Br3K w - - 1 28\th3h8 g8h8 g4d1\t403\tmateIn1\t1\n",  # longer solution
    "d1\t3r3k/p4ppp/1p3b2/8/6Q1/7R/1P4PP/2Br3K w - - 1 28\th3d3 f6d4\t403\tmateIn1\t1\n",
]


class SeedReviewTest(unittest.TestCase):
    def test_picks_distinct_from_squares_white_to_move_one_player_move(self):
        self.assertEqual([("a1", "d8", "d1"), ("d1", "f6", "d4")], seed_review.pick(ROWS, 2))

    def test_too_few_positions_fails(self):
        with self.assertRaises(SystemExit):
            seed_review.pick(ROWS, 3)

    def test_prefs_file_holds_the_solved_ids(self):
        with tempfile.TemporaryDirectory() as d:
            src, out = os.path.join(d, "f.tsv"), os.path.join(d, "chesstier.xml")
            open(src, "w", encoding="utf-8").write("".join(ROWS))
            seed_review.main(src, "2", out)
            node = ET.parse(out).getroot().find("string")
            self.assertEqual("puzzle-training.v1", node.get("name"))
            self.assertEqual({"solved": ["a1", "d1"]}, json.loads(node.text))


if __name__ == "__main__":
    unittest.main()
