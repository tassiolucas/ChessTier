#!/usr/bin/env python3
"""Builds per-floor lesson packs (composeResources/files/lessons/floor-NN.tsv) from the Lichess puzzle dump (CC0).

Usage: build_floors.py DUMP.csv.zst OUT_DIR [FLOOR ...]     (default floors: 1 2)
Floors, themes and rating bands follow curriculo-12-tutores.md section 3.3; quality filter section 3.2
(Popularity >= 80, NbPlays >= 500, RatingDeviation <= 90). Themes match the `Themes` column or `OpeningTags`.
Built positions come from constructed.tsv (same directory). Deterministic: per (floor, theme) the PER_THEME
puzzles with the smallest sha1(id) are kept; rows are written sorted by rating then id.
Pack format: see LessonPack.parse (header `#floor n min max`, rows `id fen moves rating themes setup`).
"""
import csv, hashlib, io, os, shutil, subprocess, sys

HERE = os.path.dirname(os.path.abspath(__file__))
MIN_POPULARITY, MIN_PLAYS, MAX_DEVIATION = 80, 500, 90
PER_THEME = 200

# floor -> (min rating, max rating, themes, allowed length tags)
FLOORS = {
    1: (400, 800, ["hangingPiece", "mateIn1", "backRankMate", "promotion", "castling", "advantage"], {"oneMove"}),
    2: (600, 1000, ["fork", "pin", "skewer", "attackingF2F7", "mateIn2", "backRankMate", "enPassant", "pawnEndgame",
                    "Italian_Game", "Queens_Pawn_Game"], {"oneMove", "short"}),
}


def open_csv(path):
    if path.endswith(".zst"):
        if shutil.which("zstd"):
            proc = subprocess.Popen(["zstd", "-dc", path], stdout=subprocess.PIPE)
            return io.TextIOWrapper(proc.stdout, encoding="utf-8", newline="")
        import zstandard
        return io.TextIOWrapper(zstandard.ZstdDecompressor().stream_reader(open(path, "rb")), encoding="utf-8", newline="")
    return open(path, encoding="utf-8", newline="")


def passes_quality(r):
    return (int(r["Popularity"]) >= MIN_POPULARITY and int(r["NbPlays"]) >= MIN_PLAYS
            and int(r["RatingDeviation"]) <= MAX_DEVIATION and len(r["Moves"].split()) >= 2)


def select(rows, floor):
    """rows: csv dicts. Returns [(id, fen, moves, rating, themes)] for the floor."""
    lo, hi, themes, lengths = FLOORS[floor]
    per_theme = {t: [] for t in themes}
    for r in rows:
        rating = int(r["Rating"])
        tags = set(r["Themes"].split()) | set(r["OpeningTags"].split())
        if not (lo <= rating <= hi) or not (tags & lengths) or not passes_quality(r):
            continue
        for t in themes:
            if t in tags:
                per_theme[t].append((hashlib.sha1(r["PuzzleId"].encode()).hexdigest(), r, tags))
    chosen = {}
    for t in themes:
        for _, r, tags in sorted(per_theme[t], key=lambda x: x[0])[:PER_THEME]:
            chosen[r["PuzzleId"]] = (r["PuzzleId"], r["FEN"], r["Moves"], int(r["Rating"]),
                                     [x for x in themes if x in tags])
    return list(chosen.values())


def constructed(floor):
    out = []
    with open(os.path.join(HERE, "constructed.tsv"), encoding="utf-8") as f:
        for line in f:
            if line.startswith("#") or not line.strip():
                continue
            pid, fen, moves, rating, themes, fl = line.rstrip("\n").split("\t")
            if int(fl) == floor:
                out.append((pid, fen, moves, int(rating), themes.split(), 0))
    return out


def render(floor, lichess_rows):
    lo, hi, _, _ = FLOORS[floor]
    rows = [r + (1,) for r in lichess_rows] + constructed(floor)
    rows.sort(key=lambda r: (r[3], r[0]))
    lines = [f"#floor\t{floor}\t{lo}\t{hi}"]
    lines += [f"{pid}\t{fen}\t{moves}\t{rating}\t{' '.join(themes)}\t{setup}" for pid, fen, moves, rating, themes, setup in rows]
    return "\n".join(lines) + "\n"


def main():
    if len(sys.argv) < 3:
        sys.exit(__doc__)
    dump, out = sys.argv[1], sys.argv[2]
    floors = [int(a) for a in sys.argv[3:]] or [1, 2]
    with open_csv(dump) as f:
        rows = [r for r in csv.DictReader(f) if any(FLOORS[fl][0] <= int(r["Rating"]) <= FLOORS[fl][1] for fl in floors)]
    os.makedirs(out, exist_ok=True)
    for fl in floors:
        path = os.path.join(out, f"floor-{fl:02d}.tsv")
        with open(path, "w", encoding="utf-8", newline="\n") as f:
            f.write(render(fl, select(rows, fl)))
        print(f"floor {fl}: {os.path.getsize(path)} bytes -> {path}")


if __name__ == "__main__":
    main()
