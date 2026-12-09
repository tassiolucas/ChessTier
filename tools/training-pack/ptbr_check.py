"""pt-BR checks for training-pack texts: neutral Academy voice, basic spelling and the tutor tone guide.

Stdlib only, no dictionary: it flags what is certainly wrong (the same rules as `TrainingPackCheck`, `PackVoice`
and `TutorLinesTest`, plus basic spelling and the tone rules of `docs/coach/*-guia-de-tom.md`). A false positive is
fixed by rewording the text, never by turning the rule off.
"""
from __future__ import annotations

import re

LETTER = r"[^\W\d_]"
NOT_LETTER_BEFORE, NOT_LETTER_AFTER = f"(?<!{LETTER})", f"(?!{LETTER})"


def _words(alternatives: str, flags: int = re.IGNORECASE) -> re.Pattern:
    return re.compile(f"{NOT_LETTER_BEFORE}({alternatives}){NOT_LETTER_AFTER}", flags)


# Voice: the Academy has no character and no first person (PackVoice); the app voice is formal enough for kids
# and adults (TutorLinesTest.APP_VOICE and the tutor guides: no "pra", "pro", "cê", "né", "tá", "vamo").
FIRST_PERSON = _words("sarah|eu|me|comigo|meus?|minhas?|nós|nossos?|nossas?|vou|vamos")
APP_VOICE = _words("pra|pro|cê|né|tá|vamo")
# English piece letter glued to a square ("Nf3", "Qxd5", "Kg1") in prose: the user reads Portuguese letters.
ENGLISH_NOTATION = re.compile(r"\b[NQK]x?[a-h][1-8]")
PLACEHOLDER = re.compile(r"\bTODO\b|\blorem\b|\bxxx\b", re.IGNORECASE)
# Tone: never humiliates (guide, principle 3).
HUMILIATION = _words("idiotas?|burr[oa]s?|estúpid[oa]s?|imbecis?|imbecil|ridícul[oa]s?|palhaçada|lixo|incompetentes?")
# Basic spelling: unaccented spellings that are not words in Portuguese.
UNACCENTED = _words("voce|voces|nao|tambem|entao|alem|apos|tres|ultimo|ultima|unico|unica|proximo|proxima|peao|peoes|"
                    "tatica|posicao|ameaca|estrategia|rapido|facil|util|porem|ja|ate|seguranca|inicio|atencao|opcao|variacao")
UNACCENTED_ENDING = re.compile(f"{NOT_LETTER_BEFORE}{LETTER}{{2,}}(cao|coes|soes|sao){NOT_LETTER_AFTER}", re.IGNORECASE)
SPACE_BEFORE_PUNCT = re.compile(r" [,;:!?]| \.(?!\.)")  # " ...d5" (a black move) is not a stray full stop
NO_SPACE_AFTER_PUNCT = re.compile(rf"{LETTER}[,;:]{LETTER}|[a-zà-ú][.!?]{LETTER}")
REPEATED_WORD = re.compile(rf"{NOT_LETTER_BEFORE}({LETTER}{{2,}}) \1{NOT_LETTER_AFTER}", re.IGNORECASE)
LOWER_AFTER_STOP = re.compile(r"[.!?] [a-zà-ú]")


def text_problems(text: str, sentence: bool = True) -> list[str]:
    """Problems of one text; [sentence] also demands a capital letter at the start and after each full stop."""
    found: list[str] = []

    def add(label: str, match: "re.Match | None") -> None:
        if match:
            found.append(f"{label}: '{match.group(0).strip()}'")

    add("first person or character (neutral voice)", FIRST_PERSON.search(text))
    add("app voice (use the standard register)", APP_VOICE.search(text))
    add("English notation in text (use Portuguese piece letters)", ENGLISH_NOTATION.search(text))
    add("placeholder", PLACEHOLDER.search(text))
    if "  " in text:
        found.append("double space")
    add("tone (never humiliates)", HUMILIATION.search(text))
    add("spelling (missing accent)", UNACCENTED.search(text) or UNACCENTED_ENDING.search(text))
    add("spacing before punctuation", SPACE_BEFORE_PUNCT.search(text))
    add("missing space after punctuation", NO_SPACE_AFTER_PUNCT.search(text))
    add("repeated word", REPEATED_WORD.search(text))
    if sentence:
        if text[:1].islower():
            found.append("sentence starts with a lowercase letter")
        add("lowercase after a full stop", LOWER_AFTER_STOP.search(text))
    return found
