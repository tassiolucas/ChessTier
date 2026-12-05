#!/usr/bin/env bash
# Gate de versão no emulador (qabox-reg): só o que é PRÓPRIO do Android (docs/qa/gate-android.md). Fluxo, texto, layout e
# navegação ficam com o desktop (Regressivo). O walk.sh e o run-maestro.sh seguem para investigação manual.
# Uso: gate-android.sh -a <apk-debug> [-o out-dir] [--sha SHA] [--box nome] [--total-timeout s] [--no-clean]
#   -a apk              APK debug (artefato apk-debug do SHA)
#   -o out-dir          pasta de saída (padrão build/qa-gate-android/<data>): resultado.json, resultado.md, shots/, voz/, logcat-sessao.txt
#   --sha SHA           SHA do APK, gravado no resultado.json
#   --total-timeout s   limite do gate inteiro (env GATE_TOTAL_S, padrão 1800 = 30 min); o que sobrar vira nao_testado
#   --no-clean          não desinstala antes (testa atualização por cima)
# Vídeo (#826): a passagem pelas telas principais é gravada (adb screenrecord, ~30 s) em <out>/videos/telas.mp4; o `qa_store.py promo`
# da Play copia essa pasta. Falha ao gravar não reprova o gate (só avisa): o vídeo é material de divulgação, não prova do app.
# Passos: instalar, abrir, telas principais (uma vez), fala gravada da Sarah (log), sair e voltar, girar, processo morto,
# shake do Dev Mode, análise disponível (rede do Stockfish pronta antes de abrir; falha se o analista não sobe), logcat sem FATAL do app e sem ANR. Saída: 0 tudo ok; 1 alguma falha; 3 só nao_testado; 2 uso/ambiente.
set -u
HERE=$(cd "$(dirname "$0")" && pwd)
ROOT=$(cd "$HERE/../.." && pwd)
PKG=chesstier.app; MAP=$ROOT/docs/qa/mapa-de-telas.json
APK=; OUT=; SHA=; BOX=$(hostname 2>/dev/null || echo ?); CLEAN=1; TOTAL_S=${GATE_TOTAL_S:-1800}
EXPECT_S=${GATE_EXPECT_S:-30}; PACK_WAIT_S=${GATE_PACK_WAIT_S:-20}; VOZ_WAIT_S=${GATE_VOZ_WAIT_S:-60}; ANALISE_WAIT_S=${GATE_ANALISE_WAIT_S:-60}
TELAS=${GATE_TELAS:-"home lessons-map trail-sarah academy free-play collectibles progress"}
while [ $# -gt 0 ]; do
  case $1 in
    -a) APK=$2; shift 2;; -o) OUT=$2; shift 2;; --sha) SHA=$2; shift 2;; --box) BOX=$2; shift 2;;
    --total-timeout) TOTAL_S=$2; shift 2;; --no-clean) CLEAN=0; shift;;
    -h|--help) sed -n 2,13p "$0"; exit 0;; *) echo "argumento desconhecido: $1" >&2; exit 2;;
  esac
done
case $TOTAL_S in ''|*[!0-9]*) echo "total-timeout inválido: $TOTAL_S" >&2; exit 2;; esac
[ -n "$APK" ] && [ -f "$APK" ] || { echo "informe o APK debug com -a" >&2; exit 2; }
adb get-state >/dev/null 2>&1 || { echo "nenhum emulador/aparelho no adb" >&2; exit 2; }
# Um gate por emulador: dois clientes adb no mesmo aparelho brigam por tela, rotação e logcat. O lock vale até o processo sair (fd 9).
# GATE_LOCK muda o arquivo (padrão /tmp/gate-emulador.lock); GATE_LOCK_WAIT_S é quanto esperar o outro terminar (padrão 600 s).
LOCK=${GATE_LOCK:-/tmp/gate-emulador.lock}; LOCK_WAIT_S=${GATE_LOCK_WAIT_S:-600}
exec 9>"$LOCK" || { echo "não consegui abrir o lock $LOCK" >&2; exit 2; }
flock -w "$LOCK_WAIT_S" 9 || { echo "outro gate está usando o emulador (lock $LOCK, esperei ${LOCK_WAIT_S} s)" >&2; exit 2; }
OUT=${OUT:-$ROOT/build/qa-gate-android/$(date +%Y%m%d-%H%M%S)}
mkdir -p "$OUT/shots" "$OUT/voz" "$OUT/videos"; OUT=$(cd "$OUT" && pwd)
CASOS=$OUT/casos.tsv; : > "$CASOS"; SESSAO=$OUT/logcat-sessao.txt; : > "$SESSAO"
UI() { python3 -I "$ROOT/scripts/emulator/uidump.py" "$@"; }
now() { date +%s; }
START=$(now); END=$((START + TOTAL_S)); INICIO=$(date -u +%Y-%m-%dT%H:%M:%SZ)

