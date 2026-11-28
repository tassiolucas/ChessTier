#!/usr/bin/env python3
"""ElevenLabs voice spike for Phael (issue #91).

Generates the same test lines in several candidate voices (Voice Design and Voice
Library) and in two models, so a human can listen and pick one.

    python spike_elevenlabs.py                 # same as --dry-run: shows the cost only
    python spike_elevenlabs.py --yes           # really generates (needs ELEVENLABS_API_KEY)

The API key is read only from the environment. It is never printed, written to a
file or accepted as a command line argument.
"""
from __future__ import annotations

import argparse
import json
import os
import re
import subprocess
import sys
import tempfile
import urllib.error
import urllib.parse
import urllib.request
from dataclasses import dataclass, replace
from pathlib import Path
from typing import Callable, Optional

HERE = Path(__file__).resolve().parent
ENV_KEY = "ELEVENLABS_API_KEY"
BASE_URL = "https://api.elevenlabs.io"
OUTPUT_FORMAT = "mp3_44100_128"
# Quality model first, then a Flash model (confirmed on elevenlabs.io/docs/overview/models).
DEFAULT_MODELS = ("eleven_v4", "eleven_flash_v2_5")
LIBRARY_SLOTS = 4
LINE_GAP_SECONDS = 0.6
CANDIDATE_GAP_SECONDS = 1.5
# Same soft finishing used by clone_voice.py: tames harsh highs/sibilance, moderate loudness.
MP3_FILTER = (
    "highpass=f=70,equalizer=f=3500:t=q:w=1.2:g=-3,deesser=i=0.4,"
    "highshelf=f=7000:g=-5,lowpass=f=10000,loudnorm=I=-19:TP=-3:LRA=11"
)
PHAEL_BRIEF = (
    "A young Brazilian Portuguese male voice (São Paulo or neutral Brazilian accent, "
    "absolutely not European Portuguese), around 20 years old, a calm, friendly, casual "
    "friend explaining chess. Clear voice with a slight hoarseness, never shrill. "
)
DESIGN_DESCRIPTIONS = (
    ("design-1", "calmo", PHAEL_BRIEF + "Relaxed and warm, medium-low pitch, slow and patient pace."),
    ("design-2", "animado", PHAEL_BRIEF + "A bit more upbeat and smiling, medium pitch, natural conversational rhythm."),
    ("design-3", "grave", PHAEL_BRIEF + "Deeper and softer timbre, gentle and reassuring, slightly raspy."),
)


class SpikeError(Exception):
    """Expected failure with a message that is safe to show to the user."""


class ApiError(SpikeError):
    """HTTP failure from the API; [status] is None for network errors."""

    def __init__(self, message: str, status: Optional[int] = None):
        super().__init__(message)
        self.status = status


# ---------------------------------------------------------------- pure logic

def normalize_text(raw: str) -> str:
    """Text as the app would speak it: no @mood prefix and no [[ ]] markers."""
    text = re.sub(r"^\s*@\w+\s+", "", raw)
    return text.replace("[[", "").replace("]]", "").strip()


@dataclass(frozen=True)
class Line:
    id: str
    text: str


def parse_lines(data: object) -> list[Line]:
    if not isinstance(data, list) or not data:
        raise SpikeError("spike_lines.json deve ser uma lista não vazia de falas.")
    lines = []
    for item in data:
        if not isinstance(item, dict) or not item.get("id") or not item.get("text"):
            raise SpikeError("Cada fala precisa de 'id' e 'text'.")
        text = normalize_text(str(item["text"]))
        if re.search(r"\{\w+\}", text):
            raise SpikeError(f"A fala '{item['id']}' ainda tem slot: {text}")
        lines.append(Line(str(item["id"]), text))
    return lines


def load_lines(path: Path) -> list[Line]:
    try:
        return parse_lines(json.loads(path.read_text(encoding="utf-8")))
    except (OSError, ValueError) as error:
        raise SpikeError(f"Não consegui ler {path.name}: {error}") from error


