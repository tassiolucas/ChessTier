# ChessTier — rotina de desenvolvimento

App de xadrez coach (Kotlin Multiplatform + Compose Multiplatform). Módulos: `shared` (regras, jogo, coach, análise, dados) e `composeApp` (UI Android/iOS/desktop).

## Regras gerais de sessão

Siga também o `AGENTS.md` na raiz (economia de contexto, respostas curtas, diff em vez de arquivo).

## Toda mudança de código segue o `/ub-mode`

**Antes de codar, carregue a skill `ub-mode`** (`.claude/skills/ub-mode/SKILL.md`): disciplina de engenharia do
Uncle Bob adaptada a este projeto — **fazer funcionar → arquitetura KMP → fazer certo → prática**.
Ela é a referência para TDD, fronteiras, tipos, estado compartilhado, portões de qualidade, commits e PR.
Vale para mim, para o Claude e para subagentes (que recebem a instrução de carregá-la também).

Resumo do que ela cobre, para você saber quando abri-la:

- domínio puro em `shared/commonMain` (sem Compose, BLE, arquivo ou rede), `expect`/`actual` fino, `composeApp` → `shared` e nunca o contrário;
- validar na fronteira (tabuleiro Chessnut, UCI, JSON salvo, banco de frases, Remote Config) e confiar por dentro;
- teste que falha primeiro, em `commonTest` / `jvmTest` / `desktopTest` (screenshot);
- portões de complexidade (CRAP), duplicação e mutação: `./gradlew :shared:qualityGates` (informativo, não bloqueia), relatórios em `shared/build/reports/quality/` (`crap.md`, `duplication.txt`, `mutation/index.html`; no CI, workflow `qualidade.yml` só em push na main e semanal, domingo (não roda em PR), artefato `portoes-de-qualidade`); código morto ainda à mão;
- commits pequenos com por quê / o quê / como provei, e o log de ações na seção "Log" do PR.

## Build e testes

**Dev nunca roda a suíte completa no PC**: só os testes da tarefa (`--tests '<classe>'`). Quem roda a suíte é o CI; o Dev lê o diagnóstico e corrige.

```
./gradlew :shared:jvmTest --tests '<classe>'
./gradlew :composeApp:desktopTest --tests '<classe>'
```

