# tools/puzzles

Generates `composeApp/src/commonMain/composeResources/files/puzzles/puzzles.tsv` from the Lichess puzzle
database (CC0, https://database.lichess.org/#puzzles).

```
python3 tools/puzzles/build_bank.py /work/tmp/puzzles-dump composeApp/src/commonMain/composeResources/files/puzzles/puzzles.tsv
```

- Download and extraction happen in the given scratch dir (outside the repo); the dump is never committed.
- Pin: `lichess_db_puzzle.csv.zst`, 309751173 bytes, SHA-256 `7b0d235f…f94253` (file dated 2026-11-01). Checksum mismatch aborts.
- Filter: rating 600–2200, Popularity ≥ 80, NbPlays ≥ 500, RatingDeviation ≤ 100, at least one theme mapped to a `Concept`.
- Balance: up to 700 puzzles per concept × 3 bands (600–1199, 1200–1699, 1700–2200); a puzzle can serve several concepts. Deterministic (hash of the id).
- Needs `zstd` or the python `zstandard` module. Rows keep the Lichess layout (`moves[0]` is the opponent's).
- Result for the pinned dump: 11 933 puzzles, ~1.2 MB. `PuzzleBankAssetTest` guards size, validity and coverage.
- Themes without a `Concept` (deflection, attraction…) are dropped; new concepts are the owner's decision (issue #59).
