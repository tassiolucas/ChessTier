#!/usr/bin/env bash
# Prints ANDROID_VERSION_CODE / ANDROID_VERSION_NAME lines for the Play upload.
# versionCode = BASE + run number (monotonic per workflow); versionName = tag or short SHA.
# Usage: play-version.sh <run_number> <sha> [tag]
set -euo pipefail
run="${1:?run number required}"; sha="${2:?sha required}"; tag="${3:-}"
[[ "$run" =~ ^[0-9]+$ ]] || { echo "run number must be numeric: $run" >&2; exit 1; }
base=1100  # 1000 e 1001 foram envios manuais à Play
echo "ANDROID_VERSION_CODE=$((base + run))"
if [[ -n "$tag" ]]; then echo "ANDROID_VERSION_NAME=${tag#v}"; else echo "ANDROID_VERSION_NAME=0.1.0-${sha:0:7}"; fi
