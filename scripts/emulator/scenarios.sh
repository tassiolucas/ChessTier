#!/usr/bin/env bash
# Drives the debug APK on a running emulator through the main journeys via
# uiautomator dumps (Compose exposes texts there). Writes logcat, one screenshot
# per step (shots/<scenario>/NN-<step>.png), one screenrecord video per scenario (video/<scenario>-<i>.mp4,
# 720x1600) and summary.md (time per step) to $OUT. steps.tsv feeds qa_report.py (resumo.txt, contact sheets, index.html).
# Usage: scenarios.sh <apk> <out-dir>
set -u
APK=${1:?apk}; OUT=${2:?out dir}
HERE=$(cd "$(dirname "$0")" && pwd)
mkdir -p "$OUT/shots" "$OUT/video"; : > "$OUT/steps.tsv"
UI() { python3 -I "$HERE/uidump.py" "$@"; }
FAILED=0; N=0; SCEN=setup; EXPECT_NOW=; SCEN_OK=1; SCEN_ROWS=''
SUMMARY="$OUT/summary.md"
printf '| # | Passo | Resultado | Segundos |\n|---|---|---|---|\n' > "$SUMMARY"
T0=$(date +%s)

dump_raw() { rm -f "$OUT/ui.xml"; adb shell rm -f /sdcard/ui.xml; timeout 30 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb pull -q /sdcard/ui.xml "$OUT/ui.xml" 2>/dev/null || echo '<hierarchy rotation="0"/>' > "$OUT/ui.xml"; }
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
shot() { mkdir -p "$OUT/shots/$SCEN"; adb exec-out screencap -p > "$OUT/shots/$SCEN/$(printf '%02d' "$N")-$1.png"; }
# Failed steps: print the screenshot as base64 in the job log (decode: grep "^IMG:<name>:" | cut -d: -f3- | base64 -d).
log_shot() {
  adb exec-out screencap > "$OUT/raw.bin" && UI thumb "$OUT/raw.bin" "$OUT/small.png" || return 0
  echo "::group::img $1"
  base64 -w 180 "$OUT/small.png" | sed "s/^/IMG:$1:/"
  echo "::endgroup::"
}
tap() { adb shell input tap "$1" "$2"; }
texts_hash() { UI texts "$OUT/ui.xml" | md5sum; }
# tap_confirmed <x> <y>: a busy runner drops taps. After each tap the screen texts must change
# (polled for up to 3 s); otherwise tap again, up to 3 taps in total. Needs a fresh $OUT/ui.xml of the
# screen being tapped. CONFIRM=0 sends a single tap (taps that need not change the screen).
tap_confirmed() {
  local before i j; before=$(texts_hash)
  if [ "${CONFIRM:-1}" = 0 ]; then tap "$1" "$2"; return 0; fi
  for i in 1 2 3; do
    tap "$1" "$2"
    for j in 1 2 3; do
      sleep 1; dump
      [ "$before" != "$(texts_hash)" ] && return 0
    done
    echo "tap $1 $2 lost (attempt $i of 3)"
  done
  return 1
}
# wait_tap <label> [timeout]: waits for a node with the label and taps it (confirmed).
wait_tap() {
  local end=$(( $(date +%s) + ${2:-20} )) xy
  while [ "$(date +%s)" -lt "$end" ]; do
    dump
    if xy=$(python3 -I "$HERE/uidump.py" text "$OUT/ui.xml" "$1"); then tap_confirmed $xy; return; fi
    sleep 1
  done
  return 1
}
# wait_text <label> [timeout]: succeeds only when the label is on screen (no tap).
wait_text() {
  EXPECT_NOW=$1
  local end=$(( $(date +%s) + ${2:-20} ))
  while [ "$(date +%s)" -lt "$end" ]; do
    dump
    python3 -I "$HERE/uidump.py" text "$OUT/ui.xml" "$1" >/dev/null && return 0
    sleep 1
  done
  echo "text not on screen: $1"; return 1
}
# assert_no_text <label>: fails when the label is on screen (a repeated Sarah presentation, AC-TUT-12).
assert_no_text() {
  dump
  if python3 -I "$HERE/uidump.py" text "$OUT/ui.xml" "$1" >/dev/null; then echo "text should not be on screen: $1"; return 1; fi
}
# tap_until <label> <expected>: a tap can be lost on a loaded runner (run 44946640887: the presentation stayed
# on screen), so tap again, up to 3 times, until the expected text shows.
tap_until() {
  local i
  for i in 1 2 3; do CONFIRM=0 tap_expect "$1" "$2" 20 && return 0; done
  return 1
}
# tap_expect <label> <expected> [timeout]: taps the label (the lowest match: tab bar) and requires the expected text.
tap_expect() {
  local end=$(( $(date +%s) + ${3:-20} )) xy
  while [ "$(date +%s)" -lt "$end" ]; do
    dump
    if xy=$(python3 -I "$HERE/uidump.py" low "$OUT/ui.xml" "$1"); then tap_confirmed $xy || CONFIRM=0 tap $xy; break; fi
    sleep 1
  done
  wait_text "$2" "${3:-20}"
}
# Like wait_tap, but swipes up while the label is not fully on screen (lazy list, button below the fold:
# the node can be in the tree with bounds outside the screen, where a tap does nothing).
# scroll_tap <label> [timeout] [gone-label]: with a gone-label, the tap only counts once that text is gone.
scroll_tap() {
  local end=$(( $(date +%s) + ${2:-20} )) xy h
  h=$(adb shell wm size | grep -oE '[0-9]+x[0-9]+' | tail -1 | cut -dx -f2)
  while [ "$(date +%s)" -lt "$end" ]; do
    dump
    if xy=$(python3 -I "$HERE/uidump.py" text "$OUT/ui.xml" "$1") && [ "${xy#* }" -lt $(( h - 30 )) ]; then
      [ -n "${3:-}" ] || { tap_confirmed $xy; return; }
      tap $xy; sleep 2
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
    python3 -I "$HERE/uidump.py" text "$OUT/ui.xml" "Começar as lições" >/dev/null && return 0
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
    CONFIRM=0 wait_tap "Início" 4 && return 0
    adb shell input keyevent KEYCODE_BACK; sleep 2
  done
  return 1
}
env_confirm0() { CONFIRM=0 "$@"; }
# step <name> <command...>: a failed step always fails its scenario (no "optional" steps that hide a red).
step() {
  local name=$1; shift; N=$((N + 1))
  local s=$(date +%s) res=OK read=''; EXPECT_NOW=
  if [ "$SCEN_OK" = 0 ]; then
    # An earlier step of this scenario failed: the rest depends on it, so it is not run (other scenarios still are).
    printf '| %d | %s | %s | %d |\n' "$N" "$name" "PULADO" 0 >> "$SUMMARY"
    printf '%s\t%d\t%s\tPULADO\t\t\n' "$SCEN" "$N" "$name" >> "$OUT/steps.tsv"; return 0
  fi
  if ! "$@"; then
    res=FALHOU; SCEN_OK=0
    # Artifact storage can be unavailable: print what the screen showed in the job log.
    echo "::group::diag $name"; dump
    grep -oE '(text|content-desc)="[^"]+"' "$OUT/ui.xml" 2>/dev/null | sort -u | head -40
    adb shell dumpsys activity activities 2>/dev/null | grep -m2 -E 'topResumedActivity|mResumedActivity'
    echo "::endgroup::"
  fi
  sleep 1; shot "$name"
  dump; read=$(UI texts "$OUT/ui.xml" 2>/dev/null | head -15 | tr '\n\t' '||' | cut -c1-300)
  printf '%s\t%d\t%s\t%s\t%s\t%s\n' "$SCEN" "$N" "$name" "$res" "$EXPECT_NOW" "$read" >> "$OUT/steps.tsv"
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
  BOARD_RECT=$rect; MOVE_DIGEST=$after
}
# Academy exercise: the board is a Canvas too, and the puzzle is not fixed. The second "Dica" names the
# piece ("Mova a peça da casa X."); the board is flipped when black is to move, so try both orientations
# (the right one highlights the piece). Then try destination squares until the screen texts change
# ("Isso!" or "Esse não": either way the tap-tap move reached the app).
academy_move_by_hint() {
  local rect sq i f r flip fl a b t sel before before_t
  # The board may still be animating in when its texts are already there: look for it for up to 20 s.
  for i in 1 2 3 4 5 6 7 8 9 10; do
    adb exec-out screencap > "$OUT/raw.bin"; rect=$(UI boardpx "$OUT/raw.bin") && break
    rect=""; sleep 2
  done
  [ -n "$rect" ] || { echo "no board on screen (20 s)"; return 1; }
  for i in 1 2 3; do
    wait_tap "Dica" 10 || return 1
    sq=$(UI texts "$OUT/ui.xml" | grep -oE 'casa [a-h][1-8]' | head -1 | cut -d' ' -f2); [ -n "$sq" ] && break
  done
  [ -n "$sq" ] || { echo "hint never named a square"; return 1; }
  before=$(board_digest $rect) || return 1
  # The board is flipped when black is to move, and both orientations can select a piece (the mirrored
  # square often holds a piece too). So try each orientation: select the piece, then try every other
  # square as destination. A move "reached the app" when the board region changes after the selection
  # (piece moved or the wrong move was shown) or the screen texts change ("Isso!" / "Esse não").
  # A piece without legal moves changes nothing, so the wrong orientation just falls through to the next.
  dump; before_t=$(texts_hash)
  for flip in "" flip; do
    a=$(UI squarepx $rect $sq $flip); tap $a; sleep 1
    sel=$(board_digest $rect) || return 1
    [ "$sel" != "$before" ] || { echo "orientation '${flip}': nothing selected on $sq"; continue; }
    echo "board rect: $rect; hint square $sq at $a (flip='${flip}')"
    for f in a b c d e f g h; do for r in 1 2 3 4 5 6 7 8; do
      t=$f$r; [ "$t" = "$sq" ] && continue
      b=$(UI squarepx $rect $t $flip); tap $b; sleep 1
      now=$(board_digest $rect) || return 1
      if [ "$now" != "$sel" ]; then
        dump; echo "move $sq-$t reached the app (flip='${flip}')"; UI texts "$OUT/ui.xml" | grep -E 'Isso|Esse'; return 0
      fi
      dump; [ "$before_t" != "$(texts_hash)" ] && { echo "move $sq-$t changed the texts (flip='${flip}')"; return 0; }
    done; done
    echo "orientation '${flip}': no destination moved the piece"; tap $a; sleep 1 # deselect
  done
  echo "no destination square changed the screen"; return 1
}
# After the free-play move the engine must answer: only the board region is compared, against the
# state right after our own move (taken in move()).
reply_after_move() {
  [ -n "${BOARD_RECT:-}" ] || { echo "no board region (move failed)"; return 1; }
  # Compare with the board right after our own move (MOVE_DIGEST): on a slow runner the reply can land before this runs.
  # The Stockfish net downloads on first use ("A rede ... ainda não foi baixada"): up to 90 s for the reply.
  local base="${MOVE_DIGEST:-}" now i; [ -n "$base" ] || { base=$(board_digest $BOARD_RECT) || return 1; }
  now=$(board_digest $BOARD_RECT) || return 1; [ "$now" != "$base" ] && return 0
  for i in $(seq 1 45); do
    sleep 2; now=$(board_digest $BOARD_RECT) || return 1
    [ "$now" != "$base" ] && return 0
  done
  dump; UI texts "$OUT/ui.xml" | grep -i "rede" | head -3
  return 1
}

