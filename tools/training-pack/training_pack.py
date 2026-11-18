#!/usr/bin/env python3
"""Validates a training pack (schema v1) and publishes it to Cloudflare R2, listing it in assets.json.

  validate <pack.json>
  publish  <pack.json> [--manifest assets.json] [--dry-run | --execute]

`publish` is a dry run by default and never touches the network without --execute. With --execute the pack goes
up first and assets.json LAST, so the published manifest never points to an absent file. Credentials come from
R2_ACCOUNT_ID, R2_ACCESS_KEY_ID, R2_SECRET_ACCESS_KEY and R2_BUCKET; they are never printed.
"""
from __future__ import annotations

import argparse
import hashlib
import json
import os
import re
import sys
from dataclasses import dataclass
from pathlib import Path
from typing import Callable, Optional

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent / "voice-gen"))
import publish_pack as r2  # noqa: E402  (reuses the SigV4 client; same env variables)

SCHEMA = 1
PREFIX = "v1/"
ASSETS_KEY = "assets.json"  # bucket root: KtorAssetSource.MANIFEST_URL = <base>/assets.json
TRACKS = {"opening": "openings", "middlegame": "middlegame", "endgame": "endgames"}
SIDES = ("white", "black")
ID_PATTERN = re.compile(r"^[a-z0-9]+(-[a-z0-9]+)*$")
HASH_PATTERN = re.compile(r"^[0-9a-f]{64}$")
JSON_TYPE = "application/json"
EXIT_OK, EXIT_ERROR = 0, 1

PublishError = r2.PublishError


# ------------------------------------------------------------------ validation

def validate_pack(pack: object) -> list[str]:
    """Problems found in a decoded pack; empty means valid.

    TODO(#443): once TrainingPackCheck (PR #449) is on main, a test must cross-check this against it
    (legal SAN, `why` on every student move, pt-BR rules). Until then only structure and required fields.
    """
    if not isinstance(pack, dict):
        return ["the pack must be a JSON object"]
    problems: list[str] = []

    def need(obj: dict, key: str, kind: type, where: str = "") -> object:
        value = obj.get(key)
        if not isinstance(value, kind) or isinstance(value, bool) and kind is int or (kind is str and not str(value).strip()):
            problems.append(f"{where}{key} is missing or not a valid {kind.__name__}")
            return None
        return value

    if pack.get("schema") != SCHEMA:
        problems.append(f"schema must be {SCHEMA}")
    pack_id = need(pack, "id", str)
    if pack_id is not None and not ID_PATTERN.match(pack_id):
        problems.append("id must be lowercase letters, digits and '-'")
    need(pack, "title", str)
    if pack.get("phase") not in TRACKS:
        problems.append(f"phase must be one of {', '.join(TRACKS)}")
    low, high = need(pack, "eloMin", int), need(pack, "eloMax", int)
    if low is not None and high is not None and low > high:
        problems.append("eloMin must not exceed eloMax")
    if pack.get("side") not in SIDES:
        problems.append(f"side must be one of {', '.join(SIDES)}")
    if pack.get("phase") == "opening":
        need(pack, "eco", str)
    intro = pack.get("intro")
    if not isinstance(intro, dict):
        problems.append("intro is missing")
    else:
        need(intro, "why", str, "intro.")
    lines = pack.get("lines")
    if not isinstance(lines, list) or not lines:
        problems.append("lines must be a non-empty list")
        return problems
    for i, line in enumerate(lines):
        where = f"lines[{i}]."
        if not isinstance(line, dict):
            problems.append(f"lines[{i}] must be an object")
            continue
        need(line, "id", str, where)
        need(line, "name", str, where)
        moves = line.get("moves")
        if not isinstance(moves, list) or not moves:
            problems.append(f"{where}moves must be a non-empty list")
            continue
        for j, move in enumerate(moves):
            if not isinstance(move, dict) or not isinstance(move.get("san"), str) or not move["san"].strip():
                problems.append(f"{where}moves[{j}].san is missing")
    return problems


def load_pack(path: Path) -> dict:
    try:
        pack = json.loads(path.read_text(encoding="utf-8"))
    except FileNotFoundError:
        raise PublishError(f"File not found: {path}") from None
    except (ValueError, OSError):
        raise PublishError(f"{path} is not valid UTF-8 JSON") from None
    problems = validate_pack(pack)
    if problems:
        raise PublishError(f"{path} is invalid:\n" + "\n".join(f"  - {p}" for p in problems))
    return pack


