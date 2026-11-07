#!/usr/bin/env python3
"""Records the chosen Phael voice in phael-voice.json (no secrets).

    python choose_voice.py <number>     # number as listed in out_eleven/lista.md
"""
from __future__ import annotations

import argparse
import json
import sys
from datetime import date
from pathlib import Path
from typing import Optional

HERE = Path(__file__).resolve().parent


class ChooseError(Exception):
    pass


def find_entry(entries: list[dict], number: int) -> dict:
    for entry in entries:
        if entry.get("number") == number:
            return entry
    raise ChooseError(f"Não existe a candidata {number} na lista (há {len(entries)}).")


def build_record(entry: dict, today: date) -> dict:
    return {
        "coach": "phael",
        "voice_id": entry["voice_id"],
        "model_id": entry["model_id"],
        "voice_settings": entry.get("voice_settings"),
        "output_format": entry.get("output_format"),
        "source": entry.get("kind"),
        "label": entry.get("label"),
        "description": entry.get("description"),
        "chosen_at": today.isoformat(),
    }


def main(argv: Optional[list[str]] = None, today: Optional[date] = None, err=None) -> int:
    parser = argparse.ArgumentParser(description="Registra a voz escolhida do Phael.")
    parser.add_argument("number", type=int)
    parser.add_argument("--dir", type=Path, default=HERE / "out_eleven")
    parser.add_argument("--out", type=Path, default=HERE / "phael-voice.json")
    args = parser.parse_args(argv)
    try:
        listing = args.dir / "lista.json"
        if not listing.exists():
            raise ChooseError(f"{listing} não existe. Rode o spike_elevenlabs.py --yes primeiro.")
        record = build_record(find_entry(json.loads(listing.read_text(encoding="utf-8")), args.number), today or date.today())
    except ChooseError as error:
        print(f"Erro: {error}", file=err or sys.stderr)
        return 2
    args.out.write_text(json.dumps(record, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    print(f"Voz registrada em {args.out}: {record['label']} / {record['model_id']} ({record['voice_id']})")
    return 0


if __name__ == "__main__":
    sys.exit(main())
