#!/usr/bin/env python3
"""Builds the engine-net files of #509 and lists them in assets.json (`engines` section); publishes to R2 only with --execute.

  prepare --stockfish <binary> --maia-dir <dir> --out <dir> [--manifest assets.json]   (always local, no network)
  publish --out <dir> [--manifest assets.json] [--dry-run | --execute]

`prepare` extracts the two NNUE nets embedded in the official Stockfish 16.1 Android binary (each file is found by its
header magic and its length by the sha256 prefix in its `nn-<12 hex>.nnue` name) and copies the Maia `maia-<bin>.pb.gz`
files into <out>/v1/engines/..., then writes <out>/engines.json with the `engines` entries. `publish` is a dry run by
default; with --execute the nets go up first and assets.json LAST. Credentials: R2_ACCOUNT_ID, R2_ACCESS_KEY_ID,
R2_SECRET_ACCESS_KEY, R2_BUCKET (never printed). Python 3 stdlib only; reuses the SigV4 client of tools/voice-gen.
"""
from __future__ import annotations

import argparse
import hashlib
import json
import os
import re
import shutil
import sys
from pathlib import Path
from typing import Callable, Optional

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent / "voice-gen"))
import publish_pack as r2  # noqa: E402

PublishError = r2.PublishError
ASSETS_KEY = "assets.json"
NNUE_MAGIC = b"\x20\x2f\xf3\x7a"  # little-endian 0x7AF32F20, first word of every NNUE file
NAME = re.compile(rb"nn-[0-9a-f]{12}\.nnue")
BINS = range(1100, 2000, 100)
EXIT_OK, EXIT_ERROR = 0, 1


def net_path(key: str) -> str:
    """Same convention as `enginePathOf` in AssetManifest.kt: the app finds the cache without the manifest."""
    if re.fullmatch(r"maia/[0-9]{4}", key):
        return f"v1/engines/maia/maia-{key.split('/')[1]}.pb.gz"
    if re.fullmatch(r"stockfish/nn-[0-9a-f]{12}", key):
        return f"v1/engines/{key}.nnue"
    raise PublishError(f"Invalid net key: {key}")


def entry_for(key: str, data: bytes) -> dict:
    return {"path": net_path(key), "size": len(data), "sha256": hashlib.sha256(data).hexdigest()}


def extract_nnue(binary: bytes) -> dict[str, bytes]:
    """{"stockfish/nn-xxxxxxxxxxxx": file bytes} for every embedded net; the name's hash prefix proves the length."""
    wanted = {m.group()[3:15].decode() for m in NAME.finditer(binary)}
    found: dict[str, bytes] = {}
    for m in re.finditer(re.escape(NNUE_MAGIC), binary):
        start = m.start()
        h, length = hashlib.sha256(), 0
        for limit in (2_000_000, 80_000_000):  # sha256 is fed once; the prefix is checked at every length
            chunk = binary[start + length:start + limit]
            for i in range(len(chunk)):
                h.update(chunk[i:i + 1])
                length += 1
                if length > 100_000 and h.hexdigest()[:12] in wanted:  # cheap enough: compared once per byte
                    found[f"stockfish/nn-{h.hexdigest()[:12]}"] = binary[start:start + length]
                    break
            else:
                continue
            break
    missing = wanted - {k.split("nn-")[1] for k in found}
    if missing:
        raise PublishError(f"Could not locate net(s) {sorted(missing)} in the binary.")
    return found


def stockfish_binary(path: Path) -> bytes:
    if path.suffix == ".tar":
        import tarfile
        with tarfile.open(path) as tar:
            member = next(m for m in tar.getmembers() if m.name.endswith("stockfish-android-armv8"))
            return tar.extractfile(member).read()
    return path.read_bytes()


def prepare(stockfish: Path, maia_dir: Path, out: Path) -> dict:
    nets = dict(extract_nnue(stockfish_binary(stockfish)))
    for b in BINS:
        f = maia_dir / f"maia-{b}.pb.gz"
        if not f.is_file():
            raise PublishError(f"Missing {f}")
        nets[f"maia/{b}"] = f.read_bytes()
    entries = {}
    for key, data in sorted(nets.items()):
        entries[key] = entry_for(key, data)
        target = out / entries[key]["path"]
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_bytes(data)
    (out / "engines.json").write_text(json.dumps(entries, indent=2) + "\n", encoding="utf-8")
    return entries


def merge_manifest(manifest: Optional[dict], entries: dict) -> dict:
    merged = dict(manifest) if manifest else {"version": 1, "base": "", "packs": {}}
    merged["engines"] = dict(sorted({**merged.get("engines", {}), **entries}.items()))
    return merged