# One video per scenario. Screenrecord is capped at 180 s per file: record in segments until stopped.
rec_start() {
  rm -f "$OUT/.stop"
  ( i=0; while [ ! -e "$OUT/.stop" ]; do
      adb shell screenrecord --size 720x1600 --bit-rate 4M --time-limit 170 "/sdcard/$1-$i.mp4"; i=$((i + 1)); done ) &
  REC=$!
}
rec_stop() {
  touch "$OUT/.stop"; adb shell pkill -2 screenrecord 2>/dev/null; wait "$REC" 2>/dev/null; sleep 1
  local f
  for f in $(adb shell ls /sdcard/ | tr -d '\r' | grep "^$1-[0-9]*\.mp4$"); do
    adb pull -q "/sdcard/$f" "$OUT/video/$f"; adb shell rm -f "/sdcard/$f"
  done
}
adb logcat -c; adb logcat -v time > "$OUT/logcat.txt" &
LOG=$!

# The "Viewing full screen" hint hides the app tree from uiautomator.
adb shell settings put secure immersive_mode_confirmations confirmed
# Let the freshly booted system settle (launcher ANRs on first boot).
adb shell settings put global window_animation_scale 0; adb shell settings put global transition_animation_scale 0
adb shell settings put global animator_duration_scale 0
# A slow runner leaves minutes without a tap (dumps take up to 30 s each) and the screen went black mid-scenario (#568): keep it on.
# The Google app (googlequicksearchbox) ANRs on the loaded runner and freezes the launcher (run 44941382266): disable it.
adb shell pm disable-user --user 0 com.google.android.googlequicksearchbox || true
adb shell svc power stayawake true || true; adb shell settings put system screen_off_timeout 1800000 || true
adb shell input keyevent KEYCODE_HOME; sleep 30