caso() { # caso <id> <ok|falha|nao_testado> <descrição> <evidência> <nota>
  printf '%s\t%s\t%s\t%s\t%s\n' "$1" "$2" "$3" "$4" "$(printf %s "$5" | tr '\t\n' '  ')" >> "$CASOS"; echo "[$2] $1: $3 ${5:+($5)}"; }
sem_tempo() { [ "$(now)" -ge "$END" ]; }
dump() { local i
  for i in 1 2 3; do
    rm -f "$OUT/ui.xml"; adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1
    timeout 30 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    adb pull -q /sdcard/ui.xml "$OUT/ui.xml" 2>/dev/null && UI valid "$OUT/ui.xml" 2>/dev/null && return 0
    sleep 1
  done; echo '<hierarchy rotation="0"/>' > "$OUT/ui.xml"; return 1; }
has_text() { UI text "$OUT/ui.xml" "$1" >/dev/null 2>&1; }
wait_any() { # wait_any <s> <texto>... : espera qualquer um dos textos
  local e=$(( $(now) + $1 )) t; shift
  while [ "$(now)" -lt "$e" ] && ! sem_tempo; do dump; for t in "$@"; do has_text "$t" && return 0; done; sleep 1; done; return 1; }
tap_exact() { local xy; xy=$(UI exact "$OUT/ui.xml" "$1") && adb shell input tap $xy; }
VIDEO_S=${GATE_VIDEO_S:-30}; VIDEO_REMOTO=/sdcard/gate-telas.mp4
video_inicio() { # grava a tela em segundo plano (limite VIDEO_S); video_fim para e puxa o arquivo
  adb shell rm -f $VIDEO_REMOTO >/dev/null 2>&1
  adb shell screenrecord --time-limit "$VIDEO_S" $VIDEO_REMOTO >/dev/null 2>&1 & VIDEO_PID=$!; }
video_fim() { local i
  [ -n "${VIDEO_PID:-}" ] || return 0
  adb shell pkill -2 screenrecord >/dev/null 2>&1   # SIGINT: o screenrecord fecha o mp4 direito
  for i in 1 2 3 4 5 6 7 8 9 10; do [ -n "$(adb shell pidof screenrecord 2>/dev/null | tr -d '\r ')" ] || break; sleep 1; done
  kill "$VIDEO_PID" 2>/dev/null; wait "$VIDEO_PID" 2>/dev/null; VIDEO_PID=
  if adb pull -q $VIDEO_REMOTO "$OUT/videos/telas.mp4" 2>/dev/null && [ -s "$OUT/videos/telas.mp4" ]; then echo "videos/telas.mp4"
  else rm -f "$OUT/videos/telas.mp4"; echo "AVISO: sem vídeo das telas (screenrecord falhou); o promo da Play vai reclamar" >&2; fi
  adb shell rm -f $VIDEO_REMOTO >/dev/null 2>&1; }
shoot() { adb exec-out screencap -p > "$OUT/shots/$1.png" 2>/dev/null; echo "shots/$1.png"; }
pid() { adb shell pidof "$PKG" 2>/dev/null | tr -d '\r' | awk '{print $1}'; }
launcher() { adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1; }
deeplink() { adb shell am start -W -a android.intent.action.VIEW -c android.intent.category.BROWSABLE \
  -n $PKG/app.chesstier.MainActivity -d "'chesstier-debug://open/$1'" --ez skipWelcome true >/dev/null 2>&1; }
