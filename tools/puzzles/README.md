# tools/puzzles

Generates `composeApp/src/commonMain/composeResources/files/puzzles/puzzles.tsv` from the Lichess puzzle
database (CC0, https://database.lichess.org/#puzzles).

```
STOCKFISH_PATH=/path/to/stockfish python3 tools/puzzles/build_bank.py /work/tmp/puzzles-dump composeApp/src/commonMain/composeResources/files/puzzles/puzzles.tsv
```

- Download and extraction happen in the given scratch dir (outside the repo); the dump is never committed.
- Pin: `lichess_db_puzzle.csv.zst`, 309751173 bytes, SHA-256 `7b0d235f…f94253` (file dated 2026-11-01). Checksum mismatch aborts.
- Filter: rating 600–2200, Popularity ≥ 80, NbPlays ≥ 500, RatingDeviation ≤ 100, at least one theme mapped to a `Concept`.
- Balance: up to 700 puzzles per concept × 3 bands (600–1199, 1200–1699, 1700–2200); a puzzle can serve several concepts. Deterministic (hash of the id).
- Needs `zstd` or the python `zstandard` module. Rows keep the Lichess layout (`moves[0]` is the opponent's).
- Pinned engine: Stockfish 19, `stockfish-linux-x86-64-universal.tar.gz` (81388977 bytes) from
  https://github.com/official-stockfish/Stockfish/releases/download/sf_19/stockfish-linux-x86-64-universal.tar.gz,
  archive SHA-256 `9defc0d4e55d49c65a6d042f3e571a39fcea499ade6dbe741b53b8c65e03611f`; extracted binary
  `stockfish/stockfish-linux-x86-64-universal` SHA-256 `0f83d24cc46d2c66c60f16001af5444873bc112b7d028594513426894c12da19`.
  The script checks the binary hash and aborts if it differs. The binary is never committed (keep it in /work/tmp).
- Engine check (`engine_check.py`): depth 12, Threads=1, Hash=16, `ucinewgame` + `isready` before every position, so each score
  depends only on that puzzle. After the whole solution the solver must be mating or at least +3.00; the rest are dropped and the
  next in the cell (hash order) fill in. Pinned dump: 13 820 verified, 901 dropped. ~4 min on 32 workers (`PUZZLE_WORKERS`, default 8).
- Reproducibility: same dump + same binary (+ same depth/hash/threads) = byte-identical asset, independent of row order and of
  `PUZZLE_WORKERS` (generated twice with 32 and 16 workers, same SHA-256). Another binary or version may change scores near +3.00.
- Tests: `cd tools/puzzles && STOCKFISH_PATH=... python3 -m unittest test_engine_check` (engine tests skip without it; not in PR CI).
- Result for the pinned dump: 11 932 puzzles, ~1.2 MB. `PuzzleBankAssetTest` guards size, validity and coverage. The app reads the asset without replaying moves (`PuzzleBank.parse` is trusted, AC-TRE-35): that test replays every row, so a bad row fails CI, not the app.
- Themes without a `Concept` (deflection, attraction…) are dropped; new concepts are the owner's decision (issue #59).

## Lesson floor packs (`build_floors.py`, issue #289)

`python3 tools/puzzles/build_floors.py DUMP.csv.zst composeApp/src/commonMain/composeResources/files/lessons`
(uses the same pinned dump as above; `.zst` needs `zstd` or python `zstandard`). Floors, themes and bands: `FLOORS` in the
script, from `curriculo-12-tutores.md` §3.3; quality filter §3.2. Per (floor, theme) ≤ 200 puzzles, deterministic.
Built positions: `constructed.tsv`. Tests: `cd tools/puzzles && python3 -m unittest test_build_floors`.

**Tactics index (#610)**: after any change to a floor pack run `python3 -I tools/puzzles/build_tactics_index.py`. It writes `lessons/tactics-index.tsv` (id, pack, byte offset, rating), which the daily puzzle and the Woodpecker cycle use to read 1 to 12 rows instead of the whole pool. `TacticsPoolTest.everyIndexRowPointsAtItsOwnRow` (per PR) and `TacticsPoolHeavyTest` (regression) fail when it is stale.
Packs are read by `LessonPack.parse` (shared) / `readLessonPack` (composeApp); asset check: `LessonPackAssetTest`.
All 12 floors are generated (default; pass floor numbers to regenerate some): 2.0 MB total (budget ≤ 25 MB), so PER_THEME stays 200.
Built positions (`constructed.tsv`, hand-built, legality checked by `LessonPackAssetTest`): Lucena and Philidor (floor 6), bishop+knight mate and queen vs rook (floor 9). Pinned dump hash checked: `7b0d235f…`. ~3.5 min to generate.

### Theme coherence (#289)
Every puzzle stop draws the Lichess theme of its title (`LessonThemeCoverageTest` checks stop themes and rows per theme in the pack).
`OVERRIDES` in `build_floors.py` widens the rating band (or length tags) of one theme when the floor band lacks it; the pack header
band is the union. Widened: floor 2 enPassant 600–1400; floor 3 exposedKing 800–1400; floor 6 mateIn4 (veryLong); floor 11 superGM/defensiveMove 2200–3100;
floor 12 mateIn5/underPromotion/superGM 2500–3500. Lichess has no `desperado`, rook-vs-minor, triangulation or stalemate-refuge theme:
`sacrifice`, `rookEndgame`, `pawnEndgame` and `defensiveMove` stand in. Built ladder mates (6, floor 2) are in `constructed.tsv`.

### Curadoria por regra de xadrez (AC-AUL-37)
Depois de `build_floors.py`, rode o curador: `CURATE_PACKS=write ./gradlew :shared:jvmTest --tests '*PackCuratorTool'` (`audit` só relata em `$CURATE_OUT`).
Ele aplica `ThemeRules` (jvmTest) a cada posição e a cada tema de parada que a etiqueta atende: etiqueta que a regra não confirma sai da linha; linha que não serve a nenhuma parada do andar sai do pacote. Também deriva as etiquetas `overloadedPiece`, `desperado`, `answerCheck` e `rookPawnSeventh`.
`CURATE_PACKS=kpk` gera `floor-04-built.tsv` (`opposition`, `keySquares`) e `floor-05-built.tsv` (`distantOpposition`) com o solver exato `KpkSolver` (rei e peão contra rei). Depois rode `build_tactics_index.py`. `LessonPacksFollowThemeTest` reprova pacote fora da regra.
