"""Text rules of the coach voice pack (issue #92): a faithful Python port of the app.

Ports, line by line:
  * ``SpeechQueue.kt``  ``cleanForSpeech``       -> :func:`clean_for_speech`
  * ``TemplateWriter``  ``render`` / ``capitalizeSentences`` / ``withoutVocative``
  * ``PhraseBank``      ``parse`` (tags, tones)  -> :func:`parse_bank`
  * ``Slots.kt``        ``SlotSyntax.TOKEN``     -> :data:`SLOT_TOKEN`

Pure functions only: no I/O except :func:`load_bank`.
Kotlin ``\\s`` is ASCII-only on the JVM, so every whitespace regex here uses ``re.ASCII``.
"""
from __future__ import annotations

import json
import re
from dataclasses import dataclass
from pathlib import Path
from typing import Optional

KIND_NO_SLOT = "no_slot"
KIND_VOCATIVE_FREE = "vocative_free"
KIND_OUTSIDE = "outside"

_TAGS = frozenset({"warm", "dry", "funny", "stern"})
_FLAGS = re.ASCII

# TERM_MARKER, MARKDOWN and SPACES from SpeechQueue.kt.
_TERM_MARKER = re.compile(r"\[\[([^\]|]*)(?:\|[^\]]*)?\]\]", _FLAGS)
_MARKDOWN = re.compile(r"[*_`#~]+", _FLAGS)
_SPACES = re.compile(r"\s+", _FLAGS)
# SlotSyntax.TOKEN: group 1/2 = feminine|masculine of {g:..|..}; group 3 = slot name.
SLOT_TOKEN = re.compile(r"\{(?:g:([^{}|]*)\|([^{}]*)|([a-z_0-9]+))\}", _FLAGS)
_TRAILING_VOCATIVE = re.compile(r"\s*,\s*\{nome\}", _FLAGS)
_LEADING_VOCATIVE = re.compile(r"\{nome\}\s*,\s*", _FLAGS)

_DECORATIVE_RANGES = ((0x2190, 0x21FF), (0x2600, 0x27BF), (0x2B00, 0x2BFF), (0xFE00, 0xFE0F))


class BankError(Exception):
    """Invalid phrase bank; the message is safe to show to the user."""


# ------------------------------------------------------------ speech cleaning

def _is_decorative(char: str) -> bool:
    code = ord(char)
    return code == 0x200D or any(low <= code <= high for low, high in _DECORATIVE_RANGES)


def clean_for_speech(text: str) -> str:
    """``cleanForSpeech``: [[term|alt]] -> term, drop markdown, emoji and decorative symbols."""
    unmarked = _MARKDOWN.sub("", _TERM_MARKER.sub(lambda m: m.group(1), text))
    # Kotlin drops surrogate pairs (supplementary plane = emoji); Python sees one char > U+FFFF.
    kept = (c for c in unmarked if ord(c) <= 0xFFFF and not _is_decorative(c))
    return _SPACES.sub(" ", "".join(kept)).strip()


# --------------------------------------------------------------- app rendering

def _upper_char(char: str) -> str:
    upper = char.upper()
    return upper if len(upper) == 1 else char  # Kotlin uppercaseChar() never expands ("ß" stays)


def capitalize_sentences(text: str) -> str:
    """``capitalizeSentences``: capital at the start and after '.', '!', '?' and '…'."""
    out, start, prev = [], True, " "
    for char in text:
        if char == " " and prev in ".!?…":
            start = True
        if start and char.isalpha():
            out.append(_upper_char(char))
            start = False
        else:
            out.append(char)
            if start and char.isdecimal():
                start = False
        prev = char
    return "".join(out)


def without_vocative(template: str) -> Optional[str]:
    """``withoutVocative``: drops ', {nome}' or '{nome}, '; None when the name is part of the sentence."""
    stripped = _LEADING_VOCATIVE.sub("", _TRAILING_VOCATIVE.sub("", template))
    return None if "{nome}" in stripped else stripped


def render_plain(template: str) -> str:
    """``render`` for a template without tokens: collapse spaces, trim, capitalize sentences."""
    return capitalize_sentences(_SPACES.sub(" ", template).strip())


def slot_names(template: str) -> set[str]:
    """Every slot in the text; a gender slot ``{g:A|B}`` counts as ``g``."""
    return {"g" if match.group(3) is None else match.group(3) for match in SLOT_TOKEN.finditer(template)}


def spoken_text(template: str) -> tuple[str, Optional[str]]:
    """Text the app speaks for [template] when no player name is registered.

    Returns (kind, clean text); the text is None for phrases that cannot be pre-generated
    (they have a piece, square, title, gender slot... or a name inside the sentence).
    """
    slots = slot_names(template)
    if not slots:
        return KIND_NO_SLOT, clean_for_speech(render_plain(template))
    if slots == {"nome"}:
        bare = without_vocative(template)
        if bare is not None:
            return KIND_VOCATIVE_FREE, clean_for_speech(render_plain(bare))
    return KIND_OUTSIDE, None


# ------------------------------------------------------------------ the bank

@dataclass(frozen=True)
class BankPhrase:
    intent: str
    key: str
    tone: str
    template: str


def _split_tags(path: str, raw: object) -> str:
    """``PhraseBank.phrase``: trims and removes the leading @tags (validated)."""
    if not isinstance(raw, str):
        raise BankError(f"{path}: frase deve ser texto")
    rest = raw.strip()
    while rest.startswith("@"):
        tag = rest[1:].split(" ", 1)[0]
        if tag not in _TAGS:
            raise BankError(f"{path}: marca desconhecida @{tag}")
        rest = rest[len(tag) + 1:].lstrip()
    return rest


def parse_bank(data: object) -> tuple[str, list[BankPhrase]]:
    """Validates the bank at the boundary; returns (coach id, phrases in file order)."""
    if not isinstance(data, dict):
        raise BankError("a raiz deve ser um objeto")
    coach, frases = data.get("coach"), data.get("frases")
    if not isinstance(coach, str) or not coach:
        raise BankError('falta "coach"')
    if not isinstance(frases, dict):
        raise BankError('falta "frases"')
    phrases = []
    for intent, keys in frases.items():
        if not isinstance(keys, dict):
            raise BankError(f"{intent} deve ser um objeto")
        for key, value in keys.items():
            by_tone = {"_": value} if isinstance(value, list) else value
            if not isinstance(by_tone, dict):
                raise BankError(f"{intent}/{key} deve ser lista ou objeto")
            for tone, items in by_tone.items():
                path = f"{intent}/{key}" + ("" if isinstance(value, list) else f"/{tone}")
                if not isinstance(items, list):
                    raise BankError(f"{path} deve ser uma lista")
                phrases += [BankPhrase(intent, key, tone, _split_tags(path, item)) for item in items]
    return coach, phrases


def load_bank(path: Path) -> tuple[str, list[BankPhrase]]:
    try:
        data = json.loads(path.read_text(encoding="utf-8"))
    except (OSError, ValueError) as error:
        raise BankError(f"não consegui ler {path}: {error}") from error
    try:
        return parse_bank(data)
    except BankError as error:
        raise BankError(f"banco de frases inválido ({path.name}): {error}") from error