# Scenarios are independent: each one wipes the app data and starts at its own point, so a failure in one
# never moves into the next. Debug builds only: chesstier-debug://open/<target> plus the skipWelcome extra.
# Cold start on a loaded runner can end in an ANR; with hide_error_dialogs the system then kills the app and the
# launcher stays on top (menus/collectibles/settings, run 44930071932). Launch, let it settle, relaunch if it died.
app_on_top() { adb shell dumpsys activity activities 2>/dev/null | grep -m1 -E 'topResumedActivity' | grep -q chesstier.app; }
# A killed cold start may leave a half-downloaded pack: start again from the same clean state the scenario began with.
relaunch_clean() { adb shell am force-stop chesstier.app; adb shell pm clear chesstier.app >/dev/null; sleep 3; }
launch_app() { # launch_app <launcher | target>
  local try
  for try in 1 2 3; do
    if [ "$1" = launcher ]; then adb shell monkey -p chesstier.app -c android.intent.category.LAUNCHER 1
    else adb shell am start -W -a android.intent.action.VIEW -c android.intent.category.BROWSABLE \
      -n chesstier.app/app.chesstier.MainActivity -d "chesstier-debug://open/$1" --ez skipWelcome true; fi
    # The ANR of a loaded cold start lands 25-50 s after the launch: check again once past that window.
    sleep 15; app_on_top || { echo "app not on top after launch $try (ANR kill?); relaunching"; relaunch_clean; continue; }
    sleep 20; app_on_top && return 0
    echo "app killed after launch $try (ANR kill?); relaunching"; relaunch_clean
  done
  return 1
}
# Bird training (#491), following bird-plan.txt (a test keeps that file equal to the shipped pack). The release build has
# no deep link (DebugLaunch is a stub there), so the scenario reaches the ficha through the UI: Academia > Aberturas >
# family A (Flanco e irregulares) > ficha > "Treinar a linha". Every move waits for a text that only the screen waiting for the student
# shows (the board settling after a move hides its texts, #519), so a tap never lands on a board that is still moving.
# Order played: guided; alone with one wrong move on purpose (it feeds "Os difíceis"); the hard one; the alone run again;
# then the pile. Card 1 is turned over with "Pedir ajuda" and comes back after two others: 1 2 3 1 4 5.
BIRD_WRONG=e2e4
wait_tap_exact() { # wait_tap_exact <label> [timeout]: like wait_tap, but the whole text must equal the label
  local end=$(( $(date +%s) + ${2:-20} )) xy
  while [ "$(date +%s)" -lt "$end" ]; do
    dump
    if xy=$(python3 -I "$HERE/uidump.py" exact "$OUT/ui.xml" "$1"); then tap_confirmed $xy; return; fi
    sleep 1
  done
  echo "text not on screen: $1"; return 1
}
bird_to_ficha() {
  wait_tap_exact "Academia" 30 || return 1
  CONFIRM=0 wait_tap "Entendi" 8 || true # first-open sheet of the Academia
  wait_tap "Treine a linha, lance a lance" 30 || return 1 # card Aberturas
  # No typing: the soft keyboard of the emulator garbles `input text` (run 44931497899: "Birdf gt gt ..."). Bird is in family A.
  scroll_tap "Abrir família Flanco" 40 "Abrir família Flanco" || return 1
  scroll_tap "Abertura Bird" 40 "Buscar abertura" || return 1
  scroll_tap "Treinar a linha" 40 "Treinar a linha"
}
bird_intro() { wait_text "Novo treino" 30 && scroll_tap "Começar" 60 "Novo treino"; }
bird_play() { # bird_play <wait-for-text> <uci>: waits for the screen that takes the move, then plays it
  wait_text "$1" 40 || return 1
  move "${2:0:2}" "${2:2:2}"; sleep 1
}
bird_run() { # bird_run <wait-for-text>: the three moves of the line
  local m; for m in $(grep '^run ' "$HERE/bird-plan.txt" | cut -d' ' -f2-); do bird_play "$1" "$m" || return 1; done
}
bird_alone_with_error() { # first move wrong: "Jogar de novo" puts the line back, then the right moves
  local m first=1
  for m in $(grep '^run ' "$HERE/bird-plan.txt" | cut -d' ' -f2-); do
    if [ "$first" = 1 ]; then
      first=0
      bird_play "Sua vez" "$BIRD_WRONG" || return 1
      # #589: the explanation sends the position back by itself after a few seconds, and a slow dump can miss the button:
      # tap it when it is still there, otherwise the posição voltou on its own. Either way the line must be at move 1 again
      # (the right moves below only work from the start position, so a position that did not come back fails them).
      wait_tap "Jogar de novo" 8 || true
      wait_text "LANCE 1 DE 3" 40 || return 1
    fi
    bird_play "Sua vez" "$m" || return 1
  done
}
bird_hardest() { # the position that caught the student: "Ver dica", then the line's move
  wait_text "Os difíceis" 60 || return 1
  wait_tap "Ver dica" 20 || return 1
  move "$(grep '^run ' "$HERE/bird-plan.txt" | cut -d' ' -f2 | cut -c1-2)" "$(grep '^run ' "$HERE/bird-plan.txt" | cut -d' ' -f2 | cut -c3-4)"
}
bird_card() { # bird_card <uci> [help]: waits for the card on the table, optionally turns it over, plays its move
  wait_text "E agora, o que você joga" 30 || return 1
  if [ "${2:-}" = help ]; then wait_tap "Pedir ajuda" 10 || return 1; wait_text "Por que" 10 || return 1; fi # the flipped card; its "Agora jogue esse lance" strip is below the fold, out of the dump
  move "${1:0:2}" "${1:2:2}"; sleep 1
}
bird_pile() {
  local plan c; plan=($(grep '^card ' "$HERE/bird-plan.txt" | cut -d' ' -f2))
  # 1 (with help, it comes back after two others), 2, 3, 1 again, 4, 5
  for c in 0:help 1: 2: 0: 3: 4:; do bird_card "${plan[${c%%:*}]}" "${c##*:}" || return 1; done
}
# Artifact storage can be unavailable: the diagnosis goes to the step log. The crash buffer is cleared at the start of
# every scenario, so a FATAL found here belongs to this scenario.
app_alive() {
  local pid crash; sleep 3
  pid=$(adb shell pidof chesstier.app | tr -d '\r'); echo "pidof chesstier.app: '${pid}'"
  crash=$(adb logcat -b crash -d -v brief 2>/dev/null | tail -40)
  if [ -z "$pid" ] || grep -q "FATAL EXCEPTION" <<<"$crash"; then
    echo "app_alive failed: $([ -z "$pid" ] && echo 'process is gone' || echo 'process alive')"
    echo "::group::crash buffer (last 40 lines)"; printf '%s\n' "$crash"; echo "::endgroup::"
    return 1
  fi
}

