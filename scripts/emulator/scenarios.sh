#!/usr/bin/env bash
# Drives the debug APK on a running emulator through the main journeys via
# uiautomator dumps (Compose exposes texts there). Writes logcat, one screenshot
# per step, screenrecord segments and summary.md (time per step) to $OUT.
# Usage: scenarios.sh <apk> <out-dir>
set -u
APK=${1:?apk}; OUT=${2:?out dir}
HERE=$(cd "$(dirname "$0")" && pwd)
mkdir -p "$OUT/shots" "$OUT/video"
UI() { python3 -I "$HERE/uidump.py" "$@"; }
FAILED=0; N=0
SUMMARY="$OUT/summary.md"
printf '| # | Passo | Resultado | Segundos |\n|---|---|---|---|\n' > "$SUMMARY"
T0=$(date +%s)

dump_raw() { adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb pull -q /sdcard/ui.xml "$OUT/ui.xml" 2>/dev/null; }
# System "isn't responding" dialogs (slow first boot) cover the app: press Wait / Got it.
dump() {
  local xy i
  for i in 1 2 3; do
    dump_raw
    if grep -qE "isn't responding|Viewing full screen" "$OUT/ui.xml" 2>/dev/null; then
      xy=$(python3 -I "$HERE/uidump.py" text "$OUT/ui.xml" "Wait") || xy=$(python3 -I "$HERE/uidump.py" text "$OUT/ui.xml" "Got it") || break
      tap $xy; sleep 2
    else break; fi
  done
}
shot() { adb exec-out screencap -p > "$OUT/shots/$(printf '%02d' "$N")-$1.png"; }
# Failed steps: print the screenshot as base64 in the job log (decode: grep "^IMG:<name>:" | cut -d: -f3- | base64 -d).
log_shot() {
  adb exec-out screencap > "$OUT/raw.bin" && UI thumb "$OUT/raw.bin" "$OUT/small.png" || return 0
  echo "::group::img $1"
  base64 -w 180 "$OUT/small.png" | sed "s/^/IMG:$1:/"
  echo "::endgroup::"
}
tap() { adb shell input tap "$1" "$2"; }
# wait_tap <label> [timeout]: waits for a node with the label and taps it.
wait_tap() {
  local end=$(( $(date +%s) + ${2:-20} )) xy
  while [ "$(date +%s)" -lt "$end" ]; do
    dump
    if xy=$(python3 -I "$HERE/uidump.py" text "$OUT/ui.xml" "$1"); then tap $xy; return 0; fi
    sleep 1
  done
  return 1
}
# wait_text <label> [timeout]: succeeds only when the label is on screen (no tap).
wait_text() {
  local end=$(( $(date +%s) + ${2:-20} ))
  while [ "$(date +%s)" -lt "$end" ]; do
    dump
    python3 -I "$HERE/uidump.py" text "$OUT/ui.xml" "$1" >/dev/null && return 0
    sleep 1
  done
  echo "text not on screen: $1"; return 1
}
# wait_squares [timeout]: succeeds when the academy exercise exposes its 64 squares.
wait_squares() {
  local end=$(( $(date +%s) + ${1:-30} ))
  while [ "$(date +%s)" -lt "$end" ]; do
    dump
    UI squares "$OUT/ui.xml" >/dev/null && return 0
    sleep 1
  done
  echo "academy squares not on screen"; return 1
}
# Like wait_tap, but swipes up while the label is not fully on screen (lazy list, button below the fold:
# the node can be in the tree with bounds outside the screen, where a tap does nothing).
# scroll_tap <label> [timeout] [gone-label]: with a gone-label, the tap only counts once that text is gone.
scroll_tap() {
  local end=$(( $(date +%s) + ${2:-20} )) xy h
  h=$(adb shell wm size | grep -oE '[0-9]+x[0-9]+' | tail -1 | cut -dx -f2)
  while [ "$(date +%s)" -lt "$end" ]; do
    dump
    if xy=$(python3 -I "$HERE/uidump.py" text "$OUT/ui.xml" "$1") && [ "${xy#* }" -lt $(( h - 120 )) ]; then
      tap $xy; sleep 2
      [ -n "${3:-}" ] || return 0
      dump; python3 -I "$HERE/uidump.py" text "$OUT/ui.xml" "$3" >/dev/null || return 0
      continue
    fi
    adb shell input swipe 540 1800 540 600 400; sleep 1
  done
  return 1
}
# The tutor video hides its controls: tap the screen to reveal "Pular", until the presentation screen shows up.
skip_video() {
  local end=$(( $(date +%s) + ${1:-40} )) xy
  while [ "$(date +%s)" -lt "$end" ]; do
    dump
    python3 -I "$HERE/uidump.py" text "$OUT/ui.xml" "Começar as aulas" >/dev/null && return 0
    if xy=$(python3 -I "$HERE/uidump.py" text "$OUT/ui.xml" "Pular"); then tap $xy; sleep 2; continue; fi
    tap 540 1200; sleep 1
  done
  return 1
}
# Board picker ("Boas-vindas ao ChessTier"): confirm with the "Começar" below the fold.
# Optional: when the flow already went straight to the home screen there is nothing to do.
choose_board() {
  local i
  for i in 1 2 3 4 5 6; do
    dump
    python3 -I "$HERE/uidump.py" text "$OUT/ui.xml" "Boas-vindas" >/dev/null && break
    python3 -I "$HERE/uidump.py" text "$OUT/ui.xml" "Início" >/dev/null && return 0
    sleep 2
  done
  scroll_tap "Começar" 60 "Boas-vindas"
}
# Back out of lesson/intro screens (no tab bar) until the "Início" tab is visible, then tap it.
go_home() {
  local i
  for i in 1 2 3 4 5; do
    wait_tap "Início" 4 && return 0
    adb shell input keyevent KEYCODE_BACK; sleep 2
  done
  return 1
}
# step <name> <required 1|0> <command...>
step() {
  local name=$1 req=$2; shift 2; N=$((N + 1))
  local s=$(date +%s) res=OK
  if ! "$@"; then
    res=FALHOU; [ "$req" = 1 ] && FAILED=1
    # Artifact storage can be unavailable: print what the screen showed in the job log.
    echo "::group::diag $name"; dump
    grep -oE '(text|content-desc)="[^"]+"' "$OUT/ui.xml" 2>/dev/null | sort -u | head -40
    adb shell dumpsys activity activities 2>/dev/null | grep -m2 -E 'topResumedActivity|mResumedActivity'
    echo "::endgroup::"
  fi
  sleep 1; shot "$name"
  [ "$res" = FALHOU ] && log_shot "$name"
  printf '| %d | %s | %s | %d |\n' "$N" "$name" "$res" $(( $(date +%s) - s )) >> "$SUMMARY"
}
# Digest of the board region only (clock, status bar and highlights outside it do not count).
board_digest() { # board_digest <x0> <y0> <x1> <y1>
  adb exec-out screencap > "$OUT/raw.bin" && UI digest "$OUT/raw.bin" "$@"
}
# The free-play board is a Canvas (no accessibility nodes): locate it on the screenshot by its colors.
# No board on screen -> fail without tapping. Then play <from> <to> and require that the board
# region changed (the move was accepted).
move() { # move <from> <to>
  local rect a b before after
  adb exec-out screencap > "$OUT/raw.bin"; rect=$(UI boardpx "$OUT/raw.bin") || { echo "no board on screen"; return 1; }
  a=$(UI squarepx $rect "$1") && b=$(UI squarepx $rect "$2") || return 1
  echo "board rect: $rect; $1 at $a; $2 at $b"
  before=$(UI digest "$OUT/raw.bin" $rect) || return 1
  tap $a; sleep 1; log_shot "move-after-first-tap"; tap $b; sleep 1
  adb exec-out screencap > "$OUT/raw.bin"; after=$(UI digest "$OUT/raw.bin" $rect) || return 1
  if [ "$before" = "$after" ]; then
    # Evidence for the PR: did taps work at all? Try a drag before giving up.
    echo "tap-tap ignored; trying a drag"
    adb shell input swipe $a $b 300; sleep 1
    adb exec-out screencap > "$OUT/raw.bin"; after=$(UI digest "$OUT/raw.bin" $rect) || return 1
    [ "$before" != "$after" ] && echo "drag worked, tap-tap did not"
  fi
  [ "$before" != "$after" ] || { echo "board unchanged after $1-$2"; return 1; }
  BOARD_RECT=$rect
}
# Academy exercise: the 64 squares must be exposed (content-desc) before tapping, and the screen texts must change after.
academy_move() { # academy_move <from> <to>
  dump
  UI squares "$OUT/ui.xml" >/dev/null || { echo "academy squares not on screen"; return 1; }
  local a b before
  a=$(UI exact "$OUT/ui.xml" "$1") && b=$(UI exact "$OUT/ui.xml" "$2") || return 1
  before=$(UI texts "$OUT/ui.xml" | md5sum)
  tap $a; sleep 1; tap $b; sleep 2; dump
  [ "$before" != "$(UI texts "$OUT/ui.xml" | md5sum)" ] || { echo "academy screen unchanged after $1-$2"; return 1; }
}
# After the free-play move the engine must answer: only the board region is compared, against the
# state right after our own move (taken in move()).
reply_after_move() {
  [ -n "${BOARD_RECT:-}" ] || { echo "no board region (move failed)"; return 1; }
  local base now i; base=$(board_digest $BOARD_RECT) || return 1
  for i in 1 2 3 4 5 6 7 8 9 10 11 12 13 14 15; do
    sleep 2; now=$(board_digest $BOARD_RECT) || return 1
    [ "$now" != "$base" ] && return 0
  done; return 1
}

