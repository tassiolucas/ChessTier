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

    def test_find_center_lowest(self):
        xml = '<hierarchy><node text="Aulas" bounds="[0,100][100,200]"/><node text="Aulas" bounds="[0,2200][100,2400]"/></hierarchy>'
        self.assertEqual(uidump.find_center(xml, "Aulas", lowest=True), (50, 2300))
        self.assertEqual(uidump.find_center(xml, "Aulas"), (50, 150))

    def test_find_center_missing(self):
        self.assertIsNone(uidump.find_center(XML, "Academia"))

    def test_empty_or_truncated_dump_is_not_a_parse_error(self):
        for bad in ("", "  \n", "<hierarchy rotation=", "<?xml version='1.0' ?>"):
            with self.assertRaises(uidump.EmptyDump):
                uidump.find_center(bad, "Início")
            self.assertFalse(uidump.is_valid(bad))
        self.assertTrue(uidump.is_valid(XML))
        self.assertTrue(uidump.is_valid('<hierarchy rotation="0"/>'))

    def test_cli_exit_codes_separate_missing_text_from_empty_dump(self):
        import os, subprocess, sys, tempfile
        here = os.path.dirname(os.path.abspath(__file__))
        def run(content, *args):
            with tempfile.NamedTemporaryFile("w", suffix=".xml", delete=False, encoding="utf-8") as f:
                f.write(content)
            try:
                return subprocess.run([sys.executable, "-I", os.path.join(here, "uidump.py"), args[0], f.name, *args[1:]],
                                      capture_output=True, text=True)
            finally:
                os.unlink(f.name)
        self.assertEqual(run(XML, "text", "Início").returncode, 0)
        self.assertEqual(run(XML, "text", "Academia").returncode, 1)
        r = run("", "text", "Início")
        self.assertEqual(r.returncode, 3)
        self.assertNotIn("Traceback", r.stderr)
        self.assertEqual(run("", "valid").returncode, 3)
        self.assertEqual(run(XML, "valid").returncode, 0)

    def test_board_is_largest_square(self):
        self.assertEqual(uidump.board_rect(XML), (0, 400, 1080, 1480))

    def test_square_center_white_bottom(self):
        rect = (0, 400, 1080, 1480)  # 135px squares
        self.assertEqual(uidump.square_center(rect, "e2"), (607, 1277))
        self.assertEqual(uidump.square_center(rect, "e4"), (607, 1007))

    def test_square_center_black_bottom(self):
        rect = (0, 400, 1080, 1480)
        # flipped: a1 is the top-right corner, h8 the bottom-left one
        self.assertEqual(uidump.square_center(rect, "a1", flip=True), (1012, 467))
        self.assertEqual(uidump.square_center(rect, "h8", flip=True), (67, 1412))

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

    def _board_raw(self, with_board=True):
        import struct
        w, h = 100, 200
        px = bytearray(b"\xf2\xee\xe4\xff" * (w * h))
        if with_board:  # 80x80 board at (10, 50), 10px squares, a1 (bottom-left) dark
            for rank in range(8):
                for file in range(8):
                    if (file + (7 - rank)) % 2 == 0:
                        for y in range(50 + rank * 10, 60 + rank * 10):
                            for x in range(10 + file * 10, 20 + file * 10):
                                px[(y * w + x) * 4:(y * w + x) * 4 + 4] = bytes((181, 136, 99, 255))
        return struct.pack("<IIII", w, h, 1, 0) + bytes(px)

    def test_find_board_pixels(self):
        self.assertEqual(uidump.find_board_pixels(self._board_raw(), step=2), (10, 50, 90, 130))

    def test_find_board_pixels_without_board(self):
        self.assertIsNone(uidump.find_board_pixels(self._board_raw(False), step=2))

    def test_dark_fraction_tells_a_black_screen(self):
        import struct
        black = struct.pack("<IIII", 16, 16, 1, 0) + b"\0\0\0\xff" * 256
        light = struct.pack("<IIII", 16, 16, 1, 0) + b"\xf2\xee\xe4\xff" * 256
        self.assertEqual(uidump.dark_fraction(black, step=2), 1.0)
        self.assertEqual(uidump.dark_fraction(light, step=2), 0.0)

    def test_thumbnail_is_a_png(self):
        png = uidump.thumbnail_png(self._board_raw(), step=2)
        self.assertTrue(png.startswith(b"\x89PNG"))
        self.assertTrue(png.endswith(b"IEND\xaeB`\x82"))


if __name__ == "__main__":
    unittest.main()
