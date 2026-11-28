# Dev Mode

Área do livro de aceite do ChessTier. Formato e status: [README](README.md). Estado por item: [status.json](status.json).

### AC-DEV-01: balançar o celular liga o Dev Mode, que libera todos os botões e fases
- **Pedido:** "um Dev Mode que a gente balança o celular e liga o Dev mode com um botão que habilita todos os botões pra poder jogar todos as fases do jogo" (2026-11-14)
- **Critério:**
  - Balançar o celular abre a opção, e ligá-la libera todas as fases.
  - Em release, o Dev Mode fica desligado, ou o Tássio decide o contrário.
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
