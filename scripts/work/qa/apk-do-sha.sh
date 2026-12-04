#!/usr/bin/env bash
# Baixa o APK debug do build de um SHA, em vez de recompilar (QA e gate nas qaboxes).
# Uso: apk-do-sha.sh <sha|pr|tag|branch> [pasta-de-saida]     (imprime o caminho do .apk)
#  - PR (só dígitos): usa o commit da ponta do PR;
#  - senão resolve o commit (SHA curto, tag, branch) pelo GitHub.
# Procura o run desse commit em tests.yml (PR) e, se não houver, em regression.yml (tag/gate), e baixa o artefato `apk-debug`.
# Escolhe o run mais recente do SHA que tenha o artefato apk-debug não expirado (ignora cancelados e sem artefato).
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

# Acha o run pelo head SHA, qualquer que seja o evento, a base do PR ou o workflow (#833): um PR empilhado (base != main)
# tem o mesmo run de PR e o mesmo `--commit`. Tenta tests.yml e regression.yml; se o run do commit ainda está rodando
# (o apk-debug só sobe no fim do job build), espera até APK_ESPERA_S (padrão 45 min) em vez de mandar compilar.
espera="${APK_ESPERA_S:-2700}"; passo="${APK_PASSO_S:-30}"
run=""; t=0
while :; do
  rodando=0; vistos=""
  for wf in tests.yml regression.yml; do
    # Runs do commit, do mais recente ao mais antigo (o job build pode ter passado mesmo com teste vermelho).
    # Pula run cancelado e run sem apk-debug válido (#852): olha os metadados do artefato (nome e expired=false)
    # em vez de tentar baixar às cegas, e segue para o run anterior do mesmo SHA.
    while read -r id status conclusao; do
      [ -n "$id" ] || continue
      vistos="$vistos $wf#$id($status${conclusao:+/$conclusao})"
      [ "$conclusao" != cancelled ] || continue
      case "$status" in queued|in_progress|waiting|pending|requested) rodando=1 ;; esac
      n=$(gh api "repos/$repo/actions/runs/$id/artifacts?per_page=100" --jq '[.artifacts[]|select(.name=="apk-debug" and .expired==false)]|length' 2>/dev/null || echo 0)
      [ "${n:-0}" -gt 0 ] || continue
      if gh run download "$id" -R "$repo" -n apk-debug -D "$saida" >/dev/null 2>&1; then run="$id"; break 2; fi
      rm -rf "$saida"
    done < <(gh run list -R "$repo" --commit "$sha" -w "$wf" -L 30 --json databaseId,status,conclusion --jq '.[]|"\(.databaseId) \(.status) \(.conclusion)"')
  done
  [ -z "$run" ] || break
  if [ "$rodando" = 1 ] && awk "BEGIN{exit !($t < $espera)}"; then
    echo "build do commit ${sha:0:8} ainda rodando; aguardando o apk-debug (${t}s de ${espera}s)" >&2
    sleep "$passo"; t=$(awk "BEGIN{print $t + $passo}"); continue
  fi
  break
done
[ -n "$run" ] || { echo "nenhum run de tests.yml ou regression.yml com o apk-debug do commit ${sha:0:8} (runs vistos:${vistos:- nenhum}; expirou em 3 dias, o PR não rodou ou a base do PR tem um tests.yml antigo sem o passo apk-debug: atualize a branch com a base). Compile local só nesse caso." >&2; exit 1; }

baixado=$(tr -d '[:space:]' < "$saida/SHA" 2>/dev/null || true)
[ "$baixado" = "$sha" ] || { echo "o apk-debug do run $run é de outro commit (${baixado:0:8}, esperado ${sha:0:8})" >&2; rm -rf "$saida"; exit 1; }
apk=$(ls "$saida"/*.apk | sed -n 1p)
echo "run $run, commit ${sha:0:8}" >&2
echo "$apk"
