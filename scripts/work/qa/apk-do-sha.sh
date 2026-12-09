#!/usr/bin/env bash
# Baixa o APK debug do build de um SHA, em vez de recompilar (QA e gate nas qaboxes).
# Uso: apk-do-sha.sh [--release] <sha|pr|tag|branch> [pasta-de-saida]     (imprime o caminho do .apk)
#  - --release (#906): o APK release (R8, assinado com chave debug) do workflow "Release smoke": /ci-share/apk-release/<sha>/ ou o
#    artefato `apk-release` do release-smoke.yml (só roda em PR que mexe em R8/regras/libs; sem run, exit 3).
#  - PR (só dígitos): usa o commit da ponta do PR;
#  - senão resolve o commit (SHA curto, tag, branch) pelo GitHub.
# Aceita também `origin/main`, `refs/heads/<branch>` e nomes de branch (com barra): resolve para o SHA da ponta (#885).
# Primeiro olha /ci-share/apk/<sha>/ (CI_SHARE; o job build publica ali o APK de cada SHA por 3 dias, sem depender da cota de
# artefatos do GitHub); se não houver, segue para o artefato.
# Procura o run desse commit em tests.yml (PR) e, se não houver, em regression.yml (tag/gate), e baixa o artefato `apk-debug`.
# Escolhe o run mais recente do SHA que tenha o artefato apk-debug não expirado (ignora cancelados e sem artefato).
# Confere o arquivo SHA do artefato: se for de outro commit, falha (nunca testar APK de outro build).
# Códigos de saída: 0 imprimiu o .apk; 3 sem apk-debug utilizável (nenhum run com artefato, ou a espera de APK_ESPERA_S, padrão 20 min,
# esgotou com o build ainda rodando): o chamador compila; 1 erro (commit não achado, APK de outro commit); 2 uso.
# Relógio de parede: cada chamada ao gh tem limite próprio (GH_LIMITE_S, padrão 120 s) e conta na espera, então um gh travado não segura o script.
set -euo pipefail
tipo=debug; args=()
for a in "$@"; do if [ "$a" = --release ]; then tipo=release; else args+=("$a"); fi; done
set -- "${args[@]+"${args[@]}"}"
alvo="${1:-}"; [ -n "$alvo" ] || { echo "uso: apk-do-sha.sh [--release] <sha|pr|tag|branch> [pasta]" >&2; exit 2; }
if [ "$tipo" = release ]; then sub=apk-release; art=apk-release; workflows="release-smoke.yml"; else sub=apk; art=apk-debug; workflows="tests.yml regression.yml"; fi
repo="${CHESSTIER_REPO:-tassiolucas/ChessTier}"
GH=$(command -v gh); gh() { timeout "${GH_LIMITE_S:-120}" "$GH" "$@"; }

if [[ "$alvo" =~ ^[0-9]+$ ]]; then
  sha=$(gh pr view "$alvo" -R "$repo" --json headRefOid --jq .headRefOid)
else
  ref="${alvo#refs/heads/}"; ref="${ref#refs/remotes/}"; ref="${ref#origin/}"
  sha=$(gh api "repos/$repo/commits/$ref" --jq .sha)
fi
[ -n "$sha" ] || { echo "não achei o commit de '$alvo'" >&2; exit 1; }
if [ "$tipo" = release ]; then saida="${2:-apk-release-${sha:0:8}}"; else saida="${2:-apk-${sha:0:8}}"; fi

# APK do SHA já publicado em /ci-share (o job build o grava lá mesmo com a cota de artefatos estourada).
share="${CI_SHARE:-/ci-share}/$sub/$sha"
if [ -f "$share/DONE" ] && [ "$(tr -d '[:space:]' < "$share/SHA" 2>/dev/null)" = "$sha" ] && compgen -G "$share/*.apk" >/dev/null; then
  mkdir -p "$saida"; cp "$share"/*.apk "$share/SHA" "$saida/"
  apk=$(ls "$saida"/*.apk | sed -n 1p)
  echo "/ci-share, commit ${sha:0:8}" >&2
  echo "$apk"
  exit 0
fi

# Acha o run pelo head SHA, qualquer que seja o evento, a base do PR ou o workflow (#833): um PR empilhado (base != main)
# tem o mesmo run de PR e o mesmo `--commit`. Tenta tests.yml e regression.yml; se o run do commit ainda está rodando
# (o apk-debug só sobe no fim do job build), espera até APK_ESPERA_S (padrão 20 min) em vez de mandar compilar.
espera="${APK_ESPERA_S:-1200}"; passo="${APK_PASSO_S:-30}"
run=""; esgotou=0; t0=$SECONDS
while :; do
  rodando=0; vistos=""
  for wf in $workflows; do
    # Runs do commit, do mais recente ao mais antigo (o job build pode ter passado mesmo com teste vermelho).
    # Pula run cancelado e run sem apk-debug válido (#852): olha os metadados do artefato (nome e expired=false)
    # em vez de tentar baixar às cegas, e segue para o run anterior do mesmo SHA.
    while read -r id status conclusao; do
      [ -n "$id" ] || continue
      vistos="$vistos $wf#$id($status${conclusao:+/$conclusao})"
      [ "$conclusao" != cancelled ] || continue
      case "$status" in queued|in_progress|waiting|pending|requested) rodando=1 ;; esac
      n=$(gh api "repos/$repo/actions/runs/$id/artifacts?per_page=100" --jq '[.artifacts[]|select(.name=="'"$art"'" and .expired==false)]|length' 2>/dev/null || echo 0)
      [ "${n:-0}" -gt 0 ] || continue
      if gh run download "$id" -R "$repo" -n "$art" -D "$saida" >/dev/null 2>&1; then run="$id"; break 2; fi
      rm -rf "$saida"
    done < <(gh run list -R "$repo" --commit "$sha" -w "$wf" -L 30 --json databaseId,status,conclusion --jq '.[]|"\(.databaseId) \(.status) \(.conclusion)"')
  done
  [ -z "$run" ] || break
  t=$((SECONDS - t0))
  if [ "$rodando" = 1 ] && [ "$t" -lt "$espera" ]; then
    echo "build do commit ${sha:0:8} ainda rodando; aguardando o apk-debug (${t}s de ${espera}s)" >&2
    sleep "$passo"; continue
  fi
  [ "$rodando" != 1 ] || esgotou=1
  break
done
[ -n "$run" ] || { [ "$esgotou" = 0 ] || echo "espera de ${espera}s esgotada com o build do commit ${sha:0:8} ainda rodando; COMPILE local (exit 3)" >&2
  echo "nenhum run de ${workflows// / ou } com o $art do commit ${sha:0:8} (runs vistos:${vistos:- nenhum}; expirou em 3 dias, o PR não rodou ou a base do PR tem um tests.yml antigo sem o passo apk-debug: atualize a branch com a base). Compile local só nesse caso." >&2; exit 3; }

baixado=$(tr -d '[:space:]' < "$saida/SHA" 2>/dev/null || true)
[ "$baixado" = "$sha" ] || { echo "o $art do run $run é de outro commit (${baixado:0:8}, esperado ${sha:0:8})" >&2; rm -rf "$saida"; exit 1; }
apk=$(ls "$saida"/*.apk | sed -n 1p)
echo "run $run, commit ${sha:0:8}" >&2
echo "$apk"
