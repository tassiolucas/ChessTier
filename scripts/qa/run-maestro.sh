#!/usr/bin/env bash
# Roteiros Maestro no emulador (livro de aceite): instala o APK debug, roda .maestro/*.yaml, e junta numa só pasta
# os prints (takeScreenshot), o logcat ChessTier/Voice e ChessTier de cada roteiro e um resumo por roteiro.
# Uso: run-maestro.sh -a <apk-debug> [-o out-dir] [--only <roteiro>[,<roteiro>]] [--maestro <caminho>] [--no-install]
#   -a apk          APK debug (os atalhos chesstier-debug:// não existem no release)
#   -o out-dir      pasta de saída (padrão build/qa-maestro/<data>)
#   --only nomes    só esses roteiros (sem .yaml), separados por vírgula
#   --maestro bin   binário do Maestro (env MAESTRO; padrão: o do PATH, senão /work/.home-maestro/.maestro/bin/maestro nas qaboxes)
#   --no-install    não instala (APK já no aparelho)
# Voz: a linha `# voz: <tokens>` de um roteiro liga a checagem do logcat ChessTier/Voice (scripts/qa/voice_check.py; tokens no cabeçalho dele); violação FALHA o roteiro.
# Saída: <out>/<roteiro>/{prints/<nome>.png, logcat.txt, maestro.log, resultado.txt} e <out>/resumo.md. Código 0 se todos passaram.
# Prints: cada `takeScreenshot: <nome>` do roteiro vira prints/<nome>.png (o Maestro os grava em ~/.maestro/tests/<ts>/<roteiro>/ ou em
# --test-output-dir; o runner procura nos dois). O resumo mostra "achados/esperados"; print faltando FALHA o roteiro.
# Diálogo "System UI isn't responding": o runner liga global hide_error_dialogs durante a suíte (nenhum diálogo de ANR/crash cobre a tela) e
# NÃO usa uiautomator (o dump colidia com o UiAutomation do Maestro e gerava um FATAL falso do processo uiautomator). A vigilância é por logcat:
# só "FATAL EXCEPTION" com "Process: chesstier.app," e "ANR in chesstier.app" reprovam; ANR do System UI é só contado.
# O roteiro paisagem-fonte13 roda com rotação TRAVADA em paisagem (accelerometer_rotation 0 + `wm user-rotation lock 1`, conferida esperando a rotação aplicada (dumpsys display ou mRotation do dumpsys window, prazo ROT_WAIT_S=60); o roteiro repete a paisagem com setOrientation, pois o Maestro zera user_rotation) e
# font_scale 1.3; o runner exige prints mais largos que altos e restaura tudo ao fim.
set -u
HERE=$(cd "$(dirname "$0")" && pwd)
ROOT=$(cd "$HERE/../.." && pwd)
PKG=chesstier.app
APK=; OUT=; ONLY=; INSTALL=1
MAESTRO=${MAESTRO:-}
while [ $# -gt 0 ]; do
  case $1 in
    -a) APK=$2; shift 2;; -o) OUT=$2; shift 2;; --only) ONLY=$2; shift 2;; --maestro) MAESTRO=$2; shift 2;;
    --no-install) INSTALL=0; shift;;
    -h|--help) sed -n 2,16p "$0"; exit 0;; *) echo "argumento desconhecido: $1" >&2; exit 2;;
  esac
done
if [ -z "$MAESTRO" ]; then
  if command -v maestro >/dev/null 2>&1; then MAESTRO=$(command -v maestro)
  else MAESTRO=/work/.home-maestro/.maestro/bin/maestro; fi
fi
[ -x "$MAESTRO" ] || { echo "Maestro não encontrado em $MAESTRO (use --maestro ou MAESTRO=)" >&2; exit 2; }
[ "$INSTALL" = 1 ] && { [ -n "$APK" ] && [ -f "$APK" ] || { echo "informe o APK debug com -a (ou --no-install)" >&2; exit 2; }; }
adb get-state >/dev/null 2>&1 || { echo "nenhum emulador/aparelho no adb" >&2; exit 2; }
OUT=${OUT:-$ROOT/build/qa-maestro/$(date +%Y%m%d-%H%M%S)}
mkdir -p "$OUT"
OUT=$(cd "$OUT" && pwd)

