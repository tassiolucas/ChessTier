#!/usr/bin/env bash
# Smoke do APK release (AC-REL-10, #509): o R8 rodou e não removeu o que o app lê por nome.
# Uso: smoke-release.sh <outputs-dir>   (ex.: composeApp/build/outputs)
set -euo pipefail
dir="${1:?outputs dir}"
apk=$(find "$dir/apk/release" -name '*.apk' | sed -n 1p)
map="$dir/mapping/release/mapping.txt"
fail() { echo "FAIL: $*" >&2; exit 1; }
[ -n "$apk" ] || fail "APK release não encontrado em $dir"
[ -s "$map" ] || fail "mapping.txt ausente: R8 não rodou (minify desligado?)"
# Sem R8 o app tem ~41 MB de dex em 5 arquivos; minificado cabe em bem menos.
dex=$(unzip -l "$apk" | awk '$4 ~ /^classes[0-9]*\.dex$/ { s += $1 } END { print s + 0 }')
[ "$dex" -gt 0 ] || fail "APK sem classes.dex"
[ "$dex" -lt 25000000 ] || fail "dex com $dex bytes: parece sem R8"
# kotlinx.serialization: os $$serializer do app seguem com o nome (keep em proguard-rules.pro).
n=$(grep -c 'app\.chesstier\..*\$\$serializer -> app\.chesstier\..*\$\$serializer:' "$map" || true)
[ "$n" -gt 0 ] || fail "nenhum \$\$serializer do app preservado (regra de keep quebrada)"
# Manifesto de assets (R2) e recursos do Compose seguem no pacote.
listing=$(unzip -l "$apk")
grep -q 'composeResources/' <<<"$listing" || fail "composeResources sumiu do APK (shrinkResources)"
echo "OK release smoke: dex=${dex}B serializers=$n"
