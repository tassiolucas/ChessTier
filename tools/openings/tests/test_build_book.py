import io
import json
import sys
import tempfile
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))
import build_book as bb  # noqa: E402

TSV = "# source: x\nC60\tRuy Lopez\t1. e4 e5 2. Nf3 Nc6 3. Bb5\nC60\tRuy Lopez: Morphy Defense\t1. e4 e5 2. Nf3 Nc6 3. Bb5 a6\nbad line\n"
FICHAS = {"fichas": [{"id": "italiana", "eco": "C50", "name": "Italiana", "pgn": "e4 e5 Nf3 Nc6 Bc4",
                      "variations": [{"name": "Pianissimo", "pgn": "e4 e5 Nf3 Nc6 Bc4 Bc5 c3"}],
                      "traps": [{"name": "Légal", "pgn": "e4 e5 Nf3 d6"}]}]}
ENV = {"R2_ACCOUNT_ID": "a", "R2_ACCESS_KEY_ID": "k", "R2_SECRET_ACCESS_KEY": "TOP-SECRET", "R2_BUCKET": "b"}


def write(tmp, name, text):
    path = Path(tmp) / name
    path.write_text(text, encoding="utf-8")
    return path


class BuildTest(unittest.TestCase):
    def test_book_has_header_prefix_compression_and_every_source(self):
        with tempfile.TemporaryDirectory() as tmp:
            text = bb.build(write(tmp, "o.tsv", TSV), write(tmp, "f.json", json.dumps(FICHAS)))
        rows = [l for l in text.splitlines() if not l.startswith("#")]
        self.assertTrue(text.startswith(bb.HEADER + "\n"))
        self.assertEqual(len(rows), 5)  # bad line dropped
        self.assertIn("c\tC60\tRuy Lopez: Morphy Defense\t\t5\ta6", rows)
        self.assertIn("m\tC50\tItaliana\titaliana\t4\tBc4", rows)
        self.assertIn("v\tC50\tItaliana: Pianissimo\titaliana\t5\tBc5 c3", rows)
        self.assertTrue(any(r.startswith("t\tC50\tItaliana: Légal") for r in rows))

    def test_publish_is_a_dry_run_by_default(self):
        with tempfile.TemporaryDirectory() as tmp:
            book = write(tmp, "book.txt", bb.HEADER + "\nc\tA00\tX\t\t0\te4\n")
            out, err = io.StringIO(), io.StringIO()
            code = bb.main(["publish", str(book)], env={}, store_factory=lambda c: self.fail("network"), out=out, err=err)
        self.assertEqual(code, 0)
        self.assertIn("openings/book", out.getvalue())
        self.assertIn("Dry run", out.getvalue())

    def test_publish_rejects_a_file_that_is_not_a_book(self):
        with tempfile.TemporaryDirectory() as tmp:
            err = io.StringIO()
            code = bb.main(["publish", str(write(tmp, "x.txt", "hello"))], env={}, out=io.StringIO(), err=err)
        self.assertEqual(code, 1)

    def test_execute_uploads_book_before_manifest_and_hides_secrets(self):
        class Store:
            def __init__(self): self.puts = []
            def get_object(self, key): return json.dumps({"version": 1, "base": "https://x/", "packs": {}}).encode()
            def put_object(self, key, data, ctype): self.puts.append(key)
        store, out = Store(), io.StringIO()
        with tempfile.TemporaryDirectory() as tmp:
            book = write(tmp, "book.txt", bb.HEADER + "\nc\tA00\tX\t\t0\te4\n")
            code = bb.main(["publish", str(book), "--execute"], env=ENV, store_factory=lambda c: store, out=out, err=io.StringIO())
        self.assertEqual(code, 0)
        self.assertEqual(store.puts, ["v1/openings/book", "assets.json"])
        self.assertNotIn("TOP-SECRET", out.getvalue())


if __name__ == "__main__":
    unittest.main()
