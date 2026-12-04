#!/usr/bin/env bash
# Baixa o APK debug do build de um SHA, em vez de recompilar (QA e gate nas qaboxes).
# Uso: apk-do-sha.sh <sha|pr|tag|branch> [pasta-de-saida]     (imprime o caminho do .apk)
#  - PR (só dígitos): usa o commit da ponta do PR;
#  - senão resolve o commit (SHA curto, tag, branch) pelo GitHub.
# Procura o run desse commit em tests.yml (PR) e, se não houver, em regression.yml (tag/gate), e baixa o artefato `apk-debug`.
# Confere o arquivo SHA do artefato: se for de outro commit, falha (nunca testar APK de outro build).
set -euo pipefail
alvo="${1:?uso: apk-do-sha.sh <sha|pr|tag|branch> [pasta]}"
repo="${CHESSTIER_REPO:-tassiolucas/ChessTier}"

if [[ "$alvo" =~ ^[0-9]+$ ]]; then
  sha=$(gh pr view "$alvo" -R "$repo" --json headRefOid --jq .headRefOid)
else
  sha=$(gh api "repos/$repo/commits/$alvo" --jq .sha)
fi
[ -n "$sha" ] || { echo "não achei o commit de '$alvo'" >&2; exit 1; }
saida="${2:-apk-${sha:0:8}}"

run=""
for wf in tests.yml regression.yml; do
  # Run mais recente do commit que ainda tem o artefato (o job build pode ter passado mesmo com teste vermelho).
  for id in $(gh run list -R "$repo" --commit "$sha" -w "$wf" -L 10 --json databaseId --jq '.[].databaseId'); do
    if gh run download "$id" -R "$repo" -n apk-debug -D "$saida" >/dev/null 2>&1; then run="$id"; break 2; fi
    rm -rf "$saida"
  done
done
[ -n "$run" ] || { echo "nenhum run de tests.yml ou regression.yml com o apk-debug do commit ${sha:0:8} (build ainda rodando, expirou em 3 dias ou o PR não rodou). Compile local só nesse caso." >&2; exit 1; }

baixado=$(tr -d '[:space:]' < "$saida/SHA" 2>/dev/null || true)
[ "$baixado" = "$sha" ] || { echo "o apk-debug do run $run é de outro commit (${baixado:0:8}, esperado ${sha:0:8})" >&2; rm -rf "$saida"; exit 1; }
apk=$(ls "$saida"/*.apk | sed -n 1p)
echo "run $run, commit ${sha:0:8}" >&2
echo "$apk"
