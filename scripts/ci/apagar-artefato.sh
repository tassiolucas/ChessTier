#!/usr/bin/env bash
# Apaga os artefatos do run atual com o nome dado (ex.: build-cache, que só serve dentro do próprio run), liberando a cota
# de armazenamento sem esperar o retention-days. Uso: apagar-artefato.sh <nome>. Exige GH_TOKEN com `actions: write`.
# Best effort: quem chama usa continue-on-error (PR de fork tem token só de leitura; a retenção de 1 dia cobre).
set -euo pipefail
nome="${1:?uso: apagar-artefato.sh <nome>}"
repo="${GITHUB_REPOSITORY:?}"
run="${GITHUB_RUN_ID:?}"
ids=$(gh api --paginate "repos/$repo/actions/runs/$run/artifacts?per_page=100" \
  --jq ".artifacts[] | select(.name == \"$nome\") | .id")
[ -n "$ids" ] || { echo "Nenhum artefato '$nome' no run $run"; exit 0; }
for id in $ids; do
  gh api -X DELETE "repos/$repo/actions/artifacts/$id" >/dev/null
  echo "Apagado: $nome (artefato $id)"
done
