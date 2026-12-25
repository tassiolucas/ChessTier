#!/usr/bin/env python3
"""Offline voice pack generator for a coach (issue #92).

    python generate_pack.py sarah --dry-run            # counts and cost only; no API, no key
    python generate_pack.py sarah --yes --limit 10   # really generates 10 lines
    python generate_pack.py sarah --yes              # generates what is missing

Output: out_pack/<coachId>/<voiceVersion>/<hash>.mp3 + manifest.json, where
hash = sha256("<coachId>|<voiceVersion>|<clean text>"). The API key is read only from the
environment (ELEVENLABS_API_KEY); it is never printed, logged or written to a file.
"""
from __future__ import annotations

import argparse
import base64
import hashlib
import json
import os
import re
import subprocess
import sys
import tempfile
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
PACKS = ("base", "sob-demanda")
# Finishing of every pack MP3: treatment B (#652, AC-VOZ-09), chosen by the owner on 2026-11-30. Changing it
# changes the sound of the whole pack: it needs a new voiceVersion (the old files are immutable on R2).
MP3_FILTER = (
    "highpass=f=70,equalizer=f=250:t=q:w=1.0:g=2,equalizer=f=3500:t=q:w=1.2:g=-3,deesser=i=0.7,"
    "highshelf=f=5000:g=-7,lowpass=f=7000,loudnorm=I=-19:TP=-3:LRA=11"
)


# ------------------------------------------------------------------ the plan

@dataclass(frozen=True)
class Utterance:
    hash: str
    text: str
    intent: str
    key: str
    kind: str
    line_id: str = ""  # catalog id (eventos mode), e.g. TATICA.garfo.2
    tag: str = ""      # ElevenLabs v4 audio tag sent before the text (not part of the hash)
    pack: str = ""     # "base" or "sob-demanda" (eventos mode)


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
        packs = {name: sorted(h for h, e in self.lines.items() if e.get("pack") == name) for name in PACKS}
        if any(packs.values()):  # eventos mode: base vs on-demand, by hash (the app downloads "base" first)
            document["packs"] = packs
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
    """Voice record of [coach_id] from sarah-voice.json, plus a warning when it cannot be used."""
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
    if isinstance(vid, str) and vid.strip().lower() == PENDING_VOICE:
        vid = None  # voz ainda não escolhida (#583): conta no dry-run, barra a geração real
        pending_note = f"--voice-id (o voice_id está '{PENDING_VOICE}': a voz do tutor ainda não foi escolhida)"
    else:
        pending_note = "--voice-id"
    missing = [flag for flag, value in ((pending_note, vid), ("--model", mdl)) if not value]
    settings = record.get("voice_settings") if isinstance(record.get("voice_settings"), dict) else None
    return (None, missing) if missing else (Voice(vid, mdl, settings), [])


# ----------------------------------------------------------------- media (ffmpeg)

class PackMedia(spike.FfmpegMedia):
    """The pack's finishing filter ([MP3_FILTER], treatment B) plus a duration probe."""

    def finish(self, raw_mp3: bytes, dest: Path) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            src = Path(tmp) / "raw.mp3"
            src.write_bytes(raw_mp3)
            self._run("-i", str(src), "-af", MP3_FILTER, "-ac", "1", "-ar", "24000", "-b:a", "96k", str(dest))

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


# ------------------------------------------------- eventos mode (Sarah, issue #580)
# Catalog "eventos" + spec bordões + approved greeting, with the /with-timestamps endpoint.

