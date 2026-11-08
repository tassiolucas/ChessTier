#!/usr/bin/env bash
# Runner hook: wipe the finished job's workspace so jobs never see each other's files.
# Gradle caches live in GRADLE_USER_HOME (separate volume) and are kept.
set -u
workspace="${GITHUB_WORKSPACE:-}"
case "$workspace" in
  ""|*..*) echo "job-completed: refusing empty or traversal path '$workspace'" >&2 ;;
  /home/runner/_work/*/*) find "$workspace" -mindepth 1 -delete 2>/dev/null || true ;;
  *) echo "job-completed: refusing to clean unexpected workspace '$workspace'" >&2 ;;
esac
exit 0