# The crash buffer is cleared at scenario start (and before a cold motive open), which would hide a crash that
# happened after the last app_alive of the previous scenario. Before any clear, look for a FATAL EXCEPTION of
# chesstier.app: if there is one, the scenario that was running fails and the FATAL is printed.
CUR_SCEN=''; CUR_REQ=0
crash_gate() {
  local crash; [ -n "$CUR_SCEN" ] || return 0
  crash=$(adb logcat -b crash -d -v brief 2>/dev/null)
  grep -A6 "FATAL EXCEPTION" <<<"$crash" | grep -q "Process: chesstier\.app" || return 0
  echo "::group::FATAL EXCEPTION chesstier.app in scenario $CUR_SCEN"
  grep -A25 "FATAL EXCEPTION" <<<"$crash" | head -60
  echo "::endgroup::"
  echo "scenario $CUR_SCEN: FALHOU (FATAL EXCEPTION de chesstier.app no buffer crash)"
  SCEN_ROWS=${SCEN_ROWS/"| $CUR_SCEN | $([ "$CUR_REQ" = 1 ] && echo sim || echo não) | OK |"/"| $CUR_SCEN | $([ "$CUR_REQ" = 1 ] && echo sim || echo não) | FALHOU (FATAL) |"}
  [ "$CUR_REQ" = 1 ] && FAILED=1
  return 0
}
# scenario <name> <required 1|0> <start: launcher | <target>> <body function>
scenario() {
  local name=$1 req=$2 start=$3 body=$4 s=$(date +%s) res=OK
  [ -z "${ONLY:-}" ] || [ "$ONLY" = "$name" ] || return 0
  echo "::group::scenario $name"
  crash_gate # FATAL of the previous scenario, before the buffer is cleared
  CUR_SCEN=$name; CUR_REQ=$req
  SCEN_OK=1; SCEN=$name; rec_start "$name"
  adb shell am force-stop chesstier.app; adb shell pm clear chesstier.app >/dev/null
  adb logcat -b crash -c # an old FATAL (earlier scenario) must not count in app_alive
  adb shell input keyevent KEYCODE_HOME; sleep 8 # let the runner settle: back-to-back cold starts caused ANRs
  MOVE_DIGEST=
  step "$name-start" launch_app "$start"
  wait_tap "Got it" 3 || true
  "$body"
  rec_stop "$name"
  [ "$SCEN_OK" = 1 ] || { res=FALHOU; [ "$req" = 1 ] && FAILED=1; }
  SCEN_ROWS="$SCEN_ROWS| $name | $([ "$req" = 1 ] && echo sim || echo não) | $res | $(( $(date +%s) - s )) |\n"
  echo "::endgroup::"; echo "scenario $name: $res"
}
body_open_app() {
  step welcome scroll_tap "Começar" 90 "Boas-vindas"
  # Optional: the flow may go straight to the home screen after "Começar".
  step choose-board choose_board
  # Already on the home tab after the board picker: the tap changes nothing, so it is not confirmed.
  step home env_confirm0 wait_tap "Início" 30
}
body_lessons() {
  step video-skip skip_video 240
  step presentation wait_text "Começar as lições" 60
  # Lição 1 is "Primeiros passos" (#477): intro, then the first lesson screen.
  step first-steps-intro tap_until "Começar as lições" "Vamos do zero"
  # AC-TUT-12: the tutorial intro does not introduce Sarah again (only the presentation above does).
  step first-steps-no-second-intro assert_no_text "Oi, eu sou a Sarah"
  step first-steps-start wait_tap "Começar do zero" 20
  step first-steps-board wait_text "O tabuleiro" 20
}
# First open of the tutor video with a cleared cache (#476): the screen must not stay black. Samples every 2 s for
# 20 s; every sample is kept as a screenshot and the fraction of near-black pixels goes to the log.
video_not_black() {
  local i d best=1 failed_video=0
  for i in 1 2 3 4 5 6 7 8 9 10; do
    adb exec-out screencap > "$OUT/raw.bin"; d=$(UI dark "$OUT/raw.bin")
    adb exec-out screencap -p > "$OUT/shots/$SCEN/probe-$i.png"
    echo "t=$((i * 2))s dark=$d"
    dump; UI texts "$OUT/ui.xml" | tr '\n' '|'; echo
    python3 -I -c "import sys; sys.exit(not float(sys.argv[1]) < 0.9)" "$d" && best=0
    # Since #509 the film is only in the R2 pack: a dark screen with the loading/error text and "Pular" is the
    # designed state (not the blank black screen of #476), so the player UI on screen also counts.
    python3 -I "$HERE/uidump.py" text "$OUT/ui.xml" "Pular" >/dev/null && best=0
    # ...but the error text is a failure (#476: the manifest was rejected, so the film never downloaded).
    python3 -I "$HERE/uidump.py" text "$OUT/ui.xml" "Não foi possível abrir o vídeo" >/dev/null && { echo "video error screen shown"; failed_video=1; }
    sleep 2
  done
  # The film can need over 20 s to show its first frame on a loaded runner (run 44946640887: "first frame at 20672ms"
  # with the file already downloaded from R2): the player's own log of a first frame counts too.
  adb logcat -d -s IntroVideo:V | grep -q "first frame at" && best=0
  echo "::group::player log"; adb logcat -d -s IntroVideo:V | tail -30; echo "::endgroup::"
  # Download/verification failures say why only in logcat (run 146433327936: the player log was empty): print the pack, network and player lines.
  [ "$failed_video" = 0 ] || {
    echo "::group::why the video failed (pack/network lines)"
    adb logcat -d | grep -iE "IntroVideo|VoicePack|pack|UnknownHost|SSLHandshake|SocketTimeout|okhttp|r2\." | tail -40
    echo "::endgroup::"
    echo "the video could not be opened (download/verification failed)"; return 1
  }
  [ "$best" = 0 ] || { echo "screen stayed black for 20 s"; return 1; }
}
body_video_first_open() {
  step video-first-frame video_not_black
  step video-loading-or-playing skip_video 120
}
body_free_play() {
  step free-start wait_tap "Começar a partida" 90 # slow runner: am start can time out (13 s) and one dump takes up to 30 s
  step free-intro wait_tap "Jogar" 10 # bottom sheet "Contra quem você joga?" (AC-JOG-13); sem o aviso de primeira partida (AC-JOG-11)
  step free-move move e2 e4
  step free-reply reply_after_move
}
body_academy() {
  step academy-exercise wait_text "Posição 1 de" 240 # cold start: the pool of 12 lesson packs is parsed on the first open (GC churn), over 90 s on the runner
  step academy-move academy_move_by_hint
}