GREETING_ID = "SAUDA.proposta.1"
GREETING = "Olá! Eu sou a Sarah, da Rua dos Gatos. Vamos jogar com calma?"
SPEC_PATH = REPO_ROOT / "docs/specs/tutor-comentarista.md"
BORDAO_GROUPS = ("acerto", "alerta", "calma")
BORDAO_TAGS = {"acerto": "playful", "alerta": "concerned", "calma": "calm"}
BORDAO_PER_GROUP = 4
BORDAO_SEPARATOR = " · "
# Usage-frequency class per catalog family (spec 6.2): alta/média go to the base pack, baixa to on-demand.
FAMILY_FREQUENCY = {
    "SAUDA": "alta", "BORDAO": "alta",
    "ALERTA": "alta", "ERRO": "alta", "TATICA": "alta", "ABERTURA": "alta", "FIM": "alta",
    "DICA": "média", "PERDIDA": "média", "ADVERSARIO": "média", "ROQUE": "média", "TROCA": "média",
    "FASE": "média", "ESTADO": "média", "DICA_FASE": "média",
    "PLANO": "baixa", "NOME": "baixa", "REV": "baixa",
    # Cobertura total da Sarah (#651): fala fixa de mapa, partida e revisão; a tag de cada fala vem do próprio catálogo.
    "MAPA": "alta", "PASSOS": "alta", "PARTIDA": "alta", "TENTE": "alta", "ENSINO": "alta", "REVISAO": "alta", "COMENTA": "média",
    "PUZZLE": "alta", "IDEIA": "média",  # lote 4: falas de lição e ideia da abertura por família
    "OPINIAO": "média", "CORRIGE": "média", "LEMBRA": "média", "SOLTA": "média", "MEMORIA": "baixa",
    "LICAO": "alta",  # lessons are the first contact with the app (#637): always in the base pack
}
BASE_FREQUENCIES = frozenset({"alta", "média"})
# Audio tag per id prefix (longest prefix wins). Same tags the approved sample used.
TAG_BY_PREFIX = {
    "SAUDA": "warm", "ALERTA": "concerned", "ERRO": "calm", "TATICA": "excited", "DICA": "thoughtful",
    "PERDIDA": "calm", "ADVERSARIO": "thoughtful", "PLANO": "thoughtful", "ROQUE": "calm",
    "TROCA": "thoughtful", "ABERTURA": "warm", "NOME": "thoughtful", "FASE": "calm", "ESTADO": "warm",
    "ESTADO.virada_boa": "happy", "DICA_FASE": "thoughtful", "FIM": "warm", "FIM.vitoria": "happy",
    "REV": "thoughtful", "REV.resultado.vit": "happy", "REV.resultado.der": "warm", "REV.resultado.emp": "warm",
}
TAG_PATTERN = re.compile(r"\[[a-z ]+\]\s*")
TAG_MAX_SECONDS = 0.4  # a spoken tag takes >0.5 s; the silent ones in the sample take ~0.1 s


# Lesson ids look like LICAO.l01_abertura.1 or LICAO.geral_acerto.1; the tag follows the moment of the lesson (#637).
# "dica" (#583): thoughtful, a mesma tag de DICA.* e DICA_FASE.* da Sarah (TAG_BY_PREFIX) e da revisão.
LESSON_TAGS = {"abertura": "warm", "acerto": "happy", "ajuda": "calm", "dica": "thoughtful", "fechamento": "warm", "revisao": "thoughtful"}
PENDING_VOICE = "pendente"  # voice_id placeholder (#583): dry-run reports the budget, real generation refuses
LESSON_ID = re.compile(r"LICAO\.(?:l\d+|geral)_([a-z]+)\.\d+")


def tag_for(line_id: str) -> str:
    if line_id.startswith("BORDAO."):
        return BORDAO_TAGS[line_id.split(".")[1]]
    if line_id.startswith("LICAO."):
        match = LESSON_ID.fullmatch(line_id)
        if not match or match.group(1) not in LESSON_TAGS:
            raise SpikeError(f"Sem tag de emoção para a fala de lição {line_id}.")
        return LESSON_TAGS[match.group(1)]
    best = max((p for p in TAG_BY_PREFIX if line_id == p or line_id.startswith(p + ".") or line_id.startswith(p + "_")),
               key=len, default=None)
    if best is None:
        raise SpikeError(f"Sem tag de emoção para a fala {line_id}.")
    return TAG_BY_PREFIX[best]


def frequency_for(line_id: str) -> str:
    family = line_id.split(".")[0]
    if family not in FAMILY_FREQUENCY:
        raise SpikeError(f"Sem frequência para a família {family} ({line_id}).")
    return FAMILY_FREQUENCY[family]


