#!/usr/bin/env python3
"""Publishes a coach voice pack (out_pack/<coachId>/<voiceVersion>) to Cloudflare R2.

Sends only the MP3s (and, for lines that carry one, the alignment JSON next to the MP3) missing from the remote
manifest, and the manifest LAST, so the published manifest never
points to an absent file. Talks to R2 through its S3-compatible API using only the standard library (SigV4 below),
with credentials read from environment variables and never printed or written.
"""
from __future__ import annotations

import argparse
import hashlib
import hmac
import json
import os
import re
import sys
import urllib.error
import urllib.parse
import urllib.request
from dataclasses import dataclass
from datetime import datetime, timezone
from pathlib import Path
from typing import Callable, Optional, Protocol

HERE = Path(__file__).resolve().parent
SCHEMA = 1
EXIT_OK, EXIT_ERROR = 0, 1
# The pack lives in bucket chesstier-content (moved from chesstier-videos; same keys). The variable is R2_BUCKET_CONTENT, with
# no fallback to R2_BUCKET, so a stale R2_BUCKET pointing at the old bucket can never receive a publish.
ENV_ACCOUNT, ENV_KEY_ID, ENV_SECRET, ENV_BUCKET = "R2_ACCOUNT_ID", "R2_ACCESS_KEY_ID", "R2_SECRET_ACCESS_KEY", "R2_BUCKET_CONTENT"
REQUIRED_ENV = (ENV_ACCOUNT, ENV_KEY_ID, ENV_SECRET, ENV_BUCKET)
COACH_PATTERN = re.compile(r"^[a-z0-9-]+$")  # same alphabet the Worker accepts
HASH_PATTERN = re.compile(r"^[0-9a-f]{64}$")
MP3_TYPE, JSON_TYPE = "audio/mpeg", "application/json"


class PublishError(Exception):
    """Expected failure with a message meant for the person running the tool."""


# ------------------------------------------------------------------------ S3 client

class ObjectStore(Protocol):
    def get_object(self, key: str) -> Optional[bytes]: ...
    def put_object(self, key: str, data: bytes, content_type: str) -> None: ...


def _hmac(key: bytes, message: str) -> bytes:
    return hmac.new(key, message.encode("utf-8"), hashlib.sha256).digest()


def sign_v4(method: str, host: str, path: str, headers: dict, payload_hash: str, amz_date: str,
            region: str, service: str, access_key: str, secret_key: str) -> str:
    """AWS Signature V4 `Authorization` value. [headers] are the extra headers to sign (host and x-amz-date are added)."""
    signed = {k.lower(): " ".join(str(v).split()) for k, v in headers.items()}
    signed["host"], signed["x-amz-date"] = host, amz_date
    names = sorted(signed)
    canonical_headers = "".join(f"{name}:{signed[name]}\n" for name in names)
    signed_headers = ";".join(names)
    canonical = "\n".join([method, urllib.parse.quote(path, safe="/-_.~"), "", canonical_headers, signed_headers, payload_hash])
    day = amz_date[:8]
    scope = f"{day}/{region}/{service}/aws4_request"
    to_sign = "\n".join(["AWS4-HMAC-SHA256", amz_date, scope, hashlib.sha256(canonical.encode("utf-8")).hexdigest()])
    key = _hmac(_hmac(_hmac(_hmac(("AWS4" + secret_key).encode("utf-8"), day), region), service), "aws4_request")
    signature = hmac.new(key, to_sign.encode("utf-8"), hashlib.sha256).hexdigest()
    return f"AWS4-HMAC-SHA256 Credential={access_key}/{scope}, SignedHeaders={signed_headers}, Signature={signature}"


@dataclass(frozen=True)
class R2Credentials:
    account_id: str
    access_key_id: str
    secret_access_key: str
    bucket: str


