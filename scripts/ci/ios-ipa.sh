#!/usr/bin/env bash
# Dispara o workflow ios-ipa.yml para uma tag/branch, espera terminar e baixa o .ipa não assinado do release ios-<sha>. AC-REL-12.
# Uso: scripts/ci/ios-ipa.sh <tag|branch> [pasta-de-saída (padrão: ./ios-ipa)]
# Exige `gh` autenticado (qualquer host: só fala com a API do GitHub). O macOS gasta 10x a cota: um build por vez,
# o workflow enfileira sozinho (concurrency ios-ipa). Env: IOS_IPA_POLL = segundos entre consultas (padrão 10).
set -euo pipefail
ref="${1:?uso: ios-ipa.sh <tag|branch> [pasta-de-saída]}"
out="${2:-ios-ipa}"
poll="${IOS_IPA_POLL:-10}"

# IOS_IPA_CONFIGURACAO=Debug|Release (opcional; sem ela vale o padrão do workflow, Debug).
extra=()
[ -z "${IOS_IPA_CONFIGURACAO:-}" ] || extra=(-f "configuracao=$IOS_IPA_CONFIGURACAO")

inicio="$(date -u +%Y-%m-%dT%H:%M:%SZ)"
gh workflow run ios-ipa.yml --ref "$ref" -f "ref=$ref" ${extra[@]+"${extra[@]}"}

echo "Aguardando o run aparecer..."
id=""
for _ in $(seq 1 30); do
  id="$(gh run list --workflow ios-ipa.yml --event workflow_dispatch --branch "$ref" --limit 1 \
    --json databaseId,createdAt --jq "map(select(.createdAt >= \"$inicio\")) | .[0].databaseId // empty")"
  [ -n "$id" ] && break
  sleep "$poll"
done
[ -n "$id" ] || { echo "run não apareceu em 5 min" >&2; exit 1; }

echo "Run $id; esperando terminar (pode ficar na fila atrás de outro build)..."
gh run watch "$id" --exit-status
sha="$(gh run view "$id" --json headSha --jq '.headSha[0:8]')"
gh release download "ios-$sha" --pattern '*.ipa' --clobber --dir "$out"
find "$out" -name '*.ipa' -exec ls -l {} +
