#!/usr/bin/env python3
"""Offline voice pack generator for a coach (issue #92).

    python generate_pack.py lia --dry-run            # counts and cost only; no API, no key
    python generate_pack.py phael --yes --limit 10   # really generates 10 lines
    python generate_pack.py phael --yes              # generates what is missing

Output: out_pack/<coachId>/<voiceVersion>/<hash>.mp3 + manifest.json, where
hash = sha256("<coachId>|<voiceVersion>|<clean text>"). The API key is read only from the
environment (ELEVENLABS_API_KEY); it is never printed, logged or written to a file.
"""
from __future__ import annotations

import argparse
import hashlib
import json
import os
import re
import subprocess
import sys
import time
from dataclasses import dataclass, field
from datetime import datetime, timezone
from pathlib import Path
from typing import Callable, Optional

import spike_elevenlabs as spike
from spike_elevenlabs import ApiError, SpikeError
from voice_text import KIND_NO_SLOT, KIND_VOCATIVE_FREE, BankError, BankPhrase, load_bank, spoken_text

HERE = Path(__file__).resolve().parent
REPO_ROOT = HERE.parent.parent
SCHEMA = 1
MAX_ATTEMPTS = 3
BACKOFF_SECONDS = (2.0, 5.0)
# Out of credits / invalid key / rate limit: retrying does not help, so stop and keep what exists.
STOP_STATUSES = frozenset({401, 402, 429})
EXIT_OK, EXIT_ERROR, EXIT_STOPPED = 0, 2, 3


# ------------------------------------------------------------------ the plan

@dataclass(frozen=True)
class Utterance:
    hash: str
    text: str
    intent: str
    key: str
    kind: str


@dataclass(frozen=True)
class Plan:
    total: int
    outside: int
    duplicates: int
    utterances: tuple[Utterance, ...]

    def count(self, kind: str) -> int:
        return sum(1 for u in self.utterances if u.kind == kind)


def speech_hash(coach_id: str, voice_version: int, text: str) -> str:
    return hashlib.sha256(f"{coach_id}|{voice_version}|{text}".encode("utf-8")).hexdigest()


def build_plan(phrases: list[BankPhrase], coach_id: str, voice_version: int, only: Optional[str] = None) -> Plan:
    if only is not None:
        phrases = [p for p in phrases if p.intent == only.upper()]
        if not phrases:
            raise SpikeError(f"Nenhuma fala da intenção '{only}' no banco.")
    seen: dict[str, Utterance] = {}
    outside = duplicates = 0
    for phrase in phrases:
        kind, text = spoken_text(phrase.template)
        if not text:
            outside += 1
            continue
        digest = speech_hash(coach_id, voice_version, text)
        if digest in seen:
            duplicates += 1
        else:
            seen[digest] = Utterance(digest, text, phrase.intent, phrase.key, kind)
    return Plan(len(phrases), outside, duplicates, tuple(seen.values()))


# ---------------------------------------------------------------- the manifest

def utc_now() -> str:
    return datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")


def write_atomic(path: Path, data: bytes) -> None:
    """Temp file in the same folder + rename: a crash leaves the old file or the new one, never half."""
    tmp = path.with_name(path.name + ".tmp")
    with open(tmp, "wb") as handle:
        handle.write(data)
        handle.flush()
        os.fsync(handle.fileno())
    os.replace(tmp, path)


@dataclass
class Manifest:
    coach_id: str
    voice_version: int
    lines: dict = field(default_factory=dict)

    def to_json(self) -> str:
        document = {"schema": SCHEMA, "coachId": self.coach_id, "voiceVersion": self.voice_version,
                    "generatedAt": utc_now(), "lines": self.lines}
        return json.dumps(document, indent=2, ensure_ascii=False) + "\n"

    def save(self, path: Path) -> None:
        write_atomic(path, self.to_json().encode("utf-8"))


