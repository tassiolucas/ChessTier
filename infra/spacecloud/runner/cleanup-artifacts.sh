#!/usr/bin/env bash
# Deletes CI artifact folders older than N days (default 14). For the Unraid User Scripts plugin.
# Usage: cleanup-artifacts.sh [--dry-run] [--days N] [--dir PATH]
set -euo pipefail

DIR="${ARTIFACTS_DIR:-/mnt/cache/appdata/chesstier-runner/artifacts}"
DAYS=14
DRY_RUN=false

while [ $# -gt 0 ]; do
  case "$1" in
    --dry-run) DRY_RUN=true ;;
    --days) DAYS="${2:?--days needs a value}"; shift ;;
    --dir) DIR="${2-}"; shift ;;
    *) echo "unknown option: $1" >&2; exit 2 ;;
  esac
  shift
done

case "$DAYS" in ''|*[!0-9]*) echo "--days must be a positive integer" >&2; exit 2 ;; esac
[ "$DAYS" -ge 1 ] || { echo "--days must be >= 1" >&2; exit 2; }
case "$DIR" in
  *..*) echo "refusing dir with '..': $DIR" >&2; exit 2 ;;
  */artifacts) ;;
  *) echo "refusing dir not ending in /artifacts: $DIR" >&2; exit 2 ;;
esac
[ -d "$DIR" ] || { echo "artifacts dir not found: $DIR (nothing to do)"; exit 0; }

count=0
while IFS= read -r -d '' entry; do
  count=$((count + 1))
  if $DRY_RUN; then
    echo "would delete: $entry"
  else
    rm -rf -- "$entry"
    echo "deleted: $entry"
  fi
done < <(find "$DIR" -mindepth 1 -maxdepth 1 -mtime "+$DAYS" -print0)

suffix=""
$DRY_RUN && suffix=" (dry-run)"
echo "$count entries older than $DAYS days in $DIR$suffix"
