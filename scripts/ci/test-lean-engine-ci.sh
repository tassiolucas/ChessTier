#!/usr/bin/env bash
# AC-REL-10 (docs/aceite/release.md): o AAB que vai à Play leva o Stockfish enxuto (sem NNUE embutida).
# Confere a fiação do CI, sem rede e sem Gradle:
#  - play-internal.yml (bundleRelease) e android.yml (job tamanho, medição no push da main) passam -PengineNetsOnDemand=true;
#  - NDK com versão fixa e `make` existem nos runners (setup-ci para o GitHub-hosted, Dockerfile para o self-hosted);
#  - prepareEngines religa quando a flag muda (senão um cache de build entrega o Stockfish cheio).
set -euo pipefail
cd "$(dirname "$0")/../.."
fail() { echo "FAIL: $*" >&2; exit 1; }
play=.github/workflows/play-internal.yml
tests=.github/workflows/android.yml
setup=.github/actions/setup-ci/action.yml
docker=infra/spacecloud/runner/Dockerfile
gradle=composeApp/build.gradle.kts

grep -E 'gradlew .*:composeApp:bundleRelease' "$play" | grep -q -- '-PengineNetsOnDemand=true' \
  || fail "$play: bundleRelease sem -PengineNetsOnDemand=true"
grep -E 'gradlew .*bundleRelease' "$tests" | grep -q -- '-PengineNetsOnDemand=true' \
  || fail "$tests: medição do AAB sem -PengineNetsOnDemand=true"

grep -q 'ndk: "true"' "$play" || fail "$play: setup-ci sem ndk: \"true\""
awk '/^  tamanho:/{f=1;next} /^  [a-z]/{f=0} f' "$tests" | grep -q 'ndk: "true"' || fail "$tests: job tamanho sem ndk: \"true\""
ver='[0-9]+\.[0-9]+\.[0-9]+'
sv=$(grep -Eo "NDK_VERSION: $ver" "$setup" | grep -Eo "$ver" | sed -n 1p)
dv=$(grep -Eo "ANDROID_NDK=ndk;$ver" "$docker" | grep -Eo "$ver" | sed -n 1p)
[ -n "$sv" ] || fail "$setup: NDK sem versão fixa (NDK_VERSION)"
[ -n "$dv" ] || fail "$docker: NDK sem versão fixa (ANDROID_NDK)"
[ "$sv" = "$dv" ] || fail "NDK diferente: setup-ci $sv x Dockerfile $dv"
grep -q 'ANDROID_NDK_HOME' "$setup" || fail "$setup: não exporta ANDROID_NDK_HOME"
grep -Eq '\bmake\b' "$setup" || fail "$setup: não confere o make"
grep -q "ANDROID_NDK_HOME=.*ndk/$sv" "$docker" || fail "$docker: ANDROID_NDK_HOME não aponta para o NDK $sv"
tr '\n' ' ' < "$docker" | grep -Eq 'apt-get install -y[^&]*\bmake\b' || fail "$docker: sem o pacote make"

grep -q 'inputs.property("engineNetsOnDemand"' "$gradle" || fail "$gradle: prepareEngines não declara a flag como input"
echo "OK"