def parse_spec_bordoes(spec: str, tutor_label: str) -> dict[str, list[str]]:
    """Bordões of a tutor from the Anexo B table of the spec: {group: [4 clips]}."""
    for row in spec.splitlines():
        cells = [c.strip() for c in row.strip().strip("|").split("|")]
        if (len(cells) >= 5 and row.lstrip().startswith("|") and cells[0].lower().startswith(tutor_label.lower())
                and BORDAO_SEPARATOR in cells[2]):  # skips the other tables that also start with the tutor name
            groups = {}
            for name, cell in zip(BORDAO_GROUPS, cells[2:5]):
                clips = [c.strip() for c in cell.split(BORDAO_SEPARATOR) if c.strip()]
                if len(clips) != BORDAO_PER_GROUP:
                    raise SpikeError(f"Bordões '{name}' de {tutor_label} na spec: esperava {BORDAO_PER_GROUP}, achei {len(clips)}.")
                groups[name] = clips
            return groups
    raise SpikeError(f"Não achei a linha de bordões de '{tutor_label}' na spec (Anexo B).")


def read_events(bank_path: Path, coach_id: str) -> list[tuple]:
    """Catalog lines of the bank in order: "eventos" (required), then "licoes" (optional, #637)."""
    try:
        data = json.loads(bank_path.read_text(encoding="utf-8"))
        coach = data["coach"]
        if "eventos" not in data and ("licoes" in data or "bordoes" in data):
            # Banco de tutor (#583): só 'licoes' + 'bordoes' (a tag do bordão vem do banco); sem spec nem saudação.
            pairs = [(e["id"], e["texto"]) for e in data.get("licoes", [])]
            pairs += [(e["id"], e["texto"], e["tag"]) for e in data.get("bordoes", [])]
            return _checked_pairs(pairs, coach, coach_id, bank_path)
        pairs = [(e["id"], e["texto"]) for e in data["eventos"]]
        pairs += [(e["id"], e["texto"]) for e in data.get("licoes", [])]
        pairs += [(e["id"], e["texto"], e["tag"]) for e in data.get("falas", [])]  # #651: a tag vem do catálogo
        pairs += [(e["id"], e["texto"], e["tag"]) for e in data.get("nomes", [])]  # #759: nome falado das aberturas (lote 5)
    except (OSError, ValueError, KeyError, TypeError, AttributeError):
        raise SpikeError(f"{bank_path.name} não tem as seções 'eventos'/'licoes' no formato esperado.") from None
    return _checked_pairs(pairs, coach, coach_id, bank_path)


def _checked_pairs(pairs: list[tuple], coach: str, coach_id: str, bank_path: Path) -> list[tuple]:
    if coach != coach_id:
        raise SpikeError(f"O banco {bank_path.name} é da coach '{coach}', não de '{coach_id}'.")
    ids = [p[0] for p in pairs]
    if len(set(ids)) != len(ids):
        raise SpikeError("Há ids repetidos nas seções 'eventos', 'licoes', 'bordoes', 'falas' e 'nomes'.")
    return pairs


def build_events_plan(pairs: list[tuple[str, str]], coach_id: str, voice_version: int) -> Plan:
    """pairs = [(id, text)] in catalog order. Same spoken text twice = one MP3 (the first id keeps it)."""
    seen: dict[str, Utterance] = {}
    duplicates = 0
    for line_id, raw, *own_tag in pairs:
        text = vt_clean(raw)
        if not text:
            raise SpikeError(f"A fala {line_id} ficou vazia depois da limpeza.")
        digest = speech_hash(coach_id, voice_version, text)
        if digest in seen:
            duplicates += 1
            continue
        pack = "base" if frequency_for(line_id) in BASE_FREQUENCIES else "sob-demanda"
        seen[digest] = Utterance(digest, text, line_id.split(".")[0], line_id, KIND_NO_SLOT, line_id, own_tag[0] if own_tag else tag_for(line_id), pack)
    return Plan(len(pairs), 0, duplicates, tuple(seen.values()))