snap() { # guarda o logcat desde o último snap na sessão e limpa; copia para $1 se pedido
  adb logcat -b all -d -v time > "$OUT/.snap" 2>/dev/null; adb logcat -b all -c >/dev/null 2>&1; cat "$OUT/.snap" >> "$SESSAO"; [ -n "${1:-}" ] && cp "$OUT/.snap" "$1"; true; }
app_crash() { # FATAL EXCEPTION do nosso processo no log da sessão (o de outro processo não conta)
  awk -v p="Process: $PKG," '/FATAL EXCEPTION/ { f = 4; next } f > 0 { f--; if (index($0, p)) { print "FATAL EXCEPTION (" p ")"; exit } }' "$SESSAO"; }
app_anr() { grep -E "ANR in ${PKG//./\\.}([^.A-Za-z0-9_]|$)" "$SESSAO" | head -1; }

SAVED=
save() { SAVED="$SAVED$1 $2 $(adb shell settings get "$1" "$2" 2>/dev/null | tr -d '\r')"$'\n'; }
cleanup() { local ns key val; adb shell wm user-rotation free >/dev/null 2>&1
  while read -r ns key val; do [ -n "$key" ] || continue
    if [ -z "$val" ] || [ "$val" = null ]; then adb shell settings delete "$ns" "$key" >/dev/null 2>&1
    else adb shell settings put "$ns" "$key" "$val" >/dev/null 2>&1; fi
  done <<< "$SAVED"; SAVED=; adb emu sensor set acceleration 0:9.77622:0.813417 >/dev/null 2>&1 || true; }
trap cleanup EXIT; trap 'exit 130' INT TERM
for k in accelerometer_rotation user_rotation; do save system $k; done
for k in hide_error_dialogs window_animation_scale transition_animation_scale animator_duration_scale; do save global $k; done
save secure immersive_mode_confirmations
adb shell settings put secure immersive_mode_confirmations confirmed
adb shell settings put global hide_error_dialogs 0
for s in window_animation_scale transition_animation_scale animator_duration_scale; do adb shell settings put global $s 0; done
adb shell settings put system accelerometer_rotation 0; adb shell settings put system user_rotation 0
adb logcat -b all -c >/dev/null 2>&1

PARADO=   # motivo que impede os passos seguintes (instalação falhou, app não abriu)
passo() { # passo <id> <descrição>: devolve 1 (e registra nao_testado) se não dá para rodar
  if [ -n "$PARADO" ]; then caso "$1" nao_testado "$2" "" "$PARADO"; return 1; fi
  if sem_tempo; then caso "$1" nao_testado "$2" "" "limite de ${TOTAL_S}s do gate esgotado"; return 1; fi
  return 0; }
viva() { [ -n "$(pid)" ]; }

# 1. instalar
D="Instalação limpa do APK debug (adb install -r -g)"
[ "$CLEAN" = 0 ] && D="Atualização por cima do APK debug (adb install -r -g)"
[ "$CLEAN" = 1 ] && adb uninstall $PKG >/dev/null 2>&1
if sem_tempo; then caso GATE-instalar nao_testado "$D" "" "limite de ${TOTAL_S}s do gate esgotado"; PARADO="limite de ${TOTAL_S}s do gate esgotado"
elif adb install -r -g "$APK" >"$OUT/install.txt" 2>&1 && adb shell pm path $PKG 2>/dev/null | grep -q package:; then
  caso GATE-instalar ok "$D" "install.txt" "API $(adb shell getprop ro.build.version.sdk 2>/dev/null | tr -d '\r')"
else caso GATE-instalar falha "$D" "install.txt" "$(tail -1 "$OUT/install.txt" 2>/dev/null)"; PARADO="instalação falhou"; fi