if [ "$INSTALL" = 1 ]; then
  adb install -r -g "$APK" >/dev/null || { echo "install falhou" >&2; exit 2; }
fi
# Rede do Stockfish pronta antes do roteiro (#839): sem ela a análise/revisão ao vivo falha e a prova fica sem evidência.
# Não derruba o roteiro (nem todo roteiro usa o motor): o aviso fica em prepara-motor.txt e no stderr. PREP_MOTOR=0 pula.
if [ "${PREP_MOTOR:-1}" != 0 ]; then
  bash "$HERE/prepara-motor.sh" > "$OUT/prepara-motor.txt" 2>&1 || echo "AVISO: prepara-motor.sh falhou (ver $OUT/prepara-motor.txt); análise ao vivo pode ficar sem rede do motor" >&2
fi
# Os atalhos só existem no build debug: sem o filtro do deeplink, o roteiro não chega a lugar nenhum.
adb shell pm dump $PKG 2>/dev/null | grep -q "chesstier-debug" || { echo "este APK não tem o deeplink chesstier-debug (é release?)" >&2; exit 2; }

ORIG_ROT=$(adb shell settings get system accelerometer_rotation | tr -d '\r')
ORIG_FONT=$(adb shell settings get system font_scale | tr -d '\r')
ORIG_HIDE=$(adb shell settings get global hide_error_dialogs | tr -d '\r')
restore() {
  if [ "$ORIG_HIDE" = null ] || [ -z "$ORIG_HIDE" ]; then adb shell settings delete global hide_error_dialogs >/dev/null 2>&1 || true
  else adb shell settings put global hide_error_dialogs "$ORIG_HIDE" >/dev/null 2>&1 || true; fi
  [ "$ORIG_ROT" != null ] && adb shell settings put system accelerometer_rotation "$ORIG_ROT" >/dev/null 2>&1 || true
  adb shell wm user-rotation free >/dev/null 2>&1 || true # destrava a rotação travada pelo roteiro (#791)
  if [ "$ORIG_FONT" = null ]; then adb shell settings delete system font_scale >/dev/null 2>&1 || true
  else adb shell settings put system font_scale "$ORIG_FONT" >/dev/null 2>&1 || true; fi
}
trap restore EXIT

# paisagem-fonte13: rotação travada em paisagem e fonte 1.3x; os demais: retrato e fonte padrão.
set_display() { # set_display <paisagem|retrato> <font_scale>
  adb shell settings put system accelerometer_rotation 0
  # `wm user-rotation lock N` trava a rotação de verdade (como no gate-android.sh, #823): `settings put system user_rotation` era ignorado às vezes (#791).
  if [ "$1" = paisagem ]; then adb shell wm user-rotation lock 1 >/dev/null 2>&1; else adb shell wm user-rotation lock 0 >/dev/null 2>&1; fi
  adb shell settings put system font_scale "$2"
  [ "$1" = paisagem ] || return 0
  # O mRotation do dumpsys window é a rotação da janela em primeiro plano: o launcher fica travado em retrato (mRotation=0 mesmo com user_rotation=1),
  # e um roteiro rodado sozinho começa nele (QA #784: paisagem-fonte13 reprovava aqui com o Maestro 7/7 em paisagem; na suíte o app do roteiro anterior
  # ainda estava na frente e a mesma checagem passava). Por isso o app vai para a frente antes de conferir.
  adb shell monkey -p "$PKG" -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1 || true
  # Espera a rotação APLICADA (não um tempo fixo): sai na primeira consulta que a vê, e só desiste após o prazo ROT_WAIT_S (padrão 60 s, emulador sob carga).
  # Vale a rotação da TELA (dumpsys display: DisplayInfo `rotation 1|3`) ou a da janela em foco (dumpsys window: mRotation 1|3): a janela em foco
  # às vezes ainda mostra 0 (launcher, diálogo) com a tela já em paisagem e o Maestro 7/7 em paisagem (#791, 2 de 3). O dumpsys input do Android 14 não tem SurfaceOrientation.
  # A trava é reafirmada a cada 5 consultas sem sucesso (o `wm user-rotation lock` pode ser engolido logo após o `settings put`).
  local wait=${ROT_WAIT_S:-60} poll=${ROT_POLL_S:-1} t0=$SECONDS i=0
  while :; do
    rotation_applied && return 0
    [ $((SECONDS - t0)) -ge "$wait" ] && break
    i=$((i + 1)); [ $((i % 5)) -eq 0 ] && adb shell wm user-rotation lock 1 >/dev/null 2>&1
    sleep "$poll"
  done
  return 1
}
# A tela (ou a janela em foco) está em paisagem (rotação 1 ou 3)?
rotation_applied() {
  adb shell dumpsys window 2>/dev/null | grep -Eq 'mRotation=[13]( |$)' && return 0
  adb shell dumpsys display 2>/dev/null | grep -Eq 'DisplayInfo\{[^}]*rotation [13],'
}

