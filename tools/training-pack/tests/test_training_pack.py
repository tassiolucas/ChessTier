import hashlib
import io
import json
import sys
import tempfile
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))

import training_pack as tp  # noqa: E402

ENV = {"R2_ACCOUNT_ID": "acct", "R2_ACCESS_KEY_ID": "AKID", "R2_SECRET_ACCESS_KEY": "TOP-SECRET-VALUE", "R2_BUCKET_CONTENT": "bkt"}
SHA = "a" * 64
REAL_MANIFEST = Path(__file__).resolve().parent / "fixtures" / "assets.real.json"


def sample(**over):
    pack = {"schema": 1, "id": "nimzo", "title": "Nimzo", "phase": "opening", "eloMin": 1200, "eloMax": 1800,
            "side": "black", "eco": "E46", "intro": {"why": "A Nimzo-Índia crava o cavalo de c3 e briga pelo centro."},
            "lines": [{"id": "main", "name": "Linha principal", "moves": [
                {"san": "d4"}, {"san": "Nf6", "why": "O cavalo ataca o peão de e4 e controla o centro.", "plan": "Controlar o centro.", "tags": ["centro"]}]}]}
    pack.update(over)
    return pack


class FakeStore:
    def __init__(self, objects=None):
        self.objects, self.puts = dict(objects or {}), []

    def get_object(self, key):
        return self.objects.get(key)

    def put_object(self, key, data, content_type):
        self.puts.append(key)
        self.objects[key] = data


class ValidateTest(unittest.TestCase):
    def test_valid_pack(self):
        self.assertEqual(tp.validate_pack(sample()), [])

    def test_reports_each_problem(self):
        bad = sample(schema=2, id="Bad Id", phase="x", side="green", eloMin=2000, lines=[])
        text = " ".join(tp.validate_pack(bad))
        for part in ("schema", "id", "phase", "side", "eloMin", "lines"):
            self.assertIn(part, text)

    def test_opening_needs_eco_but_endgame_does_not(self):
        self.assertTrue(tp.validate_pack(sample(eco=None)))
        self.assertEqual(tp.validate_pack(sample(eco=None, phase="endgame")), [])

    def test_move_without_san(self):
        bad = sample(lines=[{"id": "a", "name": "A", "moves": [{"san": ""}]}])
        self.assertTrue(any("san" in p for p in tp.validate_pack(bad)))

    def test_not_an_object(self):
        self.assertTrue(tp.validate_pack([]))

    # TODO(#443): cross-check against TrainingPackCheck (PR #449) once it is on main.


class ManifestTest(unittest.TestCase):
    def test_entry_computes_hash_size_and_track(self):
        data = b'{"x":1}'
        entry = tp.build_entry(sample(phase="endgame"), data)
        self.assertEqual(entry.key, "endgames/nimzo")
        self.assertEqual(entry.remote_path, "v1/training/endgames/nimzo.json")
        self.assertEqual((entry.size, entry.version, entry.sha256), (7, 1, hashlib.sha256(data).hexdigest()))

    def test_manifest_lives_at_the_bucket_root(self):
        self.assertEqual(tp.ASSETS_KEY, "assets.json")

    def test_merge_writes_the_training_map_the_app_reads(self):
        old = {"version": 3, "base": "https://x.test/", "packs": {"sarah": {"tutor": "sarah", "files": []}}}
        merged = tp.merge_manifest(old, tp.build_entry(sample(), b"abc"))
        self.assertEqual((merged["version"], merged["base"]), (3, "https://x.test/"))
        self.assertIn("sarah", merged["packs"])
        self.assertEqual(merged["packs"].keys(), {"sarah"})  # packs untouched: training has its own map
        self.assertEqual(merged["training"]["openings/nimzo"], {
            "version": 1, "path": "v1/training/openings/nimzo.json", "size": 3, "sha256": hashlib.sha256(b"abc").hexdigest()})
        self.assertNotIn("training", old)  # input not mutated

    def test_merge_is_idempotent(self):
        entry = tp.build_entry(sample(), b"abc")
        once = tp.merge_manifest(None, entry)
        self.assertEqual(tp.merge_manifest(once, entry), once)
        self.assertTrue(tp.already_published(once, entry))
        self.assertFalse(tp.already_published(once, tp.build_entry(sample(), b"abcd")))

    def test_real_manifest_keeps_existing_packs_and_url_is_base_plus_path(self):
        real = json.loads(REAL_MANIFEST.read_text(encoding="utf-8"))
        data = b'{"pack":1}'
        entry = tp.build_entry(sample(), data)
        merged = tp.merge_manifest(real, entry)
        for name in ("sarah", "tablebase-34"):
            self.assertEqual(merged["packs"][name], real["packs"][name])
        self.assertEqual((merged["version"], merged["base"], merged["updated"]), (real["version"], real["base"], real["updated"]))
        path = merged["training"]["openings/nimzo"]["path"]
        self.assertEqual(path, entry.remote_path)  # the key uploaded is exactly the manifest path
        self.assertEqual(merged["base"] + path, "https://pub-5c1f24bd7127460f93ad539d4927bad2.r2.dev/v1/training/openings/nimzo.json")
        self.assertTrue(real["base"].endswith("/") and not path.startswith("/"))  # AssetManifest.parse requires this


