import json
import os
import tempfile
import unittest
import xml.etree.ElementTree as ET

import seed_review

HERE = os.path.dirname(os.path.abspath(__file__))


class SeedReviewTest(unittest.TestCase):
    def test_prefs_file_holds_the_log_under_the_apps_key(self):
        with tempfile.TemporaryDirectory() as d:
            out = os.path.join(d, "chesstier.xml")
            seed_review.main(os.path.join(HERE, "mistake_log.json"), out)
            node = ET.parse(out).getroot().find("string")
            self.assertEqual("mistake_log", node.get("name"))
            self.assertEqual(5, len(json.loads(node.text)["entries"]))

    def test_two_positions_with_the_same_from_square_are_refused(self):
        with tempfile.TemporaryDirectory() as d:
            src = os.path.join(d, "log.json")
            entry = {"bestUci": "a1a8"}
            json.dump({"entries": [entry, entry]}, open(src, "w"))
            with self.assertRaises(SystemExit):
                seed_review.main(src, os.path.join(d, "x.xml"))


if __name__ == "__main__":
    unittest.main()