def parse_id_selection(tokens: list[str], catalog_ids: list[str]) -> list[str]:
    """Expand "A", "A-B" (inclusive, in catalog order) and comma lists into catalog ids. Unknown ids fail (a typo must not spend credits)."""
    position = {line_id: i for i, line_id in enumerate(catalog_ids)}
    chosen: set[str] = set()
    for token in (t.strip() for raw in tokens for t in raw.split(",")):
        if not token:
            continue
        first, dash, last = token.partition("-")
        for edge in (first, last) if dash else (first,):
            if edge not in position:
                raise SpikeError(f"--ids: a fala '{edge}' não está no catálogo.")
        if dash:
            if position[first] > position[last]:
                raise SpikeError(f"--ids: intervalo invertido '{token}'.")
            chosen.update(catalog_ids[position[first]:position[last] + 1])
        else:
            chosen.add(first)
    if not chosen:
        raise SpikeError("--ids: nenhuma fala selecionada.")
    return [line_id for line_id in catalog_ids if line_id in chosen]


def read_ids_file(path: Path) -> list[str]:
    try:
        lines = path.read_text(encoding="utf-8").splitlines()
    except OSError:
        raise SpikeError(f"Não consegui ler o arquivo de ids {path}.") from None
    return [line.split("#", 1)[0].strip() for line in lines]


def select_ids(plan: Plan, tokens: list[str]) -> Plan:
    """Keep only the utterances whose catalog id was asked for (--ids / --ids-file)."""
    wanted = set(parse_id_selection(tokens, [u.line_id for u in plan.utterances]))
    kept = tuple(u for u in plan.utterances if u.line_id in wanted)
    return Plan(len(kept), plan.outside, 0, kept)


def vt_clean(text: str) -> str:
    from voice_text import clean_for_speech
    return clean_for_speech(text)


def sent_text(utterance: Utterance) -> str:
    return f"[{utterance.tag}] {utterance.text}"


def cache_key(voice: "Voice", sent: str) -> str:
    return hashlib.sha256(f"{voice.voice_id}|{voice.model}|{sent}".encode("utf-8")).hexdigest()


def read_cached(cache_dir: Path, voice: "Voice", utterance: Utterance) -> Optional[dict]:
    path = cache_dir / f"{cache_key(voice, sent_text(utterance))}.json"
    try:
        data = json.loads(path.read_text(encoding="utf-8"))
        return data if "audio_base64" in data and "alignment" in data else None
    except (OSError, ValueError):
        return None


def write_cache(cache_dir: Path, voice: "Voice", utterance: Utterance, data: dict) -> None:
    cache_dir.mkdir(parents=True, exist_ok=True)
    write_atomic(cache_dir / f"{cache_key(voice, sent_text(utterance))}.json", json.dumps(data).encode("utf-8"))


def words_from_alignment(alignment: dict, skip: int) -> list[dict]:
    chars, starts, ends = alignment["characters"], alignment["character_start_times_seconds"], alignment["character_end_times_seconds"]
    words, current = [], None
    for i in range(skip, len(chars)):
        if chars[i].isspace():
            current = None
            continue
        if current is None:
            current = {"w": "", "start": round(starts[i], 3), "end": round(ends[i], 3)}
            words.append(current)
        current["w"] += chars[i]
        current["end"] = round(ends[i], 3)
    return words


def alignment_document(utterance: Utterance, voice: Voice, sent: str, alignment: dict) -> dict:
    chars = alignment["characters"]
    skip = len(sent) - len(utterance.text)
    consistent = "".join(chars) == sent
    tag_span = round(alignment["character_end_times_seconds"][skip - 1] - alignment["character_start_times_seconds"][0], 3) \
        if consistent and skip else None
    return {
        "id": utterance.line_id, "hash": utterance.hash, "pack": utterance.pack, "model": voice.model,
        "voiceId": voice.voice_id, "tag": utterance.tag, "sentText": sent, "text": utterance.text,
        "alignmentMatchesSentText": consistent, "tagSpanSeconds": tag_span,
        "characters": chars, "characterStartTimesSeconds": alignment["character_start_times_seconds"],
        "characterEndTimesSeconds": alignment["character_end_times_seconds"],
        "words": words_from_alignment(alignment, skip) if consistent else [],
    }