- **CI por PR** (`.github/workflows/tests.yml`): **um build por SHA**. O job `build` é o único que compila (`:shared:jvmTestClasses`, `:composeApp:desktopTestClasses`, `:composeApp:assembleDebug`) e publica o resultado como artefato do run (`build-cache`, ação `.github/actions/build-compartilhado`) e o `apk-debug`. Depois, em paralelo e só com `needs: build`: `shared` (`:shared:jvmTest`), `compose-unit` (`:composeApp:desktopTest -PscreenTests=exclude`) e `prints`; eles restauram o build e `scripts/ci/sem-recompilar.sh` reprova o job se alguma tarefa `compile*` executar em vez de sair FROM-CACHE. O agregador **`testes`** é o check de merge; falha se qualquer um falhar. Só avançar com ele verde. A medida de tamanho release (bundle/assembleRelease) roda só no push da main (`android.yml`, job `tamanho`); o AAB assinado é do `play-internal.yml`. Quem precisa do APK de um SHA ou PR (QA, gate nas qaboxes) baixa o `apk-debug` em vez de compilar: `scripts/work/qa/apk-do-sha.sh <sha|pr>` (docs/qa/atalhos.md). O cache remoto do Gradle só recebe escrita da main, por isso o PR usa o artefato.
- **Gate de prints no PR** (`prints` e `galeria`, mesmo `tests.yml`): só roda quando o PR muda UI ou recurso visual (`composeApp/src/**/ui/**`, drawables, fontes, strings, tema, goldens, mapa de telas, o próprio gate), e só nos grupos das áreas tocadas. O job `changes` decide pelo diff com `scripts/ci/prints-scope.py` (testes em `scripts/ci/test_prints_scope.py`); em dúvida roda tudo. O agregador `testes` trata job pulado como sucesso. Pasta de UI nova fora do mapa de áreas do script roda o gate inteiro.
- **Tour e simulador** ficam fora do PR e o **regressivo** roda o gate de prints inteiro (e tudo mais) (`.github/workflows/regression.yml`): manual com `gh workflow run regression.yml` (Actions > Regressivo), ou agendado se a variável do repositório `REGRESSION_SCHEDULE` for `on`. Compila uma vez (job `build`, publica também o `apk-debug`) e roda tudo em 5 shards repartidos por tempo (`composeApp/src/desktopTest/shard-tempos.txt`); publica `screenshots-*`, `tour-screenshots-*` e `simulador-*`. O QA dispara o regressivo e põe o checklist nos PRs.
- **Gate de prints (roda em todo PR)**: job `prints` (4 grupos em paralelo) de `tests.yml`, classes `app.chesstier.gate.PrintGate*ScreenshotTest`. Renderiza todas as telas de `docs/qa/mapa-de-telas.json` em retrato 360x800, paisagem 800x360 e fonte 1,3, nos estados relevantes, e reprova texto cortado/com reticências, conteúdo sob barra ou botão fixo após rolar até o fim, alvo de toque < 48dp e diferença contra as goldens em `composeApp/src/desktopTest/goldens/prints` (diff em `build/reports/prints/diff`). Galeria: artefato `galeria-prints` (`index.html`). Tela nova no mapa exige entrada em `GateScreens` (`PrintGateMapTest` confere). Mudança de layout aprovada: regravar com `-PupdateGoldens` e commitar as imagens; defeito antigo aceito fica em `known-issues.txt` (ver o README da pasta).
- **Convenção que separa teste de tela**: classe `*ScreenshotTest`, `*TourTest`, `*HeavyTest` (teste caro sem tela, ex.: carga fria dos 19,6 mil puzzles) ou pacote `app.chesstier.sim`. Teste novo de tela segue a convenção; os antigos (`MapScreenTest`, `ThemeTokensTest`, `KitGalleryTest`, `CoachBubbleTest`, `IntroRestoredStateTest`) estão listados em `screenTestPatterns` no `composeApp/build.gradle.kts`. Propriedades Gradle: `-PscreenTests=all|only|exclude` (padrão `all`), `-PshardIndex`/`-PshardCount`.
- **Runners**: `runs-on: ${{ fromJSON(vars.CI_RUNNER || '"ubuntu-latest"') }}` em todos os jobs; cada job é independente, então N runners rodam em paralelo. No GitHub-hosted o cache Gradle vem do `setup-gradle`; nos self-hosted vem do volume do servidor.

Build, instalação e teste no aparelho são feitos por mim; o Claude trabalha no código e eu devolvo logs/resultados.

Processo da fábrica (fases, travas, QA, via rápida, regressivo por lote, aprovação do Tássio): ver a seção "Fábrica" do `AGENTS.md`.

## Fluxo de issues

Board: `status:todo` → `status:doing` → `status:review` (ou `status:blocked` com comentário do motivo) → Done só quando 100% resolvido e testado.
Uma branch e um PR por issue, empilhado quando depender de outra. Issues novas nascem pelo `/explore`.
Use `gh api` (REST); GraphQL não funciona nas sessões do Claude Code.

## Agentes e travas de gasto

O gestor (sessão principal) planeja, delega, revisa relatórios e mergeia; não escreve código. Devs e QAs são subagentes, um por issue/PR.

Todo prompt de subagente leva estas travas:

- **Orçamento**: ~40 chamadas de ferramenta por tarefa. Chegou nisso sem terminar: para e reporta o estado e o que falta.
- **Tentativas**: no máximo 3 para o mesmo problema (mesmo teste, mesmo erro). Na 3ª sem sucesso: para e reporta a causa provável.
- **Logs**: sempre filtrados (`grep`/`tail`), nunca inteiros.
- **Espera**: Gradle e CI esperados num único comando longo (loop com `sleep`), não em checagens de 1 em 1.

O gestor confere a cada 30 minutos sinais externos de cada agente em execução (commits na branch, arquivos alterados na worktree, Gradle rodando, CI). Sem progresso desde a última checagem: encerra o agente e avisa o Tássio.

Merge: PR aprovado pelo QA com CI verde no head atualizado com a `main` é mergeado pelo gestor; o Tássio testa no aparelho só o que só o aparelho prova.

## Conteúdo

Fontes e licenças do material didático: `docs/conteudo/FONTES.md`. Princípios do tutor: `docs/conteudo/PEDAGOGIA.md`.
Regra de ouro: lances, posições e partidas são fatos; texto e diagramas de livro são obra e não entram. Todo texto do app é nosso, em pt-BR.
