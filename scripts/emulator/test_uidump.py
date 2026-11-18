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

    def test_board_min_frac_rejects_small_squares(self):
        small = XML.replace("[0,400][1080,1480]", "[100,400][400,700]")
        self.assertIsNone(uidump.board_rect(small, 0.6))
        self.assertEqual(uidump.board_rect(XML, 0.6), (0, 400, 1080, 1480))

    def test_exact_match(self):
        self.assertIsNone(uidump.find_center(XML, "Jogo", exact=True))
        self.assertEqual(uidump.find_center(XML, "jogo livre", exact=True), (405, 2300))

    def test_has_squares(self):
        names = "".join(f'<node text="" content-desc="{f}{r}" bounds="[0,0][1,1]"/>' for f in "abcdefgh" for r in "12345678")
        self.assertTrue(uidump.has_squares(f"<hierarchy>{names}</hierarchy>"))
        self.assertFalse(uidump.has_squares(XML))

    def test_texts(self):
        self.assertEqual(uidump.texts(XML), ["Início", "Jogo livre"])

    def test_region_digest_sees_only_the_region(self):
        import struct
        def raw(pixel_outside, pixel_inside):
            w, h = 4, 4
            px = bytearray(pixel_outside * (w * h))
            px[(1 * w + 1) * 4:(1 * w + 1) * 4 + 4] = pixel_inside
            return struct.pack("<IIII", w, h, 1, 0) + bytes(px)
        a, b = raw(b"\0\0\0\xff", b"\1\1\1\xff"), raw(b"\0\0\0\xff", b"\2\2\2\xff")
        self.assertNotEqual(uidump.region_digest(a, (1, 1, 2, 2)), uidump.region_digest(b, (1, 1, 2, 2)))
        self.assertEqual(uidump.region_digest(a, (2, 2, 4, 4)), uidump.region_digest(b, (2, 2, 4, 4)))


if __name__ == "__main__":
    unittest.main()
