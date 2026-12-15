#!/usr/bin/env bash
# Tests versionCode calculation and env-based signing with a throwaway keystore (no real secrets).
set -euo pipefail
cd "$(dirname "$0")/../.."
fail() { echo "FAIL: $*" >&2; exit 1; }

out=$(scripts/ci/play-version.sh 7 abcdef1234567)
[[ "$out" == *"ANDROID_VERSION_CODE=1107"* && "$out" == *"ANDROID_VERSION_NAME=0.1.0-abcdef1"* ]] || fail "version calc: $out"
[[ "$(scripts/ci/play-version.sh 8 abc v1.2.0)" == *"ANDROID_VERSION_NAME=1.2.0"* ]] || fail "tag name"
scripts/ci/play-version.sh x abc 2>/dev/null && fail "non-numeric run accepted"

tmp=$(mktemp -d); trap 'rm -rf "$tmp"' EXIT
keytool -genkeypair -keystore "$tmp/t.jks" -storepass testpass -keypass testpass -alias test \
  -keyalg RSA -keysize 2048 -validity 2 -dname "CN=test" >/dev/null 2>&1
# Resolve as dependências online uma vez (PR que muda libs.versions.toml: o cache do runner ainda não tem as versões novas e o --offline falharia).
./gradlew -q :composeApp:printReleaseConfig >/dev/null 2>&1 || true
gradle() { ./gradlew -q --offline :composeApp:printReleaseConfig "$@" 2>&1 | grep RELEASE_CONFIG || true; }

[[ "$(gradle)" == *"versionCode=1 "*"signed=false" ]] || fail "unsigned default"
export ANDROID_VERSION_CODE=1007 ANDROID_VERSION_NAME=9.9.9
r=$(ANDROID_KEYSTORE_BASE64=$(base64 -w0 "$tmp/t.jks") ANDROID_KEYSTORE_PASSWORD=testpass \
  ANDROID_KEY_ALIAS=test ANDROID_KEY_PASSWORD=testpass gradle)
[[ "$r" == *"versionCode=1007 versionName=9.9.9 signed=true" ]] || fail "signed: $r"
if ANDROID_KEYSTORE_BASE64=x ./gradlew -q --offline :composeApp:printReleaseConfig >/dev/null 2>&1; then fail "partial env accepted"; fi
# AC-REL-10 (#509): o release sai com R8 (minify) e shrinkResources ligados e com o arquivo de regras de keep.
r8=$(./gradlew -q --offline :composeApp:printReleaseConfig 2>&1 | grep RELEASE_R8 || true)
[[ "$r8" == *"minify=true shrinkResources=true" ]] || fail "AC-REL-10: R8 desligado no release: '$r8'"
grep -q "keep class kotlinx.serialization\|kotlinx.serialization" composeApp/proguard-rules.pro || fail "AC-REL-10: regras de serialização ausentes"
# bundleRelease sem segredos (valida dependências de tasks, ex.: lintVital x prepareEngines)
./gradlew -q :composeApp:bundleRelease >/dev/null 2>&1 || fail "bundleRelease sem segredos"
ls composeApp/build/outputs/bundle/release/*.aab >/dev/null || fail "aab ausente"
echo "OK"