# First visit to Academia shows the "Como funciona" dialog (Entendi / Não exibir mais): close it, then check the home.
dismiss_welcome() { CONFIRM=1 wait_tap "Entendi" 6 || true; }
open_academy_tab() {
  CONFIRM=0 tap_expect "Academia" "Entendi" 8 || true
  dismiss_welcome
  wait_text "ESTUDE COM O PORQUÊ" 30
}
# Menus (#507): every step checks a text that only that screen has. Labels come from strings.xml.
body_menus() {
  step home wait_text "Início" 30
  step tab-lessons tap_expect "Lições" "LIÇÕES · 12 ANDARES"
  step tab-jogo-livre tap_expect "Jogo livre" "Começar a partida"
  step tab-academia open_academy_tab
  step tab-colecionaveis tap_expect "Colecionáveis" "SUAS CONQUISTAS"
  step tab-inicio tap_expect "Início" "Oi"
}
# Aula 1 (Primeiros passos): intro video, presentation, then the positions until the lesson is done.
# Step 1 ends with "Continuar"; step 2 (drag the pieces onto the marked squares) has no hint to follow.
lesson_step2() { wait_tap "Continuar" 40 && wait_text "PASSO 2 DE" 40; }
body_lesson1() {
  step video-skip skip_video 240
  step presentation wait_text "Começar as lições" 60
  step lesson-intro tap_expect "Começar as lições" "Começar do zero" 60
  step lesson-start wait_tap "Começar do zero" 20
  step lesson-board wait_text "PASSO 1 DE" 60
  # Step 2 asks to drag pieces onto marked squares (no hint button): reaching it proves the lesson started.
  step lesson-step2 lesson_step2
}
# Academia -> ficha -> Treinar -> the whole Bird line: three runs of the main line (guided, alone, repeat), the five
# cards of the pile ("Carta do monte · Lance N") and the end screen ("Agora é sua!"). #556: the old "pile"/"done" steps
# waited for "4 · FLASHCARDS" and "Linha dominada!", strings no screen uses (the app was fine, the scenario was stale),
# and never played a move. The moves are the ones of training/openings/bird.json, pinned by BirdEmulatorLineTest.
academy_home_ready() { wait_text "Entendi" 30 >/dev/null 2>&1; dismiss_welcome; wait_text "ESTUDE COM O PORQUÊ" 60; }
body_academy_flow() {
  step academy-home academy_home_ready
  step openings tap_expect "Aberturas" "Aberturas" 120
  step family scroll_tap "Abrir família" 30
  step family-open scroll_tap "Abertura Bird" 30 "Abertura Larsen"
  step ficha wait_text "POR QUE EXISTE" 30
  step train-open scroll_tap "Treinar a linha" 40 "POR QUE EXISTE" # button sits below the fold
  step train wait_text "NOVO TREINO" 30 # mode picker: GUIADO / SOZINHO
  step train-start tap_expect "Começar" "FASE 1 · GUIADO" 30
  step run-guided bird_run "FASE 1 · GUIADO"
  step run-alone bird_run "FASE 2 · SOZINHO"
  step run-repeat bird_run "FASE 2 · SOZINHO"
  step pile wait_text "Carta do monte" 60
  step pile-cards bird_cards
  step done wait_text "Agora é sua" 60
}
# One run of the main line: 3 moves. The counter ("Lance n de 3") only exists once the board is at rest again
# (while the replies and the "Fase concluída" settle play, that header is hidden from the accessibility tree), so waiting
# for it is what makes the next move safe to play.
bird_run() { # bird_run <phase label>
  local n sq
  for n in 1 2 3; do
    wait_text "LANCE $n DE 3" 60 || return 1
    [ "$n" != 1 ] || python3 -I "$HERE/uidump.py" text "$OUT/ui.xml" "$1" >/dev/null || { echo "phase not on screen: $1"; return 1; }
    case $n in 1) sq="f2 f4";; 2) sq="g1 f3";; 3) sq="e2 e3";; esac
    move $sq || return 1
  done
}
# The pile asks the student's moves of both lines of the pack in line order: f4, Cf3, e3, Be2, O-O (cards 1 to 5).
# The cards waiting under the one on the table are drawn with their own "Carta do monte · Lance N" label and are in the
# accessibility tree, so "Lance n" alone does not say card n is on top. With no mistakes the cards under it are the
# following ones, so card n is on top when "Lance n" is there and "Lance n-1" (the one that just left) is gone.
card_on_top() { # card_on_top <n>
  local end=$(( $(date +%s) + 60 ))
  EXPECT_NOW="Carta do monte · Lance $1"
  while [ "$(date +%s)" -lt "$end" ]; do
    dump
    python3 -I "$HERE/uidump.py" text "$OUT/ui.xml" "Carta do monte · Lance $1" >/dev/null &&
      { [ "$1" = 1 ] || ! python3 -I "$HERE/uidump.py" text "$OUT/ui.xml" "Carta do monte · Lance $(( $1 - 1 ))" >/dev/null; } && return 0
    sleep 1
  done
  echo "card $1 never on top"; return 1
}
bird_cards() {
  local n sq
  for n in 1 2 3 4 5; do
    card_on_top $n || return 1
    case $n in 1) sq="f2 f4";; 2) sq="g1 f3";; 3) sq="e2 e3";; 4) sq="f1 e2";; 5) sq="e1 g1";; esac
    move $sq || return 1
  done
}
back_once() { adb shell input keyevent KEYCODE_BACK; sleep 2; }
# There is no "resume" button: the Jogo livre tab shows the saved game again. Require the board and no setup screen.
resume_game() {
  CONFIRM=0 wait_tap "Jogo livre" 20 || return 1
  sleep 3; adb exec-out screencap > "$OUT/raw.bin"; EXPECT_NOW='(tabuleiro na tela)'
  UI boardpx "$OUT/raw.bin" >/dev/null || { echo "no board after returning to Jogo livre"; return 1; }
  dump; ! python3 -I "$HERE/uidump.py" text "$OUT/ui.xml" "Começar a partida" >/dev/null || { echo "setup screen instead of the saved game"; return 1; }
}
# Free play: start a game, move, go back, resume.
body_free_resume() {
  step free-start wait_tap "Começar a partida" 20
  step free-intro wait_tap "Jogar" 10 # sheet do adversário (AC-JOG-13)
  step free-move move e2 e4
  step free-back back_once
  step free-resumed resume_game
}
body_collectibles_boards() {
  step collectibles tap_expect "Colecionáveis" "SUAS CONQUISTAS" 30
  step boards scroll_tap "Abrir tabuleiros dos tutores" 30
  step boards-screen wait_text "Os 12 tabuleiros dos tutores" 20
}
body_settings() {
  step home wait_text "Início" 30
  step settings tap_expect "Menu" "Ajustes do jogo" 20
}
body_bird() {
  step bird-welcome scroll_tap "Começar" 90 "Boas-vindas"
  step bird-board choose_board
  step bird-home env_confirm0 wait_tap "Início" 30
  step bird-ficha bird_to_ficha
  step bird-intro bird_intro
  step bird-guided bird_run "Siga a seta"
  step bird-alone bird_alone_with_error
  step bird-hardest bird_hardest
  step bird-repeat bird_run "Sua vez"
  step bird-pile bird_pile
  step bird-done wait_text "Agora é sua" 30
  step bird-continue scroll_tap "Continuar" 30 "Agora é sua"
  step bird-alive app_alive
}
# #547: opening a tactic theme froze the app ("ChessTier não está respondendo"). Every motive of the catalog is
# opened through the debug deep link; the first open is cold (the pool of lesson packs is read then). Needs the
# first position on screen within MOTIVE_OPEN_S, no "ANR in" in logcat, and a main-thread dump (kill -3) taken
# while the pool loads, so the PR shows what the main thread was doing.
# The cold open shares the emulator's two cores with the startup loaders (puzzle bank, opening book), so it gets
# the budget of the academy scenario; the ANR check below is what proves Main stays free. Warm opens: 30 s.
MOTIVE_COLD_S=${MOTIVE_COLD_S:-240}; MOTIVE_OPEN_S=${MOTIVE_OPEN_S:-30}
motive_keys() { grep -oE '[[:space:]]m\("[A-Za-z0-9]+"' "$HERE/../../shared/src/commonMain/kotlin/app/chesstier/academy/tactics/TacticsCatalog.kt" | grep -oE '"[A-Za-z0-9]+"' | tr -d '"'; }
main_thread_dump() { # main_thread_dump <label>: thread dump of the app (needs a userdebug image: adb root)
  local pid; pid=$(adb shell pidof chesstier.app | tr -d '\r'); [ -n "$pid" ] || return 0
  adb root >/dev/null 2>&1; sleep 1
  adb shell kill -3 "$pid"; sleep 2
  echo "::group::main thread ($1)"
  # Thread names plus the app frames of every thread (main and the background workers).
  adb shell 'f=$(ls -t /data/anr/* 2>/dev/null | head -1); [ -n "$f" ] && grep -E "^\"|app\.chesstier|kotlinx" "$f" | cut -c1-180 | head -60' || true
  echo "::endgroup::"
}
open_motive() { # open_motive <key> <cold 1|0>
  local key=$1 cold=$2 s=$(date +%s) took
  [ "$cold" = 1 ] && { crash_gate; adb shell am force-stop chesstier.app; adb logcat -c; }
  adb shell am start -W -a android.intent.action.VIEW -c android.intent.category.BROWSABLE \
    -n chesstier.app/app.chesstier.MainActivity -d "chesstier-debug://open/academy/$key" --ez skipWelcome true >/dev/null
  [ "$cold" = 1 ] && main_thread_dump "$key, 3 s after launch" # best effort, never fails the step
  local limit=$MOTIVE_OPEN_S; [ "$cold" = 1 ] && limit=$MOTIVE_COLD_S
  wait_text "Posição 1 de" "$limit" || { echo "motive $key: first position not shown in ${limit} s"; main_thread_dump "$key, stuck"; return 1; }
  took=$(( $(date +%s) - s )); echo "motive $key opened in ${took} s (cold=$cold)"
  # #601: cold-start marks of the app (ms since the process began), to compare runs.
  [ "$cold" = 1 ] && { echo "::group::startup marks"; adb logcat -d -s ChessTier | grep "Startup " | cut -c1-160; echo "::endgroup::"; }
  if adb logcat -d | grep -E "ANR in chesstier\.app|Application Not Responding.*chesstier\.app" >/dev/null; then
    echo "ANR logged while opening $key"; adb logcat -d | grep -A25 "ANR in chesstier.app" | head -60; return 1
  fi
}
body_tactics_motives() {
  local key first=1
  for key in $(motive_keys); do
    step "motive-$key" open_motive "$key" $first; first=0
  done
}

