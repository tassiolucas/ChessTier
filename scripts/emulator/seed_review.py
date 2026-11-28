"""Seeds Treino livre (#568, #569): writes the app's `chesstier` SharedPreferences with the mistake log of
mistake_log.json (five white-to-move positions with one legal best move each, all due), and prints one
`<from> <to>` line per position. The second hint names the piece's square, which tells the scenario which
position is on screen.

Usage: seed_review.py <mistake_log.json> <prefs-xml-out>
"""
import json
import sys
from xml.sax.saxutils import escape


def main(path, out):
    with open(path, encoding="utf-8") as f:
        log = json.load(f)
    moves = [(e["bestUci"][:2], e["bestUci"][2:4]) for e in log["entries"]]
    if len({a for a, _ in moves}) != len(moves):
        raise SystemExit("every position needs its own from-square")
    text = json.dumps(log, separators=(",", ":"))
    with open(out, "w", encoding="utf-8") as f:
        f.write("<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map>\n")
        f.write('    <string name="mistake_log">%s</string>\n</map>\n' % escape(text, {'"': "&quot;"}))
    for a, b in moves:
        print(a, b)


if __name__ == "__main__":
    main(*sys.argv[1:3])
