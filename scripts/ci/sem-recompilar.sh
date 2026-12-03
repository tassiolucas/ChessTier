#!/usr/bin/env bash
# Prova no log que o job não compilou: toda tarefa compile* do log do Gradle tem de sair UP-TO-DATE, FROM-CACHE ou NO-SOURCE.
# Uso: sem-recompilar.sh <log-do-gradle>   (o log vem de `./gradlew ... --console=plain | tee`)
set -euo pipefail
log="${1:?uso: sem-recompilar.sh <log>}"
# Linha de tarefa executada: "> Task :mod:compileKotlinJvm" sem sufixo. Ruído de configuração não conta.
exec_compila=$(grep -E '^> Task :[^ ]*[:]?compile[A-Za-z]*( |$)' "$log" | grep -Ev '(UP-TO-DATE|FROM-CACHE|NO-SOURCE|SKIPPED)$' || true)
total=$(grep -cE '^> Task :[^ ]*[:]?compile[A-Za-z]*( |$)' "$log" || true)
cache=$(grep -cE '^> Task :[^ ]*compile[A-Za-z]* (FROM-CACHE|UP-TO-DATE)$' "$log" || true)
echo "Tarefas compile*: $total (reaproveitadas: $cache)"
{
  echo "### Sem recompilação"
  echo "Tarefas compile*: $total, reaproveitadas do build do SHA (FROM-CACHE/UP-TO-DATE): $cache"
} >> "${GITHUB_STEP_SUMMARY:-/dev/null}"
if [ -n "$exec_compila" ]; then
  echo "FALHOU: tarefas compile* executaram em vez de reaproveitar o build do SHA:" >&2
  echo "$exec_compila" >&2
  exit 1
fi
[ "$total" -gt 0 ] || { echo "FALHOU: nenhuma tarefa compile* no log (log errado?)" >&2; exit 1; }
