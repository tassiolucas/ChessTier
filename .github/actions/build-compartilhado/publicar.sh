#!/usr/bin/env bash
# Empacota a pasta de cache local do Gradle do job `build` num único arquivo (muito mais rápido de subir que milhares de entradas).
set -euo pipefail
dir="${GRADLE_LOCAL_CACHE_DIR:?sem GRADLE_LOCAL_CACHE_DIR}"
out="${1:?uso: publicar.sh <pasta-de-saida>}"
mkdir -p "$out"
tar -C "$dir" -c . | gzip -1 > "$out/cache.tgz"
echo "Pacote: $(ls "$dir" | wc -l) entradas, $(du -sh "$out/cache.tgz" | cut -f1)"