# Screenrecord is capped at 180 s per file: record in segments until stopped.
( i=0; while [ ! -e "$OUT/.stop" ]; do
    adb shell screenrecord --time-limit 170 "/sdcard/seg$i.mp4"; i=$((i + 1)); done ) &
REC=$!
adb logcat -c; adb logcat -v time > "$OUT/logcat.txt" &
LOG=$!

# The "Viewing full screen" hint hides the app tree from uiautomator.
adb shell settings put secure immersive_mode_confirmations confirmed
# Let the freshly booted system settle (launcher ANRs on first boot).
adb shell settings put global window_animation_scale 0; adb shell settings put global transition_animation_scale 0
adb shell settings put global animator_duration_scale 0
adb shell input keyevent KEYCODE_HOME; sleep 30
adb install -r -g "$APK" >/dev/null && adb shell am force-stop app.chesstier
adb shell pm clear app.chesstier >/dev/null

step launch 1 adb shell monkey -p app.chesstier -c android.intent.category.LAUNCHER 1
wait_tap "Got it" 5 || true
step welcome 1 scroll_tap "Começar" 90 "Boas-vindas"
# Optional: the flow may go straight to the home screen after "Começar".
step choose-board 0 choose_board
step home 1 wait_tap "Início" 30

step lessons-tab 1 wait_tap "Aulas" 20
step lesson-1 1 wait_tap "Aula 1" 20
step video-skip 1 skip_video 240
step presentation 1 wait_tap "Começar as aulas" 60
step lesson-exercise 1 wait_text "Posição 1 de" 30

