#!/usr/bin/env bash
# Confere a assinatura do .ipa exportado ANTES do upload (AC-REL-13, erro 4 da Apple: "Invalid Signature ... Code failed to satisfy
# specified code requirement(s)"). Imprime o diagnóstico (nada secreto) e falha se o binário principal não estiver assinado com
# 'Apple Distribution', se tiver get-task-allow=true ou se `codesign --verify --deep --strict` não passar.
# Uso: scripts/ci/ios-verifica-ipa.sh <arquivo.ipa>
set -uo pipefail

ipa="${1:-}"
if [ -z "$ipa" ] || [ ! -f "$ipa" ]; then
  echo "::error::.ipa não encontrado: '$ipa'"
  exit 1
fi

tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
unzip -q "$ipa" -d "$tmp" || { echo "::error::não foi possível abrir o .ipa"; exit 1; }
app=$(ls -d "$tmp"/Payload/*.app 2>/dev/null | sed -n 1p)
if [ -z "$app" ]; then
  echo "::error::o .ipa não tem Payload/*.app"
  exit 1
fi
bin="$app/$(basename "$app" .app)"
falhou=0

echo "::group::codesign -dvvv (binário principal)"
sig=$(codesign -dvvv "$bin" 2>&1)
printf '%s\n' "$sig"
echo "::endgroup::"

echo "::group::codesign -d -r- (requisito designado)"
codesign -d -r- "$bin" 2>&1
echo "::endgroup::"

echo "::group::codesign --verify --deep --strict --verbose=4 (.app)"
if ! codesign --verify --deep --strict --verbose=4 "$app" 2>&1; then
  echo "::error::codesign --verify --deep --strict falhou no .app do .ipa exportado"
  falhou=1
fi
echo "::endgroup::"

echo "::group::Entitlements"
ents=$(codesign -d --entitlements :- "$bin" 2>&1)
printf '%s\n' "$ents"
echo "::endgroup::"
# Distribuição nunca tem get-task-allow=true (isso é assinatura de desenvolvimento).
if printf '%s' "$ents" | tr -d '[:space:]' | grep -q '<key>get-task-allow</key><true/>'; then
  echo "::error::get-task-allow=true nos entitlements do .ipa: a assinatura é de desenvolvimento, não de distribuição"
  falhou=1
fi

echo "::group::Perfil embutido (Name, TeamIdentifier, application-identifier, get-task-allow)"
if [ -f "$app/embedded.mobileprovision" ]; then
  security cms -D -i "$app/embedded.mobileprovision" 2>&1 \
    | grep -A1 -E '<key>(Name|TeamIdentifier|application-identifier|get-task-allow)</key>' || true
else
  echo "sem embedded.mobileprovision no .app"
fi
echo "::endgroup::"

# O primeiro Authority é o certificado que assinou o binário.
autoridade=$(printf '%s\n' "$sig" | sed -n 's/^Authority=//p' | sed -n 1p)
echo "Authority do binário: ${autoridade:-<nenhuma>}"
case "$autoridade" in
  "Apple Distribution"*) ;;
  *)
    echo "::error::o binário do .ipa não está assinado com 'Apple Distribution' (Authority: ${autoridade:-nenhuma}); a Apple recusaria com Invalid Signature. Confira o secret IOS_DIST_P12 (certificado Apple Distribution) e o perfil IOS_APPSTORE_PROFILE."
    falhou=1
    ;;
esac

exit "$falhou"