@dataclass(frozen=True)
class Candidate:
    id: str
    kind: str  # "design" | "library"
    label: str
    description: str
    voice_id: Optional[str] = None
    public_owner_id: Optional[str] = None


def build_candidates(limit: Optional[int] = None, only: Optional[str] = None) -> list[Candidate]:
    candidates = [Candidate(i, "design", label, desc) for i, label, desc in DESIGN_DESCRIPTIONS]
    candidates += [
        Candidate(f"lib-{n}", "library", f"biblioteca{n}", "Voz da biblioteca pt-BR (resolvida na execução)")
        for n in range(1, LIBRARY_SLOTS + 1)
    ]
    if only is not None:
        candidates = [c for c in candidates if c.id == only]
        if not candidates:
            raise SpikeError(f"Candidata desconhecida: {only}")
    if limit is not None:
        if limit < 1:
            raise SpikeError("--limit precisa ser maior que zero.")
        candidates = candidates[:limit]
    return candidates


def count_chars(lines: list[Line]) -> int:
    return sum(len(line.text) for line in lines)


@dataclass(frozen=True)
class Cost:
    calls: int
    characters: int


def estimate_cost(lines: list[Line], candidates: list[Candidate], models: tuple[str, ...]) -> Cost:
    combos = len(candidates) * len(models)
    return Cost(calls=combos * len(lines), characters=count_chars(lines) * combos)


def format_plan(lines: list[Line], candidates: list[Candidate], models: tuple[str, ...]) -> str:
    cost = estimate_cost(lines, candidates, models)
    rows = [f"  {c.id:<9} {c.kind:<8} {c.label}" for c in candidates]
    return "\n".join([
        f"Falas: {len(lines)} ({count_chars(lines)} caracteres por voz/modelo)",
        f"Modelos: {', '.join(models)}",
        "Candidatas:", *rows,
        f"Chamadas de síntese: {cost.calls}",
        f"Total a gastar: {cost.characters} caracteres (texto x candidatas x modelos)",
        "Obs.: Voice Design gera as prévias com texto automático, que gasta créditos à parte.",
    ])


def pick_library_voices(voices: list[dict], count: int) -> list[dict]:
    """Young Brazilian male voices from a shared-voices response, without duplicates."""
    picked, seen = [], set()
    for voice in voices:
        locale = str(voice.get("locale") or "").lower()
        accent = str(voice.get("accent") or "").lower()
        brazilian = locale == "pt-br" or "brazil" in accent
        if brazilian and voice.get("voice_id") and voice.get("public_owner_id") and voice["voice_id"] not in seen:
            seen.add(voice["voice_id"])
            picked.append(voice)
        if len(picked) == count:
            break
    return picked


def redact(text: str, secret: str) -> str:
    return text.replace(secret, "***") if secret else text


# ---------------------------------------------------------------- HTTP client

