#!/usr/bin/env bash
# Laboratório do comentarista (#585). Uso e variáveis: docs/coach/commentary-lab.md
#   tools/commentary-lab/run.sh <id-da-partida-de-ouro | arquivo.pgn> [white|black]
set -euo pipefail
cd "$(dirname "$0")/../.."
[ $# -ge 1 ] || { sed -n '2,3p' "$0"; exit 2; }
if [ -f "$1" ]; then
  export LAB_PGN="$(realpath "$1")" LAB_PLAYER="${2:-${LAB_PLAYER:-white}}"
else
  export LAB_GAME="$1"
fi
export LAB_OUT="${LAB_OUT:-$PWD/shared/build/commentary-lab/$(basename "${1%.pgn}").txt}"
rm -f "$LAB_OUT"
# --rerun: as variáveis LAB_* não são entrada do Gradle; sem isso ele reaproveita o resultado anterior.
./gradlew :shared:jvmTest --tests 'app.chesstier.lab.CommentaryLabRun' --rerun -q >&2
cat "$LAB_OUT"
echo "relatório: $LAB_OUT" >&2