# 1b. rede do motor pronta ANTES de abrir (#839): copia as redes do Stockfish para o app e marca "Wi-Fi e dados móveis" (GATE_PREP_MOTOR=0 pula)
if [ -z "$PARADO" ] && [ "${GATE_PREP_MOTOR:-1}" = 1 ]; then
  D="Rede do Stockfish copiada para o app e 'Wi-Fi e dados móveis' marcado (prepara-motor.sh)"
  if bash "$HERE/prepara-motor.sh" > "$OUT/prepara-motor.txt" 2>&1; then caso GATE-motor-rede ok "$D" "prepara-motor.txt" ""
  else caso GATE-motor-rede falha "$D" "prepara-motor.txt" "$(grep -E 'PREPARO FALHOU|SEM alcance' "$OUT/prepara-motor.txt" | tail -1)"; fi
fi

# 2. abrir (pelo ícone, como a pessoa abre)
if passo GATE-abrir "Abre pelo ícone e mostra as Boas-vindas"; then
  launcher
  if wait_any 60 "Boas-vindas"; then caso GATE-abrir ok "Abre pelo ícone e mostra as Boas-vindas" "$(shoot 01-abrir)" ""
  else caso GATE-abrir falha "Abre pelo ícone e mostra as Boas-vindas" "$(shoot 01-abrir)" "texto ausente: Boas-vindas (processo vivo: $(viva && echo sim || echo não))"; PARADO="o app não abriu"; fi
fi

# 3. telas principais, uma vez cada (texto esperado vem do mapa de telas: sem lista duplicada)
if passo GATE-telas "Percorre as telas principais uma vez: $TELAS"; then
  falhas=; n=0; evid=; video_inicio
  for t in $TELAS; do
    sem_tempo && { falhas="$falhas $t(sem tempo)"; continue; }
    row=$(python3 -I "$HERE/walkmap.py" list "$MAP" "$t" | head -1)
    if [ -z "$row" ]; then falhas="$falhas $t(fora do mapa)"; continue; fi
    IFS=$'\t' read -r _ dev _ _ expect _ _ <<< "$row"
    deeplink "$dev"; IFS='|' read -ra want <<< "$expect"
    if wait_any "$EXPECT_S" "${want[@]}"; then n=$((n + 1)); evid="$evid$(shoot "02-tela-$t") "
    else falhas="$falhas $t(texto ausente: $expect)"; evid="$evid$(shoot "02-tela-$t") "; fi
    viva || falhas="$falhas $t(processo morreu)"
  done
  v=$(video_fim); [ -n "$v" ] && evid="$evid$v "
  total=$(wc -w <<< "$TELAS" | tr -d ' ')
  if [ -z "$falhas" ]; then caso GATE-telas ok "Percorre as telas principais uma vez" "$evid" "$n/$total telas"
  else caso GATE-telas falha "Percorre as telas principais uma vez" "$evid" "$n/$total OK; falhou:$falhas"; fi
  snap
fi

# 4. fala gravada da Sarah: owner=sarah e motor≠tts no log (a Sarah tem de sair do pacote, baixado do R2)
if ! passo AC-VOZ-01 "Fala gravada da Sarah sem TTS"; then
  for id in AC-VOZ-04 AC-VOZ-06 AC-VOZ-11; do passo $id "Fala gravada da Sarah (log)" >/dev/null; done