# -------------------------------------------------------------------- manifest

@dataclass(frozen=True)
class Entry:
    key: str        # key in assets.json `training`: <track>/<id>
    remote_path: str  # object key in the bucket AND manifest path: v1/training/<track>/<id>.json
    version: int    # pack schema version
    size: int
    sha256: str


def build_entry(pack: dict, data: bytes) -> Entry:
    key = f"{TRACKS[pack['phase']]}/{pack['id']}"
    return Entry(key, f"{PREFIX}training/{key}.json", pack["schema"], len(data), hashlib.sha256(data).hexdigest())


def entry_json(entry: Entry) -> dict:
    """TrainingEntry shape of the app (`version`, `path`, `size`, `sha256`)."""
    return {"version": entry.version, "path": entry.remote_path, "size": entry.size, "sha256": entry.sha256}


def merge_manifest(manifest: Optional[dict], entry: Entry) -> dict:
    """AssetManifest shape (`version`, `base`, `packs`, `training`). Returns a new dict; `packs` and the rest are untouched."""
    base = dict(manifest) if manifest else {"version": 1, "base": "", "packs": {}}
    training = dict(base.get("training", {}))
    training[entry.key] = entry_json(entry)
    base["training"] = dict(sorted(training.items()))
    return base


def render_manifest(manifest: dict) -> bytes:
    return (json.dumps(manifest, indent=2, ensure_ascii=False, sort_keys=False) + "\n").encode("utf-8")


def read_manifest_file(path: Path) -> dict:
    try:
        manifest = json.loads(path.read_text(encoding="utf-8"))
        assert isinstance(manifest["packs"], dict) and isinstance(manifest["version"], int)
        return manifest
    except FileNotFoundError:
        raise PublishError(f"File not found: {path}") from None
    except (ValueError, KeyError, TypeError, AssertionError, OSError):
        raise PublishError(f"{path} is not an assets.json manifest") from None


def already_published(manifest: Optional[dict], entry: Entry) -> bool:
    return (manifest or {}).get("training", {}).get(entry.key) == entry_json(entry)


# ------------------------------------------------------------------------- CLI

def parse_args(argv: Optional[list]) -> argparse.Namespace:
    parser = argparse.ArgumentParser(description="Training pack tool (schema v1).")
    sub = parser.add_subparsers(dest="command", required=True)
    sub.add_parser("validate", help="check a pack file").add_argument("file", type=Path)
    pub = sub.add_parser("publish", help="list a pack in assets.json and upload it to R2")
    pub.add_argument("file", type=Path)
    pub.add_argument("--manifest", type=Path, help="local assets.json to merge into (dry run); --execute reads the remote one")
    mode = pub.add_mutually_exclusive_group()
    mode.add_argument("--dry-run", action="store_true", help="default: plan only, no network")
    mode.add_argument("--execute", action="store_true", help="upload for real")
    return parser.parse_args(argv)


def main(argv: Optional[list] = None, env: Optional[dict] = None,
         store_factory: Callable[[r2.R2Credentials], r2.ObjectStore] = r2.R2Client, out=None, err=None) -> int:
    out, err = out or sys.stdout, err or sys.stderr
    env = os.environ if env is None else env
    say = lambda message: print(message, file=out)  # noqa: E731
    try:
        args = parse_args(argv)
        pack = load_pack(args.file)
        if args.command == "validate":
            say(f"OK: {pack['id']} ({pack['phase']}, {len(pack['lines'])} lines)")
            return EXIT_OK
        data = args.file.read_bytes()
        entry = build_entry(pack, data)
        say(f"{entry.key}: version {entry.version}, {entry.size} bytes, sha256 {entry.sha256}")
        if not args.execute:
            manifest = merge_manifest(read_manifest_file(args.manifest) if args.manifest else None, entry)
            say("assets.json `training` entry:")
            say(json.dumps({entry.key: manifest["training"][entry.key]}, indent=2, ensure_ascii=False))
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
        if already_published(remote, entry):
            say("Nothing to send: R2 is already up to date.")
            return EXIT_OK
        store.put_object(entry.remote_path, data, JSON_TYPE)
        store.put_object(ASSETS_KEY, render_manifest(merge_manifest(remote, entry)), JSON_TYPE)
        say(f"Published {entry.remote_path}; assets.json updated (last).")
        return EXIT_OK
    except PublishError as error:
        print(f"Error: {error}", file=err)
        return EXIT_ERROR


if __name__ == "__main__":
    sys.exit(main())
