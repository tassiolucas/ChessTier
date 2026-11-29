#!/usr/bin/env bash
# Prova do timeout por teste do desktopTest (regressivo rc-20261129c, shard 2 preso por 2 h).
#  vermelho: com o watchdog desligado (-PperTestTimeoutSec=0) o teste que trava de propósito NÃO termina (o `timeout` externo o corta);
#  verde:    com o watchdog (limite de 20 s) a tarefa FALHA em seguida, e o log nomeia o teste e traz o jstack.
set -uo pipefail
cd "$(dirname "$0")/../.."
fail() { echo "FAIL: $*" >&2; exit 1; }
run() { WATCHDOG_SELFTEST=1 timeout "$1" ./gradlew :composeApp:desktopTest --tests 'app.chesstier.ci.WatchdogSelfTest' -PperTestTimeoutSec="$2" --no-daemon 2>&1; }

if [ "${1:-}" != "--so-verde" ]; then
  run 240 0 >/tmp/watchdog-off.log; rc=$?
  [ "$rc" -eq 124 ] || fail "sem watchdog o teste devia travar até o timeout externo (rc=$rc)"
  pkill -f 'Gradle Test Executor' 2>/dev/null || true
  echo "vermelho ok: sem watchdog a rodada não termina"
fi
run 400 20 >/tmp/watchdog-on.log; rc=$?
[ "$rc" -ne 0 ] && [ "$rc" -ne 124 ] || fail "com watchdog a tarefa devia falhar rápido (rc=$rc)"
grep -q 'TESTE TRAVADO: app.chesstier.ci.WatchdogSelfTest.hangsForeverOnlyWhenSelfTestIsOn' /tmp/watchdog-on.log || fail "log sem o nome do teste travado"
grep -q 'jstack do executor' /tmp/watchdog-on.log || fail "log sem o jstack"
echo "verde ok: o watchdog derrubou o teste e nomeou o culpado"