else
  sleep "$PACK_WAIT_S"; snap
  # Processo novo: o deeplink empilha uma Activity nova e o onStop tardio da antiga deixa a fila de voz em "segundo plano" (1ª fala motor=texto).
  adb shell am force-stop $PKG >/dev/null 2>&1; sleep 1
  deeplink "free-match?name=Teste&coach=sarah&tutor=sarah&firstSteps=1&games=4&floor=1&oelo=800&color=white&anim=fast"
  wait_any "$EXPECT_S" "Primeira partida" "Sem lances ainda" && { has_text "Primeira partida" && { tap_exact "Começar"; dump; }; }
  e=$(( $(now) + VOZ_WAIT_S )); : > "$OUT/voz/logcat.txt"
  while [ "$(now)" -lt "$e" ]; do
    adb logcat -b all -d -v time > "$OUT/voz/logcat.txt" 2>/dev/null
    grep -q 'fala owner=sarah' "$OUT/voz/logcat.txt" && grep -q ' play ' "$OUT/voz/logcat.txt" && break; sleep 2; done
  sleep 2; adb logcat -b all -d -v time > "$OUT/voz/logcat.txt" 2>/dev/null; snap
  shoot 03-voz-partida >/dev/null
  vc() { python3 -I "$HERE/voice_check.py" "$OUT/voz/logcat.txt" "$1 min-fala-sarah=1 min-play=1" 2>&1 | grep -E 'VOZ FALHOU' | head -2 | tr '\n' ' '; }
  for pair in "AC-VOZ-01|sem-tts-sarah|Nenhuma fala da Sarah pelo TTS (owner=sarah, motor≠tts)" \
              "AC-VOZ-04|primeiras-pack=1 sem-miss|Primeira fala da Sarah com motor=pack e play, sem miss" \
              "AC-VOZ-06|primeira-fala-haspack|Pacote da Sarah já baixado (hasPack=true) na primeira fala" \
              "AC-VOZ-11|primeira-fala-sem-tts|Primeira fala da partida não usa o TTS"; do
    IFS='|' read -r id tok desc <<< "$pair"; r=$(vc "$tok")
    if [ -z "$r" ]; then caso "$id" ok "$desc" "voz/logcat.txt; shots/03-voz-partida.png" "$(grep -c 'fala owner=sarah' "$OUT/voz/logcat.txt") falas da Sarah"
    else caso "$id" falha "$desc" "voz/logcat.txt; shots/03-voz-partida.png" "$r"; fi
  done
  # Volta ao estado dos passos de ciclo de vida: raiz da tarefa pelo ícone (como a pessoa abre) e a partida na tela. Com a raiz em VIEW (deeplink) o ícone empilha
  # uma Activity nova no Início e "mesma tela" falha por artefato do gate, não do app. A fala já foi provada acima.
  adb shell am force-stop $PKG >/dev/null 2>&1; sleep 1; launcher; wait_any 60 "Início" "Boas-vindas"
  deeplink "free-match?name=Teste&coach=sarah&tutor=sarah&firstSteps=1&games=4&floor=1&oelo=800&color=white&anim=fast"
  wait_any "$EXPECT_S" "Primeira partida" "Sem lances ainda" && { has_text "Primeira partida" && { tap_exact "Começar"; dump; }; }
  snap
fi

# 5. sair e voltar (segundo plano): mesmo processo, mesma tela
if passo GATE-sair-e-voltar "Sai para o Início do sistema e volta: mesma tela, mesmo processo"; then
  p0=$(pid); adb shell input keyevent KEYCODE_HOME; sleep 3; launcher
  if wait_any "$EXPECT_S" "Sem lances ainda" && [ "$(pid)" = "$p0" ] && [ -n "$p0" ]; then
    caso GATE-sair-e-voltar ok "Sai para o Início do sistema e volta: mesma tela, mesmo processo" "$(shoot 05-voltou)" "pid $p0"
  else caso GATE-sair-e-voltar falha "Sai para o Início do sistema e volta: mesma tela, mesmo processo" "$(shoot 05-voltou)" "pid antes=$p0 depois=$(pid); 'Sem lances ainda' ${PARADO:-ausente ou processo trocado}"; fi
  snap
fi

