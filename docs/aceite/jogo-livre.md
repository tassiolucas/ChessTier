# Jogo livre e partida livre

Área do livro de aceite do ChessTier. Formato e status: [README](README.md). Estado por item: [status.json](status.json).

### AC-JOG-01: partida livre contra o motor, escolhendo Elo, motor e tabuleiro
- **Pedido:** "uma tela de jogo clássica, onde a pessoa selecionasse ali o elo, … qual motor de IA vai usar …, escolheu o tipo de tabuleiro" (2026-11-15)
- **Critério:** a tela de configuração tem o Elo, o motor e o tabuleiro, e a partida começa com essas escolhas.
- **Prova:** print da configuração e log do motor e do Elo usados.
- **Roteiro:** desktop-print e maestro
- **Issue/PR:** #269 (PR #429)
- **Status conhecido:** entregue (PR).

### AC-JOG-02: a aba se chama "Jogo Livre"
- **Pedido:** "Aqui poderia ser Jogo Livre" (2026-11-15)
- **Critério:** o rótulo da aba é "Jogo livre".
- **Prova:** print.
- **Roteiro:** desktop-print
- **Issue/PR:** #286
- **Status conhecido:** fechada s/ PR (provavelmente entrou por integração).

### AC-JOG-03: ritmos Bullet, Blitz, Rápido e Clássico, e Elo editável
- **Pedido:**
  - "Coloque aqui as opções de xadrez do mundo conhecido … Blitz Bullet e Xadrez pensado" (2026-11-15)
  - "Esse cara aqui pode ser um texto editável do Elo Rating" (2026-11-15)
- **Critério:** os 4 ritmos aparecem e o relógio segue o ritmo escolhido. O Elo é editável.
- **Prova:** print em retrato, em paisagem e com fonte 1,3.
- **Roteiro:** desktop-print
- **Issue/PR:** #308, #670 (PR #673, #676)
- **Status conhecido:** parcial. O walk de 27/11 viu Bullet e Blitz e o "Elo 1100" cortados em paisagem com fonte 1,3.

### AC-JOG-04: Elo do adversário em slider
- **Pedido:** "Vamos mudar isso para um slider" (2026-11-21)
- **Critério:** "Menos 100 / Mais 100" deu lugar a um slider.
- **Prova:** print.
- **Roteiro:** desktop-print
- **Issue/PR:** #544 (PR #551)
- **Status conhecido:** entregue (1106).

### AC-JOG-05: "No meu nível" usa o meu Elo atual
- **Pedido:** "No meu nível não está pegando o perfil do Elo Rating meu atual." (2026-11-21)
- **Critério:** com um perfil semeado com Elo 640, "No meu nível" põe o adversário em 640.
- **Prova:** unit e print.
- **Roteiro:** unit
- **Issue/PR:** #545 (PR #551)
- **Status conhecido:** entregue (1106). Desde o #790 fase 2 o "No meu nível" é o "Médio" da bottom sheet (AC-JOG-13).

### AC-JOG-06: a aba Jogo livre é a própria partida, no design system, retomando a partida em andamento
- **Pedido:** "Quando a pessoa clica em jogo livre … retomar a partida que ela tava jogando" (2026-11-16, Code Review)
- **Critério:**
  - Com uma partida em andamento, abrir a aba mostra a partida no lance em que parou.
  - Não há blocos laranja.
- **Prova:** print e vídeo.
- **Roteiro:** maestro
- **Issue/PR:** #356 (PR #373)
- **Status conhecido:** entregue (PR).

### AC-JOG-07: sem a tela "Retomar a partida"; voltar só pausa e a barra de navegação fica embaixo
- **Pedido:** "Não precisa ter essa tela. Se ao voltar voce sai da tela deveria ser so um pause … E deveria só ter a barra de navegação em baixo" (2026-11-19)
- **Critério:**
  - Não existe a tela intermediária.
  - O botão Voltar pausa o relógio.
  - A barra inferior aparece na partida livre.
- **Prova:** print e vídeo.
- **Roteiro:** maestro
- **Issue/PR:** #494 (PR #500, #618)
- **Status conhecido:** entregue (PR).

