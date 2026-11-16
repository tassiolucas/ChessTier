#!/usr/bin/env bash
# Runs the Elo calibration tool (see docs/ELO_CALIBRATION.md). Needs STOCKFISH_PATH.
# Usage: ELO_FLOORS=1,2 ELO_GAMES=40 tools/elo/measure.sh
set -euo pipefail
cd "$(dirname "$0")/../.."
: "${STOCKFISH_PATH:?set STOCKFISH_PATH to a Stockfish 16+ binary}"
ELO_CALIBRATION=1 ./gradlew :shared:jvmTest --tests 'app.chesstier.engine.EloCalibrationTool' \
  --rerun --console=plain -i 2>&1 | grep -E "ELO_ROW|FAILED|^e: " || true
