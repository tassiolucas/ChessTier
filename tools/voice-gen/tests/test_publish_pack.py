import io
import json
import sys
import tempfile
import unittest
from datetime import datetime, timezone
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))

import publish_pack as pp  # noqa: E402

ENV = {"R2_ACCOUNT_ID": "acct", "R2_ACCESS_KEY_ID": "AKID", "R2_SECRET_ACCESS_KEY": "TOP-SECRET-VALUE", "R2_BUCKET_CONTENT": "bkt"}


class FakeStore:
    def __init__(self, objects=None, fail_on=None):
        self.objects = dict(objects or {})
        self.puts = []
        self.gets = []
        self.fail_on = fail_on

    def get_object(self, key):
        self.gets.append(key)
        return self.objects.get(key)

    def put_object(self, key, data, content_type):
        if self.fail_on and self.fail_on in key:
            raise pp.PublishError("falha simulada")
        self.puts.append((key, content_type))
        self.objects[key] = data


def make_pack(root: Path, hashes, coach="phael", version=1, aligned=()):
    folder = root / coach / str(version)
    folder.mkdir(parents=True)
    lines = {}
    for i, h in enumerate(hashes):
        data = bytes([i]) * (10 + i)
        (folder / f"{h}.mp3").write_bytes(data)
        lines[h] = {"text": f"t{i}", "bytes": len(data)}
        if h in aligned:
            (folder / f"{h}.json").write_text(json.dumps({"words": [i]}), encoding="utf-8")
            lines[h]["alignment"] = f"{h}.json"
    doc = {"schema": 1, "coachId": coach, "voiceVersion": version, "generatedAt": "x", "lines": lines}
    (folder / "manifest.json").write_text(json.dumps(doc), encoding="utf-8")
    return folder


H = [c * 64 for c in "abc"]


