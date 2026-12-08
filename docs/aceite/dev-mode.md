# Dev Mode

Área do livro de aceite do ChessTier. Formato e status: [README](README.md). Estado por item: [status.json](status.json).

### AC-DEV-01: balançar o celular liga o Dev Mode, que libera todos os botões e fases
- **Pedido:** "um Dev Mode que a gente balança o celular e liga o Dev mode com um botão que habilita todos os botões pra poder jogar todos as fases do jogo" (2026-11-14)
- **Critério:**
  - Balançar o celular abre a opção, e ligá-la libera todas as fases.
  - Em release, o Dev Mode fica desligado, ou o Tássio decide o contrário. (Decidido em 2026-12-03 para o teste interno da Play: ver AC-DEV-04; a produção segue sem Dev Mode.)
- **Prova:** vídeo.
- **Roteiro:** maestro
- **Issue/PR:** #231 (aberta)
- **Status conhecido:** parcial. A issue segue aberta.

### AC-DEV-02: no Dev Mode, as fases já feitas são clicáveis e jogáveis
- **Pedido:** "o Dev Mode não está habilitando o clique nos botões das fases que já passaram … eu não consigo clicar nelas e jogar" (2026-11-15)
- **Critério:** com o Dev Mode ligado, tocar em qualquer lição de qualquer andar abre a lição.
- **Prova:** vídeo.
- **Roteiro:** maestro
- **Issue/PR:** #266
- **Status conhecido:** fechada s/ PR.

### AC-DEV-03: a semente de debug `mastered=<ids>` semeia conceitos dominados, e só no debug
- **Pedido:** achado do QA do #697: "Falta semente de debug mastered=<ids> no DebugSeed para provar conceitos que dependem de outros (ex.: Trocar quando está na frente depende de pecas-soltas)" (issue #699, 2026-11-28)
- **Critério:**
  - `mastered=pecas-soltas,garfo` deixa esses nós "Dominado" em "Meu progresso", e quem depende deles passa a "Disponível".
  - Id que não existe na árvore recusa a semente inteira (nada é semeado pela metade).
  - `lesson-match/<N>?fen=<FEN>` joga a partida da lição N a partir dessa posição (para o QA provar troca em vantagem e o progresso por partida); `fen` inválido não abre nada; sem `fen` a partida segue como hoje. A partida com `fen` não avança a trilha real. `fen=startpos` começa desde a posição inicial, como numa partida normal.
  - Documentado em `docs/qa/atalhos.md`.
  - O release não contém o parâmetro nem o código que o aplica (`DebugLaunchReleaseGuardTest`).
- **Prova:** unit.
- **Roteiro:** unit
- **Issue/PR:** #699
- **Status conhecido:** em desenvolvimento.

### AC-DEV-04: o Dev Mode também vale no app instalado pela faixa de teste interno da Play, e só nela
- **Pedido:** "adiciona o Developer Mode ao Test App para que eu consiga também testar o Developer Mode mesmo não subindo pelo USB e sim pelo app de teste aqui da Google Play." (2026-12-03). Substitui o "em release, o Dev Mode fica desligado" do AC-DEV-01 só para o teste interno.
- **Critério:**
  - Na versão instalada pela faixa de teste interno da Play, balançar o celular abre o Dev Mode com tudo o que ele libera hoje no debug (todas as fases, fases feitas jogáveis).
  - A versão de produção continua sem Dev Mode.
  - A chave é a propriedade Gradle `chesstier.devMode` (padrão `false`), ligada só por `.github/workflows/play-internal.yml`. O build segue não-debuggable, e as sementes e atalhos de debug (intent/adb) continuam só no debug.
  - O AAB de produção deve ser gerado sem a chave (ver `docs/qa/atalhos.md`, seção Dev Mode no teste interno).
- **Prova:** unit (gesto liga com a chave num build não-debuggable e não liga sem ela; só o `play-internal.yml` passa a chave); vídeo do balanço na versão da Play pelo Tássio.
- **Roteiro:** unit
- **Issue/PR:** #807
- **Status conhecido:** em desenvolvimento.

### AC-DEV-05: deeplink de debug que libera e abre o desafio do tutor de um andar, e só no debug
- **Pedido:** achado do QA do #891/#892: "lessons?floor=2 deixa o cartão do desafio do Raffi travado; só se chega nele balançando o Dev Mode ou jogando as lições" (issue #895). Pedido de `chesstier-debug://challenge?floor=2`.
- **Critério:**
  - `chesstier-debug://challenge?floor=N`, com N de 1 a 12, libera o desafio do andar N (andares abaixo vencidos, desafio aberto) e abre direto a partida contra o tutor desse andar.
  - `floor` ausente ou fora de 1..12 não abre nada.
  - O release não contém o link (nem o host no manifesto), só o `androidDebug`.
  - Documentado em `docs/qa/atalhos.md`.
- **Prova:** unit (`DebugChallengeLaunchTest`, `DebugLaunchReleaseGuardTest`).
- **Roteiro:** unit
- **Issue/PR:** #895
- **Status conhecido:** em desenvolvimento. Critério redigido a partir do texto da issue; o Dono deve confirmar.