def load_manifest(path: Path, coach_id: str, voice_version: int) -> Manifest:
    """Missing file = empty manifest. A damaged or foreign one is an error: never overwritten silently."""
    if not path.exists():
        return Manifest(coach_id, voice_version)
    try:
        data = json.loads(path.read_text(encoding="utf-8"))
        lines = data["lines"]
        same = (data["schema"], data["coachId"], data["voiceVersion"]) == (SCHEMA, coach_id, voice_version)
        if not isinstance(lines, dict):
            raise ValueError("lines")
    except (OSError, ValueError, KeyError, TypeError) as error:
        raise SpikeError(f"O manifest {path} está ilegível ou fora do formato ({type(error).__name__}). "
                         "Confira ou apague a pasta desta versão para regerar.") from None
    if not same:
        raise SpikeError(f"O manifest {path} é de outro schema, coach ou voiceVersion.")
    return Manifest(coach_id, voice_version, lines)


def is_done(manifest: Manifest, utterance: Utterance, folder: Path) -> bool:
    """In the manifest AND the MP3 is present with the recorded size."""
    entry = manifest.lines.get(utterance.hash)
    file = folder / f"{utterance.hash}.mp3"
    return bool(entry) and file.is_file() and file.stat().st_size == entry.get("bytes")


# ----------------------------------------------------------------------- voice

@dataclass(frozen=True)
class Voice:
    voice_id: str
    model: str
    settings: Optional[dict] = None


def read_voice_record(path: Path, coach_id: str) -> tuple[dict, Optional[str]]:
    """Voice record of [coach_id] from phael-voice.json, plus a warning when it cannot be used."""
    if not path.exists():
        return {}, f"{path.name} não existe ainda (voz da #91 não registrada)."
    try:
        record = json.loads(path.read_text(encoding="utf-8"))
        if not isinstance(record, dict):
            raise ValueError("não é um objeto")
    except (OSError, ValueError) as error:
        raise SpikeError(f"Não consegui ler {path.name}: {error}") from None
    if record.get("coach") not in (None, coach_id):
        return {}, f"{path.name} é da coach '{record.get('coach')}', não de '{coach_id}'; ignorado."
    return record, None


def resolve_voice(record: dict, voice_id: Optional[str], model: Optional[str]) -> tuple[Optional[Voice], list[str]]:
    """Explicit flags win over the record. Returns (voice or None, what is missing)."""
    vid, mdl = voice_id or record.get("voice_id"), model or record.get("model_id")
    missing = [flag for flag, value in (("--voice-id", vid), ("--model", mdl)) if not value]
    settings = record.get("voice_settings") if isinstance(record.get("voice_settings"), dict) else None
    return (None, missing) if missing else (Voice(vid, mdl, settings), [])


# ----------------------------------------------------------------- media (ffmpeg)

class PackMedia(spike.FfmpegMedia):
    """The spike's finishing filter plus a duration probe."""

    def duration_ms(self, path: Path) -> int:
        try:
            result = subprocess.run(
                ["ffprobe", "-v", "error", "-show_entries", "format=duration", "-of", "csv=p=0", str(path)],
                check=True, capture_output=True, text=True)
            return round(float(result.stdout.strip()) * 1000)
        except FileNotFoundError:
            raise SpikeError("ffprobe não encontrado no PATH (vem junto com o ffmpeg).") from None
        except (subprocess.CalledProcessError, ValueError):
            raise SpikeError(f"Não consegui medir a duração de {path.name}.") from None


@dataclass
class Services:
    make_client: Callable[[str], object] = spike.ElevenLabsClient
    media: object = None
    sleep: Callable[[float], None] = time.sleep

    def __post_init__(self):
        self.media = self.media or PackMedia()


# --------------------------------------------------------------------- running

class CreditsStop(Exception):
    """The API refused (401/402/429): stop the run, keep what was generated."""


