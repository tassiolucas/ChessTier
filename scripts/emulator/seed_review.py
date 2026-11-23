"""Seeds free training (#568): picks N solved lesson positions the scenario can play blind.

Usage: seed_review.py <floor-tsv> <n> <prefs-xml-out>
Picks positions whose solution is the opponent's opening move plus one player move (the Lichess layout: the
player moves second, so white to move in the FEN means the player has black), each with a different from-square
of the player's move (the app's hint names that square, so the scenario learns which position is on screen).
Writes the `chesstier` SharedPreferences file with those ids as solved; prints one `<from> <to>` line per position.
"""
import json
import sys
from xml.sax.saxutils import escape


def pick(rows, n):
    chosen, froms = [], set()
    for row in rows:
        if row.startswith("#") or not row.strip():
            continue
        cols = row.rstrip("\n").split("\t")
        if len(cols) < 3:
            continue
        pid, fen, moves = cols[0], cols[1], cols[2].split()
        if len(moves) != 2 or fen.split()[1] != "w" or moves[1][:2] in froms:
            continue
        froms.add(moves[1][:2])
        chosen.append((pid, moves[1][:2], moves[1][2:4]))
        if len(chosen) == n:
            return chosen
    raise SystemExit("not enough positions")


def main(path, n, out):
    with open(path, encoding="utf-8") as f:
        chosen = pick(f, int(n))
    training = json.dumps({"solved": [c[0] for c in chosen]}, separators=(",", ":"))
    with open(out, "w", encoding="utf-8") as f:
        f.write("<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map>\n")
        f.write('    <string name="puzzle-training.v1">%s</string>\n</map>\n' % escape(training, {'"': "&quot;"}))
    for _, a, b in chosen:
        print(a, b)


if __name__ == "__main__":
    main(*sys.argv[1:4])