# Largura > altura de um PNG (cabeçalho IHDR, sem depender de ferramenta externa).
is_landscape_png() { python3 -I -c 'import struct,sys;d=open(sys.argv[1],"rb").read(24);w,h=struct.unpack(">II",d[16:24]);sys.exit(0 if w>h else 1)' "$1" 2>/dev/null; }
# Nomes dos prints que o roteiro promete (takeScreenshot: <nome>), um por linha.
expected_shots() { sed -n 's/^[[:space:]]*-[[:space:]]*takeScreenshot:[[:space:]]*\([^[:space:]#]*\).*/\1/p' "$1"; }
# collect_shots <roteiro.yaml> <pasta-prints> <marca> <test-output-dir>: copia cada print esperado, com o nome do takeScreenshot.
# Procura onde o Maestro grava: --test-output-dir, ~/.maestro/tests/<ts>/ mais novos que <marca> e a pasta de prints.
collect_shots() {
  local yaml=$1 dest=$2 mark=$3 odir=$4 name f found=0
  local roots=("$odir" "$dest") d
  for d in "${HOME:-/root}"/.maestro/tests/*/; do [ -d "$d" ] && [ "$d" -nt "$mark" ] && roots+=("$d"); done
  while IFS= read -r name; do
    [ -n "$name" ] || continue
    [ -f "$dest/$name.png" ] && { found=$((found + 1)); continue; }
    f=$(find "${roots[@]}" -type f -name "*$name*.png" -newer "$mark" 2>/dev/null | head -1)
    if [ -n "$f" ]; then cp "$f" "$dest/$name.png" && found=$((found + 1)); fi
  done < <(expected_shots "$yaml")
  echo "$found"
}

FLOWS=()
for f in "$ROOT"/.maestro/*.yaml; do
  n=$(basename "$f" .yaml)
  if [ -n "$ONLY" ]; then case ",$ONLY," in *",$n,"*) ;; *) continue;; esac; fi
  FLOWS+=("$n")
done
[ ${#FLOWS[@]} -gt 0 ] || { echo "nenhum roteiro em .maestro/ para: ${ONLY:-todos}" >&2; exit 2; }

FAIL=0
printf '# Resumo Maestro\n\nAPK: %s\n\n| Roteiro | Resultado | Prints (achados/esperados) | Linhas ChessTier/Voice | Segundos | ANRs do System UI | Checagem de voz |\n|---|---|---|---|---|---|---|\n' "${APK:-(já instalado)}" > "$OUT/resumo.md"
# --test-output-dir existe nas versões novas do Maestro; sem ele o runner cai no ~/.maestro/tests.
adb shell settings put global hide_error_dialogs 1 >/dev/null 2>&1 || true
OUTDIR_FLAG=; "$MAESTRO" test --help 2>&1 | grep -q -- '--test-output-dir' && OUTDIR_FLAG=1
for n in "${FLOWS[@]}"; do
  dir="$OUT/$n"; mkdir -p "$dir/prints" "$dir/maestro-out"
  rotfail=0
  case $n in paisagem-*) set_display paisagem 1.3 || rotfail=1;; *) set_display retrato 1.0;; esac
  adb logcat -c
  mark="$dir/.inicio"; touch "$mark"; sleep 1
  t0=$(date +%s)
  if [ -n "$OUTDIR_FLAG" ]; then ( cd "$dir/prints" && "$MAESTRO" test --test-output-dir "$dir/maestro-out" "$ROOT/.maestro/$n.yaml" ) > "$dir/maestro.log" 2>&1
  else ( cd "$dir/prints" && "$MAESTRO" test "$ROOT/.maestro/$n.yaml" ) > "$dir/maestro.log" 2>&1; fi
  rc=$?
  secs=$(( $(date +%s) - t0 ))
  adb logcat -d -v time -s 'ChessTier:*' 'ChessTier/Voice:*' 'AndroidRuntime:E' 'ActivityManager:E' > "$dir/logcat.txt" 2>&1
  want=$(expected_shots "$ROOT/.maestro/$n.yaml" | grep -c .)
  shots=$(collect_shots "$ROOT/.maestro/$n.yaml" "$dir/prints" "$mark" "$dir/maestro-out")
  anrs=$(grep -c 'ANR in com.android.systemui' "$dir/logcat.txt")
  appanr=$(grep -c 'ANR in chesstier.app' "$dir/logcat.txt")
  voice=$(grep -c 'ChessTier/Voice' "$dir/logcat.txt")
  crash=$(grep -c 'Process: chesstier\.app,' "$dir/logcat.txt")
  res=PASSOU
  [ $rc -eq 0 ] || res=FALHOU
  # Checagem do log ChessTier/Voice: a linha `# voz: <tokens>` do roteiro diz o que o log tem de provar (scripts/qa/voice_check.py).
  vozres=-
  vtokens=$(sed -n 's/^#[[:space:]]*voz:[[:space:]]*//p' "$ROOT/.maestro/$n.yaml" | head -1)
  if [ -n "$vtokens" ]; then
    if python3 -I "$HERE/voice_check.py" "$dir/logcat.txt" "$vtokens" >> "$dir/maestro.log" 2>&1; then vozres=OK
    else vozres=FALHOU; res=FALHOU; fi
  fi
  [ "$crash" -eq 0 ] || { res=FALHOU; echo "crash de chesstier.app no logcat (FATAL EXCEPTION)" >> "$dir/maestro.log"; }
  [ "$appanr" -eq 0 ] || { res=FALHOU; echo "ANR de chesstier.app no logcat" >> "$dir/maestro.log"; }
  [ "$rotfail" -eq 0 ] || { res=FALHOU; echo "rotação em paisagem não aplicou (dumpsys window sem mRotation 1/3)" >> "$dir/maestro.log"; }
  case $n in paisagem-*) for png in "$dir"/prints/*.png; do [ -f "$png" ] && ! is_landscape_png "$png" && { res=FALHOU; echo "print em retrato: $png (paisagem exige largura > altura)" >> "$dir/maestro.log"; }; done;; esac
  [ "$shots" -eq "$want" ] && [ "$want" -gt 0 ] || { res=FALHOU; echo "prints: $shots de $want esperados" >> "$dir/maestro.log"; }
  [ "$res" = PASSOU ] || FAIL=1
  printf '%s\nroteiro=%s\nprints=%s\nesperados=%s\nvoice=%s\nsegundos=%s\nanrs=%s\nvoz=%s\n' "$res" "$n" "$shots" "$want" "$voice" "$secs" "$anrs" "$vozres" > "$dir/resultado.txt"
  printf '| %s | %s | %s/%s | %s | %s | %s | %s |\n' "$n" "$res" "$shots" "$want" "$voice" "$secs" "$anrs" "$vozres" >> "$OUT/resumo.md"
  echo "$n: $res ($shots/$want prints, $secs s)"
done
echo "saída: $OUT (resumo.md)"
exit $FAIL
