#!/usr/bin/env bash
# Prints a Markdown table with the size of the release AAB and APK (arm64-v8a only, see abiFilters).
# Usage: measure-size.sh <outputs-dir>   (e.g. composeApp/build/outputs)
set -euo pipefail
dir="${1:?outputs dir}"
aab=$(find "$dir/bundle/release" -name '*.aab' | sed -n 1p)
apk=$(find "$dir/apk/release" -name '*.apk' | sed -n 1p)
[ -n "$aab" ] && [ -n "$apk" ] || { echo "release AAB/APK not found under $dir" >&2; exit 1; }
mb() { awk -v b="$(stat -c%s "$1")" 'BEGIN { printf "%.1f MB (%d bytes)", b / 1048576, b }'; }
echo "### App size"
echo
echo "| Artifact | Size |"
echo "|---|---|"
echo "| AAB (release) | $(mb "$aab") |"
echo "| APK arm64-v8a (release) | $(mb "$apk") |"
