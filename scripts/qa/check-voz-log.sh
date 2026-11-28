#!/usr/bin/env bash
# Confere o log de voz (ChessTier/Voice) de uma rodada do run-maestro.sh: o gate v1 de 27/11 reprovou por fala da Sarah em texto mudo.
# Uso: check-voz-log.sh <pasta-da-rodada | logcat.txt> [...]   (a pasta tem <roteiro>/logcat.txt, como o run-maestro.sh grava)
# Reprova (código 1) se, nas linhas `fala owner=sarah ...`:
#   - alguma fala de família do pacote inicial do APK (composeApp/voice-seed-families.txt) saiu `motor=texto` (AC-REV-02, AC-VOZ-03, AC-VOZ-04);
#   - alguma fala saiu sem id (`ids=-`) e foi para o pacote ou caiu por falta de clipe: tem de ligar a um id do catálogo (AC-VOZ-08);
#   - o motivo do texto for "não chegou em": atraso de áudio virou texto mudo (o teto de espera é maior e o clipe atrasado toca; AC-VOZ-03).
# Só avisa: falas `cortada` (confira se houve ação da pessoa; AC-VOZ-05) e texto por falta de rede ("sem rede e sem clipe em disco").
set -u
HERE=$(cd "$(dirname "$0")" && pwd)
FAMS=$(sed 's/#.*//' "$HERE/../../composeApp/voice-seed-families.txt" | tr -s ' \t\n' '|' | sed 's/^|//; s/|$//')
[ $# -gt 0 ] || { sed -n 2,9p "$0"; exit 2; }
files=()
for a in "$@"; do
  if [ -d "$a" ]; then while IFS= read -r f; do files+=("$f"); done < <(find "$a" -name logcat.txt | sort); else files+=("$a"); fi
done
[ ${#files[@]} -gt 0 ] || { echo "nenhum logcat.txt em: $*" >&2; exit 2; }
fail=0
for f in "${files[@]}"; do
  n=$(grep -c 'fala owner=' "$f")
  mute=$(grep 'fala owner=sarah' "$f" | grep 'motor=texto' | grep -E "ids=($FAMS)\." || true)
  late=$(grep 'fala owner=sarah' "$f" | grep 'motor=texto' | grep 'não chegou em' || true)
  noid=$(grep 'fala owner=sarah' "$f" | grep 'ids=- ' | grep -E 'motor=pack|sem clipe|sem pacote' || true)
  cut=$(grep -c 'balão .* cortada ' "$f")
  offline=$(grep 'fala owner=sarah' "$f" | grep -c 'sem rede e sem clipe em disco')
  printf '%s: %s falas, %s cortadas (conferir se houve ação), %s sem rede e sem clipe\n' "$f" "$n" "$cut" "$offline"
  [ -z "$mute" ] || { echo "REPROVADO: fala do pacote inicial em texto mudo:"; echo "$mute" | sed 's/^/  /'; fail=1; }
  [ -z "$late" ] || { echo "REPROVADO: áudio atrasado virou texto mudo:"; echo "$late" | sed 's/^/  /'; fail=1; }
  [ -z "$noid" ] || { echo "REPROVADO: fala sem id do catálogo:"; echo "$noid" | sed 's/^/  /'; fail=1; }
done
[ $fail -eq 0 ] && echo "log de voz OK"
exit $fail