class R2Client:
    """Path-style S3 client for R2 (region "auto"). The secret only ever lives inside [credentials]."""

    def __init__(self, credentials: R2Credentials, now: Callable[[], datetime] = lambda: datetime.now(timezone.utc),
                 timeout: float = 60.0):
        self._c, self._now, self._timeout = credentials, now, timeout
        self._host = f"{credentials.account_id}.r2.cloudflarestorage.com"

    def get_object(self, key: str) -> Optional[bytes]:
        status, body = self._send("GET", key, b"", {})
        if status == 404:
            return None
        self._expect_ok(status, "ler", key)
        return body

    def put_object(self, key: str, data: bytes, content_type: str) -> None:
        status, _ = self._send("PUT", key, data, {"content-type": content_type})
        self._expect_ok(status, "enviar", key)

    def _send(self, method: str, key: str, data: bytes, extra: dict) -> tuple[int, bytes]:
        path = f"/{self._c.bucket}/{key}"
        payload_hash = hashlib.sha256(data).hexdigest()
        amz_date = self._now().strftime("%Y%m%dT%H%M%SZ")
        headers = {**extra, "x-amz-content-sha256": payload_hash}
        auth = sign_v4(method, self._host, path, headers, payload_hash, amz_date, "auto", "s3",
                       self._c.access_key_id, self._c.secret_access_key)
        request = urllib.request.Request(f"https://{self._host}{urllib.parse.quote(path, safe='/-_.~')}",
                                         data=data if method == "PUT" else None, method=method,
                                         headers={**headers, "x-amz-date": amz_date, "Authorization": auth})
        try:
            with urllib.request.urlopen(request, timeout=self._timeout) as response:
                return response.status, response.read()
        except urllib.error.HTTPError as error:
            return error.code, b""
        except (urllib.error.URLError, TimeoutError, OSError) as error:
            raise PublishError(f"Falha de rede ao falar com o R2 ({type(error).__name__}). "
                               "Confira a conexão e R2_ACCOUNT_ID.") from None

    @staticmethod
    def _expect_ok(status: int, verb: str, key: str) -> None:
        if status in (401, 403):
            raise PublishError("O R2 recusou as credenciais (HTTP %d). Confira as variáveis R2_* e as "
                               "permissões do token (Object Read & Write no bucket)." % status)
        if not 200 <= status < 300:
            raise PublishError(f"O R2 respondeu HTTP {status} ao {verb} {key}.")


# ---------------------------------------------------------------------- the pack

@dataclass(frozen=True)
class Pack:
    coach_id: str
    voice_version: int
    folder: Path
    manifest_bytes: bytes
    lines: dict  # hash -> manifest entry

    @property
    def prefix(self) -> str:
        return f"{self.coach_id}/{self.voice_version}"


def has_alignment(entry) -> bool:
    """Lines generated with timestamps list their alignment JSON; older packs have none."""
    return isinstance(entry, dict) and bool(entry.get("alignment"))


def load_pack(root: Path, coach_id: str, voice_version: int) -> Pack:
    """Reads and validates the local pack: every manifest line must have its MP3, with the recorded size."""
    folder = root / coach_id / str(voice_version)
    path = folder / "manifest.json"
    if not path.is_file():
        raise PublishError(f"Não achei {path}. Gere o pacote antes (generate_pack.py).")
    raw = path.read_bytes()
    try:
        data = json.loads(raw.decode("utf-8"))
        lines = data["lines"]
        header = (data["schema"], data["coachId"], data["voiceVersion"])
        if not isinstance(lines, dict):
            raise ValueError("lines")
    except (ValueError, KeyError, TypeError):
        raise PublishError(f"O manifest {path} está ilegível ou fora do formato.") from None
    if header != (SCHEMA, coach_id, voice_version):
        raise PublishError(f"O manifest {path} é de outro schema, coach ou voiceVersion.")
    problems = [name for name in lines if not HASH_PATTERN.match(name)]
    if problems:
        raise PublishError(f"O manifest tem chaves que não são um hash sha256 (ex.: {problems[0][:20]}).")
    for name, entry in lines.items():
        file = folder / f"{name}.mp3"
        if not file.is_file() or file.stat().st_size != entry.get("bytes"):
            raise PublishError(f"O MP3 {name[:12]}… falta ou não tem o tamanho do manifest. Rode generate_pack.py de novo.")
        if has_alignment(entry):
            if entry["alignment"] != f"{name}.json":
                raise PublishError(f"A fala {name[:12]}… aponta para um alinhamento que não é {name[:12]}….json.")
            if not (folder / f"{name}.json").is_file():
                raise PublishError(f"O JSON de alinhamento {name[:12]}… falta. Rode generate_pack.py de novo.")
    return Pack(coach_id, voice_version, folder, raw, lines)


def read_remote_lines(store: ObjectStore, pack: Pack) -> Optional[dict]:
    """Lines of the published manifest, or None when nothing was published yet."""
    raw = store.get_object(f"{pack.prefix}/manifest.json")
    if raw is None:
        return None
    try:
        lines = json.loads(raw.decode("utf-8"))["lines"]
        if isinstance(lines, dict):
            return lines
    except (ValueError, KeyError, TypeError):
        pass
    raise PublishError("O manifest remoto está ilegível; confira o bucket antes de publicar por cima.")


@dataclass(frozen=True)
class Diff:
    missing_mp3: list  # hashes to upload
    manifest_changed: bool
    missing_json: tuple = ()  # hashes whose alignment JSON must be uploaded


def diff_pack(pack: Pack, remote_lines: Optional[dict]) -> Diff:
    """Published manifest = what was fully uploaded, so anything it lists is already there."""
    published = remote_lines or {}
    missing = sorted(name for name in pack.lines if name not in published)
    # A remote line without "alignment" was published before the JSON existed, so its JSON is still missing.
    missing_json = tuple(sorted(name for name, entry in pack.lines.items()
                                if has_alignment(entry) and not has_alignment(published.get(name))))
    return Diff(missing, remote_lines is None or remote_lines != pack.lines, missing_json)


