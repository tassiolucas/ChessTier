# Atalhos de debug (QA e Maestro)

Só no **build debug**. O release não tem o filtro do deeplink, nem a semente, nem as ações (`DebugLaunchReleaseGuardTest` garante). Servem para os roteiros `.maestro/` e para o `scripts/qa/walk.sh`: abrir qualquer tela do [mapa de telas](mapa-de-telas.md) já no ponto, sem passar pelo progresso das lições nem semear `shared_prefs` à mão.

## Forma

```
adb shell am start -a android.intent.action.VIEW -d 'chesstier-debug://open/<alvo>?<parametros>' chesstier.app
adb shell am start -a android.intent.action.VIEW -d 'chesstier-debug://seed?<parametros>' chesstier.app   # só semeia, abre o início
adb shell am start -n chesstier.app/app.chesstier.MainActivity -e target puzzle/1 -e completed 0 --ez skipWelcome true
```

- Os parâmetros vêm da query do URI ou dos extras do intent (mesmo nome; a query vence). Qualquer parâmetro já pula as boas-vindas.
- **A semente é gravada na partida do processo**, antes de o app ler o disco. Para trocar de estado: `am force-stop chesstier.app` (ou `stopApp` no Maestro) e abrir de novo. Intent para app já aberto não semeia.
- **Hosts**: `open/<alvo>` (abre a tela), `seed` (só semeia e abre o início) e `challenge?floor=N` (abre o desafio do andar, seção abaixo); os dois estão no manifest do APK debug do CI (conferido no `apk-debug` do #844 com `apkanalyzer manifest print`: `chesstier-debug` com hosts `open` e `seed`, `debuggable=true`, pacote `chesstier.app`). Com o app já aberto o intent chega sem semear (só a partida do processo semeia): `am force-stop chesstier.app` antes, ou `clearState`/`stopApp` no Maestro. Se o filtro "não resolve", o APK não é o do SHA do PR (use `scripts/work/qa/apk-do-sha.sh <PR>`, que confere o `SHA` do artefato).
- **1ª visita ao andar 2 (Raffi, #844):** `floor=2` (com `elo` opcional entre 400 e 799) vence o andar 1 e **não apresenta o Raffi** (só `presented=raffi` ou lições começadas apresentam; o Dev Mode não conta). Receita: `force-stop`, `open/lessons?floor=2&elo=500&firstSteps=1&games=4`, tocar o cartão do Raffi: abre o **banner de apresentação** (sem "Rever apresentação": o filme é só da Sarah); "Começar as lições" abre a lição 1 com a fala de abertura dele; voltar cai na lista, cabeçalho "ANDAR 2 · ELO 400–800". Segunda visita ao cartão: a lista. Para pular o banner: `presented=raffi`.
- Valor inválido de semente derruba a abertura com `chesstier-debug: parâmetro de semente inválido` no logcat (nada é semeado pela metade). Alvo inválido abre o início normal.
- A semente **sobrescreve** só o que foi pedido; o resto do estado fica. Para partir do zero: `pm clear` / `clearState`.

## Semente (perfil, progresso, animações)

| Parâmetro | Efeito | Valores |
|---|---|---|
| `name` | nome do perfil | texto (vazio = sem nome) |
| `coach` | coach do perfil (`profile.coachId`: voz e escolha em Opções > Coach). Na jornada o personagem **em cena** é o do andar (Sarah no 1, Vitor no 6…), então `coach=raffi` não troca o rosto da home; para outro personagem em cena, use `floor`/`elo` | id (`sarah`, `raffi`…; `lia` e `phael` foram cancelados e abrem com a Sarah) |
| `elo` | Elo estimado do jogador. A tela mostra o Elo preso à faixa do andar atual, então sem `floor` o andar é o da faixa que contém o Elo (`elo=1500` = "TIER 6 · ELO 1500", andar do Vitor) | 0..3000 |
| `floor` | andar da torre (os de baixo ficam vencidos); com `elo`, o Elo tem de caber na faixa do andar (senão a semente é recusada) | 1..12 |
| `games` | `gamesPlayed`. Com `> 0` o diálogo "Primeira partida" não aparece (só `gamesPlayed == 0` o mostra) | 0..100000 |
| `firstSteps` | "Primeiros passos" feito (lição 1 abre) | `1`/`0` |
| `completed` | lições da trilha da Sarah concluídas; `>0` implica `firstSteps` | 0..15 |
| `presented` | tutores **apresentados** (AC-VOZ-16, marca o vídeo de apresentação como visto). `coach`, `firstSteps` e `games` **não** apresentam: a regra do produto exige vídeo visto, `completed > 0` ou posição resolvida. Para a Sarah aparecer na sheet "Contra quem você joga?" use `presented=sarah` (gate v8). `completed>0` também a apresenta | ids separados por vírgula (`sarah`) |
| `anim` | velocidade das animações (a preferência do menu da partida) | `slow` (450 ms), `normal` (260), `fast` (130) |
| `mastered` | conceitos da árvore já **dominados** (aparecem "Dominado" em Meu progresso; quem depende deles vira "Disponível"). Ids separados por vírgula, de `KnowledgeTree` (ex.: `pecas-soltas,garfo`); id inexistente recusa a semente inteira. Não semeia pré-requisitos sozinho: liste-os. Só no debug (`DebugLaunchReleaseGuardTest`, AC-DEV-03) | ids (`pecas-soltas,garfo`) |
| `lastGame` | grava uma partida perdida (mate do louco, 1 lance-chave) para a revisão | `1`/`0` |
| `cleanGame` | grava uma vitória sem lance-chave: "Revisar partidas" responde "Partida limpa, nada a revisar." (AC-REV-12) | `1`/`0` |
| `quickWin` | grava a vitória rápida 1.e4 f6 2.d4 g5 3.Dh5#: a revisão mostra as 2 chances aproveitadas (AC-REV-12) | `1`/`0` |

Essa partida semeada não conta para o Elo nem para `games`.

## Alvos (`chesstier-debug://open/<alvo>`)

| Alvo | Abre |
|---|---|
| `home`, `lessons`, `lessons/first-steps`, `lessons/trail`, `lessons/trail/<tutor>`, `lessons/1` (vídeo da Sarah) | início, torre de 12 andares (`lessons`), Primeiros passos (Voltar cai na lista de 15), **lista das 15 lições da Sarah** (`lessons/trail`), trilhas |
| `puzzle/<N>` ou `lesson/<N>` | a lição de **quebra-cabeças** N da Sarah, direto na tela de resolver (N = 1..8). Libere antes: `completed`/`firstSteps`. Com `solve=1` o app joga os lances certos da primeira posição (contam como solução de verdade) e o botão "Próxima posição" aparece com a fala ainda correndo |
| `lesson-match/<N>` | a **partida da lição** N (N = 9..15), já começada com a fala de abertura. Com `fen=<FEN>` (URL-encoded) a partida começa nessa posição, ex. uma troca em vantagem; `fen=startpos` começa **desde a posição inicial** (partida normal, lance 1; vale também nas partidas 9–12, que normalmente nascem de uma posição montada; é o atalho para provar "Desenvolver as peças" avançando numa partida comum, #706). `fen` inválido (ou `startpos` com lixo) não abre nada, e a partida com `fen` não avança a trilha real (AC-DEV-03). Ex.: `chesstier-debug://open/lesson-match/11?fen=startpos&firstSteps=1&games=4` |
| `free-play`, `free-play/setup`, `free-play/review`, `review` | jogo livre, preparar a partida, treino livre |
| `free-match` | **jogo livre com setup**, já em partida. Parâmetros: `oelo` (Elo do oponente; sem ele vale `elo`; padrão 1200), `elo` (também é o Elo da semente, que escolhe o andar: ver abaixo), `color` (`white`/`black`/`random`), `engine` (`human_maia`/`stockfish`), `board` (id do tabuleiro, padrão `classico`), `tutor` (id do tutor já escolhido como adversário, ex. `sarah`: o mesmo que escolhê-lo na sheet "Contra quem você joga?" (#792); motor Stockfish e Elo fixo do tutor, salvo `oelo`; sem `tutor` o Jogo livre fica sem tutor, AC-JOG-12; id desconhecido recusa a abertura), `fen` (posição inicial, URL-encoded) |
| `review/last` | **revisão da última partida** salva (use `lastGame=1` para ter uma) |
| `academy`, `academy/tactics`, `academy/openings`, `academy/area/<middlegame\|endgames>`, `academy/daily`, `academy/cycle`, `academy/<tema>` | academia e áreas |
| `collectibles`, `collectibles/boards` | colecionáveis e tabuleiros dos tutores |
| `help` | Ajuda e documentação (fontes, créditos, como os tutores ensinam), sobre o Início (#695) |

**Abertura por lista de lances (`moves=`, só `free-match`, #759).** Para o QA provar o nome falado de uma abertura sem depender da Maia: `moves` é a partida inteira, **os dois lados, na ordem**, em SAN ou UCI separados por vírgula (`moves=d4,d5,Bf4`). O app joga os lances do jogador por ele e o oponente responde do roteiro (a Maia só acorda se a partida sair da lista). Lance ilegal, lista vazia ou `fen` ruim não abre nada. Com `color=black` o primeiro lance da lista é do oponente.

- `chesstier-debug://open/free-match?floor=1&tutor=sarah&oelo=800&color=white&moves=d4,d5,Bf4`: Sistema de Londres (a Sarah diz `NOME.37`, "Sistema de Londres" no texto menor).
- **Lista que termina em lance do oponente** (ex. `e4,c6`): o anúncio da abertura só sai depois do lance do **jogador** (P6 é evento do jogador); o QA joga um lance a mais à mão (é o caso do Caro-Kann `NOME.09`). Termine a lista num lance do jogador para ver o nome sem mexer.
- O app espera o livro completo carregar (~1 s no PC; no emulador alguns segundos) antes de jogar a lista, e **não se joga à mão enquanto isso**: um lance seu antes do primeiro da lista faz o atalho desistir (`moves=: parou no lance N` no log); com o embutido a Vienense (`e4,e5,Nc3`) não é teoria e a Sarah dizia "A teoria acabou" (#766).
- Com `fen=` a lista parte dessa posição. **O `fen` exige `%2F` no lugar de cada `/`** (e `%20` nos espaços): `fen=7k%2F8%2F5K2%2F8%2F8%2F8%2F8%2F6Q1%20w%20-%20-%200%201`. Com `/` solta a URI quebra no meio do valor e o atalho é recusado.
- Para ver a abertura sair do livro completo e do embutido, rode o mesmo `moves=` antes e depois do livro carregar; o nome falado tem de ser o mesmo (`OpeningNameReachTest`).
- Cobertura: `DebugSeedTest` (`free match moves list…`, `scripted engine…`).

**Falas forçadas na partida (`fala=`, só `free-match`, AC-LAY-01, #714).** Para o QA provar o balão longo e o painel de ensino sem esperar a partida render: (AC-JOG-12: o Jogo livre normal não tem tutor; o `fala=` é o único caminho que o devolve, só em debug.)

| Atalho | Efeito |
|---|---|
| `free-match?floor=1&oelo=800&fala=longa` | com a partida no ar e a saudação no balão, a Sarah diz a fala real `OPINIAO.queen_early_poor.1` do catálogo (108 caracteres, com clipe de voz): "Dama cedo vira alvo, porque o adversário ataca com uma peça menor e você tem de fugir. Cavalo e bispo antes." É a fala mais longa da partida no catálogo; o número de linhas depende da largura e da fonte (não medido aqui: confira no emulador em retrato com fonte 1,3 se passa das 4 linhas da janela e rola por dentro). |
| `free-match?floor=1&oelo=800&fala=ensino` | abre o momento de ensino ("Posso te mostrar uma coisa?", seta e5, fala `ENSINO.resposta`) com "Seguir jogando", "Tentar de novo" e "Voltar meu lance". "Seguir jogando" fecha o painel; os outros dois só fecham também (não há lance real a desfazer). |

| `free-match?floor=1&oelo=800&fala=sequencia` | AC-VOZ-13, lances injetados (não depende do motor nem do modo tela): a Sarah diz a fala de rotina `OPINIAO.queen_early_poor.1` e, atrás dela, a narração `PARTIDA.mova` (`narration = true`, o mesmo caminho do lance do adversário). Esperado no log: os dois balões nessa ordem e zero `cortada`. Roteiro `ac-voz-13-sequencia`. |
| `free-match?floor=1&oelo=800&fala=erro-grave` | AC-VOZ-13: a fala de rotina longa e, 1,5 s depois de ela entrar no ar, o alerta `ERRO.captura.1` com `alert = true` (o mesmo do E1+BLUNDER). Esperado no log: `balão sarah cortada [OPINIAO.queen_early_poor.1] ... por: erro grave` e nenhum outro corte. Roteiro `ac-voz-13-erro-grave`. |

**`puzzle/<N>?solve=1&fala=longa` (AC-VOZ-05, #782).** Resolvida a posição, a Sarah diz a fala longa conhecida `OPINIAO.queen_early_poor.1` com o clipe repetido 4x (~30 s de áudio, o texto uma vez). A tela do puzzle troca o balão do acerto por essa fala (`debugPuzzleLine`, #787) e fala por `speakLesson`; o texto aparece quando a fala começa (`AC-VOZ-05`, `LessonPuzzleVoiceQueueTest`). O roteiro espera o balão "Dama cedo vira alvo…" e toca em "Próxima posição" logo depois: o toque sempre pega uma fala em curso, mesmo com o emulador sob carga. Sem `solve=1`, `fala` é ignorado fora do `free-match`.

**`lessons/trail?scroll=top|bottom` (AC-LAY-01, QA #782).** A lista das 15 lições abre rolada até a próxima lição (`completed=3` esconde o cabeçalho ~3.300 px acima em paisagem com fonte 1,3). `scroll=top` abre a lista já no topo (cabeçalho "ANDAR 1 · ELO 0–400") e `scroll=bottom` já no fim (cartão "Primeiros passos"), sem swipe nem `scrollUntilVisible`. Só vale em `lessons/trail`; outro valor, ou o parâmetro em outro alvo, recusa a abertura. Coberto por `LessonsDebugScrollTest` e `LaunchTargetTest`.

`fala` com outro valor recusa a abertura (como `fen` inválido). Nos dois casos use `am force-stop` antes (a semente e a ação só valem na partida do processo). Os dois valem só no debug: `DebugFreeSpeech` é tipo inerte em `shared`, o parâmetro é lido só em `androidDebug/DebugLaunch.kt` e o stub de release não o conhece (`DebugLaunchReleaseGuardTest`). Cobertos por `FreeMatchLaunchScreenshotTest`, `LaunchTargetTest` e `DebugSeedTest`.

**Quem está em cena na partida livre.** O cabeçalho da partida é `ANDAR <n> · <TUTOR>` (ex.: `ANDAR 1 · SARAH`) e o tutor é o do **andar** da semente, não o `coach` (que só troca a voz/escolha em Opções). Sem `floor`, o andar sai do `elo` da semente: `elo=800` abria a Carol. Para a Sarah em cena contra um oponente de Elo 800: `free-match?coach=sarah&floor=1&oelo=800`. `floor=1&elo=800` é recusado (Elo fora da faixa 0–400 do andar). Coberto por `DebugSeedTest` (`free match opponent elo has its own key…`) e, nos roteiros, por `MaestroScriptsTest`.

Alvo com parâmetros inválidos (`free-match` com `fen` ruim, `puzzle/9`, `lesson-match/3`) não abre nada além do início.

### Onde cada tela do mapa cai

| Tela do mapa (`id`) | Atalho |
|---|---|
| `home`, `lessons-map`, `first-steps`, `trail-sarah`, `trail-raffi`, `intro-video` | `home`, `lessons`, `lessons/first-steps`, `lessons/trail`, `lessons/trail/raffi`, `lessons/1` |
| `play-lesson` | `puzzle/<N>` |
| partida da lição | `lesson-match/<N>` |
| `free-play`, `free-setup`, `free-match`, `mistake-review` | `free-play`, `free-play/setup`, `free-match?...`, `free-play/review` |
| revisão da última partida | `review/last?lastGame=1` |
| `academy`, `openings-list`, `tactics-*`, `area-*` | `academy`, `academy/openings`, `academy/tactics`, `academy/daily`, `academy/cycle`, `academy/area/<área>` |
| `collectibles`, `tutor-boards`, `tutor-videos` | `collectibles`, `collectibles/boards`, `collectibles/videos` |
| `help` | `help` |

(`welcome`, `board-picker` e as telas de fim de lição continuam manuais, como no mapa.)

## Desafio do tutor de um andar (AC-DEV-05, #895)

```
adb shell am force-stop chesstier.app
adb shell am start -a android.intent.action.VIEW -d 'chesstier-debug://challenge?floor=2' chesstier.app
```

Libera e abre **direto a partida do desafio** do tutor do andar `N` (1..12), sem jogar as lições nem balançar o Dev Mode. Antes, `lessons?floor=2` deixava o cartão do desafio do Raffi travado.

- **Semente**: andares abaixo de `N` vencidos, andar `N` com o desafio aberto (4 lições feitas, como no jogo real), acima de `N` travados. Como toda semente, é gravada na partida do processo: faça `force-stop` antes.
- **Ação**: marca o desafio do andar (`beginChallenge`, a vitória dá a insígnia) e abre a partida contra o tutor do andar (1 Sarah, 2 Raffi, ...). Voltar cai na lista de Aulas.
- `floor` é obrigatório e vai de 1 a 12; ausente ou fora disso **não abre nada** (e a semente é recusada), em vez de abrir o tutor errado.
- Para só deixar o cartão aberto e tocar nele na lista, use a semente comum e o Dev Mode; este link é o caminho curto.
- **Só no debug**: o host `challenge` está só no `src/debug/AndroidManifest.xml`, e o release tem o stub que ignora qualquer intent (`DebugLaunchReleaseGuardTest`, `the challenge deep link exists only in the debug source set_ACDEV05`). O app do teste interno da Play (Dev Mode ligado, mas não debuggable) também **não** tem o link.
- Cobertura: `DebugChallengeLaunchTest` (andares 1 a 12 abrem o desafio certo, semente abre o cartão, `floor` inválido não abre nada).

## APK debug pronto do SHA (#815, #816)

**Um build por SHA.** O job `build` de `tests.yml` (PR) e o de `regression.yml` (Regressivo, inclusive o de uma tag) compilam uma vez e publicam o artefato `apk-debug`: `ChessTier-debug-<sha8>.apk` (assinado com a chave de debug, sem segredos) e um arquivo `SHA` com o commit completo. A qabox e o gate **baixam em vez de compilar**:

```
scripts/work/qa/apk-do-sha.sh <sha|pr|tag|branch> [pasta] # imprime o caminho do .apk (aceita origin/main e nomes de branch)
scripts/work/qa/apk-do-sha.sh 816                        # ponta do PR #816
scripts/work/qa/apk-do-sha.sh --release 906               # APK release (R8, chave debug) do workflow Release smoke: /ci-share/apk-release/<sha> ou artefato apk-release
scripts/work/qa/apk-do-sha.sh v1.2.0                     # APK do run do Regressivo daquela tag (o mesmo do gate)
scripts/work/qa/apk-do-sha.sh origin/main                # APK da ponta da main
# O build guarda o APK de cada SHA em /ci-share/apk/<sha> por 3 dias (vale mesmo com a cota de artefatos estourada, #885); o script olha lá primeiro e cai no artefato `apk-debug`.
scripts/qa/run-maestro.sh -a "$(scripts/work/qa/apk-do-sha.sh 816)"
# saída 3 = sem apk-debug utilizável (nenhum run com artefato ou espera de APK_ESPERA_S, padrão 1200 s, esgotada): compile local; 1 = erro (APK de outro commit)
```

O script resolve o commit, procura o run em `tests.yml` e depois em `regression.yml` (`gh run list --commit <sha> -w <workflow>`), baixa com `gh run download <run> -n apk-debug` e **confere o `SHA` do artefato**: se for de outro commit, falha. Retenção: 3 dias no PR, 7 no Regressivo. Só compile local se o build ainda não terminou, o artefato expirou ou o PR não rodou o CI; o APK testado tem de ser o do último commit do PR.

## Roteiros Maestro

**Partida livre pelos roteiros (#780/#792/#779):** o Jogo livre não tem tutor; "Começar a partida" abre a sheet "Contra quem você joga?". Os roteiros de voz da Sarah abrem `free-play/setup?...` (`presented=sarah` marca a Sarah como apresentada; `coach`/`firstSteps`/`games` não, gate v8), tocam "Começar a partida", escolhem "Sarah" e tocam "Jogar"; os demais tocam só "Jogar" (motor). `ac-voz-07-aberturas` usa `free-match?tutor=sarah&moves=` e prova no log os nomes `NOME.27/37/09` (`fala-id`).

`.maestro/`: `primeiros-passos`, `puzzle-1`, `licao-11-partida`, `jogo-livre-revisao`, `paisagem-fonte13`. Cada um começa com `clearState` + `openLink` do atalho, tira prints com nome estável (`takeScreenshot: <roteiro>-NN-<passo>`) e, pelo runner, tem o logcat `ChessTier`/`ChessTier/Voice` gravado.

```
scripts/qa/run-maestro.sh -a composeApp/build/outputs/apk/debug/composeApp-debug.apk [-o saida] [--only puzzle-1,licao-11-partida]
```

Nas qaboxes o Maestro está em `/work/.home-maestro/.maestro/bin/maestro` (o script usa esse caminho se `maestro` não estiver no PATH; `--maestro`/`MAESTRO=` troca). Saída: `<saida>/<roteiro>/{prints/, logcat.txt, maestro.log, resultado.txt}` e `<saida>/resumo.md` (resultado, nº de prints, linhas `ChessTier/Voice`, segundos). `paisagem-fonte13` roda com rotação em paisagem e `font_scale` 1.3; o runner restaura os dois.

Os roteiros afirmam texto concreto de cada tela (título, botão, balão) e **falham** com tela vazia ou errada; nenhum usa `assertVisible ".*"` (`MaestroScriptsTest` confere). `puzzle-1` abre `puzzle/1?solve=1`, espera "Próxima posição" durante a fala, toca nele e exige "Posição 2 de …". Os que abrem partida passam `games=4` e, por garantia, dispensam "Primeira partida" se ele aparecer. `paisagem-fonte13` rola até o elemento-chave aparecer inteiro (`visibilityPercentage: 100`).

Prints: o runner procura cada `takeScreenshot: <nome>` em `--test-output-dir`, em `~/.maestro/tests/<ts>/` e na pasta de prints, copia para `prints/<nome>.png` e o resumo mostra `achados/esperados`; print faltando **falha** o roteiro. ANR do System UI: o runner toca em "Wait"/"Aguardar" antes do roteiro e a cada 3 s durante ele (`ANR_POLL` muda o intervalo); o resumo conta quantos tratou. O runner é testado com adb e Maestro de mentira (`scripts/qa/test_run_maestro.py`).

## Como o release fica de fora

- O filtro do deeplink (`chesstier-debug`, hosts `open` e `seed`) está só em `composeApp/src/debug/AndroidManifest.xml`.
- `debugLaunchFrom` e `debugSeedFrom` têm implementação em `androidDebug` e um stub em `androidRelease` (`null` / `Unit`, sem referência a semente nem alvos).
- `DebugSeed` e `debugFreeMatch` (`shared/.../qa/DebugSeed.kt`) são dados inertes, testados em `DebugSeedTest`; nenhum código de produção os chama fora do `androidDebug`.
- `DebugLaunchReleaseGuardTest` (desktopTest) confere tudo isso nos fontes; ao criar atalho novo, mantenha o ponto de entrada em `androidDebug`.

## Dev Mode no teste interno da Play (AC-DEV-04)

O gesto de balançar o celular abre o Dev Mode (todas as fases, fases feitas jogáveis) em dois tipos de build:

- **debug** (`FLAG_DEBUGGABLE`), como sempre;
- **release gerado com `-Pchesstier.devMode=true`**: vira `BuildConfig.DEV_MODE`. O padrão é `false`. Só o `.github/workflows/play-internal.yml` passa a chave, para o Tássio testar o Dev Mode pelo app de teste interno da Play. O build continua não-debuggable.

O que a chave **não** liga: as sementes e os atalhos de debug (`chesstier-debug://`, `DebugSeed`, `skipWelcome`) continuam só no debug (`DebugLaunchReleaseGuardTest`). Nada de dados é exposto por intent/adb.

**Produção:** o AAB de produção deve ser gerado **sem** a chave. Hoje não existe workflow de produção; o único envio é o `play-internal.yml`. Por isso, **não promova o AAB da faixa interna para a produção**: ele tem o Dev Mode. Quando houver um workflow de produção, ele não pode conter `chesstier.devMode`. O `DevModeWorkflowGuardTest` falha se qualquer outro workflow passar a chave, ou se um workflow de produção (nome com "prod" ou `track: production|beta|alpha`) a tiver.
