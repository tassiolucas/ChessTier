#!/usr/bin/env bash
# Compartilha o build entre os jobs de um run pela pasta /ci-share do host (montada em todos os runners), sem usar a cota de
# artefatos do GitHub. Subcomandos:
#   publicar <pasta-do-pacote>  copia o pacote para $CI_SHARE/<run_id>-<run_attempt>/ e grava DONE por último.
#                               Imprime `local=true|false` (false: sem /ci-share, quem chama sobe o artefato do GitHub).
#   localizar                   imprime `dir=<pasta>` do build mais recente (tentativa <= a atual) que tem DONE, ou `dir=`
#                               se não há /ci-share (cair no artefato). Com /ci-share mas sem DONE: erro (não há fallback possível).
#   publicar-apk <pasta>        (#885) guarda o APK debug do SHA (pasta com *.apk e o arquivo SHA) em $CI_SHARE/apk/<sha>/, com DONE
#                               por último. Não é apagado com o run: `podar` o tira com 3 dias. Imprime `local=true|false`.
#   publicar-apk-release <pasta>  (#906) o mesmo para o APK release do smoke (R8): $CI_SHARE/apk-release/<sha>/, com DONE por último.
#   apagar                      remove as pastas deste run (run verde: libera disco).
#   podar                       remove pastas de run com mais de 2 dias (abandonados) e APKs de apk/ e apk-release/ com mais de 3 dias. Best effort.
# CI_SHARE (padrão /ci-share) só muda nos testes.
set -euo pipefail
raiz="${CI_SHARE:-/ci-share}"
run="${GITHUB_RUN_ID:-}"
tentativa="${GITHUB_RUN_ATTEMPT:-1}"

exige_run() { : "${GITHUB_RUN_ID:?sem GITHUB_RUN_ID}"; }
disponivel() { [ -d "$raiz" ] && [ -w "$raiz" ]; }

case "${1:-}" in
  publicar)
    exige_run; pacote="${2:?uso: ci-share.sh publicar <pasta-do-pacote>}"
    if ! disponivel; then echo "local=false"; exit 0; fi
    destino="$raiz/$run-$tentativa"
    rm -rf "$destino"; mkdir -p "$destino"
    cp -R "$pacote/." "$destino/"
    : > "$destino/DONE"   # por último: quem lê só confia em pasta com DONE
    echo "Build publicado em $destino ($(du -sh "$destino" | cut -f1))" >&2
    echo "local=true"
    ;;
  publicar-apk|publicar-apk-release)
    sub=apk; [ "$1" = publicar-apk-release ] && sub=apk-release
    pasta="${2:?uso: ci-share.sh $1 <pasta-do-apk>}"
    if ! disponivel; then echo "local=false"; exit 0; fi
    sha=$(tr -d '[:space:]' < "$pasta/SHA")
    [[ "$sha" =~ ^[0-9a-f]{40}$ ]] || { echo "SHA inválido em $pasta/SHA" >&2; exit 1; }
    mkdir -p "$raiz/$sub"
    tmp="$raiz/$sub/.$sha.$$"; destino="$raiz/$sub/$sha"
    rm -rf "$tmp"; mkdir -p "$tmp"
    cp -R "$pasta/." "$tmp/"
    : > "$tmp/DONE"   # por último
    rm -rf "$destino"; mv "$tmp" "$destino"
    echo "APK ($sub) de ${sha:0:8} publicado em $destino ($(du -sh "$destino" | cut -f1))" >&2
    echo "local=true"
    ;;
  localizar)
    exige_run
    if [ ! -d "$raiz" ]; then echo "dir="; exit 0; fi
    for ((t = tentativa; t >= 1; t--)); do   # re-run de jobs que falharam: o build é da tentativa anterior
      if [ -f "$raiz/$run-$t/DONE" ]; then echo "dir=$raiz/$run-$t"; exit 0; fi
    done
    echo "FALHOU: $raiz existe, mas não há $run-<tentativa>/DONE (o job build não publicou?)" >&2
    exit 1
    ;;
  apagar)
    exige_run
    disponivel || exit 0
    rm -rf "$raiz/$run"-*
    ;;
  podar)
    disponivel || exit 0
    find "$raiz" -mindepth 1 -maxdepth 1 -mtime +2 ! -name apk ! -name apk-release -exec rm -rf {} + 2>/dev/null || true
    # APK por SHA: 3 dias (4320 min) a partir da publicação, para o QA e o gate acharem sem recompilar.
    for sub in apk apk-release; do
      [ ! -d "$raiz/$sub" ] || find "$raiz/$sub" -mindepth 1 -maxdepth 1 -mmin +4320 -exec rm -rf {} + 2>/dev/null || true
    done
    ;;
  *) echo "uso: ci-share.sh publicar|localizar|publicar-apk|publicar-apk-release|apagar|podar" >&2; exit 2 ;;
esac