class CliTest(unittest.TestCase):
    def setUp(self):
        self.dir = Path(tempfile.mkdtemp())
        self.file = self.dir / "p.json"
        self.file.write_text(json.dumps(sample()), encoding="utf-8")

    def run_cli(self, *argv, store=None, env=ENV):
        out, err = io.StringIO(), io.StringIO()

        def factory(_):
            if store is None:
                raise AssertionError("network must not be touched")
            return store
        code = tp.main(list(argv), env=env, store_factory=factory, out=out, err=err)
        return code, out.getvalue(), err.getvalue()

    def test_validate_ok_and_fail(self):
        self.assertEqual(self.run_cli("validate", str(self.file))[0], 0)
        self.file.write_text("{}", encoding="utf-8")
        code, _, err = self.run_cli("validate", str(self.file))
        self.assertEqual(code, 1)
        self.assertIn("invalid", err)

    def test_default_is_dry_run_without_network(self):
        code, out, _ = self.run_cli("publish", str(self.file))
        self.assertEqual(code, 0)
        self.assertIn("openings/nimzo", out)
        self.assertIn("sha256 " + hashlib.sha256(self.file.read_bytes()).hexdigest(), out)
        self.assertNotIn("TOP-SECRET-VALUE", out)

    def test_dry_run_merges_local_manifest(self):
        manifest = self.dir / "assets.json"
        manifest.write_text(json.dumps({"version": 1, "base": "https://x.test/", "packs": {}}), encoding="utf-8")
        code, out, _ = self.run_cli("publish", str(self.file), "--dry-run", "--manifest", str(manifest))
        self.assertEqual(code, 0)
        self.assertIn('"path": "v1/training/openings/nimzo.json"', out)

    def test_execute_uploads_pack_then_manifest(self):
        remote = {"version": 1, "base": "https://x.test/", "packs": {}}
        store = FakeStore({tp.ASSETS_KEY: json.dumps(remote).encode()})
        code, _, _ = self.run_cli("publish", str(self.file), "--execute", store=store)
        self.assertEqual(code, 0)
        self.assertEqual(store.puts, ["v1/training/openings/nimzo.json", tp.ASSETS_KEY])
        again = self.run_cli("publish", str(self.file), "--execute", store=store)
        self.assertEqual(again[0], 0)
        self.assertEqual(len(store.puts), 2)  # idempotent: nothing new sent

    def test_execute_against_real_manifest_uploads_at_published_key(self):
        store = FakeStore({tp.ASSETS_KEY: REAL_MANIFEST.read_bytes()})
        code, _, _ = self.run_cli("publish", str(self.file), "--execute", store=store)
        self.assertEqual(code, 0)
        self.assertEqual(store.puts, ["v1/training/openings/nimzo.json", "assets.json"])
        published = json.loads(store.objects["assets.json"])
        self.assertEqual(set(published["packs"]), {"sarah", "tablebase-34"})
        self.assertEqual(store.objects[published["training"]["openings/nimzo"]["path"]], self.file.read_bytes())

    def test_execute_without_remote_manifest_or_credentials_fails_cleanly(self):
        code, _, err = self.run_cli("publish", str(self.file), "--execute", store=FakeStore())
        self.assertEqual(code, 1)
        self.assertIn("assets.json", err)
        code, _, err = self.run_cli("publish", str(self.file), "--execute", env={})
        self.assertEqual(code, 1)
        self.assertIn("R2_ACCOUNT_ID", err)


if __name__ == "__main__":
    unittest.main()