class ElevenLabsClient:
    def __init__(self, api_key: str, urlopen: Callable = urllib.request.urlopen):
        self._key = api_key
        self._urlopen = urlopen

    def _request(self, method: str, path: str, body: Optional[dict] = None, query: Optional[dict] = None) -> bytes:
        url = BASE_URL + path + ("?" + urllib.parse.urlencode(query) if query else "")
        data = json.dumps(body).encode("utf-8") if body is not None else None
        headers = {"xi-api-key": self._key, "Content-Type": "application/json", "User-Agent": "chesstier-voice-spike/1.0"}
        try:
            with self._urlopen(urllib.request.Request(url, data=data, headers=headers, method=method), timeout=120) as resp:
                return resp.read()
        except urllib.error.HTTPError as error:
            detail = redact(error.read().decode("utf-8", "replace")[:300], self._key)
            raise ApiError(f"A API do ElevenLabs respondeu {error.code} em {path}: {detail}", error.code) from None
        except urllib.error.URLError as error:
            raise ApiError(f"Falha de rede ao chamar a API do ElevenLabs: {error.reason}") from None

    def _json(self, *args, **kwargs) -> dict:
        return json.loads(self._request(*args, **kwargs))

    def tts(self, voice_id: str, model_id: str, text: str, voice_settings: Optional[dict] = None) -> bytes:
        body = {"text": text, "model_id": model_id}
        if voice_settings:
            body["voice_settings"] = voice_settings
        return self._request("POST", f"/v1/text-to-speech/{voice_id}", body, {"output_format": OUTPUT_FORMAT})

    def tts_with_timestamps(self, voice_id: str, model_id: str, text: str,
                            voice_settings: Optional[dict] = None) -> dict:
        """``/with-timestamps``: JSON with ``audio_base64`` (MP3) and the per-character ``alignment``."""
        body = {"text": text, "model_id": model_id}
        if voice_settings:
            body["voice_settings"] = voice_settings
        return self._json("POST", f"/v1/text-to-speech/{voice_id}/with-timestamps", body,
                          {"output_format": OUTPUT_FORMAT})

    def design_voice(self, description: str) -> str:
        data = self._json("POST", "/v1/text-to-voice/design",
                          {"voice_description": description, "auto_generate_text": True})
        previews = data.get("previews") or []
        if not previews:
            raise SpikeError("O Voice Design não devolveu nenhuma prévia.")
        return previews[0]["generated_voice_id"]

    def create_voice(self, name: str, description: str, generated_voice_id: str) -> str:
        data = self._json("POST", "/v1/text-to-voice", {
            "voice_name": name, "voice_description": description, "generated_voice_id": generated_voice_id})
        return data["voice_id"]

    def search_shared_voices(self) -> list[dict]:
        data = self._json("GET", "/v1/shared-voices", query={
            "language": "pt", "gender": "male", "age": "young", "page_size": 100,
            "sort": "usage_character_count_1y"})
        return data.get("voices") or []

    def add_shared_voice(self, public_owner_id: str, voice_id: str, name: str) -> str:
        data = self._json("POST", f"/v1/voices/add/{public_owner_id}/{voice_id}", {"new_name": name})
        return data["voice_id"]


# ---------------------------------------------------------------- audio (ffmpeg)

class FfmpegMedia:
    def _run(self, *args: str) -> None:
        try:
            subprocess.run(["ffmpeg", "-loglevel", "error", "-y", *args], check=True)
        except FileNotFoundError:
            raise SpikeError("ffmpeg não encontrado no PATH.") from None
        except subprocess.CalledProcessError as error:
            raise SpikeError(f"ffmpeg falhou (código {error.returncode}).") from None

    def finish(self, raw_mp3: bytes, dest: Path) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            src = Path(tmp) / "raw.mp3"
            src.write_bytes(raw_mp3)
            self._run("-i", str(src), "-af", MP3_FILTER, "-ac", "1", "-ar", "24000", "-b:a", "96k", str(dest))

    def silence(self, seconds: float, dest: Path) -> None:
        self._run("-f", "lavfi", "-i", "anullsrc=r=24000:cl=mono", "-t", str(seconds), "-b:a", "96k", str(dest))

    def join(self, files: list[Path], dest: Path) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            listing = Path(tmp) / "list.txt"
            listing.write_text("\n".join(f"file '{f.resolve().as_posix()}'" for f in files), encoding="utf-8")
            self._run("-f", "concat", "-safe", "0", "-i", str(listing), "-b:a", "96k", str(dest))


@dataclass
class Services:
    make_client: Callable[[str], object] = ElevenLabsClient
    media: object = None

    def __post_init__(self):
        self.media = self.media or FfmpegMedia()


# ---------------------------------------------------------------- execution

def _load_cache(path: Path) -> dict:
    return json.loads(path.read_text(encoding="utf-8")) if path.exists() else {}


