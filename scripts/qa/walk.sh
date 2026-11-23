#!/usr/bin/env bash
# Regressivo no emulador (qabox-reg): percorre docs/qa/mapa-de-telas.json num emulador local (adb), tira um
# print de cada tela, grava um vídeo por fluxo, detecta crash/ANR e gera report.md/report.html com o print
# ao lado da referência aprovada. Só debug (usa o deeplink chesstier-debug://open/<alvo>, ver LaunchTarget).
# Uso: walk.sh [-a apk] [-o out-dir] [-m mapa.json] [--only <id>] [--list] [--validate]
# Saída: 0 se nenhuma tela caiu (FALHOU/CRASH/ANR); telas manuais ficam como MANUAL.
set -u
HERE=$(cd "$(dirname "$0")" && pwd)
ROOT=$(cd "$HERE/../.." && pwd)
MAP=$ROOT/docs/qa/mapa-de-telas.json; OUT=; APK=; ONLY=; MODE=walk
while [ $# -gt 0 ]; do
  case $1 in
    -a) APK=$2; shift 2;; -o) OUT=$2; shift 2;; -m) MAP=$2; shift 2;; --only) ONLY=$2; shift 2;;
    --list) MODE=list; shift;; --validate) MODE=validate; shift;;
    -h|--help) sed -n 2,6p "$0"; exit 0;; *) echo "argumento desconhecido: $1" >&2; exit 2;;
  esac
done
MAPPY() { python3 -I "$HERE/walkmap.py" "$@"; }
UI() { python3 -I "$ROOT/scripts/emulator/uidump.py" "$@"; }
[ "$MODE" = validate ] && { MAPPY validate "$MAP" "$ROOT"; exit $?; }
[ "$MODE" = list ] && { MAPPY list "$MAP" "$ONLY"; exit 0; }
OUT=${OUT:-$ROOT/build/qa-walk/$(date +%Y%m%d-%H%M%S)}
PKG=chesstier.app
SETTLE=${WALK_SETTLE:-3}; EXPECT_S=${WALK_EXPECT_S:-30}
mkdir -p "$OUT/shots" "$OUT/video"
RES="$OUT/results.tsv"; : > "$RES"
MAPPY validate "$MAP" "$ROOT" || { echo "mapa inválido" >&2; exit 2; }

dump() { rm -f "$OUT/ui.xml"; adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1
  timeout 30 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  adb pull -q /sdcard/ui.xml "$OUT/ui.xml" 2>/dev/null || echo '<hierarchy rotation="0"/>' > "$OUT/ui.xml"; }
has_text() { UI text "$OUT/ui.xml" "$1" >/dev/null; }
tap_text() { local xy; xy=$(UI text "$OUT/ui.xml" "$1") && adb shell input tap $xy; }
wait_text() { local end=$(( $(date +%s) + ${2:-$EXPECT_S} ))
  while [ "$(date +%s)" -lt "$end" ]; do dump; has_text "$1" && return 0; sleep 1; done; return 1; }
wait_tap() { wait_text "$1" "${2:-$EXPECT_S}" && tap_text "$1"; }
launch() { # launch <alvo|launcher>
  adb shell am force-stop $PKG; adb shell pm clear $PKG >/dev/null
  adb shell input keyevent KEYCODE_HOME; sleep 1
  if [ "$1" = launcher ]; then adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null
  else adb shell am start -W -a android.intent.action.VIEW -c android.intent.category.BROWSABLE \
    -n $PKG/app.chesstier.MainActivity -d "chesstier-debug://open/$1" --ez skipWelcome true >/dev/null; fi
}
# Fluxos com passos além de abrir a tela (funções flow_<id>); o resto só abre, espera e fotografa.
flow_welcome() { wait_text "Boas-vindas" 60; }
flow_free_match() { wait_tap "Começar a partida" 60 || return 1; sleep 2; dump; tap_text "Começar" || true; sleep 2
  adb shell input tap 540 1500; sleep 1; wait_text "Jogo livre" 5 >/dev/null; return 0; }
flow_play_lesson() { wait_text "Lição" 30 >/dev/null; dump; adb shell input tap 540 900; sleep 3; }
# crash/ANR desde o logcat -c do início da tela: buffer crash, "ANR in" e o diálogo "isn't responding".
health() {
  local crash anr
  crash=$(adb logcat -b crash -d 2>/dev/null | grep -E "FATAL EXCEPTION|Process: $PKG" | head -3)
  anr=$(adb logcat -d 2>/dev/null | grep -E "ANR in $PKG|ANR in .*chesstier|Application Not Responding" | head -2)
  dump; has_text "not responding" && anr="${anr:-dialog not responding}"
  has_text "isn't responding" && anr="${anr:-dialog isnt responding}"
  [ -n "$crash" ] && { echo "CRASH	$crash"; return; }
  [ -n "$anr" ] && { echo "ANR	$anr"; return; }
  echo "OK	"
}
[ -n "$APK" ] && { adb install -r -g "$APK" >/dev/null || { echo "install falhou" >&2; exit 2; }; }
adb shell settings put secure immersive_mode_confirmations confirmed
adb shell settings put global hide_error_dialogs 1 || true
for s in window_animation_scale transition_animation_scale animator_duration_scale; do adb shell settings put global $s 0; done

FAILED=0
while IFS=$'\t' read -r -u 3 id dev manual fluxo expect ref; do
  echo "== $id ($dev)"
  if [ "$manual" = 1 ]; then printf '%s\tMANUAL\tsem deeplink: ver passos no mapa\n' "$id" >> "$RES"; continue; fi
  adb logcat -c; adb logcat -b crash -c 2>/dev/null
  adb shell rm -f /sdcard/walk.mp4
  adb shell screenrecord --time-limit 60 /sdcard/walk.mp4 & REC=$!
  target=$dev; [ "$id" = welcome ] && target=launcher
  launch "$target"; sleep "$SETTLE"
  fn=flow_${id//-/_}; status=OK; note=
  if [ "$expect" != "-" ]; then
    IFS='|' read -ra want <<< "$expect"
    for w in "${want[@]}"; do wait_text "$w" || { status=FALHOU; note="texto ausente: $w"; break; }; done
  fi
  if [ "$status" = OK ] && declare -F "$fn" >/dev/null; then "$fn" || { status=FALHOU; note="fluxo $fn falhou"; }; fi
  sleep 1; adb exec-out screencap -p > "$OUT/shots/$id.png"
  h=$(health); hs=${h%%	*}; hn=${h#*	}
  [ "$hs" != OK ] && { status=$hs; note=$hn; }
  adb shell pkill -2 screenrecord 2>/dev/null; wait "$REC" 2>/dev/null
  [ "$fluxo" = 1 ] && adb pull -q /sdcard/walk.mp4 "$OUT/video/$id.mp4" 2>/dev/null
  printf '%s\t%s\t%s\n' "$id" "$status" "$note" >> "$RES"
  [ "$status" = OK ] || FAILED=1
done 3< <(MAPPY list "$MAP" "$ONLY")

adb logcat -d > "$OUT/logcat.txt" 2>/dev/null
MAPPY report "$MAP" "$RES" "$OUT" "$ROOT" || FAILED=1
cat "$OUT/report.md"; echo "relatório: $OUT/report.html"
exit $FAILED
