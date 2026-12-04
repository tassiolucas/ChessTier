#!/usr/bin/env bash
# Regressivo no emulador (qabox-reg): percorre docs/qa/mapa-de-telas.json num emulador local (adb), tira um
# print de cada tela, grava um vídeo por fluxo, detecta crash/ANR e gera report.md/report.html com o print
# ao lado da referência aprovada. Só debug (usa o deeplink chesstier-debug://open/<alvo>, ver LaunchTarget).
# Uso: walk.sh [-a apk] [-o out-dir] [-m mapa.json] [--only <id>] [--screen-timeout s] [--total-timeout s]
#              [--retry-wait s] [--list] [--validate]
#   --screen-timeout s  limite de cada tela (por tentativa), em segundos (env WALK_SCREEN_S, padrão 300)
#   --total-timeout s   limite do walk inteiro (env WALK_TOTAL_S, padrão 0 = sem limite); as telas que sobrarem
#                       ficam NAO-RODOU e o walk reprova. Sem limite fixo: dimensione por telas x cold start.
#   --retry-wait s      espera antes de repetir uma tela com ANR no cold start (env WALK_RETRY_WAIT, padrão 20)
# Saída: 0 se nenhuma tela caiu (FALHOU/CRASH/ANR); telas manuais ficam como MANUAL. ANR no cold start é
# repetido uma vez; se passar na 2ª, a tela fica OK com o ANR registrado na nota ("[ANR recuperado]").
set -u
HERE=$(cd "$(dirname "$0")" && pwd)
ROOT=$(cd "$HERE/../.." && pwd)
MAP=$ROOT/docs/qa/mapa-de-telas.json; OUT=; APK=; ONLY=; MODE=walk
SCREEN_S=${WALK_SCREEN_S:-300}; TOTAL_S=${WALK_TOTAL_S:-0}; RETRY_WAIT=${WALK_RETRY_WAIT:-20}
while [ $# -gt 0 ]; do
  case $1 in
    -a) APK=$2; shift 2;; -o) OUT=$2; shift 2;; -m) MAP=$2; shift 2;; --only) ONLY=$2; shift 2;;
    --screen-timeout) SCREEN_S=$2; shift 2;; --total-timeout) TOTAL_S=$2; shift 2;; --retry-wait) RETRY_WAIT=$2; shift 2;;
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
SETTLE=${WALK_SETTLE:-3}; EXPECT_S=${WALK_EXPECT_S:-30}; ESPERA_MAX=${WALK_ESPERA_MAX:-600}
for v in SCREEN_S TOTAL_S RETRY_WAIT; do case ${!v} in ''|*[!0-9]*) echo "$v inválido: ${!v} (segundos, inteiro)" >&2; exit 2;; esac; done
[ "$SCREEN_S" -gt 0 ] || { echo "SCREEN_S precisa ser > 0" >&2; exit 2; }
APP_LABEL=${WALK_APP_LABEL:-ChessTier}  # nome que aparece nos diálogos "<app> isn't responding" / "keeps stopping"
mkdir -p "$OUT/shots" "$OUT/video"
RES="$OUT/results.tsv"; : > "$RES"
MAPPY validate "$MAP" "$ROOT" || { echo "mapa inválido" >&2; exit 2; }

dump() { # até 3 tentativas: o uiautomator às vezes deixa o ui.xml vazio; sem dump válido, um stub (nada é achado)
  local i
  for i in 1 2 3; do
    rm -f "$OUT/ui.xml"; adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1
    timeout 30 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    adb pull -q /sdcard/ui.xml "$OUT/ui.xml" 2>/dev/null && UI valid "$OUT/ui.xml" 2>/dev/null && return 0
    sleep 1
  done
  echo '<hierarchy rotation="0"/>' > "$OUT/ui.xml"; return 1
}
has_text() { UI text "$OUT/ui.xml" "$1" >/dev/null; }
tap_text() { local xy; xy=$(UI text "$OUT/ui.xml" "$1") && adb shell input tap $xy; }
now() { date +%s; }
SCREEN_END=0; TOTAL_END=0; [ "$TOTAL_S" -gt 0 ] && TOTAL_END=$(( $(now) + TOTAL_S ))
cap_end() { # cap_end <epoch>: limita ao fim da tela (e do walk, se houver limite total)
  local e=$1; [ "$SCREEN_END" -gt 0 ] && [ "$e" -gt "$SCREEN_END" ] && e=$SCREEN_END; echo "$e"; }