def _save_cache(path: Path, cache: dict) -> None:
    path.write_text(json.dumps(cache, indent=2, ensure_ascii=False), encoding="utf-8")


def resolve_candidates(candidates: list[Candidate], client, out_dir: Path, log: Callable[[str], None]) -> list[Candidate]:
    """Gives every candidate a voice id; results are cached so reruns do not spend again."""
    cache_path = out_dir / "_voices.json"
    cache = _load_cache(cache_path)
    shared = None
    resolved = []
    for cand in candidates:
        if cand.id not in cache:
            if cand.kind == "design":
                log(f"Criando voz por descrição: {cand.id}")
                generated = client.design_voice(cand.description)
                voice_id = client.create_voice(f"phael-spike-{cand.id}", cand.description[:200], generated)
                cache[cand.id] = {"voice_id": voice_id}
            else:
                if shared is None:
                    shared = pick_library_voices(client.search_shared_voices(), LIBRARY_SLOTS)
                    if len(shared) < LIBRARY_SLOTS:
                        log(f"Aviso: só {len(shared)} voz(es) pt-BR masculina(s) encontradas na biblioteca.")
                slot = int(cand.id.split("-")[1]) - 1
                if slot >= len(shared):
                    continue
                voice = shared[slot]
                log(f"Adicionando voz da biblioteca: {voice.get('name')}")
                voice_id = client.add_shared_voice(voice["public_owner_id"], voice["voice_id"], f"phael-spike-{cand.id}")
                cache[cand.id] = {"voice_id": voice_id, "name": voice.get("name"), "description": voice.get("description")}
            _save_cache(cache_path, cache)
        entry = cache[cand.id]
        label = cand.label if cand.kind == "design" else f"{cand.label}_{_slug(entry.get('name'))}"
        description = cand.description if cand.kind == "design" else (entry.get("description") or entry.get("name") or "")
        resolved.append(replace(cand, voice_id=entry["voice_id"], label=label, description=description))
    return resolved


def _slug(name: object) -> str:
    return re.sub(r"[^a-z0-9]+", "-", str(name or "voz").lower()).strip("-")[:20] or "voz"


def generate_combo(client, media, lines: list[Line], cand: Candidate, model: str, folder: Path, log) -> list[Path]:
    folder.mkdir(parents=True, exist_ok=True)
    files = []
    for line in lines:
        dest = folder / f"{line.id}.mp3"
        if not dest.exists():  # idempotent: reruns skip what is already there
            log(f"  {folder.name}/{line.id}")
            media.finish(client.tts(cand.voice_id, model, line.text), dest)
        files.append(dest)
    return files


def write_listing(out_dir: Path, entries: list[dict]) -> None:
    (out_dir / "lista.json").write_text(json.dumps(entries, indent=2, ensure_ascii=False), encoding="utf-8")
    rows = ["# Candidatas de voz do Phael", "",
            "| Nº | Candidata | Modelo | Voice id | Caracteres | Descrição |", "|---|---|---|---|---|---|"]
    for e in entries:
        desc = e["description"].replace("|", "/").replace("\n", " ")
        rows.append(f"| {e['number']:02d} | {e['label']} | {e['model_id']} | `{e['voice_id']}` | {e['characters']} | {desc} |")
    rows += ["", "Ouça `_todas.mp3` em sequência (1,5 s de silêncio entre candidatas) e escolha com:",
             "`python choose_voice.py <número>`"]
    (out_dir / "lista.md").write_text("\n".join(rows) + "\n", encoding="utf-8")


