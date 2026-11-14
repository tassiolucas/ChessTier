#!/usr/bin/env python3
"""Builds composeResources/files/puzzles/puzzles.tsv from the Lichess puzzle dump (CC0).

Usage: STOCKFISH_PATH=/path/to/stockfish build_bank.py WORKDIR OUT_TSV
  WORKDIR  empty/scratch directory OUTSIDE the repo; the ~300 MB dump is downloaded and checked here.
  OUT_TSV  asset to write (rows: id<TAB>fen<TAB>moves<TAB>rating<TAB>themes).
Every kept puzzle is checked with the pinned Stockfish 19 binary (STOCKFISH_PATH, SHA-256 checked, see engine_check.py):
Threads=1, Hash=16, depth 12, `ucinewgame` + `isready` before each position. After the full solution the solver must
be mating or at least +3.00; puzzles that are not are dropped and the next ones in the cell fill in.
Needs the `zstd` CLI or the python `zstandard` module to read the dump.

The dump is pinned by URL + size + SHA-256: if Lichess republishes the file the checksum fails and the
pin must be updated on purpose (re-run, re-check the asset test, update README.md).
Guarantee: with the same dump and the same Stockfish binary the asset is byte-identical, whatever the order of the
  rows or PUZZLE_WORKERS (each score depends only on that puzzle). Not guaranteed with another binary or depth.
"""
import csv, hashlib, io, multiprocessing, os, shutil, subprocess, sys, urllib.request

import engine_check

DUMP_URL = "https://database.lichess.org/lichess_db_puzzle.csv.zst"
DUMP_SHA256 = "7b0d235fa40cfd7fdb7df1fec56a96b3b6ee1496b32ed2eb05be90d0ebf94253"
DUMP_BYTES = 309751173

# Must mirror LichessThemes (shared/.../puzzle/PuzzleBank.kt); PuzzleBankAssetTest fails if a theme is unmapped.
THEMES = {
    "fork": "FORK", "pin": "PIN", "skewer": "SKEWER", "hangingPiece": "CAPTURES_HANGING",
    "discoveredAttack": "DISCOVERED_ATTACK", "mate": "CHECKMATE", "mateIn1": "CHECKMATE", "mateIn2": "CHECKMATE",
    "mateIn3": "CHECKMATE", "mateIn4": "CHECKMATE", "mateIn5": "CHECKMATE", "backRankMate": "CHECKMATE",
    "smotheredMate": "CHECKMATE",
}
BANDS = [(600, 1199), (1200, 1699), (1700, 2200)]
PER_CELL = 700  # puzzles kept per concept x band
MIN_POPULARITY, MIN_PLAYS, MAX_DEVIATION = 80, 500, 100


def sha256(path):
    h = hashlib.sha256()
    with open(path, "rb") as f:
        for chunk in iter(lambda: f.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()


def download(workdir):
    path = os.path.join(workdir, "lichess_db_puzzle.csv.zst")
    if not (os.path.exists(path) and sha256(path) == DUMP_SHA256):
        urllib.request.urlretrieve(DUMP_URL, path)
    if os.path.getsize(path) != DUMP_BYTES or sha256(path) != DUMP_SHA256:
        sys.exit(f"checksum mismatch for {path}: the dump changed, update the pin on purpose")
    return path


def open_csv(path):
    if shutil.which("zstd"):
        proc = subprocess.Popen(["zstd", "-dc", path], stdout=subprocess.PIPE)
        return io.TextIOWrapper(proc.stdout, encoding="utf-8", newline="")
    import zstandard
    return io.TextIOWrapper(zstandard.ZstdDecompressor().stream_reader(open(path, "rb")), encoding="utf-8", newline="")


def candidates(path):
    with open_csv(path) as f:
        for r in csv.DictReader(f):
            rating = int(r["Rating"])
            if not (BANDS[0][0] <= rating <= BANDS[-1][1]):
                continue
            if int(r["Popularity"]) < MIN_POPULARITY or int(r["NbPlays"]) < MIN_PLAYS:
                continue
            if int(r["RatingDeviation"]) > MAX_DEVIATION:
                continue
            themes = [t for t in r["Themes"].split() if t in THEMES]
            if themes and len(r["Moves"].split()) >= 2:
                yield r["PuzzleId"], r["FEN"], r["Moves"], rating, themes


_engine = None


def _init_worker(path):
    global _engine
    _engine = engine_check.Engine(path)


def _verify(row):
    return engine_check.solution_is_decisive(_engine, row[1], row[2])


def select(rows, stockfish, workers=None):
    """Per cell, walks the rows in hash order and keeps the first PER_CELL the engine confirms."""
    cells = {}
    for row in rows:
        rating = row[3]
        band = next(i for i, (lo, hi) in enumerate(BANDS) if lo <= rating <= hi)
        for concept in {THEMES[t] for t in row[4]}:
            cells.setdefault((concept, band), []).append(row)
    chosen, verdicts, dropped = {}, {}, 0
    with multiprocessing.Pool(workers or int(os.environ.get("PUZZLE_WORKERS", "8")), _init_worker, (stockfish,)) as pool:
        for cell in cells.values():
            cell.sort(key=lambda r: hashlib.sha1(r[0].encode()).hexdigest())
            kept = 0
            for start in range(0, len(cell), 256):
                if kept >= PER_CELL:
                    break
                batch = [r for r in cell[start:start + 256] if r[0] not in verdicts]
                verdicts.update(zip((r[0] for r in batch), pool.map(_verify, batch)))
                for row in cell[start:start + 256]:
                    if kept < PER_CELL and verdicts[row[0]]:
                        chosen[row[0]] = row
                        kept += 1
    dropped = sum(1 for ok in verdicts.values() if not ok)
    print(f"engine verified {len(verdicts)} puzzles, dropped {dropped}")
    return sorted(chosen.values(), key=lambda r: r[0])


def main():
    if len(sys.argv) != 3:
        sys.exit(__doc__)
    workdir, out = sys.argv[1], sys.argv[2]
    os.makedirs(workdir, exist_ok=True)
    stockfish = os.environ.get("STOCKFISH_PATH") or sys.exit("set STOCKFISH_PATH to the pinned Stockfish binary")
    engine_check.require_pinned_binary(stockfish)
    rows = select(candidates(download(workdir)), stockfish)
    os.makedirs(os.path.dirname(out), exist_ok=True)
    with open(out, "w", encoding="utf-8", newline="\n") as f:
        for pid, fen, moves, rating, themes in rows:
            f.write(f"{pid}\t{fen}\t{moves}\t{rating}\t{' '.join(themes)}\n")
    print(f"{len(rows)} puzzles, {os.path.getsize(out)} bytes -> {out}")


if __name__ == "__main__":
    main()