def synthesize(client, voice: Voice, text: str, sleep: Callable[[float], None]) -> bytes:
    """One TTS call with limited retries (network and 5xx); auth/credit/limit errors stop at once."""
    for attempt in range(MAX_ATTEMPTS):
        try:
            return client.tts(voice.voice_id, voice.model, text, voice.settings)
        except ApiError as error:
            if error.status in STOP_STATUSES:
                raise CreditsStop(str(error)) from None
            if error.status is not None and error.status < 500:
                raise
            if attempt == MAX_ATTEMPTS - 1:
                raise
            sleep(BACKOFF_SECONDS[min(attempt, len(BACKOFF_SECONDS) - 1)])
    raise AssertionError("unreachable")


def generate_one(utterance: Utterance, client, media, voice: Voice, folder: Path, manifest: Manifest,
                 sleep: Callable[[float], None]) -> None:
    """MP3 first (atomic rename), manifest second (atomic): a crash in between only costs one regeneration."""
    final, tmp = folder / f"{utterance.hash}.mp3", folder / f"{utterance.hash}.tmp.mp3"
    try:
        media.finish(synthesize(client, voice, utterance.text, sleep), tmp)
        duration, size = media.duration_ms(tmp), tmp.stat().st_size
        os.replace(tmp, final)
    finally:
        tmp.unlink(missing_ok=True)
    manifest.lines[utterance.hash] = {
        "text": utterance.text, "intent": utterance.intent, "key": utterance.key, "kind": utterance.kind,
        "durationMs": duration, "bytes": size, "model": voice.model, "createdAt": utc_now()}
    manifest.save(folder / "manifest.json")


@dataclass(frozen=True)
class RunResult:
    generated: int
    stopped: Optional[str] = None


def run_pack(pending: list[Utterance], client, media, voice: Voice, folder: Path, manifest: Manifest,
             log: Callable[[str], None], sleep: Callable[[float], None] = time.sleep) -> RunResult:
    folder.mkdir(parents=True, exist_ok=True)
    for stale in folder.glob("*.tmp*"):  # leftovers of an interrupted run
        stale.unlink()
    generated = 0
    for index, utterance in enumerate(pending, 1):
        log(f"[{index}/{len(pending)}] {utterance.intent}/{utterance.key} {utterance.hash[:12]}")
        try:
            generate_one(utterance, client, media, voice, folder, manifest, sleep)
        except CreditsStop as stop:
            return RunResult(generated, str(stop))
        generated += 1
    return RunResult(generated)


# ------------------------------------------------------------------------ CLI

def format_report(plan: Plan, existing: int, pending: list[Utterance]) -> str:
    chars = sum(len(u.text) for u in pending)
    return "\n".join([
        f"Falas no banco: {plan.total}",
        f"  (a) sem slot, pré-geráveis: {plan.count(KIND_NO_SLOT)}",
        f"  (b) só vocativo {{nome}}, versão sem nome: {plan.count(KIND_VOCATIVE_FREE)}",
        f"  repetidas (mesmo texto falado): {plan.duplicates}",
        f"  fora do pacote (peça, casa, título...): {plan.outside}",
        f"Já existentes: {existing}",
        f"Novas a gerar: {len(pending)}",
        f"Caracteres a gastar: {chars}",
    ])


def parse_args(argv: Optional[list[str]]) -> argparse.Namespace:
    parser = argparse.ArgumentParser(description="Gera o pacote de áudio de uma coach (hash + manifest).")
    parser.add_argument("coach_id")
    parser.add_argument("--dry-run", action="store_true", help="só conta falas e caracteres; não chama a API")
    parser.add_argument("--yes", action="store_true", help="confirma o gasto e gera de verdade")
    parser.add_argument("--limit", type=int, help="gera no máximo N falas novas")
    parser.add_argument("--only", help="só uma intenção (ex.: START)")
    parser.add_argument("--voice-version", type=int, default=1)
    parser.add_argument("--voice-id", help="sobrescreve o voice_id de phael-voice.json")
    parser.add_argument("--model", help="sobrescreve o model_id de phael-voice.json")
    parser.add_argument("--voice-file", type=Path, default=HERE / "phael-voice.json")
    parser.add_argument("--bank", type=Path, help="banco de frases (padrão: o do coach no composeApp)")
    parser.add_argument("--out", type=Path, default=HERE / "out_pack")
    return parser.parse_args(argv)