def build_all(media, entries: list[dict], out_dir: Path) -> None:
    line_gap, cand_gap = out_dir / "_gap_line.mp3", out_dir / "_gap_cand.mp3"
    media.silence(LINE_GAP_SECONDS, line_gap)
    media.silence(CANDIDATE_GAP_SECONDS, cand_gap)
    sequence = []
    for e in entries:
        for index, name in enumerate(e["files"]):
            sequence += [out_dir / e["dir"] / name] + ([line_gap] if index < len(e["files"]) - 1 else [cand_gap])
    media.join(sequence[:-1], out_dir / "_todas.mp3")
    line_gap.unlink()
    cand_gap.unlink()


def run_spike(lines: list[Line], candidates: list[Candidate], models: tuple[str, ...],
              client, media, out_dir: Path, log: Callable[[str], None]) -> list[dict]:
    out_dir.mkdir(parents=True, exist_ok=True)
    resolved = resolve_candidates(candidates, client, out_dir, log)
    entries = []
    for cand in resolved:
        for model in models:
            number = len(entries) + 1
            folder = out_dir / f"{number:02d}_{cand.label}_{model}"
            files = generate_combo(client, media, lines, cand, model, folder, log)
            entries.append({
                "number": number, "dir": folder.name, "candidate_id": cand.id, "kind": cand.kind,
                "label": cand.label, "description": cand.description, "voice_id": cand.voice_id,
                "model_id": model, "characters": count_chars(lines), "voice_settings": None,
                "output_format": OUTPUT_FORMAT, "files": [f.name for f in (folder / f"{l.id}.mp3" for l in lines)],
            })
    write_listing(out_dir, entries)
    build_all(media, entries, out_dir)
    return entries


# ---------------------------------------------------------------- CLI

def parse_args(argv: Optional[list[str]]) -> argparse.Namespace:
    parser = argparse.ArgumentParser(description="Spike de vozes do Phael no ElevenLabs.")
    parser.add_argument("--dry-run", action="store_true", help="só mostra candidatas e custo; não chama a API")
    parser.add_argument("--yes", action="store_true", help="confirma o gasto e executa de verdade")
    parser.add_argument("--limit", type=int, help="usa só as N primeiras candidatas")
    parser.add_argument("--only", help="usa só uma candidata (ex.: design-2, lib-1)")
    parser.add_argument("--models", default=",".join(DEFAULT_MODELS), help="modelos separados por vírgula")
    parser.add_argument("--lines", type=Path, default=HERE / "spike_lines.json")
    parser.add_argument("--out", type=Path, default=HERE / "out_eleven")
    return parser.parse_args(argv)


def main(argv: Optional[list[str]] = None, env: Optional[dict] = None,
         services: Optional[Services] = None, out=None, err=None) -> int:
    out, err = out or sys.stdout, err or sys.stderr
    env = os.environ if env is None else env
    args = parse_args(argv)

    def say(message: str) -> None:
        print(message, file=out)

    try:
        models = tuple(m.strip() for m in args.models.split(",") if m.strip())
        if not models:
            raise SpikeError("Informe ao menos um modelo em --models.")
        lines = load_lines(args.lines)
        candidates = build_candidates(args.limit, args.only)
        say(format_plan(lines, candidates, models))
        if args.dry_run or not args.yes:
            say("\nNada foi gasto." + ("" if args.dry_run else " Rode de novo com --yes para gerar de verdade."))
            return 0
        key = env.get(ENV_KEY, "").strip()
        if not key:
            raise SpikeError(f"A variável de ambiente {ENV_KEY} não está definida. "
                             "Defina a chave (veja o README) e abra um terminal novo.")
        services = services or Services()
        entries = run_spike(lines, candidates, models, services.make_client(key), services.media, args.out, say)
        say(f"\nPronto: {len(entries)} combinações em {args.out}. Ouça {args.out / '_todas.mp3'} e leia lista.md.")
        return 0
    except SpikeError as error:
        print(f"Erro: {error}", file=err)
        return 2


if __name__ == "__main__":
    for stream in (sys.stdout, sys.stderr):
        if hasattr(stream, "reconfigure"):
            stream.reconfigure(encoding="utf-8")
    sys.exit(main())