timed_out() { [ "$SCREEN_END" -gt 0 ] && [ "$(now)" -ge "$SCREEN_END" ]; }
# Diálogo do sistema sobre o app (ANR ou "parou"): sem sentido seguir esperando texto da tela.
dialog_up() { local t
  for t in "$APP_LABEL isn't responding" "$APP_LABEL isn’t responding" "$APP_LABEL keeps stopping" "$APP_LABEL has stopped" \
           "$APP_LABEL não está respondendo" "$APP_LABEL parou"; do has_text "$t" && return 0; done; return 1; }
wait_text() { local end; end=$(cap_end $(( $(now) + ${2:-$EXPECT_S} )))
  while [ "$(now)" -lt "$end" ]; do dump; has_text "$1" && return 0; dialog_up && return 1; sleep 1; done; return 1; }
tap_exact() { local xy; xy=$(UI exact "$OUT/ui.xml" "$1") && adb shell input tap $xy; }
wait_gone() { local end; end=$(cap_end $(( $(now) + ${2:-10} ))) # espera o texto sumir da tela
  while [ "$(now)" -lt "$end" ]; do dump; dialog_up && return 1; has_text "$1" || return 0; sleep 1; done; return 1; }
wait_any() { local end t; end=$(cap_end $(( $(now) + ${1:-$EXPECT_S} ))); shift # espera qualquer um dos textos
  while [ "$(now)" -lt "$end" ]; do dump; for t in "$@"; do has_text "$t" && return 0; done; dialog_up && return 1; sleep 1; done; return 1; }
