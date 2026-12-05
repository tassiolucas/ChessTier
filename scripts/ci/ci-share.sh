#!/usr/bin/env bash
# Compartilha o build entre os jobs de um run pela pasta /ci-share do host (montada em todos os runners), sem usar a cota de
# artefatos do GitHub. Subcomandos:
#   publicar <pasta-do-pacote>  copia o pacote para $CI_SHARE/<run_id>-<run_attempt>/ e grava DONE por último.
#                               Imprime `local=true|false` (false: sem /ci-share, quem chama sobe o artefato do GitHub).
#   localizar                   imprime `dir=<pasta>` do build mais recente (tentativa <= a atual) que tem DONE, ou `dir=`
#                               se não há /ci-share (cair no artefato). Com /ci-share mas sem DONE: erro (não há fallback possível).
#   apagar                      remove as pastas deste run (run verde: libera disco).
#   podar                       remove pastas com mais de 2 dias (runs abandonados). Best effort.
# CI_SHARE (padrão /ci-share) só muda nos testes.
set -euo pipefail
raiz="${CI_SHARE:-/ci-share}"
run="${GITHUB_RUN_ID:?sem GITHUB_RUN_ID}"
tentativa="${GITHUB_RUN_ATTEMPT:-1}"

disponivel() { [ -d "$raiz" ] && [ -w "$raiz" ]; }

case "${1:-}" in
  publicar)
    pacote="${2:?uso: ci-share.sh publicar <pasta-do-pacote>}"
    if ! disponivel; then echo "local=false"; exit 0; fi
    destino="$raiz/$run-$tentativa"
    rm -rf "$destino"; mkdir -p "$destino"
    cp -R "$pacote/." "$destino/"
    : > "$destino/DONE"   # por último: quem lê só confia em pasta com DONE
    echo "Build publicado em $destino ($(du -sh "$destino" | cut -f1))" >&2
    echo "local=true"
    ;;
  localizar)
    if [ ! -d "$raiz" ]; then echo "dir="; exit 0; fi
    for ((t = tentativa; t >= 1; t--)); do   # re-run de jobs que falharam: o build é da tentativa anterior
      if [ -f "$raiz/$run-$t/DONE" ]; then echo "dir=$raiz/$run-$t"; exit 0; fi
    done
    echo "FALHOU: $raiz existe, mas não há $run-<tentativa>/DONE (o job build não publicou?)" >&2
    exit 1
    ;;
  apagar)
    disponivel || exit 0
    rm -rf "$raiz/$run"-*
    ;;
  podar)
    disponivel || exit 0
    find "$raiz" -mindepth 1 -maxdepth 1 -mtime +2 -exec rm -rf {} + 2>/dev/null || true
    ;;
  *) echo "uso: ci-share.sh publicar|localizar|apagar|podar" >&2; exit 2 ;;
esac