# #568: after "Isso! Posição resolvida." the app froze ("ChessTier não está respondendo") near "Próxima posição": the
# lesson-pack parse ran on Main on every tap (#547's cause). Treino livre (#569) is seeded with five due mistakes
# (mistake_log.json, via run-as), then five positions are played in a row: the hint names the piece's square, the
# seeded map gives the destination, and "Próxima posição" must show the next board within REVIEW_NEXT_S with no
# "ANR in" in logcat. Main-thread dumps (kill -3) are taken around the first "Próxima posição".
REVIEW_NEXT_S=${REVIEW_NEXT_S:-60}
REVIEW_MOVES=""
seed_review() {
  REVIEW_MOVES=$(python3 -I "$HERE/seed_review.py" "$HERE/mistake_log.json" "$OUT/chesstier.xml") || return 1
  echo "$REVIEW_MOVES"
  adb shell am force-stop chesstier.app
  adb push "$OUT/chesstier.xml" /data/local/tmp/chesstier.xml >/dev/null || return 1
  adb shell "run-as chesstier.app sh -c 'mkdir -p shared_prefs && cp /data/local/tmp/chesstier.xml shared_prefs/chesstier.xml'" || return 1
  adb shell am start -W -a android.intent.action.VIEW -c android.intent.category.BROWSABLE \
    -n chesstier.app/app.chesstier.MainActivity -d "chesstier-debug://open/review" --ez skipWelcome true >/dev/null
}
# The line after a right answer is a Sarah voice line picked from a pool (or "Isso! Posição resolvida."), so it is not a stable
# text. What is stable: the "Próxima posição" button, or the empty state when that was the last position of the queue.
review_solved() {
  local end=$(( $(date +%s) + 20 )) t
  while [ "$(date +%s)" -lt "$end" ]; do
    dump
    for t in "Próxima posição" "Posição resolvida" "Nenhum erro por aqui ainda" "Em dia"; do
      python3 -I "$HERE/uidump.py" text "$OUT/ui.xml" "$t" >/dev/null && return 0
    done
    sleep 1
  done
  echo "position not solved: no \"Próxima posição\" or empty state in 20 s"; return 1
}
review_play_one() { # play the position on screen with its seeded move; ends on "Isso! Posição resolvida."
  local rect sq dst a b i flip before sel
  for i in 1 2 3 4 5 6 7 8 9 10; do
    adb exec-out screencap > "$OUT/raw.bin"; rect=$(UI boardpx "$OUT/raw.bin") && break
    rect=""; sleep 2
  done
  [ -n "$rect" ] || { echo "no board on screen (20 s)"; return 1; }
  for i in 1 2 3; do
    wait_tap "Dica" 15 || return 1
    # The hint ends on "De e2 para e4." (lesson_puzzle_detail_path)
    sq=$(UI texts "$OUT/ui.xml" | grep -oE '^De [a-h][1-8] para' | head -1 | cut -d' ' -f2); [ -n "$sq" ] && break
  done
  [ -n "$sq" ] || { echo "hint never named a square"; return 1; }
  dst=$(echo "$REVIEW_MOVES" | awk -v f="$sq" '$1 == f { print $2 }')
  [ -n "$dst" ] || { echo "square $sq is not one of the seeded positions"; return 1; }
  # White moves in every seeded position (board not flipped); both orientations are tried anyway, like academy_move_by_hint.
  before=$(board_digest $rect) || return 1
  for flip in "" flip; do
    a=$(UI squarepx $rect "$sq" $flip); b=$(UI squarepx $rect "$dst" $flip)
    tap $a; sleep 1
    sel=$(board_digest $rect) || return 1
    [ "$sel" != "$before" ] || { echo "orientation '${flip}': nothing selected on $sq"; continue; }
    echo "playing $sq-$dst (board $rect, flip='${flip}')"
    tap $b
    review_solved && return 0
    tap $a; sleep 1 # wrong orientation moved something else: deselect and try the other
  done
  return 1
}
review_next() { # review_next <n>: tap "Próxima posição"; the next board must come without an ANR
  local s=$(date +%s)
  [ "$1" = 1 ] && main_thread_dump "review, before the first Próxima posição"
  wait_tap "Próxima posição" 30 || return 1
  [ "$1" = 1 ] && main_thread_dump "review, 1 s after the first Próxima posição"
  wait_text "Dica" "$REVIEW_NEXT_S" || { main_thread_dump "review, stuck after Próxima posição $1"; return 1; }
  echo "next position $1 shown in $(( $(date +%s) - s )) s"
  if adb logcat -d | grep -E "ANR in chesstier\.app|Application Not Responding.*chesstier\.app" >/dev/null; then
    echo "ANR logged after Próxima posição $1"; adb logcat -d | grep -A25 "ANR in chesstier.app" | head -60; return 1
  fi
}
body_free_review() {
  step review-seed seed_review
  # #694: Treino livre opens on "Seus erros por tema"; the first position comes after "Revisar tudo (n)".
  step review-all wait_tap "Revisar tudo" 240
  step review-open wait_text "Dica" 60
  local i
  for i in 1 2 3 4 5; do
    step "review-play-$i" review_play_one
    # The fifth answer empties today's queue: it has no next position, only the empty state.
    [ "$i" = 5 ] || step "review-next-$i" review_next "$i"
  done
}