### AC-JOG-08: ao fechar e reabrir o app, a partida livre mantém o tempo
- **Pedido:** "quando eu volto a partida finaliza por causa do tempo zerado … mesmo quando o tempo é infinito" (2026-11-26)
- **Critério:** jogar 3 lances, apertar HOME e fazer force-stop. Ao reabrir, a partida continua com o relógio no valor salvo, inclusive no modo que conta para a frente.
- **Prova:** vídeo e log.
- **Roteiro:** maestro
- **Issue/PR:** #653 (PR #656)
- **Status conhecido:** entregue. O walk de 27/11 confirmou ("relógio sobrevive a HOME + force-stop").

### AC-JOG-09: escolher brancas ou pretas antes de jogar (inferido)
- **Pedido:** "primeiro poderia ter uma seleção de brancas ou pretas" (2026-11-16, Code Review, sobre "Jogar a partir daqui")
- **Critério:** a configuração da partida tem um seletor de cor.
- **Prova:** print.
- **Roteiro:** desktop-print
- **Issue/PR:** não identificada
- **Status conhecido:** desconhecido.

### AC-JOG-10: a partida livre não dá Elo
- **Pedido:** decisão do Tássio na Mesa (2026-11-30): "a partida livre NÃO dá Elo". Vale o texto da tela, "Fora da história: não muda seu Elo". O pedido original do Code Review (2026-11-16) foi: "No jogo, se ela enfrentar um bot e perder, ela vai perder a Hello8".
- **Critério:** ao fim da partida livre (vitória, derrota ou empate) o Elo do jogador não muda e a tela final não mostra "ELO GANHO +N".
- **Prova:** unit e print.
- **Roteiro:** unit
- **Issue/PR:** #626 (fechada s/ PR), #757, #984 (revanche: `FreeRematchTest.rematchOfAFreeMatchNeverChangesTheTankElo`)
- **Status conhecido:** verde por unit (`FreeMatchTest.winningAFreeMatchNeitherChangesEloNorShowsEloGained`). A decisão substitui o pedido do Code Review de perder Elo contra bot, no Jogo livre.

### AC-JOG-11: a partida livre não mostra o cabeçalho "ANDAR 1" nem repete o aviso de primeira partida
- **Pedido:** inferido da queixa de 27/11 sobre pontas soltas na Partida Livre
- **Critério:** a partida livre não tem rótulo de andar, e o aviso de primeira partida só sai uma vez.
- **Prova:** print.
- **Roteiro:** desktop-print
- **Issue/PR:** #677
- **Status conhecido:** corrigido no PR (cabeçalho "JOGO LIVRE", sem aviso de primeira partida; a livre também não altera knowledge/stats/concepts). Falta print.