# 6. girar a tela (NÃO recria a Activity: configChanges=orientation|screenSize; só a fonte recria): paisagem e volta ao retrato com a partida intacta
if passo GATE-girar "Gira para paisagem e volta: a partida segue na tela, sem queda"; then
  p0=$(pid); ok=1; nota=
  adb shell wm user-rotation lock 1 >/dev/null 2>&1   # trava a rotação (accelerometer_rotation voltava a 1 durante o gate e user_rotation era ignorado)
  rot=0; for _ in $(seq 1 15); do sleep 1; adb shell dumpsys window 2>/dev/null | grep -Eq 'mRotation=[13]( |$)' && { rot=1; break; }; done
  [ "$rot" = 1 ] || { ok=0; nota="a rotação não aplicou em 15 s (mRotation); "
    { for k in accelerometer_rotation user_rotation; do echo "$k=$(adb shell settings get system $k)"; done; adb shell dumpsys window 2>/dev/null | grep -E 'mUserRotation|mRotation=|mCurrentFocus|mFocusedApp|mSupportAutoRotation|mLockedRotation|isKeyguardShowing|mSensorRotation' | cut -c1-200; } > "$OUT/rot-debug.txt" 2>&1; }
  wait_any 20 "Sem lances ainda" || { ok=0; nota="${nota}partida sumiu em paisagem; "; }
  e1=$(shoot 06-paisagem)
  adb shell wm user-rotation lock 0 >/dev/null 2>&1; sleep 3
  wait_any 20 "Sem lances ainda" || { ok=0; nota="${nota}partida sumiu ao voltar ao retrato; "; }
  [ "$(pid)" = "$p0" ] || { ok=0; nota="${nota}o processo morreu ao girar; "; }
  [ "$ok" = 1 ] && caso GATE-girar ok "Gira para paisagem e volta: a partida segue na tela, sem queda" "$e1; $(shoot 06-retrato)" "" \
    || caso GATE-girar falha "Gira para paisagem e volta: a partida segue na tela, sem queda" "$e1" "$nota"
  snap
fi

# 7. processo morto: mata em segundo plano e reabre pelo ícone (restauração)
if passo GATE-processo-morto "Mata o processo e reabre: abre sem queda, com processo novo"; then
  p0=$(pid); adb shell input keyevent KEYCODE_HOME; sleep 2; adb shell am kill $PKG >/dev/null 2>&1; sleep 1; how="am kill"
  if viva; then adb shell am force-stop $PKG >/dev/null 2>&1; how="force-stop (o am kill não matou)"; fi
  sleep 1; launcher
  if wait_any 45 "Sem lances ainda" "Início" "Boas-vindas" && [ -n "$(pid)" ] && [ "$(pid)" != "$p0" ]; then
    caso GATE-processo-morto ok "Mata o processo e reabre: abre sem queda, com processo novo" "$(shoot 07-reaberto)" "$how; pid $p0 -> $(pid)"
  else caso GATE-processo-morto falha "Mata o processo e reabre: abre sem queda, com processo novo" "$(shoot 07-reaberto)" "$how; pid $p0 -> $(pid); tela esperada não apareceu"; fi
  snap
fi

# 8. shake do Dev Mode (sensor). Precisa do console do emulador (adb emu); sem ele não dá para provar: nao_testado.
D="Shake abre 'Ligar o Dev Mode?' e ligar mostra o selo DEV MODE (AC-DEV-01)"
if passo AC-DEV-01 "$D"; then
  if ! adb emu sensor status 2>&1 | grep -qi 'acceleration'; then
    caso AC-DEV-01 nao_testado "$D" "" "sem console do emulador (adb emu sensor): rode no emulador, não em aparelho"
  else
    for v in 0:30:9.81 0:-30:9.81 0:30:9.81 0:-30:9.81 0:30:9.81; do adb emu sensor set acceleration $v >/dev/null 2>&1; sleep 0.3; done
    adb emu sensor set acceleration 0:9.77622:0.813417 >/dev/null 2>&1
    if wait_any 10 "Ligar o Dev Mode?"; then
      e1=$(shoot 08-dev-pergunta); tap_exact "Ligar"
      wait_any 10 "DEV MODE" "Primeira partida" && has_text "Primeira partida" && { tap_exact "Começar"; sleep 1; dump; }   # o Dev Mode abre o andar 12 (Fabiano) e o modal cobre o selo
      if has_text "DEV MODE"; then caso AC-DEV-01 ok "$D" "$e1; $(shoot 08-dev-ligado)" ""; tap_exact "Desligar" || true
      else caso AC-DEV-01 falha "$D" "$e1; $(shoot 08-dev-ligar-falhou)" "ligou mas o selo DEV MODE não apareceu"; tap_exact "Desligar" || true; fi
    else caso AC-DEV-01 falha "$D" "$(shoot 08-dev-pergunta)" "o shake não abriu 'Ligar o Dev Mode?'"; fi
  fi
  snap
fi