class PublishTest(unittest.TestCase):
    def setUp(self):
        self._tmp = tempfile.TemporaryDirectory()
        self.root = Path(self._tmp.name)
        self.addCleanup(self._tmp.cleanup)
        self.store = FakeStore()

    def run_main(self, *extra, env=ENV, store=None):
        store = store or self.store
        out, err = io.StringIO(), io.StringIO()
        code = pp.main(["phael", "--out", str(self.root), *extra], env=env, store_factory=lambda creds: store, out=out, err=err)
        return code, out.getvalue(), err.getvalue()

    def test_first_publish_uploads_missing_mp3s_then_manifest_last(self):
        make_pack(self.root, H)
        code, _, _ = self.run_main("--yes")
        self.assertEqual(code, 0)
        keys = [k for k, _ in self.store.puts]
        self.assertEqual(len(keys), 4)
        self.assertEqual(keys[-1], "phael/1/manifest.json")
        self.assertEqual(sorted(keys[:-1]), sorted(f"phael/1/{h}.mp3" for h in H))
        self.assertEqual(dict(self.store.puts)["phael/1/manifest.json"], "application/json")
        self.assertEqual(dict(self.store.puts)[f"phael/1/{H[0]}.mp3"], "audio/mpeg")

    def test_second_publish_sends_nothing(self):
        make_pack(self.root, H)
        self.run_main("--yes")
        self.store.puts.clear()
        code, out, _ = self.run_main("--yes")
        self.assertEqual(code, 0)
        self.assertEqual(self.store.puts, [])
        self.assertIn("Nada a enviar", out)

    def test_only_new_lines_are_sent_and_manifest_updated(self):
        make_pack(self.root, H[:2])
        self.run_main("--yes")
        self.store.puts.clear()
        (self.root / "phael").rename(self.root / "old")
        make_pack(self.root, H)
        self.run_main("--yes")
        self.assertEqual([k for k, _ in self.store.puts], [f"phael/1/{H[2]}.mp3", "phael/1/manifest.json"])

    def test_dry_run_and_missing_yes_never_build_the_client(self):
        make_pack(self.root, H)
        def boom(_):
            raise AssertionError("network layer touched")
        for flags in (("--dry-run",), ("--dry-run", "--yes"), ()):
            out, err = io.StringIO(), io.StringIO()
            code = pp.main(["phael", "--out", str(self.root), *flags], env={}, store_factory=boom, out=out, err=err)
            self.assertEqual(code, 0, flags)
            self.assertIn("rede não foi tocada", out.getvalue())

    def test_failure_midway_does_not_publish_manifest_and_retry_finishes(self):
        make_pack(self.root, H)
        failing = FakeStore(fail_on=H[1])
        code, _, err = self.run_main("--yes", store=failing)
        self.assertEqual(code, 1)
        self.assertNotIn("phael/1/manifest.json", failing.objects)
        self.assertIn("falha simulada", err)
        failing.fail_on = None
        code, _, _ = self.run_main("--yes", store=failing)
        self.assertEqual(code, 0)
        self.assertIn("phael/1/manifest.json", failing.objects)

    def test_missing_env_names_the_variables_without_traceback(self):
        make_pack(self.root, H)
        code, _, err = self.run_main("--yes", env={"R2_BUCKET_CONTENT": "b"})
        self.assertEqual(code, 1)
        for name in ("R2_ACCOUNT_ID", "R2_ACCESS_KEY_ID", "R2_SECRET_ACCESS_KEY"):
            self.assertIn(name, err)
        self.assertNotIn("Traceback", err)

    def test_bucket_comes_from_r2_bucket_content_and_never_from_the_old_r2_bucket(self):
        # Migration chesstier-videos -> chesstier-content: the old R2_BUCKET must not receive a publish.
        creds = pp.read_credentials({**ENV, "R2_BUCKET_CONTENT": "chesstier-content", "R2_BUCKET": "chesstier-videos"})
        self.assertEqual(creds.bucket, "chesstier-content")
        only_old = {k: v for k, v in ENV.items() if k != "R2_BUCKET_CONTENT"} | {"R2_BUCKET": "chesstier-videos"}
        with self.assertRaises(pp.PublishError) as ctx:
            pp.read_credentials(only_old)
        self.assertIn("R2_BUCKET_CONTENT", str(ctx.exception))

    def test_secret_never_appears_in_output(self):
        make_pack(self.root, H)
        _, out, err = self.run_main("--yes")
        self.assertNotIn("TOP-SECRET-VALUE", out + err)

    def test_missing_local_mp3_aborts_before_any_upload(self):
        folder = make_pack(self.root, H)
        (folder / f"{H[1]}.mp3").unlink()
        code, _, err = self.run_main("--yes")
        self.assertEqual(code, 1)
        self.assertEqual(self.store.puts, [])
        self.assertIn("falta", err)

    def test_wrong_size_foreign_manifest_and_bad_input_are_errors(self):
        folder = make_pack(self.root, H)
        (folder / f"{H[0]}.mp3").write_bytes(b"short")
        self.assertEqual(self.run_main("--yes")[0], 1)
        self.assertEqual(self.run_main("--voice-version", "9")[0], 1)
        self.assertEqual(self.run_main("--voice-version", "0")[0], 1)
        bad = io.StringIO()
        self.assertEqual(pp.main(["Bad_Coach"], env=ENV, store_factory=lambda c: self.store, out=io.StringIO(), err=bad), 1)

    def test_corrupt_remote_manifest_is_refused(self):
        make_pack(self.root, H)
        store = FakeStore({"phael/1/manifest.json": b"not json"})
        code, _, err = self.run_main("--yes", store=store)
        self.assertEqual(code, 1)
        self.assertEqual(store.puts, [])
        self.assertIn("ilegível", err)

    def test_diff_pack(self):
        make_pack(self.root, H)
        pack = pp.load_pack(self.root, "phael", 1)
        self.assertEqual(pp.diff_pack(pack, None), pp.Diff(sorted(H), True))
        self.assertEqual(pp.diff_pack(pack, dict(pack.lines)), pp.Diff([], False))