def fetch_timed(client, voice: Voice, utterance: Utterance, cache_dir: Path, sleep: Callable[[float], None]) -> tuple[dict, bool]:
    """(response, from_cache). One call with limited retries; auth/credit/limit errors stop at once."""
    cached = read_cached(cache_dir, voice, utterance)
    if cached is not None:
        return cached, True
    sent = sent_text(utterance)
    for attempt in range(MAX_ATTEMPTS):
        try:
            data = client.tts_with_timestamps(voice.voice_id, voice.model, sent, voice.settings)
            break
        except ApiError as error:
            if error.status in STOP_STATUSES:
                raise CreditsStop(str(error)) from None
            if (error.status is not None and error.status < 500) or attempt == MAX_ATTEMPTS - 1:
                raise
            sleep(BACKOFF_SECONDS[min(attempt, len(BACKOFF_SECONDS) - 1)])
    write_cache(cache_dir, voice, utterance, data)  # paid for: keep it even if ffmpeg fails below
    return data, False


def generate_timed_one(utterance: Utterance, client, media, voice: Voice, folder: Path, manifest: Manifest,
                       cache_dir: Path, sleep: Callable[[float], None]) -> bool:
    """MP3 + alignment JSON first (atomic renames), manifest last. Returns True when the API was called."""
    data, cached = fetch_timed(client, voice, utterance, cache_dir, sleep)
    sent = sent_text(utterance)
    document = alignment_document(utterance, voice, sent, data["alignment"])
    final, tmp = folder / f"{utterance.hash}.mp3", folder / f"{utterance.hash}.tmp.mp3"
    try:
        media.finish(base64.b64decode(data["audio_base64"]), tmp)
        duration, size = media.duration_ms(tmp), tmp.stat().st_size
        os.replace(tmp, final)
    finally:
        tmp.unlink(missing_ok=True)
    document["durationMs"] = duration
    write_atomic(folder / f"{utterance.hash}.json", (json.dumps(document, ensure_ascii=False, indent=1) + "\n").encode("utf-8"))
    manifest.lines[utterance.hash] = {
        "id": utterance.line_id, "text": utterance.text, "intent": utterance.intent, "key": utterance.key,
        "kind": utterance.kind, "pack": utterance.pack, "tag": utterance.tag, "chars": len(sent),
        "durationMs": duration, "bytes": size, "alignment": f"{utterance.hash}.json", "model": voice.model,
        "createdAt": utc_now()}
    manifest.save(folder / "manifest.json")
    return not cached


def run_timed_pack(pending: list[Utterance], client, media, voice: Voice, folder: Path, manifest: Manifest,
                   cache_dir: Path, log: Callable[[str], None], sleep: Callable[[float], None] = time.sleep) -> RunResult:
    folder.mkdir(parents=True, exist_ok=True)
    for stale in folder.glob("*.tmp*"):
        stale.unlink()
    generated = 0
    for index, utterance in enumerate(pending, 1):
        log(f"[{index}/{len(pending)}] {utterance.line_id} {utterance.hash[:12]}")
        try:
            generate_timed_one(utterance, client, media, voice, folder, manifest, cache_dir, sleep)
        except CreditsStop as stop:
            return RunResult(generated, str(stop))
        generated += 1
    return RunResult(generated)


def is_timed_done(manifest: Manifest, utterance: Utterance, folder: Path) -> bool:
    entry = manifest.lines.get(utterance.hash)
    return is_done(manifest, utterance, folder) and (folder / f"{utterance.hash}.json").is_file() and bool(entry.get("alignment"))


