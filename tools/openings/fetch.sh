#!/usr/bin/env bash
# Rebuilds composeResources/files/openings/openings.tsv from lichess-org/chess-openings (CC0).
# Depois de regerar o .tsv, regere o índice que o app lê: UPDATE_OPENING_IDX=1 ./gradlew :shared:jvmTest --tests app.chesstier.OpeningIdxFileTest (#789).
# Usage: tools/openings/fetch.sh   (version pinned below; bump COMMIT to update)
set -euo pipefail
COMMIT=3ba6b20d31b2e6125cb0e6a2e792f400717d9d39
OUT="$(cd "$(dirname "$0")/../.." && pwd)/composeApp/src/commonMain/composeResources/files/openings/openings.tsv"
{
  echo "# source: https://github.com/lichess-org/chess-openings @ $COMMIT (CC0). columns: eco, name, pgn"
  for f in a b c d e; do
    curl -fsS "https://raw.githubusercontent.com/lichess-org/chess-openings/$COMMIT/$f.tsv" | tail -n +2
  done
} > "$OUT"
wc -lc "$OUT"
