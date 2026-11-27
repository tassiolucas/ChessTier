#!/usr/bin/env bash
# Roteiros Maestro no emulador (livro de aceite): instala o APK debug, roda .maestro/*.yaml, e junta numa só pasta
# os prints (takeScreenshot), o logcat ChessTier/Voice e ChessTier de cada roteiro e um resumo por roteiro.
# Uso: run-maestro.sh -a <apk-debug> [-o out-dir] [--only <roteiro>[,<roteiro>]] [--maestro <caminho>] [--no-install]
#   -a apk          APK debug (os atalhos chesstier-debug:// não existem no release)
#   -o out-dir      pasta de saída (padrão build/qa-maestro/<data>)
#   --only nomes    só esses roteiros (sem .yaml), separados por vírgula
#   --maestro bin   binário do Maestro (env MAESTRO; padrão: o do PATH, senão /work/.home-maestro/.maestro/bin/maestro nas qaboxes)
#   --no-install    não instala (APK já no aparelho)
# Saída: <out>/<roteiro>/{prints/*.png, logcat.txt, maestro.log, resultado.txt} e <out>/resumo.md. Código 0 se todos passaram.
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
    -h|--help) sed -n 2,12p "$0"; exit 0;; *) echo "argumento desconhecido: $1" >&2; exit 2;;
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

FLOWS=()
for f in "$ROOT"/.maestro/*.yaml; do
  n=$(basename "$f" .yaml)
  if [ -n "$ONLY" ]; then case ",$ONLY," in *",$n,"*) ;; *) continue;; esac; fi
  FLOWS+=("$n")
done
[ ${#FLOWS[@]} -gt 0 ] || { echo "nenhum roteiro em .maestro/ para: ${ONLY:-todos}" >&2; exit 2; }

FAIL=0
printf '# Resumo Maestro\n\nAPK: %s\n\n| Roteiro | Resultado | Prints | Linhas ChessTier/Voice | Segundos |\n|---|---|---|---|---|\n' "${APK:-(já instalado)}" > "$OUT/resumo.md"
for n in "${FLOWS[@]}"; do
  dir="$OUT/$n"; mkdir -p "$dir/prints"
  case $n in paisagem-*) set_display paisagem 1.3;; *) set_display retrato 1.0;; esac
  adb logcat -c
  t0=$(date +%s)
  # takeScreenshot grava no diretório de trabalho: o roteiro roda dentro de prints/.
  ( cd "$dir/prints" && "$MAESTRO" test "$ROOT/.maestro/$n.yaml" ) > "$dir/maestro.log" 2>&1
  rc=$?
  secs=$(( $(date +%s) - t0 ))
  adb logcat -d -v time -s 'ChessTier:*' 'ChessTier/Voice:*' 'AndroidRuntime:E' > "$dir/logcat.txt" 2>&1
  # Maestro pode deixar os prints em ~/.maestro/tests/<data>/ quando o diretório de trabalho não vale: junta os que faltam.
  if ! ls "$dir/prints"/*.png >/dev/null 2>&1; then
    last=$(ls -dt "${HOME:-/root}"/.maestro/tests/*/ 2>/dev/null | head -1)
    [ -n "$last" ] && cp "$last"/*.png "$dir/prints/" 2>/dev/null
  fi
  shots=$(ls "$dir/prints"/*.png 2>/dev/null | wc -l)
  voice=$(grep -c 'ChessTier/Voice' "$dir/logcat.txt")
  crash=$(grep -c 'FATAL EXCEPTION' "$dir/logcat.txt")
  if [ $rc -eq 0 ] && [ "$crash" -eq 0 ]; then res=PASSOU; else res=FALHOU; FAIL=1; fi
  [ "$crash" -gt 0 ] && echo "crash no logcat (FATAL EXCEPTION)" >> "$dir/maestro.log"
  printf '%s\nroteiro=%s\nprints=%s\nvoice=%s\nsegundos=%s\n' "$res" "$n" "$shots" "$voice" "$secs" > "$dir/resultado.txt"
  printf '| %s | %s | %s | %s | %s |\n' "$n" "$res" "$shots" "$voice" "$secs" >> "$OUT/resumo.md"
  echo "$n: $res ($shots prints, $secs s)"
done
echo "saída: $OUT (resumo.md)"
exit $FAIL
