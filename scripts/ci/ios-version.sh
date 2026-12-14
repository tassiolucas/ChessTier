#!/usr/bin/env bash
# Imprime IOS_BUILD_NUMBER e IOS_MARKETING_VERSION para o TestFlight (ios-testflight.yml). AC-REL-13.
# Build number = BASE + run number do workflow (cresce sempre, nunca repete). A Apple recusa build number repetido na mesma versão.
# Versão de marketing = a do Android (padrão de versionName em composeApp/build.gradle.kts); a Apple só aceita inteiros
# separados por ponto, então tag rc-* ou SHA (que o Android usa como versionName) não serve: só tag no formato [v]N.N[.N] muda a versão.
# Uso: ios-version.sh <run_number> [tag]
set -euo pipefail
run="${1:?run number required}"; tag="${2:-}"
[[ "$run" =~ ^[0-9]+$ ]] || { echo "run number must be numeric: $run" >&2; exit 1; }
base=100  # folga para envios manuais feitos pelo Xcode antes do pipeline
root="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
versao="$(sed -n 's/.*ANDROID_VERSION_NAME")?.takeIf { it.isNotBlank() } ?: "\([0-9][0-9.]*\)".*/\1/p' "$root/composeApp/build.gradle.kts" | sed -n 1p)"
[[ -n "$versao" ]] || { echo "versionName padrão do Android não encontrado" >&2; exit 1; }
if [[ "${tag#v}" =~ ^[0-9]+(\.[0-9]+){1,2}$ ]]; then versao="${tag#v}"; fi
echo "IOS_BUILD_NUMBER=$((base + run))"
echo "IOS_MARKETING_VERSION=$versao"