def format_events_report(plan: Plan, done: list[Utterance], pending: list[Utterance], cached: list[Utterance], coach_id: str = "") -> str:
    sent = lambda items: sum(len(sent_text(u)) for u in items)  # noqa: E731
    spoken = lambda items: sum(len(u.text) for u in items)  # noqa: E731
    by_pack = lambda items, name: [u for u in items if u.pack == name]  # noqa: E731
    uncached = [u for u in pending if u not in cached]
    lines = [f"Falas no catálogo (eventos + lições + bordões + saudação): {plan.total}",
             f"  repetidas (mesmo texto falado): {plan.duplicates}", f"  MP3 únicos: {len(plan.utterances)}"]
    for name in PACKS:
        items = by_pack(plan.utterances, name)
        lines.append(f"  pacote {name}: {len(items)} falas, {spoken(items)} caracteres falados, {sent(items)} enviados (com tag)")
    lines.append(f"Orçamento do tutor {coach_id}: {len(plan.utterances)} falas, {spoken(plan.utterances)} caracteres falados, "
                 f"{sent(plan.utterances)} enviados (com tag)")
    lines += [f"Já existentes na saída: {len(done)}",
              f"Novas a gerar: {len(pending)} ({len(cached)} já no cache da API, sem custo)",
              f"Caracteres a gastar (enviados, com tag, só o que não está no cache): {sent(uncached)}",
              f"Caracteres do pacote inteiro (enviados, com tag): {sent(plan.utterances)}"]
    return "\n".join(lines)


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
    parser.add_argument("--voice-id", help="sobrescreve o voice_id de sarah-voice.json")
    parser.add_argument("--model", help="sobrescreve o model_id de sarah-voice.json")
    parser.add_argument("--voice-file", type=Path, default=None, help="registro da voz (padrão: <coach>-voice.json, ou sarah-voice.json)")
    parser.add_argument("--bank", type=Path, help="banco de frases (padrão: o do coach no composeApp)")
    parser.add_argument("--out", type=Path, default=HERE / "out_pack")
    parser.add_argument("--eventos", action="store_true",
                        help="modo catálogo: seção 'eventos' do banco + bordões da spec + saudação, via /with-timestamps")
    parser.add_argument("--spec", type=Path, default=SPEC_PATH, help="spec com o Anexo B dos bordões (modo --eventos)")
    parser.add_argument("--tutor-label", default=None, help="nome da linha de bordões na spec (padrão: coachId capitalizado)")
    parser.add_argument("--ids", action="append", default=[],
                        help="modo --eventos: só estas falas do catálogo; ids e intervalos separados por vírgula "
                             "(ex.: NOME.040-NOME.137). Id desconhecido aborta antes de qualquer chamada")
    parser.add_argument("--ids-file", type=Path,
                        help="modo --eventos: arquivo com um id ou intervalo por linha (# comenta); soma-se ao --ids")
    parser.add_argument("--max-chars", type=int,
                        help="modo --eventos: aborta antes de chamar a API se os caracteres a gastar (com tag, fora do cache) passarem de N")
    parser.add_argument("--offline", action="store_true",
                        help="modo --eventos: só reprocessa o áudio bruto do cache da API; nunca chama a ElevenLabs "
                             "(falha antes de tudo se alguma fala não estiver no cache)")
    parser.add_argument("--cache-dir", type=Path, help="cache das respostas da API (padrão: <out>/<coach>/.api-cache)")
    return parser.parse_args(argv)


def default_bank_path(coach_id: str) -> Path:
    return REPO_ROOT / "composeApp/src/commonMain/composeResources/files/coach" / coach_id / "pt-BR.json"


COACH_ID_PATTERN = re.compile(r"[a-z0-9-]+")


def validate_args(args: argparse.Namespace) -> None:
    if args.limit is not None and args.limit < 1:
        raise SpikeError("--limit precisa ser maior que zero.")
    if args.voice_version < 1:
        raise SpikeError("--voice-version precisa ser maior que zero.")
    if (args.ids or args.ids_file or args.max_chars is not None) and not args.eventos:
        raise SpikeError("--ids, --ids-file e --max-chars só valem no modo --eventos.")
    if args.max_chars is not None and args.max_chars < 1:
        raise SpikeError("--max-chars precisa ser maior que zero.")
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
        if args.voice_file is None:
            own = HERE / f"{args.coach_id}-voice.json"
            args.voice_file = own if own.exists() else HERE / "sarah-voice.json"
        bank_path = args.bank or default_bank_path(args.coach_id)
        if args.eventos:
            return main_events(args, bank_path, env, services, out, err, say)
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


