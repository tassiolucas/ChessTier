#!/usr/bin/env python3
"""Builds the tactics index (#610): one light row per position of the floor packs, so the daily puzzle and the
Woodpecker cycle pick 1 to 12 positions without reading and replaying the ~19.6k rows.

Usage: build_tactics_index.py [lessons_dir]   (default: composeApp/src/commonMain/composeResources/files/lessons)
Writes <lessons_dir>/tactics-index.tsv, rows `id<TAB>file<TAB>offset<TAB>rating`, where `file` is the pack
name without `floor-` and `.tsv` (`03`, `03-built`) and `offset` the byte where the row starts in that file.
Order of precedence is the one of the pool: floors 1..12, main pack before built, first id wins.
Run it again whenever a pack changes; TacticsIndexTest fails when the index drifts from the packs.
"""
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
DEFAULT_DIR = os.path.join(HERE, "..", "..", "composeApp", "src", "commonMain", "composeResources", "files", "lessons")
FLOORS = range(1, 13)
# Rows the pool already drops as illegal (the queen crosses her own king), kept out so the daily pick and the cycle
# set stay what they were. Data issue of the built endgames; remove from here when the rows are fixed in the pack.
ILLEGAL_IN_PACKS = {"b-exp-9", "b-exp-10"}
HEADER = "#tactics-index\t1"


def pack_rows(path):
    """(id, rating, offset) of each well-formed row; the validity of the moves is checked by the Kotlin tests."""
    out = []
    with open(path, "rb") as f:
        data = f.read()
    offset = 0
    for i, line in enumerate(data.split(b"\n")):
        start, offset = offset, offset + len(line) + 1
        if i == 0 or not line.strip():
            continue
        cols = line.decode("utf-8").split("\t")
        if len(cols) == 6 and cols[0] and cols[3].lstrip("-").isdigit():
            out.append((cols[0], int(cols[3]), start))
    return out


def build(lessons_dir):
    seen, lines = set(), [HEADER]
    for floor in FLOORS:
        for suffix in ("", "-built"):
            name = f"{floor:02d}{suffix}"
            path = os.path.join(lessons_dir, f"floor-{name}.tsv")
            if not os.path.exists(path):
                continue
            for pid, rating, offset in pack_rows(path):
                if pid not in seen and pid not in ILLEGAL_IN_PACKS:
                    seen.add(pid)
                    lines.append(f"{pid}\t{name}\t{offset}\t{rating}")
    return "\n".join(lines) + "\n"


if __name__ == "__main__":
    target = sys.argv[1] if len(sys.argv) > 1 else DEFAULT_DIR
    text = build(target)
    out = os.path.join(target, "tactics-index.tsv")
    with open(out, "w", encoding="utf-8", newline="\n") as f:
        f.write(text)
    print(f"{text.count(chr(10)) - 1} positions, {len(text)} bytes -> {out}")
