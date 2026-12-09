#!/usr/bin/env bash
# Prepara o APK release do smoke (#906) para o QA instalar no emulador: zipalign + assinatura com chave debug descartável
# (gerada aqui, sem segredo; não é a chave da Play) e o arquivo SHA ao lado.
# Uso: assina-release-debug.sh <outputs-dir> <sha> <pasta-de-saida>
set -euo pipefail
dir="${1:?outputs dir}"; sha="${2:?sha}"; saida="${3:?pasta de saida}"
[[ "$sha" =~ ^[0-9a-f]{40}$ ]] || { echo "SHA inválido: $sha" >&2; exit 1; }
unsigned=$(find "$dir/apk/release" -name '*-unsigned.apk' | sed -n 1p)
[ -n "$unsigned" ] || { echo "APK release (unsigned) não encontrado em $dir/apk/release" >&2; exit 1; }
bt=$(ls -d "${ANDROID_HOME:?}"/build-tools/* | sort -V | tail -1)
tmp=$(mktemp -d); trap 'rm -rf "$tmp"' EXIT
mkdir -p "$saida"
alvo="$saida/ChessTier-release-${sha:0:8}.apk"
keytool -genkeypair -keystore "$tmp/debug.keystore" -storepass android -keypass android -alias k -keyalg RSA -keysize 2048 \
  -validity 10000 -dname "CN=debug" >/dev/null 2>&1
"$bt/zipalign" -p -f 4 "$unsigned" "$alvo"
"$bt/apksigner" sign --ks "$tmp/debug.keystore" --ks-pass pass:android --key-pass pass:android "$alvo"
echo "$sha" > "$saida/SHA"
ls -l "$saida"