def publish(store: ObjectStore, pack: Pack, diff: Diff, say: Callable[[str], None]) -> int:
    """MP3s, then alignment JSONs, manifest last: a failure in between leaves the old manifest, which never points
    to a missing file. Returns the number of MP3s sent."""
    for index, name in enumerate(diff.missing_mp3, 1):
        store.put_object(f"{pack.prefix}/{name}.mp3", (pack.folder / f"{name}.mp3").read_bytes(), MP3_TYPE)
        say(f"  [{index}/{len(diff.missing_mp3)}] {name[:12]}….mp3")
    for index, name in enumerate(diff.missing_json, 1):
        store.put_object(f"{pack.prefix}/{name}.json", (pack.folder / f"{name}.json").read_bytes(), JSON_TYPE)
        say(f"  [{index}/{len(diff.missing_json)}] {name[:12]}….json")
    if diff.manifest_changed:
        store.put_object(f"{pack.prefix}/manifest.json", pack.manifest_bytes, JSON_TYPE)
        say("  manifest.json publicado (por último)")
    return len(diff.missing_mp3)


# --------------------------------------------------------------------------- CLI

def parse_args(argv: Optional[list]) -> argparse.Namespace:
    parser = argparse.ArgumentParser(description="Publica o pacote de áudio de uma coach no Cloudflare R2.")
    parser.add_argument("coach_id")
    parser.add_argument("--voice-version", type=int, default=1)
    parser.add_argument("--dry-run", action="store_true", help="só mostra o plano local; não toca a rede")
    parser.add_argument("--yes", action="store_true", help="envia de verdade (sem isso nada é enviado)")
    parser.add_argument("--out", type=Path, default=HERE / "out_pack")
    return parser.parse_args(argv)


def read_credentials(env: dict) -> R2Credentials:
    missing = [name for name in REQUIRED_ENV if not env.get(name, "").strip()]
    if missing:
        raise PublishError(f"Faltam variáveis de ambiente: {', '.join(missing)}. Defina-as (veja o README) "
                           "e abra um terminal novo.")
    return R2Credentials(*(env[name].strip() for name in REQUIRED_ENV))


def format_plan(pack: Pack, total_bytes: int) -> str:
    aligned = sum(1 for e in pack.lines.values() if has_alignment(e))
    return (f"Pacote {pack.prefix}: {len(pack.lines)} falas, {total_bytes / 1_048_576:.1f} MB no total, "
            f"{aligned} JSON de alinhamento.")


def format_listing(pack: Pack) -> str:
    """Local files a real run would consider (the remote diff needs the network, so --dry-run omits it)."""
    names = [f"{n}.mp3" for n in sorted(pack.lines)] + [f"{n}.json" for n in sorted(pack.lines) if has_alignment(pack.lines[n])]
    return "Arquivos (MP3, depois JSON; o manifest vai por último):\n" + "\n".join(f"  {pack.prefix}/{n}" for n in names)


def main(argv: Optional[list] = None, env: Optional[dict] = None,
         store_factory: Callable[[R2Credentials], ObjectStore] = R2Client, out=None, err=None) -> int:
    out, err = out or sys.stdout, err or sys.stderr
    env = os.environ if env is None else env
    say = lambda message: print(message, file=out)  # noqa: E731
    try:
        args = parse_args(argv)
        if not COACH_PATTERN.match(args.coach_id):
            raise PublishError("coachId inválido (use letras minúsculas, números e '-').")
        if args.voice_version < 1:
            raise PublishError("--voice-version precisa ser maior que zero.")
        pack = load_pack(args.out, args.coach_id, args.voice_version)
        say(format_plan(pack, sum(e["bytes"] for e in pack.lines.values())))
        if args.dry_run:
            say(format_listing(pack))
        if args.dry_run or not args.yes:
            say("\nNada foi enviado e a rede não foi tocada."
                + ("" if args.dry_run else " Rode de novo com --yes para publicar."))
            return EXIT_OK
        store = store_factory(read_credentials(env))
        diff = diff_pack(pack, read_remote_lines(store, pack))
        if not diff.missing_mp3 and not diff.missing_json and not diff.manifest_changed:
            say("Nada a enviar: o R2 já está atualizado.")
            return EXIT_OK
        say(f"Enviando {len(diff.missing_mp3)} MP3 e {len(diff.missing_json)} JSON novos (de {len(pack.lines)} falas).")
        sent = publish(store, pack, diff, say)
        say(f"\nPronto: {sent} MP3, {len(diff.missing_json)} JSON e o manifest publicados em {pack.prefix}/.")
        return EXIT_OK
    except PublishError as error:
        print(f"Erro: {error}", file=err)
        return EXIT_ERROR


if __name__ == "__main__":
    sys.exit(main())