step home-again 1 go_home
step free-play-tab 1 wait_tap "Jogo livre" 20
step free-start 1 wait_tap "Começar a partida" 20
step free-intro 0 wait_tap "Começar" 10 # first-game dialog ("Primeira partida")
step free-move 1 move e2 e4
step free-reply 1 reply_after_move

step leave-game 1 go_home
step academy-tab 1 wait_tap "Academia" 20
step academy-card 1 wait_tap "Puzzles por tema" 20
step academy-theme 1 scroll_tap "Garfo" 30
step academy-exercise 1 wait_squares 30
step academy-move 1 academy_move e2 e4

touch "$OUT/.stop"; adb shell pkill -2 screenrecord 2>/dev/null; sleep 3
kill "$LOG" 2>/dev/null; wait "$REC" 2>/dev/null
for f in $(adb shell ls /sdcard/ | tr -d '\r' | grep '^seg.*mp4$'); do adb pull -q "/sdcard/$f" "$OUT/video/$f"; done
printf '\nTotal dos cenários: %d s\n' $(( $(date +%s) - T0 )) >> "$SUMMARY"
cat "$SUMMARY"
echo "::group::logcat (erros e app.chesstier)"
grep -E 'FATAL|AndroidRuntime|ANR in|app\.chesstier|ActivityManager.*(Start|Displayed)' "$OUT/logcat.txt" | tail -80
echo "::endgroup::"
exit $FAILED
