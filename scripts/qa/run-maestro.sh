#!/usr/bin/env bash
# Roteiros Maestro no emulador (livro de aceite): instala o APK debug, roda .maestro/*.yaml, e junta numa só pasta
# os prints (takeScreenshot), o logcat ChessTier/Voice e ChessTier de cada roteiro e um resumo por roteiro.
# Uso: run-maestro.sh -a <apk-debug> [-o out-dir] [--only <roteiro>[,<roteiro>]] [--maestro <caminho>] [--no-install]
#   -a apk          APK debug (os atalhos chesstier-debug:// não existem no release)
#   -o out-dir      pasta de saída (padrão build/qa-maestro/<data>)
#   --only nomes    só esses roteiros (sem .yaml), separados por vírgula
#   --maestro bin   binário do Maestro (env MAESTRO; padrão: o do PATH, senão /work/.home-maestro/.maestro/bin/maestro nas qaboxes)
#   --no-install    não instala (APK já no aparelho)
# Saída: <out>/<roteiro>/{prints/<nome>.png, logcat.txt, maestro.log, resultado.txt} e <out>/resumo.md. Código 0 se todos passaram.
# Prints: cada `takeScreenshot: <nome>` do roteiro vira prints/<nome>.png (o Maestro os grava em ~/.maestro/tests/<ts>/<roteiro>/ ou em
# --test-output-dir; o runner procura nos dois). O resumo mostra "achados/esperados"; print faltando FALHA o roteiro.
# Diálogo "System UI isn't responding": o runner toca em "Wait"/"Aguardar" antes de cada roteiro e a cada 3 s durante ele.
# O roteiro paisagem-fonte13 roda com rotação ligada e font_scale 1.3; o runner restaura os dois ao fim.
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
# Os atalhos só existem no build debug: sem o filtro do deeplink, o roteiro não chega a lugar nenhum.
adb shell pm dump $PKG 2>/dev/null | grep -q "chesstier-debug" || { echo "este APK não tem o deeplink chesstier-debug (é release?)" >&2; exit 2; }

ORIG_ROT=$(adb shell settings get system accelerometer_rotation | tr -d '\r')
ORIG_FONT=$(adb shell settings get system font_scale | tr -d '\r')
restore() {
  [ "$ORIG_ROT" != null ] && adb shell settings put system accelerometer_rotation "$ORIG_ROT" >/dev/null 2>&1 || true
  adb shell settings put system user_rotation 0 >/dev/null 2>&1 || true
  if [ "$ORIG_FONT" = null ]; then adb shell settings delete system font_scale >/dev/null 2>&1 || true
  else adb shell settings put system font_scale "$ORIG_FONT" >/dev/null 2>&1 || true; fi
}
trap restore EXIT

# paisagem-fonte13: rotação travada em paisagem e fonte 1.3x; os demais: retrato e fonte padrão.
set_display() { # set_display <paisagem|retrato> <font_scale>
  adb shell settings put system accelerometer_rotation 0
  if [ "$1" = paisagem ]; then adb shell settings put system user_rotation 1; else adb shell settings put system user_rotation 0; fi
  adb shell settings put system font_scale "$2"
}