def default_bank_path(coach_id: str) -> Path:
    return REPO_ROOT / "composeApp/src/commonMain/composeResources/files/coach" / coach_id / "pt-BR.json"


COACH_ID_PATTERN = re.compile(r"[a-z0-9-]+")


def validate_args(args: argparse.Namespace) -> None:
    if args.limit is not None and args.limit < 1:
        raise SpikeError("--limit precisa ser maior que zero.")
    if args.voice_version < 1:
        raise SpikeError("--voice-version precisa ser maior que zero.")
    if not COACH_ID_PATTERN.fullmatch(args.coach_id):
        raise SpikeError(f"coachId inválido: '{args.coach_id}'. Use só letras minúsculas, números e '-' "
                         "(mesma regra do Worker e do publish_pack.py).")


def main(argv: Optional[list[str]] = None, env: Optional[dict] = None,
         services: Optional[Services] = None, out=None, err=None) -> int:
    out, err = out or sys.stdout, err or sys.stderr
    env = os.environ if env is None else env
    say = lambda message: print(message, file=out)  # noqa: E731
    try:
        args = parse_args(argv)
        validate_args(args)
        bank_path = args.bank or default_bank_path(args.coach_id)
        bank_coach, phrases = load_bank(bank_path)
        if bank_coach != args.coach_id:
            raise SpikeError(f"O banco {bank_path.name} é da coach '{bank_coach}', não de '{args.coach_id}'.")
        plan = build_plan(phrases, args.coach_id, args.voice_version, args.only)
        folder = args.out / args.coach_id / str(args.voice_version)
        manifest = load_manifest(folder / "manifest.json", args.coach_id, args.voice_version)
        todo = [u for u in plan.utterances if not is_done(manifest, u, folder)]
        pending = todo[:args.limit] if args.limit else todo
        say(format_report(plan, len(plan.utterances) - len(todo), pending))
        record, warning = read_voice_record(args.voice_file, args.coach_id)
        voice, missing = resolve_voice(record, args.voice_id, args.model)
        if args.dry_run or not args.yes:
            if warning or missing:
                say(f"Aviso: {warning or ''} Faltam {', '.join(missing)} para gerar de verdade.".replace("  ", " "))
            say("\nNada foi gasto." + ("" if args.dry_run else " Rode de novo com --yes para gerar de verdade."))
            return EXIT_OK
        if voice is None:
            raise SpikeError(f"Voz não definida: informe {' e '.join(missing)} ou registre a voz em {args.voice_file.name}.")
        key = env.get(spike.ENV_KEY, "").strip()
        if not key:
            raise SpikeError(f"A variável de ambiente {spike.ENV_KEY} não está definida. "
                             "Defina a chave (veja o README) e abra um terminal novo.")
        if not pending:
            say("\nNada a gerar: o pacote já está completo.")
            return EXIT_OK
        services = services or Services()
        result = run_pack(pending, services.make_client(key), services.media, voice, folder, manifest, say, services.sleep)
        if result.stopped:
            print(f"Erro: a API recusou a chamada e a geração parou ({result.stopped}). "
                  "Verifique créditos, limite ou chave. O que já foi gerado foi mantido; rode de novo para continuar.", file=err)
            say(f"Geradas nesta execução: {result.generated}")
            return EXIT_STOPPED
        say(f"\nPronto: {result.generated} falas geradas em {folder}")
        return EXIT_OK
    except (SpikeError, BankError) as error:
        print(f"Erro: {error}", file=err)
        return EXIT_ERROR


if __name__ == "__main__":
    for stream in (sys.stdout, sys.stderr):
        if hasattr(stream, "reconfigure"):
            stream.reconfigure(encoding="utf-8")
    sys.exit(main())
