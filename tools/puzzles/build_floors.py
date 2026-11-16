#!/usr/bin/env python3
"""Builds per-floor lesson packs (composeResources/files/lessons/floor-NN.tsv) from the Lichess puzzle dump (CC0).

Usage: build_floors.py DUMP.csv.zst OUT_DIR [FLOOR ...]     (default floors: all of FLOORS, 1-12)
Floors, themes and rating bands follow curriculo-12-tutores.md section 3.3; quality filter section 3.2
(Popularity >= 80, NbPlays >= 500, RatingDeviation <= 90). Themes match the `Themes` column or `OpeningTags`.
Built positions come from constructed.tsv (same directory). Deterministic: per (floor, theme) the PER_THEME
puzzles with the smallest sha1(id) are kept; rows are written sorted by rating then id.
Size: PER_THEME bounds the total (meta <= 25 MB over all floors; see README for the measured size).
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
    3: (800, 1200, ["discoveredAttack", "doubleCheck", "capturingDefender", "trappedPiece", "smotheredMate", "anastasiaMate",
                    "arabianMate", "exposedKing", "opening", "mateIn3", "crushing", "Scotch_Game", "Scandinavian_Defense",
                    "Philidor_Defense"], {"short"}),
    4: (1000, 1400, ["deflection", "attraction", "hookMate", "bodenMate", "zugzwang", "pawnEndgame", "kingsideAttack",
                     "mateIn3", "rookEndgame", "queenEndgame", "French_Defense", "Caro-Kann_Defense"], {"short", "long"}),
    5: (1200, 1600, ["intermezzo", "xRayAttack", "clearance", "interference", "advancedPawn", "morphysMate", "operaMate",
                     "doubleBishopMate", "bishopEndgame", "knightEndgame", "Queens_Gambit_Declined", "Ruy_Lopez"],
        {"short", "long"}),
    6: (1400, 1800, ["sacrifice", "kingsideAttack", "queensideAttack", "exposedKing", "capturingDefender", "rookEndgame",
                     "defensiveMove", "pillsburysMate", "cornerMate", "mateIn4", "Sicilian_Defense", "English_Opening"],
        {"long"}),
    7: (1600, 2000, ["quietMove", "zugzwang", "defensiveMove", "equality", "vukovicMate", "swallowstailMate",
                     "bishopEndgame", "rookEndgame", "Indian_Defense", "sacrifice", "pawnEndgame", "long"], {"long"}),
    8: (1800, 2200, ["underPromotion", "discoveredCheck", "veryLong", "intermezzo", "queenEndgame", "rookEndgame",
                     "advancedPawn", "trappedPiece"], {"long", "veryLong"}),
    9: (2000, 2400, ["mateIn5", "mateIn4", "crushing", "quietMove", "queenRookEndgame", "master", "sacrifice", "rookEndgame"], {"veryLong"}),
    10: (2200, 2600, ["equality", "defensiveMove", "masterVsMaster", "xRayAttack", "interference", "collinearMove",
                      "zugzwang", "bishopEndgame", "pawnEndgame"], {"veryLong"}),
    11: (2400, 2900, ["superGM", "zugzwang", "pawnEndgame", "knightEndgame", "bishopEndgame", "queenEndgame", "equality",
                      "defensiveMove"], {"veryLong"}),
    12: (2700, 3500, ["superGM", "mateIn5", "zugzwang", "quietMove", "underPromotion", "interference", "deflection",
                      "rookEndgame", "defensiveMove"], {"veryLong"}),
}

# Per (floor, theme) overrides, issue #289 (theme coherence): the lesson title names the theme, so the pack must hold it.
# "band": (min, max) widened because the floor band has too few rows of the theme; "lengths": allowed length tags.
# The pack header band (LessonPack.ratingBand) is the union of the floor band and these bands; each widening is declared here.
OVERRIDES = {
    2: {"enPassant": {"band": (600, 1400)}},  # 1 en passant row in 600-1000
    3: {"exposedKing": {"band": (800, 1400), "lengths": {"short", "long"}}},  # 2 rows in 800-1200 (+8 built, all alike)
    6: {"mateIn4": {"lengths": {"long", "veryLong"}}},  # mateIn4 puzzles are tagged veryLong; none is `long`
    11: {"superGM": {"band": (2200, 3100)}, "defensiveMove": {"band": (2200, 3100)}},  # 13 superGM in 2400-2900
    12: {"mateIn5": {"band": (2500, 3500)}, "underPromotion": {"band": (2500, 3500)},  # 12 and 3 rows in 2700-3500
         "superGM": {"band": (2500, 3500)}},
}
# Every theme a lesson draws on must have at least this many rows in the pack (more than any stop asks for).
MIN_ROWS_PER_THEME = 12


def rule(floor, theme):
    lo, hi, _, lengths = FLOORS[floor]
    o = OVERRIDES.get(floor, {}).get(theme, {})
    return (*o.get("band", (lo, hi)), o.get("lengths", lengths))


def pack_band(floor):
    lo, hi, themes, _ = FLOORS[floor]
    bands = [rule(floor, t)[:2] for t in themes]
    return min(lo, *(b[0] for b in bands)), max(hi, *(b[1] for b in bands))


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
    themes = FLOORS[floor][2]
    per_theme = {t: [] for t in themes}
    for r in rows:
        rating = int(r["Rating"])
        tags = set(r["Themes"].split()) | set(r["OpeningTags"].split())
        if not passes_quality(r):
            continue
        for t in themes:
            lo, hi, lengths = rule(floor, t)
            if t in tags and lo <= rating <= hi and (tags & lengths):
                per_theme[t].append((hashlib.sha1(r["PuzzleId"].encode()).hexdigest(), r, tags))
    chosen = {}
    for t in themes:
        for _, r, tags in sorted(per_theme[t], key=lambda x: x[0])[:PER_THEME]:
            chosen[r["PuzzleId"]] = (r["PuzzleId"], r["FEN"], r["Moves"], int(r["Rating"]),
                                     [x for x in themes if x in tags])
    return list(chosen.values())


def theme_counts(floor, rows):
    """rows: tuples as returned by select/constructed. Rows per theme of the floor."""
    return {t: sum(1 for r in rows if t in r[4]) for t in FLOORS[floor][2]}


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
    lo, hi = pack_band(floor)
    rows = [r + (1,) for r in lichess_rows] + constructed(floor)
    rows.sort(key=lambda r: (r[3], r[0]))
    lines = [f"#floor\t{floor}\t{lo}\t{hi}"]
    lines += [f"{pid}\t{fen}\t{moves}\t{rating}\t{' '.join(themes)}\t{setup}" for pid, fen, moves, rating, themes, setup in rows]
    return "\n".join(lines) + "\n"


def main():
    if len(sys.argv) < 3:
        sys.exit(__doc__)
    dump, out = sys.argv[1], sys.argv[2]
    floors = [int(a) for a in sys.argv[3:]] or sorted(FLOORS)
    with open_csv(dump) as f:
        rows = [r for r in csv.DictReader(f) if any(pack_band(fl)[0] <= int(r["Rating"]) <= pack_band(fl)[1] for fl in floors)]
    os.makedirs(out, exist_ok=True)
    for fl in floors:
        path = os.path.join(out, f"floor-{fl:02d}.tsv")
        chosen = select(rows, fl)
        with open(path, "w", encoding="utf-8", newline="\n") as f:
            f.write(render(fl, chosen))
        short = {t: n for t, n in theme_counts(fl, chosen + constructed(fl)).items() if n < MIN_ROWS_PER_THEME}
        if short:
            print(f"floor {fl}: WARNING themes under {MIN_ROWS_PER_THEME} rows: {short}")
        print(f"floor {fl}: {os.path.getsize(path)} bytes -> {path}")


if __name__ == "__main__":
    main()
