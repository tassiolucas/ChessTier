#!/usr/bin/env bash
# Registers (idempotently) and runs the ChessTier GitHub Actions runner.
#
# Env:
#   RUNNER_REPO_URL     required  e.g. https://github.com/tassiolucas/ChessTier
#   RUNNER_TOKEN        registration token (valid ~1h), or
#   GITHUB_PAT          PAT with repo admin scope: used to fetch fresh tokens (also lets us unregister on stop)
#   RUNNER_NAME         default: chesstier-runner
#   RUNNER_LABELS       default: chesstier
#   UNREGISTER_ON_STOP  true|false; default true when GITHUB_PAT is set, else false
#                       (a one-hour token is usually expired by the time the container stops)
# Flags: --dry-run  print what would happen (token masked) and exit without touching anything.
set -euo pipefail

RUNNER_DIR="${RUNNER_DIR:-/home/runner/actions-runner}"
RUNNER_NAME="${RUNNER_NAME:-chesstier-runner}"
RUNNER_LABELS="${RUNNER_LABELS:-chesstier}"
RUNNER_REPO_URL="${RUNNER_REPO_URL:-}"
RUNNER_TOKEN="${RUNNER_TOKEN:-}"
GITHUB_PAT="${GITHUB_PAT:-}"
UNREGISTER_ON_STOP="${UNREGISTER_ON_STOP:-}"
DRY_RUN=false
[ "${1:-}" = "--dry-run" ] && DRY_RUN=true

log() { echo "[entrypoint] $*"; }
die() { echo "[entrypoint] ERROR: $*" >&2; exit 1; }

repo_slug() { # https://github.com/owner/repo -> owner/repo
  local slug="${RUNNER_REPO_URL#https://github.com/}"
  echo "${slug%/}"
}

validate() {
  [ -n "$RUNNER_REPO_URL" ] || die "RUNNER_REPO_URL is required"
  case "$RUNNER_REPO_URL" in https://github.com/*/*) ;; *) die "RUNNER_REPO_URL must look like https://github.com/owner/repo" ;; esac
  if [ ! -f "$RUNNER_DIR/.runner" ] && [ -z "$RUNNER_TOKEN" ] && [ -z "$GITHUB_PAT" ]; then
    die "not registered yet: set RUNNER_TOKEN (registration token) or GITHUB_PAT"
  fi
  if [ -z "$UNREGISTER_ON_STOP" ]; then
    if [ -n "$GITHUB_PAT" ]; then UNREGISTER_ON_STOP=true; else UNREGISTER_ON_STOP=false; fi
  fi
}

fresh_token() { # $1 = registration-token | remove-token
  if [ -n "$GITHUB_PAT" ]; then
    curl -fsS -X POST -H "Authorization: Bearer $GITHUB_PAT" -H "Accept: application/vnd.github+json" \
      "https://api.github.com/repos/$(repo_slug)/actions/runners/$1" | jq -r .token
  else
    echo "$RUNNER_TOKEN"
  fi
}

register() {
  if [ -f "$RUNNER_DIR/.runner" ]; then
    log "already registered (restart): skipping config"
    return
  fi
  log "registering '$RUNNER_NAME' with labels '$RUNNER_LABELS' on $RUNNER_REPO_URL"
  "$RUNNER_DIR/config.sh" --unattended --replace --url "$RUNNER_REPO_URL" \
    --token "$(fresh_token registration-token)" --name "$RUNNER_NAME" \
    --labels "$RUNNER_LABELS" --work "${RUNNER_WORKDIR:-/home/runner/_work}"
}

unregister() {
  [ "$UNREGISTER_ON_STOP" = "true" ] || { log "keeping registration (UNREGISTER_ON_STOP=false)"; return 0; }
  [ -f "$RUNNER_DIR/.runner" ] || return 0
  log "removing runner registration"
  "$RUNNER_DIR/config.sh" remove --token "$(fresh_token remove-token)" \
    || log "WARN: unregister failed; remove it in Settings > Actions > Runners"
}

validate

if $DRY_RUN; then
  log "dry-run: repo=$RUNNER_REPO_URL name=$RUNNER_NAME labels=$RUNNER_LABELS"
  log "dry-run: token=$([ -n "$RUNNER_TOKEN$GITHUB_PAT" ] && echo '***set***' || echo 'unset (already registered)')"
  log "dry-run: unregister_on_stop=$UNREGISTER_ON_STOP; would run $RUNNER_DIR/run.sh"
  exit 0
fi

mkdir -p "${RUNNER_WORKDIR:-/home/runner/_work}" "${CI_ARTIFACTS_DIR:-/artifacts}"
register

# Headless display for desktopTest (Skia/AWT).
Xvfb :99 -screen 0 1280x1024x24 >/dev/null 2>&1 &

"$RUNNER_DIR/run.sh" &
child=$!
trap 'kill -TERM "$child" 2>/dev/null || true; wait "$child" 2>/dev/null || true; unregister; exit 0' TERM INT
status=0
wait "$child" || status=$?
unregister
exit "$status"