UI() { python3 -I "$ROOT/scripts/emulator/uidump.py" "$@"; }
# ANR do System UI (ou de qualquer app) cobre a tela e derruba o roteiro: toca em "Wait"/"Aguardar" quando o diálogo aparece.
# Devolve 0 se tocou, 1 se não havia diálogo.
dismiss_anr() {
  local ui=$OUT/.anr-ui.xml xy w
  rm -f "$ui"; adb shell rm -f /sdcard/anr-ui.xml >/dev/null 2>&1
  timeout 20 adb shell uiautomator dump /sdcard/anr-ui.xml >/dev/null 2>&1
  adb pull -q /sdcard/anr-ui.xml "$ui" 2>/dev/null || return 1
  UI text "$ui" "isn't responding" >/dev/null 2>&1 || UI text "$ui" "isn’t responding" >/dev/null 2>&1 \
    || UI text "$ui" "não está respondendo" >/dev/null 2>&1 || return 1
  for w in "Wait" "Aguardar"; do
    if xy=$(UI exact "$ui" "$w" 2>/dev/null); then adb shell input tap $xy; ANRS=$((ANRS + 1)); return 0; fi
  done
  return 1
}
ANRS=0
# Vigia que roda ao lado do Maestro; o arquivo de contagem leva o total para fora do subshell.
watch_anr() { while :; do dismiss_anr && echo x >> "$OUT/.anr-count"; sleep "${ANR_POLL:-3}"; done; }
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
printf '# Resumo Maestro\n\nAPK: %s\n\n| Roteiro | Resultado | Prints (achados/esperados) | Linhas ChessTier/Voice | Segundos | ANRs tratados |\n|---|---|---|---|---|---|\n' "${APK:-(já instalado)}" > "$OUT/resumo.md"
# --test-output-dir existe nas versões novas do Maestro; sem ele o runner cai no ~/.maestro/tests.
OUTDIR_FLAG=; "$MAESTRO" test --help 2>&1 | grep -q -- '--test-output-dir' && OUTDIR_FLAG=1
for n in "${FLOWS[@]}"; do
  dir="$OUT/$n"; mkdir -p "$dir/prints" "$dir/maestro-out"
  case $n in paisagem-*) set_display paisagem 1.3;; *) set_display retrato 1.0;; esac
  dismiss_anr; : > "$OUT/.anr-count"
  adb logcat -c
  mark="$dir/.inicio"; touch "$mark"; sleep 1
  t0=$(date +%s)
  watch_anr & watcher=$!
  if [ -n "$OUTDIR_FLAG" ]; then ( cd "$dir/prints" && "$MAESTRO" test --test-output-dir "$dir/maestro-out" "$ROOT/.maestro/$n.yaml" ) > "$dir/maestro.log" 2>&1
  else ( cd "$dir/prints" && "$MAESTRO" test "$ROOT/.maestro/$n.yaml" ) > "$dir/maestro.log" 2>&1; fi
  rc=$?
  kill "$watcher" 2>/dev/null; wait "$watcher" 2>/dev/null
  secs=$(( $(date +%s) - t0 ))
  adb logcat -d -v time -s 'ChessTier:*' 'ChessTier/Voice:*' 'AndroidRuntime:E' > "$dir/logcat.txt" 2>&1
  want=$(expected_shots "$ROOT/.maestro/$n.yaml" | grep -c .)
  shots=$(collect_shots "$ROOT/.maestro/$n.yaml" "$dir/prints" "$mark" "$dir/maestro-out")
  anrs=$(grep -c x "$OUT/.anr-count" 2>/dev/null)
  voice=$(grep -c 'ChessTier/Voice' "$dir/logcat.txt")
  crash=$(grep -c 'FATAL EXCEPTION' "$dir/logcat.txt")
  res=PASSOU
  [ $rc -eq 0 ] || res=FALHOU
  [ "$crash" -eq 0 ] || { res=FALHOU; echo "crash no logcat (FATAL EXCEPTION)" >> "$dir/maestro.log"; }
  [ "$shots" -eq "$want" ] && [ "$want" -gt 0 ] || { res=FALHOU; echo "prints: $shots de $want esperados" >> "$dir/maestro.log"; }
  [ "$res" = PASSOU ] || FAIL=1
  printf '%s\nroteiro=%s\nprints=%s\nesperados=%s\nvoice=%s\nsegundos=%s\nanrs=%s\n' "$res" "$n" "$shots" "$want" "$voice" "$secs" "$anrs" > "$dir/resultado.txt"
  printf '| %s | %s | %s/%s | %s | %s | %s |\n' "$n" "$res" "$shots" "$want" "$voice" "$secs" "$anrs" >> "$OUT/resumo.md"
  echo "$n: $res ($shots/$want prints, $secs s)"
done
echo "saída: $OUT (resumo.md)"
exit $FAIL
