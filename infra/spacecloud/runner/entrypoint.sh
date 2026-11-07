#!/usr/bin/env bash
# Registers (idempotently) and runs the ChessTier GitHub Actions runner.
#
# Env:
#   RUNNER_REPO_URL     required  e.g. https://github.com/tassiolucas/ChessTier
#   RUNNER_TOKEN        registration token (valid ~1h; the .registration-token file is preferred), or
#   GITHUB_PAT          PAT with repo admin scope: used to fetch fresh tokens (also lets us unregister on stop)
#   RUNNER_NAME         default: chesstier-runner
#   RUNNER_LABELS       default: chesstier
#   UNREGISTER_ON_STOP  true|false; default true when GITHUB_PAT is set, else false
#                       (a one-hour token is usually expired by the time the container stops)
#   RUNNER_CONFIG_DIR   volume where .runner/.credentials are kept so a recreated container
#                       reuses its registration (default /home/runner/runner-config)
#   BACKOFF_SECONDS    sleep before exiting on a missing registration (default 300; avoids a restart loop)
# Flags: --dry-run  print what would happen (token masked) and exit without touching anything.
set -euo pipefail

RUNNER_DIR="${RUNNER_DIR:-/home/runner/actions-runner}"
RUNNER_CONFIG_DIR="${RUNNER_CONFIG_DIR:-/home/runner/runner-config}"
BACKOFF_SECONDS="${BACKOFF_SECONDS:-300}"
POLL_SECONDS="${POLL_SECONDS:-30}"
TOKEN_FILE="${TOKEN_FILE:-$RUNNER_CONFIG_DIR/.registration-token}"
PERSISTED_FILES=(.runner .credentials .credentials_rsaparams)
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

is_registered() { [ -f "$RUNNER_DIR/.runner" ] || [ -f "$RUNNER_CONFIG_DIR/.runner" ]; }

restore_config() { # volume -> runner dir (after a container recreate)
  [ -f "$RUNNER_CONFIG_DIR/.runner" ] || return 0
  for f in "${PERSISTED_FILES[@]}"; do
    [ -f "$RUNNER_CONFIG_DIR/$f" ] && cp -p "$RUNNER_CONFIG_DIR/$f" "$RUNNER_DIR/$f"
  done
  log "restored stored registration from $RUNNER_CONFIG_DIR"
}

persist_config() { # runner dir -> volume
  mkdir -p "$RUNNER_CONFIG_DIR"
  for f in "${PERSISTED_FILES[@]}"; do
    [ -f "$RUNNER_DIR/$f" ] && cp -p "$RUNNER_DIR/$f" "$RUNNER_CONFIG_DIR/$f"
  done
  chmod 600 "$RUNNER_CONFIG_DIR"/.[cr]* 2>/dev/null || true
}

# Preferred way to hand over the registration token: a root-owned-then-chowned file on the config volume,
# so the token never passes through a template field, the container environment or a chat.
consume_token_file() { # reads the token and deletes the file BEFORE it is used
  [ -s "$TOKEN_FILE" ] || return 1
  RUNNER_TOKEN=$(tr -d '[:space:]' < "$TOKEN_FILE")
  rm -f "$TOKEN_FILE"
  [ -n "$RUNNER_TOKEN" ] || return 1
  log "registration token read from $TOKEN_FILE (file deleted)"
}

wait_for_token_file() { # poll until the file appears; give up after BACKOFF_SECONDS (avoids a restart loop)
  local waited=0
  echo "[entrypoint] ERROR: no stored registration in $RUNNER_CONFIG_DIR and no RUNNER_TOKEN/GITHUB_PAT set." >&2
  echo "[entrypoint] Create the file $TOKEN_FILE (container path) with the registration token; it is checked every ${POLL_SECONDS}s for ${BACKOFF_SECONDS}s. See EXECUTION.md." >&2
  while [ "$waited" -lt "$BACKOFF_SECONDS" ]; do
    consume_token_file && return 0
    sleep "$POLL_SECONDS"
    waited=$((waited + POLL_SECONDS))
  done
  consume_token_file && return 0
  echo "[entrypoint] ERROR: $TOKEN_FILE did not appear within ${BACKOFF_SECONDS}s; exiting (restart policy will retry)." >&2
  exit 1
}