class OfflineClient:
    """--offline: any API call is a bug (the cache must cover everything), so it fails instead of spending credits."""

    def tts_with_timestamps(self, *args, **kwargs):
        raise SpikeError("--offline: uma chamada à API foi pedida; abortado sem gastar créditos.")

    tts = tts_with_timestamps


def main_events(args, bank_path, env, services, out, err, say) -> int:
    pairs = read_events(bank_path, args.coach_id)
    if not any(p[0].startswith("BORDAO.") for p in pairs):  # banco de tutor já traz os bordões (#583)
        try:
            spec = args.spec.read_text(encoding="utf-8")
        except OSError:
            raise SpikeError(f"Não consegui ler a spec {args.spec}.") from None
        groups = parse_spec_bordoes(spec, args.tutor_label or args.coach_id.capitalize())
        pairs += [(GREETING_ID, GREETING)]
        pairs += [(f"BORDAO.{group}.{n}", text) for group in BORDAO_GROUPS for n, text in enumerate(groups[group], 1)]
    plan = build_events_plan(pairs, args.coach_id, args.voice_version)
    tokens = list(args.ids) + (read_ids_file(args.ids_file) if args.ids_file else [])
    if args.ids or args.ids_file:
        plan = select_ids(plan, tokens)
    folder = args.out / args.coach_id / str(args.voice_version)
    cache_dir = args.cache_dir or args.out / args.coach_id / ".api-cache"
    manifest = load_manifest(folder / "manifest.json", args.coach_id, args.voice_version)
    record, warning = read_voice_record(args.voice_file, args.coach_id)
    voice, missing = resolve_voice(record, args.voice_id, args.model)
    todo = [u for u in plan.utterances if not is_timed_done(manifest, u, folder)]
    done = [u for u in plan.utterances if u not in todo]
    pending = todo[:args.limit] if args.limit else todo
    cached = [u for u in pending if voice and read_cached(cache_dir, voice, u) is not None]
    say(format_events_report(plan, done, pending, cached, args.coach_id))
    to_spend = sum(len(sent_text(u)) for u in pending if u not in cached)
    if args.max_chars is not None and to_spend > args.max_chars:
        raise SpikeError(f"--max-chars {args.max_chars}: o plano gastaria {to_spend} caracteres. Nada foi gerado e nenhum crédito foi gasto.")
    if args.dry_run or not args.yes:
        if warning or missing:
            say(f"Aviso: {warning or ''} Faltam {', '.join(missing)} para gerar de verdade.".replace("  ", " "))
        say("\nNada foi gasto." + ("" if args.dry_run else " Rode de novo com --yes para gerar de verdade."))
        return EXIT_OK
    if voice is None:
        raise SpikeError(f"Voz não definida: informe {' e '.join(missing)} ou registre a voz em {args.voice_file.name}.")
    if args.offline:
        missing_audio = [u.line_id for u in pending if u not in cached]
        if missing_audio:
            raise SpikeError(f"--offline: {len(missing_audio)} fala(s) sem áudio bruto no cache {cache_dir} "
                             f"(ex.: {', '.join(missing_audio[:3])}). Nada foi gerado e nenhum crédito foi gasto.")
        key = ""
    else:
        key = env.get(spike.ENV_KEY, "").strip()
        if not key:
            raise SpikeError(f"A variável de ambiente {spike.ENV_KEY} não está definida.")
    if not pending:
        say("\nNada a gerar: o pacote já está completo.")
        return EXIT_OK
    services = services or Services()
    client = OfflineClient() if args.offline else services.make_client(key)
    result = run_timed_pack(pending, client, services.media, voice, folder, manifest,
                            cache_dir, say, services.sleep)
    if result.stopped:
        print(f"Erro: a API recusou a chamada e a geração parou ({result.stopped}). "
              "O que já foi gerado foi mantido; rode de novo para continuar.", file=err)
        say(f"Geradas nesta execução: {result.generated}")
        return EXIT_STOPPED
    say(f"\nPronto: {result.generated} falas geradas em {folder}")
    return EXIT_OK


if __name__ == "__main__":
    for stream in (sys.stdout, sys.stderr):
        if hasattr(stream, "reconfigure"):
            stream.reconfigure(encoding="utf-8")
    sys.exit(main())
