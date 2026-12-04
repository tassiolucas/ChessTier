#!/usr/bin/env bash
# CI instável: `cmd | head -1` sob pipefail falha à toa (head fecha o pipe, cmd morre com SIGPIPE/'write error', rc 141).
# Casos reais: `make --version | head -1` no setup-ci (job apk do #804, prints do #810).
# (Correção de CI, sem AC- no livro docs/aceite; critério do Dono: o CI não falha por causa do fechamento do pipe.)
#  1. comportamento: com saída grande, `| head -1` falha sob pipefail e `| sed -n 1p` passa;
#  2. varredura: nenhum `| head` em workflow/ação (bash do Actions roda com pipefail) nem em script com pipefail.
set -uo pipefail
cd "$(dirname "$0")/../.."
fail() { echo "FAIL: $*" >&2; exit 1; }

bash -c 'set -o pipefail; seq 1 3000000 | head -1 >/dev/null' 2>/dev/null \
  && fail "premissa: seq | head -1 devia falhar sob pipefail"
bash -c 'set -o pipefail; seq 1 3000000 | sed -n 1p >/dev/null' || fail "seq | sed -n 1p devia passar sob pipefail"
echo "comportamento ok: head falha (141), sed -n 1p passa"

bad=$( { grep -rnE '\|[[:space:]]*head\b' .github --include='*.yml' --include='*.yaml'
         for f in $(grep -rlE 'set (-[a-z]*e[a-z]*u?o|-o) pipefail|set -[a-z]*o pipefail' scripts infra --include='*.sh'); do
           [ "$f" = scripts/ci/test-no-pipe-head.sh ] || grep -nHE '\|[[:space:]]*head\b' "$f"
         done; } || true)
[ -z "$bad" ] || fail "'| head' sob pipefail (troque por '| sed -n 1p'):
$bad"
echo "varredura ok: sem '| head' em passos com pipefail"
