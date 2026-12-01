#!/usr/bin/env bash
# Confere o log de voz (ChessTier/Voice) de uma rodada do run-maestro.sh: o gate v1 de 27/11 reprovou por fala da Sarah em texto mudo.
# Uso: check-voz-log.sh <pasta-da-rodada | logcat.txt> [...]   (a pasta tem <roteiro>/logcat.txt, como o run-maestro.sh grava)
# Reprova (código 1) se, nas linhas `fala owner=sarah ...`:
#   - alguma fala de família do pacote inicial do APK (composeApp/voice-seed-families.txt) saiu `motor=texto` (AC-REV-02, AC-VOZ-03, AC-VOZ-04);
#   - alguma fala saiu sem id (`ids=-`) e foi para o pacote ou caiu por falta de clipe: tem de ligar a um id do catálogo (AC-VOZ-08);
#   - o motivo do texto for "não chegou em": atraso de áudio virou texto mudo (o teto de espera é maior e o clipe atrasado toca; AC-VOZ-03).
# Fala descartada da fila ou trocada antes de aparecer não conta como texto mudo (nunca foi mostrada; AC-VOZ-13).
# Só avisa: falas `cortada` (confira se houve ação da pessoa; AC-VOZ-05) e texto por falta de rede ("sem rede e sem clipe em disco").
# Mostra onde os ms entram entre o toque e a próxima fala (linhas `tempo <etapa> acao=<toque> dt=<ms>`, VoiceTrace; AC-VOZ-05, limite 300 ms):
#   toque → espera → corte → posicao → pedido → fala → play; marca com <<< a etapa que mais demorou.
# AC-VOZ-14: o limite de 300 ms vale para toque→fim da espera da legenda (etapa `espera`, ou `corte` se não havia espera): é o que o app controla.
#   Montar a posição e carregar/tocar o clipe (espera→play: animação, rede, disco, emulador lento) sai separado, só informativo.
set -u
HERE=$(cd "$(dirname "$0")" && pwd)
FAMS=$(sed 's/#.*//' "$HERE/../../composeApp/voice-seed-families.txt" | tr -s ' \t\n' '|' | sed 's/^|//; s/|$//')
[ $# -gt 0 ] || { sed -n 2,12p "$0"; exit 2; }
files=()
for a in "$@"; do
  if [ -d "$a" ]; then while IFS= read -r f; do files+=("$f"); done < <(find "$a" -name logcat.txt | sort); else files+=("$a"); fi
done
[ ${#files[@]} -gt 0 ] || { echo "nenhum logcat.txt em: $*" >&2; exit 2; }
# Uma linha por toque: ms de cada etapa (dt - dt anterior) e o total até o play; a maior etapa leva <<<.
tempo_report() {
  grep -o 'tempo [a-z]* acao=[^ ]* dt=[0-9-]*' "$1" | awk -v limit=300 '
    function flush(   i, line, big, bi) {
      if (!n) return
      line = "  tempo " acao ":"; big = -1
      for (i = 1; i <= n; i++) { line = line " " name[i] " +" step[i] "ms"; if (name[i] != "toque" && step[i] > big) { big = step[i]; bi = i } }
      if (waitAt >= 0) line = line " | toque→fim da espera " waitAt "ms" (waitAt > limit ? " (limite " limit " ms: ESTOUROU)" : " (dentro de " limit " ms)")
      if (play) { line = line " | toque→play " total "ms" (waitAt >= 0 ? " (depois da espera: posição, pedido e clipe " (total - waitAt) "ms, só informativo)" : "") } else line = line " | sem play depois deste toque"
      if (bi && n > 2) line = line " | maior etapa: " name[bi] " <<<"
      print line; n = 0
    }
    { split($0, a, " "); stage = a[2]; sub("acao=", "", a[3]); d = a[4]; sub("dt=", "", d); d += 0
      if (stage == "toque") { flush(); acao = a[3]; n = 0; prev = 0; play = 0; total = 0; waitAt = -1 }
      if (waitAt < 0 && (stage == "espera" || stage == "corte")) waitAt = d
      n++; name[n] = stage; step[n] = d - prev; prev = d
      if (stage == "play") { play = 1; total = d } }
    END { flush() }'
}
# Falas da Sarah em `motor=texto` que chegaram a ser mostradas: a que foi descartada da fila ("...foi descartada") ou trocada antes de aparecer
# (`balão sarah trocado antes de aparecer [ID]`) nunca foi dita nem escrita, então não é texto mudo (AC-VOZ-13).
falas_texto_mudo() {
  awk 'NR == FNR { if (match($0, /trocado antes de aparecer \[[^]]*\]/)) { id = substr($0, RSTART, RLENGTH); sub(/^[^[]*\[/, "", id); sub(/\]$/, "", id); trocada[id] = 1 } ; next }
       /fala owner=sarah/ && /motor=texto/ { if ($0 ~ /foi descartada/) next
         if (match($0, /ids=[^ ]*/)) { ids = substr($0, RSTART + 4, RLENGTH - 4); n = split(ids, a, ","); all = 1; for (i = 1; i <= n; i++) if (!(a[i] in trocada)) all = 0; if (all) next }
         print }' "$1" "$1"
}
fail=0
for f in "${files[@]}"; do
  n=$(grep -c 'fala owner=' "$f")
  mute=$(falas_texto_mudo "$f" | grep -E "ids=($FAMS)\." || true)
  late=$(grep 'fala owner=sarah' "$f" | grep 'motor=texto' | grep 'não chegou em' || true)
  noid=$(grep 'fala owner=sarah' "$f" | grep 'ids=- ' | grep -E 'motor=pack|sem clipe|sem pacote' || true)
  cut=$(grep -c 'balão .* cortada ' "$f")
  offline=$(grep 'fala owner=sarah' "$f" | grep -c 'sem rede e sem clipe em disco')
  printf '%s: %s falas, %s cortadas (conferir se houve ação), %s sem rede e sem clipe\n' "$f" "$n" "$cut" "$offline"
  tempo_report "$f"
  [ -z "$mute" ] || { echo "REPROVADO: fala do pacote inicial em texto mudo:"; echo "$mute" | sed 's/^/  /'; fail=1; }
  [ -z "$late" ] || { echo "REPROVADO: áudio atrasado virou texto mudo:"; echo "$late" | sed 's/^/  /'; fail=1; }
  [ -z "$noid" ] || { echo "REPROVADO: fala sem id do catálogo:"; echo "$noid" | sed 's/^/  /'; fail=1; }
done
[ $fail -eq 0 ] && echo "log de voz OK"
exit $fail