def render(manifest: dict) -> bytes:
    return (json.dumps(manifest, indent=2, ensure_ascii=False) + "\n").encode("utf-8")


def read_manifest(path: Path) -> dict:
    try:
        manifest = json.loads(path.read_text(encoding="utf-8"))
        assert isinstance(manifest["packs"], dict) and isinstance(manifest["version"], int)
        return manifest
    except FileNotFoundError:
        raise PublishError(f"File not found: {path}") from None
    except (ValueError, KeyError, TypeError, AssertionError, OSError):
        raise PublishError(f"{path} is not an assets.json manifest") from None


def parse_args(argv: Optional[list]) -> argparse.Namespace:
    parser = argparse.ArgumentParser(description="Engine nets (#509).")
    sub = parser.add_subparsers(dest="command", required=True)
    prep = sub.add_parser("prepare", help="extract/copy the nets and compute the manifest entries (local)")
    prep.add_argument("--stockfish", type=Path, required=True, help="stockfish-android-armv8 binary or the release .tar")
    prep.add_argument("--maia-dir", type=Path, required=True)
    prep.add_argument("--out", type=Path, required=True)
    prep.add_argument("--manifest", type=Path)
    pub = sub.add_parser("publish", help="upload the prepared nets and list them in assets.json")
    pub.add_argument("--out", type=Path, required=True)
    pub.add_argument("--manifest", type=Path, help="local assets.json to merge into (dry run); --execute reads the remote one")
    mode = pub.add_mutually_exclusive_group()
    mode.add_argument("--dry-run", action="store_true", help="default: plan only, no network")
    mode.add_argument("--execute", action="store_true", help="upload for real (host only)")
    return parser.parse_args(argv)


def main(argv: Optional[list] = None, env: Optional[dict] = None,
         store_factory: Callable[[r2.R2Credentials], r2.ObjectStore] = r2.R2Client, out=None, err=None) -> int:
    out, err = out or sys.stdout, err or sys.stderr
    env = os.environ if env is None else env
    say = lambda message: print(message, file=out)  # noqa: E731
    try:
        args = parse_args(argv)
        if args.command == "prepare":
            entries = prepare(args.stockfish, args.maia_dir, args.out)
            for key, e in entries.items():
                say(f"{key}: {e['size']} bytes, sha256 {e['sha256']}")
            merged = merge_manifest(read_manifest(args.manifest) if args.manifest else None, entries)
            say("assets.json `engines` section:")
            say(json.dumps(merged["engines"], indent=2))
            return EXIT_OK
        entries = json.loads((args.out / "engines.json").read_text(encoding="utf-8"))
        for key, e in entries.items():
            data = (args.out / e["path"]).read_bytes()
            if entry_for(key, data) != e:
                raise PublishError(f"{e['path']} does not match engines.json; run prepare again.")
        total = sum(e["size"] for e in entries.values())
        if not args.execute:
            say(f"Would upload {len(entries)} objects ({total} bytes) and list them under `engines` in assets.json:")
            for key, e in entries.items():
                say(f"  {e['path']}  {e['size']}  {e['sha256']}")
            if args.manifest:
                say(f"Merged manifest has {len(merge_manifest(read_manifest(args.manifest), entries)['engines'])} engine entries.")
            say("\nDry run: nothing was sent and the network was not touched. Use --execute to publish.")
            return EXIT_OK
        store = store_factory(r2.read_credentials(env))
        raw = store.get_object(ASSETS_KEY)
        if raw is None:
            raise PublishError(f"{ASSETS_KEY} does not exist in the bucket; publish the base manifest first.")
        try:
            remote = json.loads(raw.decode("utf-8"))
            assert isinstance(remote["packs"], dict) and remote["base"]
        except (ValueError, KeyError, TypeError, AssertionError):
            raise PublishError("The remote assets.json is unreadable; check the bucket before publishing.") from None
        pending = {k: e for k, e in entries.items() if remote.get("engines", {}).get(k) != e}
        if not pending:
            say("Nothing to send: R2 is already up to date.")
            return EXIT_OK
        for key, e in pending.items():
            store.put_object(e["path"], (args.out / e["path"]).read_bytes(), "application/octet-stream")
        store.put_object(ASSETS_KEY, render(merge_manifest(remote, entries)), "application/json")
        say(f"Published {len(pending)} nets; assets.json updated (last).")
        return EXIT_OK
    except PublishError as error:
        print(f"Error: {error}", file=err)
        return EXIT_ERROR


if __name__ == "__main__":
    sys.exit(main())
