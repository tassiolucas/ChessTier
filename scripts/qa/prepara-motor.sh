#!/usr/bin/env bash
# Deixa a rede do Stockfish pronta no emulador ANTES do teste (#839): diagnostica o alcance do R2, baixa as redes no host (sha256 conferido),
# copia para o armazenamento do app (files/engine-nets) e marca "Wi-Fi e dados móveis". Rodar com o APK debug JÁ instalado e antes de abri-lo.
# Uso: prepara-motor.sh [-c cache-dir] [-p pacote]   (cache padrão ~/.cache/chesstier-qa/redes; env R2_BASE troca o host público)
# Saída: 0 pronto; 1 falhou (motivo na última linha `PREPARO FALHOU: ...`); 2 uso/ambiente.
set -u
HERE=$(cd "$(dirname "$0")" && pwd)
PKG=chesstier.app; CACHE=${HOME:-/tmp}/.cache/chesstier-qa/redes
R2=${R2_BASE:-https://pub-8c0c94397695464aaca3878ae54a5c04.r2.dev}
KEYS="stockfish/nn-b1a57edbea57 stockfish/nn-baff1ede1f90"
while [ $# -gt 0 ]; do case $1 in -c) CACHE=$2; shift 2;; -p) PKG=$2; shift 2;; -h|--help) sed -n 2,6p "$0"; exit 0;; *) echo "argumento desconhecido: $1" >&2; exit 2;; esac; done
falha() { echo "PREPARO FALHOU: $*"; exit 1; }
adb get-state >/dev/null 2>&1 || { echo "nenhum emulador/aparelho no adb" >&2; exit 2; }
adb shell pm path "$PKG" 2>/dev/null | grep -q package: || falha "$PKG não está instalado (instale o APK debug antes)"
HOSTR2=${R2#https://}; HOSTR2=${HOSTR2%%/*}
# 1. alcance do R2: do host (rede do container) e de dentro do emulador (DNS + TCP 443)
curl -sS -m 20 -o /dev/null -w "host -> R2 assets.json: http=%{http_code}\n" "$R2/assets.json" || falha "o host não alcança o R2 ($HOSTR2)"
if adb shell "echo | nc -w 5 $HOSTR2 443" >/dev/null 2>&1; then echo "emulador -> $HOSTR2:443: ok"
else echo "emulador -> $HOSTR2:443: SEM alcance (DNS ou TCP); a cópia por adb abaixo contorna, mas o download do app falharia"; fi
mkdir -p "$CACHE" || falha "sem pasta de cache $CACHE"
curl -sS -m 30 -f -o "$CACHE/assets.json" "$R2/assets.json" || falha "assets.json não baixou do R2"
# 2. baixa (com retomada) e confere o sha256 no host; 3. copia para files/engine-nets/<path> e confere no aparelho
for key in $KEYS; do
  read -r path size sha < <(python3 -I "$HERE/engine_check.py" manifest "$CACHE/assets.json" "$key") || falha "$key fora do assets.json"
  f="$CACHE/$(basename "$path")"
  [ "$(stat -c %s "$f" 2>/dev/null || echo 0)" = "$size" ] && [ "$(sha256sum "$f" | cut -d' ' -f1)" = "$sha" ] || {
    curl -sS -f -C - -m 900 -o "$f" "$R2/$path" || falha "download de $key"
    [ "$(sha256sum "$f" | cut -d' ' -f1)" = "$sha" ] || { rm -f "$f"; falha "sha256 de $key não confere"; }; }
  tmp=/data/local/tmp/$(basename "$path")
  adb push "$f" "$tmp" >/dev/null 2>&1 || falha "adb push de $key"
  adb shell chmod 644 "$tmp"
  dest=files/engine-nets/$path
  adb shell run-as "$PKG" sh -c "'mkdir -p $(dirname "$dest") && cat $tmp > $dest'" || falha "run-as cp de $key (o APK é debug?)"
  adb shell rm -f "$tmp"
  got=$(adb shell run-as "$PKG" sha256sum "$dest" 2>/dev/null | tr -d '\r' | cut -d' ' -f1)
  [ "$got" = "$sha" ] || falha "sha256 de $key no aparelho: $got"
  echo "rede $key: ok ($size bytes, sha256 conferido no aparelho)"
done
# 4. "Wi-Fi e dados móveis" por padrão no build de QA: preferência assets.heavyMode.v1 (o app lê a cada download)
adb shell run-as "$PKG" mkdir -p shared_prefs
adb shell run-as "$PKG" cat shared_prefs/chesstier.xml 2>/dev/null | tr -d '\r' > "$CACHE/prefs.xml"
python3 -I "$HERE/engine_check.py" pref "$CACHE/prefs.xml" wifi+mobile > "$CACHE/prefs.new" || falha "não montou a preferência"
adb push "$CACHE/prefs.new" /data/local/tmp/chesstier-prefs.xml >/dev/null 2>&1 && adb shell chmod 644 /data/local/tmp/chesstier-prefs.xml
adb shell run-as "$PKG" sh -c "'cat /data/local/tmp/chesstier-prefs.xml > shared_prefs/chesstier.xml'" || falha "não gravou shared_prefs/chesstier.xml"
adb shell rm -f /data/local/tmp/chesstier-prefs.xml
adb shell run-as "$PKG" cat shared_prefs/chesstier.xml 2>/dev/null | grep -q 'wifi+mobile' || falha "a preferência não ficou gravada"
echo "Wi-Fi e dados móveis: marcado"
echo "PREPARO OK"
