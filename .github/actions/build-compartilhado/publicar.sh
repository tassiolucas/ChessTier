#!/usr/bin/env bash
# Empacota a pasta de cache local do Gradle do job `build` num único arquivo (muito mais rápido de subir que milhares de entradas).
set -euo pipefail
dir="${GRADLE_LOCAL_CACHE_DIR:?sem GRADLE_LOCAL_CACHE_DIR}"
out="${1:?uso: publicar.sh <pasta-de-saida>}"
mkdir -p "$out"
# zstd (multi-thread) quando o runner tem; senão gzip. A action restaura os dois formatos.
if command -v zstd >/dev/null 2>&1; then
  pacote="$out/cache.tar.zst"
  tar -C "$dir" -c . | zstd -T0 -3 -q -o "$pacote"
else
  pacote="$out/cache.tgz"
  tar -C "$dir" -c . | gzip -1 > "$pacote"
fi
echo "Pacote: $(ls "$dir" | wc -l) entradas, $(du -sh "$pacote" | cut -f1) ($(basename "$pacote"))"
