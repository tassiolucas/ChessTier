#!/bin/bash
# Prints the Syzygy category (win/draw/loss for the side to move) of each FEN given as an argument,
# from the public Lichess tablebase. Used to (re)capture EndgameVerdictFixture.
for fen in "$@"; do
  q=$(echo "$fen" | tr ' ' '_')
  echo "$fen => $(curl -s -m 8 "https://tablebase.lichess.ovh/standard?fen=$q" | grep -o -m1 '"category":"[a-z-]*"' | head -1)"
  sleep 0.3
done
