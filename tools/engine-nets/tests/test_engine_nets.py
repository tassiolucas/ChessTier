import hashlib
import io
import json
import sys
import tempfile
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))

import engine_nets as en  # noqa: E402

ENV = {"R2_ACCOUNT_ID": "acct", "R2_ACCESS_KEY_ID": "AKID", "R2_SECRET_ACCESS_KEY": "TOP-SECRET-VALUE", "R2_BUCKET": "bkt"}


def fake_net(seed: int, size: int = 150_000):
    data = en.NNUE_MAGIC + bytes((seed * 31 + i) % 251 for i in range(size))
    return f"nn-{hashlib.sha256(data).hexdigest()[:12]}.nnue", data


class FakeStore:
    def __init__(self, objects=None):
        self.objects, self.puts = dict(objects or {}), []

    def get_object(self, key):
        return self.objects.get(key)

    def put_object(self, key, data, content_type):
        self.puts.append(key)
        self.objects[key] = data


class EngineNetsTest(unittest.TestCase):
    def setUp(self):
        self.tmp = Path(tempfile.mkdtemp())
        (self.tmp / "maia").mkdir()
        for b in en.BINS:
            (self.tmp / "maia" / f"maia-{b}.pb.gz").write_bytes(b"maia%d" % b)
        (n1, d1), (n2, d2) = fake_net(1), fake_net(2, 220_000)
        self.nets = {n1: d1, n2: d2}
        self.binary = self.tmp / "sf"
        self.binary.write_bytes(b"CODE" * 100 + d1 + b"\0" * 7 + d2 + b"\0" * 9 + n1.encode() + n2.encode())

    def prepare(self):
        return en.prepare(self.binary, self.tmp / "maia", self.tmp / "out")

    def test_extracts_each_net_with_its_real_hash(self):
        entries = self.prepare()
        for name, data in self.nets.items():
            e = entries[f"stockfish/{name[:-5]}"]
            self.assertEqual(e["sha256"], hashlib.sha256(data).hexdigest())
            self.assertEqual(e["size"], len(data))
            self.assertEqual(e["path"], f"v1/engines/stockfish/{name}")
        self.assertEqual(entries["maia/1500"]["path"], "v1/engines/maia/maia-1500.pb.gz")
        self.assertEqual(len(entries), 2 + 9)

    def test_dry_run_sends_nothing_and_never_builds_a_client(self):
        self.prepare()
        out = io.StringIO()
        code = en.main(["publish", "--out", str(self.tmp / "out")], env={}, store_factory=lambda c: self.fail("no network"), out=out)
        self.assertEqual(code, 0)
        self.assertIn("Dry run", out.getvalue())

    def test_execute_uploads_nets_first_and_manifest_last_without_leaking_secret(self):
        self.prepare()
        store = FakeStore({"assets.json": json.dumps({"version": 1, "base": "https://x/", "packs": {}}).encode()})
        out, err = io.StringIO(), io.StringIO()
        code = en.main(["publish", "--out", str(self.tmp / "out"), "--execute"], env=ENV, store_factory=lambda c: store, out=out, err=err)
        self.assertEqual(code, 0)
        self.assertEqual(store.puts[-1], "assets.json")
        self.assertEqual(len(store.puts), 12)
        self.assertEqual(len(json.loads(store.objects["assets.json"])["engines"]), 11)
        self.assertNotIn("TOP-SECRET-VALUE", out.getvalue() + err.getvalue())
        again = en.main(["publish", "--out", str(self.tmp / "out"), "--execute"], env=ENV, store_factory=lambda c: store, out=io.StringIO())
        self.assertEqual((again, len(store.puts)), (0, 12))

    def test_tampered_file_is_refused(self):
        self.prepare()
        (self.tmp / "out/v1/engines/maia/maia-1500.pb.gz").write_bytes(b"other")
        err = io.StringIO()
        self.assertEqual(en.main(["publish", "--out", str(self.tmp / "out")], env={}, err=err), 1)


if __name__ == "__main__":
    unittest.main()