# 8b. análise disponível (#839, AC-REV-01): o analista Stockfish roda DURANTE a partida (um lance por vez) e a revisão só espera por ele no fim; abrir a revisão
#     não o dispara (TrainingFacade.catchUpAnalyses / game_over; só o "tentar de novo" da análise indisponível chama o motor depois). A semente `lastGame=1` grava a
#     partida pronta, com lance-chave, e nunca aciona o analista. Por isso o gate joga uma partida de verdade (mate do louco pelo atalho `moves=`, processo novo
#     com a semente na própria URL) e exige no logcat o analista pronto (com as 2 redes só no APK lean, MINR) E ao menos uma `Análise d=`. Depois abre a revisão dessa partida.
D="Análise disponível: partida jogada aciona o Stockfish de análise com as 2 redes e analisa lances (logcat ChessTier/Engine)"
if passo GATE-analise "$D"; then
  adb shell am force-stop $PKG >/dev/null 2>&1; sleep 1
  adb logcat -b all -c >/dev/null 2>&1
  deeplink "free-match?name=Teste&coach=sarah&tutor=sarah&firstSteps=1&games=4&floor=1&oelo=800&color=white&anim=fast&moves=f2f3,e7e5,g2g4,d8h4"
  wait_any "$EXPECT_S" "Primeira partida" "Sem lances ainda" && { has_text "Primeira partida" && { tap_exact "Começar"; dump; }; }
  e=$(( $(now) + ANALISE_WAIT_S )); mkdir -p "$OUT/analise"
  while [ "$(now)" -lt "$e" ]; do
    adb logcat -b all -d -v time > "$OUT/analise/logcat.txt" 2>/dev/null
    grep -qE 'Análise d=|analista sem rede|rede falhou|O motor de análise falhou' "$OUT/analise/logcat.txt" && break; sleep 2; done
  adb logcat -b all -d -v time > "$OUT/analise/logcat.txt" 2>/dev/null
  shoot 09-analise-partida >/dev/null
  # a revisão da partida que acabou de ser salva (processo novo, sem semente: a partida já está no disco)
  adb shell am force-stop $PKG >/dev/null 2>&1; sleep 1
  deeplink "review/last"; wait_any "$EXPECT_S" "Chance de vitória" "Revisão"; snap
  # redes>=2 só vale no Stockfish 'lean' (rede baixada sob demanda); o APK debug com Stockfish completo loga redes=0 e analisa
  if unzip -l "$APK" 2>/dev/null | grep -q 'engines/lean-stockfish'; then MINR=2; else MINR=0; fi
  r=$(python3 -I "$HERE/engine_check.py" check "$OUT/analise/logcat.txt" --min-redes "$MINR")
  if [ $? = 0 ]; then caso GATE-analise ok "$D" "analise/logcat.txt; $(shoot 09-analise)" "$r"
  else caso GATE-analise falha "$D" "analise/logcat.txt; $(shoot 09-analise)" "$r"; fi
fi

# 9. logcat da sessão inteira: sem FATAL do app, sem ANR do app
snap
c=$(app_crash); a=$(app_anr)
if [ -z "$c" ] && [ -z "$a" ]; then caso GATE-logcat ok "Logcat sem FATAL EXCEPTION do app e sem ANR do app" "logcat-sessao.txt" "0 FATAL, 0 ANR do $PKG"
else caso GATE-logcat falha "Logcat sem FATAL EXCEPTION do app e sem ANR do app" "logcat-sessao.txt" "${c:+$c }${a:+$a}"; fi

DUR=$(( $(now) - START ))
python3 -I "$HERE/gate_android.py" report "$CASOS" "$OUT" --sha "$SHA" --box "$BOX" --inicio "$INICIO" --fim "$(date -u +%Y-%m-%dT%H:%M:%SZ)" \
  --apk-bytes "$(stat -c %s "$APK" 2>/dev/null || echo 0)" --carga "$(cut -d' ' -f1 /proc/loadavg 2>/dev/null)" --duracao-s "$DUR"
rc=$?
cat "$OUT/resultado.md"; echo "resultado: $OUT/resultado.json (${DUR}s)"
exit $rc