validate() {
  [ -n "$RUNNER_REPO_URL" ] || die "RUNNER_REPO_URL is required"
  case "$RUNNER_REPO_URL" in https://github.com/*/*) ;; *) die "RUNNER_REPO_URL must look like https://github.com/owner/repo" ;; esac
  if ! is_registered && [ -z "$RUNNER_TOKEN" ] && [ -z "$GITHUB_PAT" ]; then
    if $DRY_RUN; then
      [ -s "$TOKEN_FILE" ] || die "not registered and no RUNNER_TOKEN/GITHUB_PAT/$TOKEN_FILE"
      log "dry-run: would read the registration token from $TOKEN_FILE"
    else
      wait_for_token_file
    fi
  fi
  if [ -z "$UNREGISTER_ON_STOP" ]; then
    if [ -n "$GITHUB_PAT" ]; then UNREGISTER_ON_STOP=true; else UNREGISTER_ON_STOP=false; fi
  fi
}

fresh_token() { # $1 = registration-token | remove-token
  if [ -z "$GITHUB_PAT" ]; then
    echo "$RUNNER_TOKEN"
    return
  fi
  local response token
  response=$(curl -fsS -X POST -H "Authorization: Bearer $GITHUB_PAT" -H "Accept: application/vnd.github+json"     "https://api.github.com/repos/$(repo_slug)/actions/runners/$1")     || { echo "[entrypoint] ERROR: could not fetch a $1 from GitHub (check GITHUB_PAT scope and network)" >&2; return 1; }
  token=$(jq -r '.token // empty' <<<"$response")
  [ -n "$token" ] || { echo "[entrypoint] ERROR: GitHub returned no $1" >&2; return 1; }
  echo "$token"
}

register() {
  restore_config
  if [ -f "$RUNNER_DIR/.runner" ]; then
    log "already registered: skipping config"
    return
  fi
  log "registering '$RUNNER_NAME' with labels '$RUNNER_LABELS' on $RUNNER_REPO_URL"
  local token
  token=$(fresh_token registration-token) || exit 1
  "$RUNNER_DIR/config.sh" --unattended --replace --url "$RUNNER_REPO_URL"     --token "$token" --name "$RUNNER_NAME"     --labels "$RUNNER_LABELS" --work "${RUNNER_WORKDIR:-/home/runner/_work}"
  persist_config
}

unregister() {
  [ "$UNREGISTER_ON_STOP" = "true" ] || { log "keeping registration (UNREGISTER_ON_STOP=false)"; return 0; }
  [ -f "$RUNNER_DIR/.runner" ] || return 0
  log "removing runner registration"
  local token
  if token=$(fresh_token remove-token) && "$RUNNER_DIR/config.sh" remove --token "$token"; then
    rm -f "${PERSISTED_FILES[@]/#/$RUNNER_CONFIG_DIR/}"
  else
    log "WARN: unregister failed; remove it in Settings > Actions > Runners"
  fi
}

start_display() { # Xvfb for desktopTest; clear stale locks left by a docker restart
  rm -f /tmp/.X99-lock /tmp/.X11-unix/X99
  Xvfb :99 -screen 0 1280x1024x24 >/dev/null 2>&1 &
  for _ in 1 2 3 4 5 6 7 8 9 10; do
    [ -S /tmp/.X11-unix/X99 ] && { log "Xvfb up on :99"; return; }
    sleep 0.5
  done
  die "Xvfb did not start on :99"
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

start_display

# Jobs must not see the registration token or PAT: drop them from the runner's environment.
env -u GITHUB_PAT -u RUNNER_TOKEN "$RUNNER_DIR/run.sh" &
child=$!
trap 'kill -TERM "$child" 2>/dev/null || true; wait "$child" 2>/dev/null || true; unregister; exit 0' TERM INT
status=0
wait "$child" || status=$?
unregister
exit "$status"