### AC-JOG-12: o Jogo livre não tem tutor, só o tabuleiro e o motor
- **Pedido:** decisão do Tássio na Mesa (2026-12-01, #790, fase 1): "o Jogo livre fica sem tutor. Só o tabuleiro e o motor de xadrez como adversário, sem busto, sem balão, sem voz e sem comentários de tutor. Vale desde a primeira instalação." Na revisão de partida livre também sem tutor, até a fase 2.
- **Critério:**
  1. Na partida livre não há busto, nome de tutor nem balão; o adversário aparece como "Motor de xadrez", com o relógio dele e os avisos do motor.
  2. Nenhuma fala (voz ou texto) de tutor na partida livre: sem convite de abertura, sem comentário de lance, sem fala de fim de partida. Vale com a Sarah já apresentada ou não.
  3. A revisão de uma partida livre (logo ao terminar ou pelo histórico) segue funcionando com as setas e o detalhe do lance, mas sem voz, balão ou rosto; o botão diz "Rever a partida".
  4. A partida livre fica marcada no histórico (`GameRecord.free`); partidas salvas antes valem como não livres.
  5. As partidas das Lições, do mapa e dos desafios não mudam.
- **Prova:** unit e print (retrato, paisagem e fonte 1,3).
- **Roteiro:** unit (`FreeGameHasNoTutorTest`) e desktop-print
- **Issue/PR:** #790 (PR #780)
- **Status conhecido:** entregue (PR do #780), falta o vídeo no aparelho. Fase 2 (#790): bottom sheet com a escolha do adversário (motor ou tutor liberado) e da dificuldade, em PR separado.

### AC-JOG-13: antes do Jogo livre, escolher o adversário (motor ou tutor liberado) e a dificuldade
- **Pedido:** decisão do Tássio na Mesa (2026-12-01, #790, fase 2): "antes de começar o Jogo livre, abre uma bottom sheet de seleção de adversário: a opção sem tutor, só o motor; cada tutor JÁ liberado (apresentado nas Lições), com o Elo fixo daquele tutor; a dificuldade Fácil / Médio / Difícil, escolhida antes do jogo." Substitui a escolha de "Elo do adversário" ("Um pouco mais fácil / No meu nível / Um pouco mais difícil", AC-JOG-05).
- **Critério:**
  1. "Começar" na configuração do Jogo livre abre uma bottom sheet com o adversário e a dificuldade; a partida só começa ao confirmar.
  2. O adversário "Motor de xadrez" (sem tutor) é o padrão. Cada tutor apresentado nas Lições aparece com nome, rosto e Elo; tutor não apresentado não aparece (nem bloqueado, sem rosto e sem voz).
  3. Dificuldade Fácil / Médio / Difícil, Médio como padrão. Motor: Elo = base −100 / 0 / +100, e a base é o Elo do jogador (o que os três botões faziam) até a pessoa mexer no slider, que continua na configuração como ajuste fino da base. Tutor: Elo = Elo fixo do tutor (meio da faixa dele no Roster) −100 / 0 / +100; o slider não vale.
  4. Os três botões "Um pouco mais fácil / No meu nível / Um pouco mais difícil" saem da configuração (substituído por Fácil/Médio/Difícil).
  6. O Voltar do sistema fecha a bottom sheet primeiro (também na aba, onde não há tela anterior). A linha de cada adversário mostra o Elo efetivo da dificuldade escolhida. No motor, se base −100 cair abaixo do piso do Maia (1100), vale o Stockfish iniciante, para o Fácil ser mais fácil que o Médio.
  5. Com um tutor escolhido, a partida é contra ele (busto, nome e Elo calculado; o aviso antes do primeiro lance é o do Jogo livre, Elo fixo e sem andar a conquistar); com o motor, vale o AC-JOG-12 (sem tutor). O Elo do tutor escolhido não é reajustado durante a partida e a partida continua não dando Elo (AC-JOG-10).
- **Prova:** unit (`FreeOpponentChoiceTest`) e print da bottom sheet (retrato, paisagem e fonte 1,3).
- **Roteiro:** unit e desktop-print
- **Issue/PR:** #790 (fase 2)
- **Status conhecido:** entregue no PR da fase 2 (unit, UI e prints verdes), falta o vídeo no aparelho. Depende do #780 (`TutorPresentation`, `GameRecord.free`) só pela fala do tutor escolhido: a fala do tutor na partida livre fica para o merge dos dois.

### AC-JOG-14: sem lição no meio da partida
- **Pedido:** "um tutorial no meio da partida não faz sentido; ele deve ficar para a revisão" (Tássio, 2026-11-30, #771)
- **Critério:** durante o Jogo livre e a partida da história não aparece o botão "Ver lição: …" (nem outro atalho para a Academia); a Sarah continua comentando (balão e fala) como antes, inclusive nas falas que antes traziam o botão.
- **Prova:** unit (a partida não expõe destino de lição) e print (Jogo livre com a fala "peça sem defesa" sem botão, retrato, paisagem e fonte 1,3).
- **Roteiro:** unit
- **Issue/PR:** #771
- **Status conhecido:** pedido novo; o botão era o chip do #579.

### AC-JOG-15: o Jogo livre não trava no fim da partida
- **Pedido:** "quando eu venço uma partida no jogo livre, sem ter selecionado nenhum personagem, ele está travando no final do jogo... nenhuma interação com a tela funciona" (Tássio, 2026-12-16, iPhone, TestFlight 111; no print o relógio do motor estava em 0:01).
- **Critério:**
  1. O mate do aluno no Jogo livre sem tutor mostra a tela de fim (resultado, revisão e histórico) e os botões e abas respondem.
  2. Uma partida acabada por tempo (inclusive o relógio do motor zerando enquanto ele pensa) continua acabada: o lance do motor que chega depois do fim, ou o erro dele, não devolve a partida a "esperando o aluno" nem emite lance.
- **Prova:** unit (`FreeMatchMateFreezeTest`, `EngineFlagWhileThinkingTest`) e tela (`FreeMatchMateScreenTest`).
- **Roteiro:** unit e desktop
- **Issue/PR:** branch `fix/jogo-livre-trava-fim`
- **Status conhecido:** o mate sem tutor já passa nos testes (não reproduz sozinho); o caminho do relógio do motor zerando com ele pensando reproduziu e foi corrigido. Falta confirmar no aparelho.

### AC-JOG-18: com a rede do motor ausente ou corrompida, o adversário sempre responde o lance
- **Pedido:** achado do QA do #1012 (2026-12-26, #1016): com a rede do Stockfish baixada corrompida (sha256 errado), o adversário não jogou e o app ficou em "A rede … ainda não foi baixada", sem se recuperar em 3 partidas novas.
- **Critério:**
  1. Sem a rede (ausente, corrompida ou motor real que não sobe), o adversário joga com o motor básico; nenhum lance do jogador fica sem resposta nem vira "engine_error" por causa da rede.
  2. Arquivo com sha256 errado nunca é aceito: é descartado e o download é tentado de novo na mesma partida, no máximo 4 vezes, com espera crescente (2 s, 4 s, 8 s). Esgotadas, segue com o motor básico ("Sem rede: jogando com o motor básico.") e a próxima partida tenta de novo.
  3. Um arquivo parcial sobrando de outra versão não trava a rede para sempre.
  4. A Maia joga com a própria rede mesmo sem as redes do Stockfish no aparelho: abrir a Maia nunca pede as opções de rede do Stockfish.
  5. Motor real que falhou ao iniciar ou jogar é parado (sem processo vivo) e não é reiniciado a cada lance na mesma partida; tenta de novo só num novo início de partida ou quando um download termina depois da falha.
  6. Rede com o nome final mas truncada ou corrompida: depois de uma falha do motor real, em segundo plano (o motor básico responde na hora), os arquivos das redes são conferidos; o que não confere é apagado e baixado de novo (as mesmas 4 tentativas) e, chegando a rede boa, o motor real assume. A conferência é só depois de falha, nunca a cada início; arquivo que confere nunca é apagado nem baixado de novo; sem internet só se apaga o que dá para provar ruim (rede do Stockfish: o nome traz os 12 primeiros hex do sha256; rede da Maia: só com o manifesto, senão fica como está). A conferência usa a trava de `EngineNets`, então o analista espera e não baixa em duplicata.
  7. Motor real mudo (processo vivo que nunca responde, como o lc0 com rede da Maia truncada) não deixa o adversário sem lance: passado o limite (30 s para iniciar; 30 s mais o tempo de pensar do motor para o lance; 120 s para uma análise) conta como falha, o motor real é parado (o processo morre, sem thread presa), o motor básico joga e a rede é conferida como no critério 6. Arquivo bom com aparelho lento só cai para o básico nessa partida, sem apagar nada. Sair da partida com o motor mudo não trava e não é falha do motor.
  8. Quando a conferência apaga um arquivo, o motor real é tentado de novo assim que todas as redes estiverem no disco, quem quer que as baixe (o adversário ou o analista); falha com arquivo bom continua sem reiniciar a cada lance. Se o download parou por falta de Wi-Fi e a rede continua faltando, o lance seguinte pede de novo, sem esperar e sem dois downloads juntos. Quando o motor real assume no meio da partida, o aviso "Sem Wi-Fi"/"Baixando" sai da tela ("Rede pronta.").
  9. Analista mudo (#1020): o Stockfish da análise vivo que nunca responde não trava a fila de análise. Há limite para iniciar (60 s, mais que o dobro dos 25 s que o motor bom levou no emulador) e para cada posição (o tempo de pensar mais 30 s); aparelho lento dentro do limite não é cortado. Passado o limite o processo é morto (sem thread presa), a posição falha pelo caminho de falha da fila (sem análise, como motor que falhou) e a posição seguinte sobe um processo novo; o trinco da fila e o de `EngineNets` não ficam presos. Depois de 3 estouros seguidos não reinicia mais, até uma análise dar certo, a fila recomeçar (partida nova ou takeback) ou parar. Fechar a revisão no meio de uma análise é cancelamento: solta quem pediu na hora, não mata o processo saudável e não conta como estouro; a chamada termina sozinha em segundo plano (resultado descartado) e a análise seguinte a espera, dentro do limite dela, sem subir outro processo (nem outro início, se o cancelado era o início); só se a pendente estourar o limite o processo morre, conta como estouro e sobe um novo. Parar o analista (`stop`) no meio do início é falha daquela posição (sem análise), nunca cancelamento de quem pediu. Rede recém-descartada é uma linha de log normal, sem stack trace, também na fila; outras falhas continuam em nível de erro.
- **Prova:** unit (`OnDemandNetEngineTest`: `realEngineThatCannotStartWithCachedNetFallsBackToLight`, `corruptDownloadIsDiscardedAndRetriedInTheSameGame`, `staleHalfFileFromAnotherVersionDoesNotBlockTheNetForever`, `alwaysCorruptDownloadStopsAfterTheLimitAndNeverCachesTheFile`, `maiaNeverAsksForTheStockfishNetOptions`, `realEngineThatFailedIsNotRestartedOnEveryMove`, `realEngineIsRetriedWhenADownloadEndsAfterItFailed`, `realEngineThatFailedToStartIsStopped`, `realEngineThatFailedMidGameIsStoppedAndStopStopsItToo`, `truncatedNetWithFinalNameIsDiscardedRedownloadedAndTheRealEngineTakesOver`, `truncatedStockfishNetIsDiscardedEvenWithoutInternet`, `goodNetWhenTheEngineFailedForAnotherReasonIsKeptAndNotDownloaded`, `netIsNotCheckedOnEveryStartOnlyAfterAFailure`, `maiaFileThatCannotBeCheckedOfflineIsNotDeleted`, `maiaFileThatDoesNotMatchTheManifestIsReplacedWhenOnline`, `theMoveDoesNotWaitForTheCheck`, `checkAndRedownloadHoldTheNetsLockSoTheAnalystWaitsAndDownloadsOnce`, `realEngineThatNeverStartsFallsBackAfterTheStartTimeout`, `realEngineThatNeverAnswersTheMoveFallsBackAfterTheMoveTimeout`, `muteMaiaWithBadFileAndInternetIsDiscardedRedownloadedAndTheRealEngineTakesOver`, `muteMaiaWithoutInternetKeepsTheFileAndTheLightEnginePlays`, `muteMaiaWithGoodFileDeletesNothingAndIsNotRestartedPerMove`, `netDownloadedByAnotherLetsTheRealEngineTakeOverAndClearsTheNotice`, `missingNetAfterNoWifiIsRetriedOnTheNextMoveWithoutBlockingOrDoubleDownload`, `leavingTheGameWithAMuteEngineDoesNotHangAndIsNotAnEngineFailure` e, com thread bloqueada de verdade, `OnDemandNetEngineBlockingTest` e, para o critério 9, `GuardedAnalystTest`).
- **Roteiro:** unit; QA no aparelho (Android, rede corrompida ou sem rede).
- **Issue/PR:** #1016, #1020
- **Status conhecido:** corrigido no PR do #1016 (critério 9: PR do #1020, o `StockfishAnalyst` em si é só Android e não roda na JVM); falta o QA no aparelho. Causa do erro com a Maia: `stockfishNetOptions()` era avaliado antes do `takeIf` do tipo de motor. Causa da corrupção do arquivo não provada.

### AC-JOG-19: o motor do adversário não sobrevive à partida nem à saída dela
- **Pedido:** achado do QA do #1017 (2026-12-26, #1018): o processo do adversário (`lc0` ou Stockfish real) seguia vivo depois de voltar à Início e depois de a partida terminar por desistência (mais de 75 s no emulador); com a Maia muda, 25 s depois de sair o log ainda dizia "motor real falhou (não respondeu em 30s)".
- **Critério:**
  1. Partida terminada por qualquer motivo (mate, empate, desistência, tempo): o motor do adversário é parado e nenhum processo dele fica vivo. A análise e a revisão da partida têm motor próprio e seguem funcionando.
  2. Saiu da partida (Voltar, outra aba, Início): o motor é parado, inclusive um motor mudo no meio da leitura. Sair não é falha do motor (nada de "motor real falhou" nem aviso de erro depois da saída) e não segura a tela.
  3. Voltou à partida em andamento: o motor inicia de novo na mesma posição; se era a vez do adversário, ele joga uma vez só, nunca duas.
  4. App em segundo plano e girar a tela não param nem reiniciam o motor e não perdem o lance que ele está pensando.
  5. Partida nova logo depois de sair: só um motor vivo; o stop atrasado da partida velha não mata o motor da nova.
  6. Sair enquanto o motor ainda carrega (abrir a partida ou o desafio e voltar em 1-3 s), mesmo com um início que não volta ao ser cancelado: nenhum processo do adversário fica vivo com o jogador fora; ao voltar, a partida abre jogável com um motor só e o adversário responde uma vez. Sair, voltar e sair de novo rápido termina sem nenhum motor. Abrir o app não derruba um início legítimo.
  7. Voltar cortado ou repetido (Activity recriada por fonte, densidade ou tema, com o início ainda preso): a volta seguinte retoma a partida e o adversário joga uma vez só.
  8. Estacionado, a força nova do desafio do andar não religa o motor; vale ao voltar.
  9. Sair durante o carregamento não é falha: nenhuma mensagem técnica na tela e nenhum processo do adversário vivo. Cortar o app logo depois de "Jogar" (QA: cerca de 0,3 s), antes de a partida existir, volta à tela de escolha; depois de a partida existir, a volta abre a partida nova (uma partida nova que substituía outra em curso não deixa a tela com tabuleiro morto). Em nenhum caso volta a partida anterior. A partida salva (retomada) continua acessível ao voltar, não só depois de reabrir o app.
  10. O processo do adversário morre mesmo congelado (SIGSTOP) ou ignorando o SIGTERM: ao parar, o motor manda SIGKILL ao pid (`killAndroidProcess`, no Android `destroyForcibly()` é só `destroy()`) e nunca escreve nele (sem `quit`); um início que falha no meio do aperto de mão também mata o processo que criou. Só se prova no aparelho.
- **Prova:** unit (`OpponentEngineLifecycleTest`, `OnDemandNetEngineTest`, e com thread bloqueada de verdade `OnDemandNetEngineBlockingTest`).
- **Roteiro:** unit; QA no aparelho (Android, Maia muda, `ps` do `lc0` depois de sair e depois de desistir).
- **Issue/PR:** #1018
- **Status conhecido:** corrigido no PR do #1018; falta o QA no aparelho. iOS não tem motor nativo (usa `FallbackHumanEngine`, sem processo), então não tinha o defeito do processo vivo.

### AC-JOG-17: "Iniciar Jogo Livre" da Início abre a preparação de partida nova; Voltar nas abas volta à Início
- **Pedido:** achados baixos do QA do #946 (2026-12-19, #958): com partida livre salva, "Iniciar" abria a partida em andamento (relógio correndo), e Voltar nas abas Academia e Jogo livre abertas pelo botão da Início saía do app em vez de voltar à Início.
- **Critério:**
  1. "Iniciar Jogo Livre" na Início abre a preparação (escolha de adversário, cor, tabuleiro e relógio), mesmo com uma partida salva ou em curso.
  2. Com partida salva ou em curso, a preparação mostra "Continuar partida" (volta a ela) e o botão de começar vira "Nova partida" (troca a salva pela nova). Sem partida salva, só "Começar a partida".
  3. A aba "Jogo livre" da barra inferior continua retomando a partida em andamento (AC-JOG-06, AC-JOG-07).
  4. Voltar do sistema numa aba que não é a Início (Academia, Jogo livre, Colecionáveis…) leva à Início; na Início, sai do app.
- **Prova:** unit (`StartFreePlayFromHomeTest`) e tela (`FreeSetupContinueTest`).
- **Roteiro:** unit e desktop; QA no aparelho (Android e iOS).
- **Issue/PR:** #958
- **Status conhecido:** corrigido no PR do #958; falta o QA no aparelho.

### AC-JOG-16: a revanche do Jogo livre continua Jogo livre
- **Pedido:** achado do QA do #941 (2026-12-19, #945): na tela de fim do Jogo livre sem tutor, "Brancas"/"Pretas" abriam a partida da história com a Sarah (ANDAR 1, "Primeira partida", relógio 10:00), contra o AC-JOG-12.
- **Critério:** os botões "Brancas" e "Pretas" da tela de fim (e "Nova partida" do menu, depois do fim) de uma partida livre abrem outra partida livre contra o mesmo adversário (motor ou tutor escolhido), com o mesmo Elo e relógio, na cor escolhida e da posição inicial. Continua sem tutor (AC-JOG-12) e sem dar Elo (AC-JOG-10). Depois de sair da tela de fim não há revanche a repetir.
- **Prova:** unit (`FreeRematchTest`).
- **Roteiro:** unit
- **Issue/PR:** #945
- **Status conhecido:** corrigido no PR do #945; falta o vídeo no aparelho (Android e iOS).