# A loaded runner makes SystemUI/system_server miss the ANR deadline and a dialog covers the app (open-app/home in
# runs 44670033561 and 44675691928); the per-dump "Wait" tap loses to the reopening dialog, so hide them.
adb shell settings put global hide_error_dialogs 1 || true
adb install -r -g "$APK" >/dev/null || { echo "install failed"; FAILED=1; }
scenario video-first-open 1 lessons/1 body_video_first_open
scenario open-app 1 launcher body_open_app
scenario lessons 1 lessons/1 body_lessons
scenario free-play 1 free-play body_free_play
scenario academy 1 academy/fork body_academy
scenario bird-training 1 launcher body_bird
scenario menus 1 home body_menus
scenario lesson1 1 lessons/1 body_lesson1
scenario academy-flow 1 academy body_academy_flow
scenario free-resume 1 free-play body_free_resume
scenario collectibles-boards 1 home body_collectibles_boards
scenario settings 1 home body_settings
scenario tactics-motives 1 home body_tactics_motives
scenario free-review 1 review body_free_review

crash_gate # the last scenario has no next one to check it
kill "$LOG" 2>/dev/null
{ printf '\n| Cenário | Obrigatório | Resultado | Segundos |\n|---|---|---|---|\n'; printf "$SCEN_ROWS"
  printf '\nTotal dos cenários: %d s\n' $(( $(date +%s) - T0 )); } >> "$SUMMARY"
cat "$SUMMARY"
echo "::group::logcat (erros e chesstier.app)"
grep -E 'FATAL|AndroidRuntime|ANR in|chesstier\.app|app\.chesstier|ActivityManager.*(Start|Displayed)' "$OUT/logcat.txt" | tail -80
echo "::endgroup::"
exit $FAILED