class AlignmentPublishTest(PublishTest):
    """Reuses the PublishTest fixture; the inherited tests are dropped right after the class body."""

    def test_json_goes_after_mp3s_and_before_manifest_with_json_type(self):
        make_pack(self.root, H, aligned=H[:2])
        code, _, _ = self.run_main("--yes")
        self.assertEqual(code, 0)
        keys = [k for k, _ in self.store.puts]
        self.assertEqual(len(keys), 6)
        self.assertEqual({k for k in keys[:3]}, {f"phael/1/{h}.mp3" for h in H})
        self.assertEqual(keys[3:5], [f"phael/1/{h}.json" for h in sorted(H[:2])])
        self.assertEqual(keys[5], "phael/1/manifest.json")
        types = dict(self.store.puts)
        self.assertEqual(types[f"phael/1/{H[0]}.json"], "application/json")
        self.assertEqual(types[f"phael/1/{H[0]}.mp3"], "audio/mpeg")
        self.assertNotIn(f"phael/1/{H[2]}.json", types)

    def test_only_missing_json_is_sent_and_republish_is_noop(self):
        make_pack(self.root, H, aligned=H)
        self.run_main("--yes")
        self.store.puts.clear()
        self.assertIn("Nada a enviar", self.run_main("--yes")[1])
        self.assertEqual(self.store.puts, [])

    def test_remote_published_before_json_existed_gets_only_the_json(self):
        folder = make_pack(self.root, H, aligned=H)
        old = {"schema": 1, "coachId": "phael", "voiceVersion": 1, "lines":
               {h: {k: v for k, v in e.items() if k != "alignment"} for h, e in json.loads((folder / "manifest.json").read_text())["lines"].items()}}
        store = FakeStore({"phael/1/manifest.json": json.dumps(old).encode()})
        code, _, _ = self.run_main("--yes", store=store)
        self.assertEqual(code, 0)
        keys = [k for k, _ in store.puts]
        self.assertEqual(keys, [f"phael/1/{h}.json" for h in sorted(H)] + ["phael/1/manifest.json"])

    def test_json_failure_keeps_manifest_unpublished(self):
        make_pack(self.root, H, aligned=H)
        failing = FakeStore(fail_on=".json")
        code, _, err = self.run_main("--yes", store=failing)
        self.assertEqual(code, 1)
        self.assertNotIn("phael/1/manifest.json", failing.objects)
        self.assertIn("falha simulada", err)

    def test_missing_local_json_aborts_before_any_upload(self):
        folder = make_pack(self.root, H, aligned=H)
        (folder / f"{H[1]}.json").unlink()
        code, _, err = self.run_main("--yes")
        self.assertEqual(code, 1)
        self.assertEqual(self.store.puts, [])
        self.assertIn("alinhamento", err)

    def test_alignment_pointing_elsewhere_is_refused(self):
        folder = make_pack(self.root, H, aligned=H)
        doc = json.loads((folder / "manifest.json").read_text())
        doc["lines"][H[0]]["alignment"] = "outro.json"
        (folder / "manifest.json").write_text(json.dumps(doc))
        self.assertEqual(self.run_main("--yes")[0], 1)

    def test_dry_run_lists_json_and_never_touches_network(self):
        make_pack(self.root, H, aligned=H[:2])
        def boom(_):
            raise AssertionError("network layer touched")
        out = io.StringIO()
        code = pp.main(["phael", "--out", str(self.root), "--dry-run"], env={}, store_factory=boom, out=out, err=io.StringIO())
        self.assertEqual(code, 0)
        text = out.getvalue()
        self.assertIn("2 JSON de alinhamento", text)
        for h in H[:2]:
            self.assertIn(f"phael/1/{h}.json", text)
        self.assertNotIn(f"phael/1/{H[2]}.json", text)
        self.assertIn(f"phael/1/{H[2]}.mp3", text)


for _name in [n for n in dir(PublishTest) if n.startswith("test_") and n not in AlignmentPublishTest.__dict__]:
    setattr(AlignmentPublishTest, _name, None)


class SigV4Test(unittest.TestCase):
    def test_matches_aws_get_vanilla_test_vector(self):
        auth = pp.sign_v4("GET", "example.amazonaws.com", "/", {}, pp.hashlib.sha256(b"").hexdigest(),
                          "20150830T123600Z", "us-east-1", "service", "AKIDEXAMPLE",
                          "wJalrXUtnFEMI/K7MDENG+bPxRfiCYEXAMPLEKEY")
        self.assertTrue(auth.endswith("Signature=5fa00fa31553b73ebf1942676e86291e8372ff2a2260956d9b8aae1d763fbf31"))
        self.assertIn("SignedHeaders=host;x-amz-date", auth)

    def test_client_signs_with_host_date_and_payload_hash(self):
        client = pp.R2Client(pp.R2Credentials("acct", "AKID", "sek", "bkt"),
                             now=lambda: datetime(2026, 1, 2, 3, 4, 5, tzinfo=timezone.utc))
        captured = {}
        import urllib.request as ur
        original = ur.urlopen

        class Resp:
            status = 200
            def __enter__(self): return self
            def __exit__(self, *a): return False
            def read(self): return b"ok"

        def fake_urlopen(request, timeout=None):
            captured["req"] = request
            return Resp()

        ur.urlopen = fake_urlopen
        try:
            client.put_object("phael/1/x.mp3", b"data", "audio/mpeg")
        finally:
            ur.urlopen = original
        req = captured["req"]
        self.assertEqual(req.full_url, "https://acct.r2.cloudflarestorage.com/bkt/phael/1/x.mp3")
        headers = {k.lower(): v for k, v in req.header_items()}
        self.assertEqual(headers["x-amz-date"], "20260102T030405Z")
        self.assertIn("SignedHeaders=content-type;host;x-amz-content-sha256;x-amz-date", headers["authorization"])
        self.assertNotIn("sek", headers["authorization"])


if __name__ == "__main__":
    unittest.main()