# Rola a lista até o texto aparecer (nunca toque por coordenada fixa): primeiro para o topo, depois para o fim.
SW=; SH=
screen_size() { [ -n "$SW" ] && return 0
  local wh; wh=$(adb shell wm size 2>/dev/null | tr -d '\r' | grep -oE '[0-9]+x[0-9]+' | tail -1)
  SW=${wh%x*}; SH=${wh#*x}; [ -n "$SW" ] && [ -n "$SH" ] || { SW=1080; SH=2400; }; }
# O Compose mantém no ui.xml a linha parcialmente à mostra na borda: achar o texto não basta, o centro tem de estar
# na área tocável (senão o toque cai na borda/barra do sistema e a tela não muda).
visible_text() { local xy; xy=$(UI text "$OUT/ui.xml" "$1") || return 1
  local y=${xy#* }; [ "$y" -ge $((SH * 8 / 100)) ] && [ "$y" -le $((SH * 88 / 100)) ]; }
scroll_to_text() { # scroll_to_text <texto> [máx. de rolagens por sentido]
  local max=${2:-12} dir i prev cur x y1 y2
  screen_size; x=$((SW / 2))
  dump; visible_text "$1" && return 0
  for dir in top bottom; do
    if [ $dir = top ]; then y1=$((SH * 30 / 100)); y2=$((SH * 75 / 100)); else y1=$((SH * 75 / 100)); y2=$((SH * 30 / 100)); fi
    prev=
    for i in $(seq "$max"); do
      timed_out && return 1
      adb shell input swipe $x $y1 $x $y2 300; sleep 1; dump; visible_text "$1" && return 0
      cur=$(md5sum < "$OUT/ui.xml"); [ "$cur" = "$prev" ] && break; prev=$cur  # a lista parou de andar: chegou na ponta
    done
  done
  return 1; }
# O tabuleiro do jogo livre é um Canvas (sem nós): acha-se pelas cores no screencap. Sem tabuleiro, falha sem tocar.
board_move() { # board_move <de> <para>
  local rect a b
  adb exec-out screencap > "$OUT/raw.bin"; rect=$(UI boardpx "$OUT/raw.bin") || { echo "sem tabuleiro na tela" >&2; return 1; }
  a=$(UI squarepx $rect "$1") && b=$(UI squarepx $rect "$2") || return 1
  adb shell input tap $a; sleep 1; adb shell input tap $b
}
wait_tap() { wait_text "$1" "${2:-$EXPECT_S}" && tap_text "$1"; }
launch() { # launch <alvo|launcher>
  adb shell am force-stop $PKG; adb shell pm clear $PKG >/dev/null
  adb shell input keyevent KEYCODE_HOME; sleep 1
  if [ "$1" = launcher ]; then adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1
  else adb shell am start -W -a android.intent.action.VIEW -c android.intent.category.BROWSABLE \
    -n $PKG/app.chesstier.MainActivity -d "chesstier-debug://open/$1" --ez skipWelcome true >/dev/null; fi
}
# Fluxos com passos além de abrir a tela (funções flow_<id>); o resto só abre, espera e fotografa.
flow_welcome() { wait_text "Boas-vindas" 60; }
# #792: "Começar a partida" abre a sheet "Contra quem você joga?" (motor já escolhido); "Jogar" começa a partida.
flow_free_match() { wait_tap "Começar a partida" "${FLOW_S:-60}" || { echo "sem 'Começar a partida'" >&2; return 1; }
  wait_text "Contra quem você joga?" 30 || { echo "a sheet 'Contra quem você joga?' não abriu" >&2; return 1; }
  tap_exact "Jogar" || { echo "sem o botão 'Jogar' da sheet" >&2; return 1; }
  wait_any 30 "Primeira partida" "Sem lances ainda" || { echo "a partida não abriu" >&2; return 1; }
  has_text "Primeira partida" && { tap_exact "Começar"; wait_text "Sem lances ainda" 30 || { echo "a partida não abriu" >&2; return 1; }; }
  board_move e2 e4 || return 1
  wait_gone "Sem lances ainda" 15 || { echo "o lance e2-e4 não aconteceu (histórico segue vazio)" >&2; return 1; }; }
# A Lição 1 fica bloqueada até concluir "Primeiros passos" (#527): tocar nela não abre nada. A primeira linha da trilha é
# "Primeiros passos", no fim da lista; só a linha atual tem o botão "Jogar", e ele abre a intro "Vamos do zero." (uma fala só, sem se apresentar de novo: AC-TUT-12).
FIRST_STEPS_TITLE="Primeiros passos"
# O "Pular" do vídeo da Sarah é transparente e só existe na tela depois de um toque (#638): toca no centro até ele
# aparecer no ui.xml. Os controles somem sozinhos em ~3s, então a conferência é esta mesma (o expect não repete o dump,
# senão o "Pular" já sumiu: #661 achava e perdia). Tenta até o fim da espera da tela (o pacote do vídeo pode baixar
# por minutos): sem o toque o vídeo só mostra o "Pular" durante o carregamento. Retorna 0 = "Pular" visto agora.
reveal_flow_intro_video() { screen_size; local end
  end=$(cap_end $(( $(now) + $([ "${espera:-0}" -gt 0 ] && echo "$((espera < ESPERA_MAX ? espera : ESPERA_MAX))" || echo "$EXPECT_S") )))
  while [ "$(now)" -lt "$end" ]; do
    dump; has_text "Pular" && return 0
    dialog_up && return 1
    adb shell input tap $((SW / 2)) $((SH / 2)); sleep 1
  done; return 1; }
flow_play_lesson() { wait_text "Rua dos Gatos" "${FLOW_S:-30}" || return 1
  scroll_to_text "$FIRST_STEPS_TITLE" || { echo "'$FIRST_STEPS_TITLE' não apareceu na trilha mesmo rolando" >&2; return 1; }
  tap_exact "Jogar" || { echo "sem o botão 'Jogar' em '$FIRST_STEPS_TITLE' (ui.xml guardado em lesson-open.ui.xml)" >&2; cp "$OUT/ui.xml" "$OUT/lesson-open.ui.xml" 2>/dev/null; return 1; }
  wait_text "Vamos do zero" 30 \
    || { echo "a intro 'Vamos do zero.' não abriu (ui.xml guardado em lesson-open.ui.xml)" >&2; cp "$OUT/ui.xml" "$OUT/lesson-open.ui.xml" 2>/dev/null; return 1; }
  # AC-TUT-12: a abertura do tutorial do zero não repete a apresentação da Sarah (só o banner do submapa se apresenta).
  dump; has_text "Eu sou a Sarah" && { echo "AC-TUT-12: a intro do tutorial repete a apresentação da Sarah" >&2; cp "$OUT/ui.xml" "$OUT/lesson-open.ui.xml" 2>/dev/null; return 1; }
  [ "${WALK_LESSON1_AFTER_SKIP:-1}" = 0 ] || flow_lesson1_after_skip; }
# AC-TUT-12 (QA do #802): pulados os Primeiros passos, abrir a Lição 1 não mostra o banner "Oi! Eu sou a Sarah…": pular → Lição 1 → voltar → Lição 1.
# O estado "pulou" vem da semente firstSteps=1 (mesmo LessonProgress de "Já sei jogar"; a semente só vale na partida do processo, por isso relança).
flow_lesson1_after_skip() { local vez
  launch "lessons/trail?firstSteps=1"
  for vez in 1 2; do
    wait_text "Rua dos Gatos" "${FLOW_S:-30}" || { echo "AC-TUT-12: a trilha não abriu (abertura $vez da Lição 1)" >&2; return 1; }
    tap_exact "Jogar" || { echo "AC-TUT-12: sem o botão 'Jogar' da Lição 1 (abertura $vez)" >&2; return 1; }
    sleep 3; dump
    has_text "Eu sou a Sarah" && { echo "AC-TUT-12: a Lição 1 mostrou a apresentação da Sarah na abertura $vez (ui.xml guardado em lesson1-$vez.ui.xml)" >&2; cp "$OUT/ui.xml" "$OUT/lesson1-$vez.ui.xml" 2>/dev/null; return 1; }
    has_text "Rua dos Gatos" && { echo "AC-TUT-12: tocar 'Jogar' não abriu a Lição 1 (abertura $vez)" >&2; return 1; }
    adb shell input keyevent KEYCODE_BACK; sleep 1
  done
  return 0; }
# crash/ANR do chesstier.app desde o logcat -c do início da tela. Só conta o nosso processo: o "FATAL EXCEPTION" de
# outro (ex.: o próprio uiautomator dump) e o "ANR in" de outro app não reprovam a tela.
PKG_RE=${PKG//./\\.}
health() {
  local crash anr pid
  crash=$(adb logcat -b crash -d 2>/dev/null | awk -v p="Process: $PKG," '
    /FATAL EXCEPTION/ { f = 4; l = $0; sub(/^.*FATAL EXCEPTION/, "FATAL EXCEPTION", l); next }
    f > 0 { f--; if (index($0, p)) { print l " (" p ")"; f = 0; n++; if (n >= 3) exit } }')
  anr=$(adb logcat -d 2>/dev/null | grep -E "ANR in $PKG_RE([^.A-Za-z0-9_]|$)" | head -2)
  dump; dialog_up && anr="${anr:-diálogo de ANR/parou do $APP_LABEL na tela}"
  [ -n "$crash" ] && { echo "CRASH	$crash"; return; }
  [ -n "$anr" ] && { echo "ANR	$anr"; return; }
  pid=$(adb shell pidof "$PKG" 2>/dev/null | tr -d '\r')
  [ -z "$pid" ] && { echo "CRASH	processo $PKG morreu (sem FATAL EXCEPTION do app no logcat; ver logcat-<tela>.txt)"; return; }
  echo "OK	"
}
[ -n "$APK" ] && { adb install -r -g "$APK" >/dev/null || { echo "install falhou" >&2; exit 2; }; }
# Rede do Stockfish pronta antes do roteiro (#839): sem ela a análise/revisão ao vivo falha e a prova fica sem evidência.
# Não derruba o roteiro (nem todo roteiro usa o motor): o aviso fica em prepara-motor.txt e no stderr. PREP_MOTOR=0 pula.
if [ "${PREP_MOTOR:-1}" != 0 ]; then
  bash "$HERE/prepara-motor.sh" > "$OUT/prepara-motor.txt" 2>&1 || echo "AVISO: prepara-motor.sh falhou (ver $OUT/prepara-motor.txt); análise ao vivo pode ficar sem rede do motor" >&2
fi
# Restaura no fim (trap): animações e hide_error_dialogs voltam ao valor de antes, mesmo com erro ou Ctrl-C.
SAVED=
save_setting() { SAVED="$SAVED$1 $2 $(adb shell settings get "$1" "$2" 2>/dev/null | tr -d '\r')"$'\n'; }
restore_settings() { local ns key val
  while read -r ns key val; do [ -n "$key" ] || continue
    if [ -z "$val" ] || [ "$val" = null ]; then adb shell settings delete "$ns" "$key" >/dev/null 2>&1
    else adb shell settings put "$ns" "$key" "$val" >/dev/null 2>&1; fi
  done <<< "$SAVED"; SAVED=; }
cleanup() { restore_settings; adb shell pkill -2 screenrecord >/dev/null 2>&1 || true; }
trap cleanup EXIT; trap 'exit 130' INT TERM
for k in immersive_mode_confirmations; do save_setting secure $k; done
for k in hide_error_dialogs window_animation_scale transition_animation_scale animator_duration_scale; do save_setting global $k; done
adb shell settings put secure immersive_mode_confirmations confirmed
# Diálogos de ANR/crash ficam visíveis (WALK_HIDE_DIALOGS=1 os esconde): é o print do diálogo que prova a falha.
adb shell settings put global hide_error_dialogs "${WALK_HIDE_DIALOGS:-0}" || true
for s in window_animation_scale transition_animation_scale animator_duration_scale; do adb shell settings put global $s 0; done

shoot() { adb exec-out screencap -p > "$OUT/shots/$1.png"; }
# Uma tentativa da tela: abre, espera o expect, roda o fluxo, checa saúde e tira o print (o diálogo, se houver).
# Define status/note e cold_anr (1 = o app tomou ANR/caiu ainda na abertura, antes do fluxo).
attempt() {
  SCREEN_END=$(( $(now) + SCREEN_S )); [ "$TOTAL_END" -gt 0 ] && [ "$SCREEN_END" -gt "$TOTAL_END" ] && SCREEN_END=$TOTAL_END
  adb logcat -c; adb logcat -b crash -c 2>/dev/null
  launch "$target"; sleep "$SETTLE"
  status=OK; note=; cold_anr=0
  revealed=0 # telas cujo texto esperado só aparece depois de um toque: o reveal já conferiu, sem novo dump
  declare -F "reveal_$fn" >/dev/null && "reveal_$fn" && revealed=1
  if [ "$expect" != "-" ] && [ "$revealed" = 0 ]; then
    IFS='|' read -ra want <<< "$expect"
    for w in "${want[@]}"; do wait_text "$w" "$([ "${espera:-0}" -gt 0 ] && echo "$((espera < ESPERA_MAX ? espera : ESPERA_MAX))" || echo "$EXPECT_S")" || {
      status=FALHOU; note="texto ausente: $w"; has_text "Carregando" && note="$note (ainda 'Carregando…' após ${espera:-$EXPECT_S}s)"
      timed_out && note="$note (limite de ${SCREEN_S}s da tela)"; break; }; done
  fi
  if [ "$status" != OK ]; then # a abertura falhou: foi ANR/queda no cold start?
    h=$(health); [ "${h%%	*}" = ANR ] && cold_anr=1
  fi
  flow_ran=0
  if [ "$status" = OK ] && declare -F "$fn" >/dev/null; then flow_ran=1; "$fn" || { status=FALHOU; note="fluxo $fn falhou"; timed_out && note="$note (limite de ${SCREEN_S}s da tela)"; }; fi
  sleep 1; h=$(health); hs=${h%%	*}; hn=${h#*	}
  shoot "$id"  # depois da saúde: com o diálogo de ANR/crash na tela, o print é o diálogo, não o launcher
  if [ "$hs" != OK ]; then
    [ "$hs" = ANR ] && [ "$flow_ran" = 0 ] && cold_anr=1  # ANR sem ter chegado ao fluxo = cold start
    status=$hs; note=$hn; adb logcat -d > "$OUT/logcat-$id.txt" 2>/dev/null; cp "$OUT/ui.xml" "$OUT/shots/$id.ui.xml" 2>/dev/null
    foco=$(adb shell dumpsys window 2>/dev/null | grep -m1 mCurrentFocus | tr -d '\r' | sed 's/^ *//'); [ -n "$foco" ] && note="$note [$foco]"
  fi
}

FAILED=0
while IFS=$'\t' read -r -u 3 id dev manual fluxo expect espera ref; do
  echo "== $id ($dev)"
  if [ "$manual" = 1 ]; then printf '%s\tMANUAL\tsem deeplink: ver passos no mapa\n' "$id" >> "$RES"; continue; fi
  if [ "$TOTAL_END" -gt 0 ] && [ "$(now)" -ge "$TOTAL_END" ]; then
    printf '%s\tNAO-RODOU\tlimite total de %ss do walk esgotado antes desta tela\n' "$id" "$TOTAL_S" >> "$RES"; FAILED=1; continue; fi
  adb shell rm -f /sdcard/walk.mp4
  adb shell screenrecord --time-limit 180 /sdcard/walk.mp4 & REC=$!
  target=$dev; [ "$id" = welcome ] && target=launcher
  fn=flow_${id//-/_}
  attempt
  if [ "$status" = ANR ] && [ "$cold_anr" = 1 ]; then # ANR no cold start: espera e repete uma vez, registrando o ANR
    first=$note; cp "$OUT/shots/$id.png" "$OUT/shots/$id.anr1.png"; cp "$OUT/logcat-$id.txt" "$OUT/logcat-$id.anr1.txt" 2>/dev/null
    echo "   ANR no cold start; esperando ${RETRY_WAIT}s e tentando de novo"; sleep "$RETRY_WAIT"
    attempt
    case $status in
      OK) note="[ANR recuperado] ANR no cold start na 1ª tentativa ($first); passou na 2ª após ${RETRY_WAIT}s (print: shots/$id.anr1.png)";;
      ANR) note="ANR nas 2 tentativas. 1ª: $first | 2ª: $note";;
      *) note="ANR no cold start na 1ª tentativa ($first); 2ª tentativa: $note";;
    esac
  fi
  adb shell pkill -2 screenrecord 2>/dev/null; wait "$REC" 2>/dev/null
  [ "$fluxo" = 1 ] && adb pull -q /sdcard/walk.mp4 "$OUT/video/$id.mp4" 2>/dev/null
  printf '%s\t%s\t%s\n' "$id" "$status" "$note" >> "$RES"
  [ "$status" = OK ] || FAILED=1
done 3< <(MAPPY list "$MAP" "$ONLY")

adb logcat -d > "$OUT/logcat.txt" 2>/dev/null
MAPPY report "$MAP" "$RES" "$OUT" "$ROOT" || FAILED=1
cat "$OUT/report.md"; echo "relatório: $OUT/report.html"
exit $FAILED
