import unittest
import uidump

XML = """<?xml version='1.0' encoding='UTF-8' standalone='yes' ?>
<hierarchy rotation="0">
 <node text="Início" content-desc="" bounds="[0,2200][270,2400]" />
 <node text="" content-desc="Jogo livre" bounds="[270,2200][540,2400]" />
 <node text="" content-desc="" bounds="[0,400][1080,1480]" />
 <node text="" content-desc="" bounds="[0,1500][1080,1700]" />
</hierarchy>"""


class UiDumpTest(unittest.TestCase):
    def test_find_center_by_text(self):
        self.assertEqual(uidump.find_center(XML, "Início"), (135, 2300))

    def test_find_center_by_content_desc(self):
        self.assertEqual(uidump.find_center(XML, "Jogo livre"), (405, 2300))

    def test_find_center_ignores_case(self):
        self.assertEqual(uidump.find_center(XML, "INÍCIO"), (135, 2300))
        self.assertEqual(uidump.find_center(XML, "jogo LIVRE"), (405, 2300))

    def test_find_center_missing(self):
        self.assertIsNone(uidump.find_center(XML, "Academia"))

    def test_board_is_largest_square(self):
        self.assertEqual(uidump.board_rect(XML), (0, 400, 1080, 1480))

    def test_square_center_white_bottom(self):
        rect = (0, 400, 1080, 1480)  # 135px squares
        self.assertEqual(uidump.square_center(rect, "e2"), (607, 1277))
        self.assertEqual(uidump.square_center(rect, "e4"), (607, 1007))


if __name__ == "__main__":
    unittest.main()
