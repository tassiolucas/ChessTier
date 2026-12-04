# AGENTS.md

## Economia de contexto

- Antes de ler um arquivo inteiro, procure com grep e leia apenas o que precisar.
- Para explorar o projeto, use um subagente e traga-me apenas o resumo.
- Mostre-me o diff, não o arquivo completo.
- Não repita o que já decidimos nesta sessão.
- Se mudarmos de tarefa, proponha /compact ou uma nova sessão.
- Respostas curtas por padrão.

## Critérios de aceite (QA)

- O QA marca no corpo da issue cada critério verificado (`- [ ]` → `- [x]`) e comenta quais aceitou e como provou cada um.
- Merge e Done só com **todos** os critérios ticados.
- Faltou algum (só o aparelho prova, arte ou texto pendente, ressalva): a issue fica em `status:review` com comentário do que falta, para o Tássio revisar.

## Mapa de telas (QA)

- Toda issue de UI aprovada acrescenta ou atualiza a entrada da tela em `docs/qa/mapa-de-telas.json` (e o `.md`) no mesmo PR: deeplink de dev (`LaunchTarget`), texto esperado, print aprovado e issue de origem. O `scripts/qa/walk.sh` (qabox-reg) percorre esse mapa para investigação manual; o gate da versão é o `scripts/qa/gate-android.sh` (só o próprio do Android, ~30 min; `docs/qa/gate-android.md`), e o resto é coberto no desktop (gate de prints, Regressivo).

## Testes e CI

- Dev roda só os testes da tarefa; a suíte completa é do CI (`testes` agrega `shared`, `compose-unit`, `apk`).
- Exceção: o **gate de prints** (`PrintGate*ScreenshotTest`, job `prints`) roda em todo PR e publica a galeria (`galeria-prints`); ver `CLAUDE.md`.
- Testes de tela (`*ScreenshotTest`, `*TourTest`, pacote `sim`) saem do PR e rodam no workflow `regression.yml` (manual/agendado). Detalhes em `CLAUDE.md`.

## Fábrica (processo aprovado pelo Tássio)

1. Plano na issue com fases; cada fase declara modelo, esforço e arquivos que toca; uma fase por sessão; ~8 fases no máximo por entrega.
2. Teste antes do código; em correção, reproduzir o defeito antes de consertar.
3. Fase travada (3 commits vermelhos, ou a mesma falha em 2 seguidos): para; um ajudante resume os fatos e um modelo forte lê só o resumo e devolve causa e direção.
4. QA não corrige: relata ✅/❌ e "o que atrapalhou"; teste novo cobre só o que falhou ou foi afetado; achado de baixa severidade vira issue e não volta ao teste; até 5 ciclos.
5. Esforço alto por risco (dados, segurança, CI, permissões, publicação, mais de 5 fases), não por tamanho.
6. Decisão de produto vira issue com pergunta de múltipla escolha, e a fila segue.
7. Via rápida, sem fila: ajuste pequeno de processo ou doc (até 80 linhas).
8. CI de PR: meta verde em até 10 min; falha de infraestrutura refaz sozinha até 3 vezes; execução parada há 15 min é travada.
9. Medir pela mediana por tipo de sessão.
10. Regressivo completo (com telas) a cada lote de ~20 tarefas, ajustado pela complexidade.
11. PR que depende do Tássio traz a seção "Aprovação do Tássio (validação manual)" com checkbox próprio; o gestor só mergeia com ela marcada.

## Caminhos local e nuvem (SpaceCloud)

- **Workspace dos agentes**: `/work/ChessTier` dentro de `chesstier-devbox-1..4`. Toolchain igual à do runner: JDK 21, Android SDK 35, Xvfb em `:99`.
- **Runners self-hosted**: label `chesstier`, 4 runners (`runs-on` via `vars.CI_RUNNER`, ver `CLAUDE.md`).
- **Cache remoto do Gradle**: `$GRADLE_REMOTE_CACHE_URL`. Leitura para todos; escrita só no job da `main` com o environment `gradle-cache-writer`.
- **Artefatos de cada run**: gravados no disco do runner em `$CI_ARTIFACTS_DIR` (no host: `/mnt/cache/appdata/chesstier-runner*/artifacts/`), porque a cota de artefatos do GitHub está cheia (#199).
- Operação detalhada fica no servidor (`fabrica/infra/devbox/EXECUTION.md` e `fabrica/infra/runners/EXECUTION.md`).

## APK de debug até o aparelho

Hoje: o job `apk` de cada run grava o APK em `$CI_ARTIFACTS_DIR/apk-<run>-<sha8>/` no runner. O Tássio pega pelo share/SSH do SpaceCloud e instala no aparelho.
Opções para automatizar (decisão do Tássio, ver #110): share Samba do appdata dos runners em somente leitura, ou `adb install` pela VPN a partir de um devbox.
