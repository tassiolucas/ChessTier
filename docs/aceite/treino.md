# Treino livre, flash card e treino da Academia

Área do livro de aceite do ChessTier. Formato e status: [README](README.md). Estado por item: [status.json](status.json).

### AC-TRE-01: Treino livre é a revisão dos meus erros
- **Pedido:** "O treino livre deveria ser a revisao das coisaa que errei no geral no app para serem revisadas." (2026-11-23)
- **Critério:** com um perfil semeado com 5 erros (aula, partida e tática), o Treino livre propõe essas 5 posições. Com um perfil sem erros, o Treino livre fica escondido ou mostra um estado vazio.
- **Prova:** print e unit.
- **Roteiro:** unit e maestro
- **Issue/PR:** #569 (PR #588, #592)
- **Status conhecido:** entregue (PR). A #597 (aberta) diz que a origem mostra "contra Maia 1100" quando a partida era com a Sarah.

### AC-TRE-02: Treino livre não trava (ANR)
- **Pedido:** "O app está chashando en Treino Livre." (2026-11-23)
- **Critério:** abrir o Treino livre e resolver 3 posições sem ANR e sem FATAL.
- **Prova:** log (logcat sem `ANR in chesstier.app` nem `FATAL`) e vídeo.
- **Roteiro:** maestro
- **Issue/PR:** #568 (PR #588)
- **Status conhecido:** entregue (PR).

### AC-TRE-03: no flash card, as minhas peças deslizam como as do adversário
- **Pedido:** "As peças minhas no Treino Flash Card estão teletransportando … Deveria seguir com animação igual do inimigo." (2026-11-23)
- **Critério:** o lance do jogador anima com a mesma duração do lance do adversário. Isso só pode ser verificado com as escalas de animação do emulador em 1.
- **Prova:** vídeo.
- **Roteiro:** maestro
- **Issue/PR:** #589 (PR #598)
- **Status conhecido:** entregue (PR).

### AC-TRE-04: "Jogar de novo" começa sozinho depois de um tempo
- **Pedido:** "O repetir pra jogar poderia acontecer automaticamente depois se um tempo" (2026-11-23)
- **Critério:** sem toque do usuário, a repetição começa sozinha em alguns segundos.
- **Prova:** vídeo.
- **Roteiro:** maestro
- **Issue/PR:** #589 (PR #598)
- **Status conhecido:** entregue (PR).

### AC-TRE-05: o monte não fecha o app ao tocar Continuar
- **Pedido:** "Crashando depois do Continuar após resolver o Card de Flash Card da Academia!!!" (2026-11-19)
- **Critério:** resolver 3 cartas do monte e tocar Continuar em cada uma, sem crash.
- **Prova:** log (logcat sem FATAL) e vídeo.
- **Roteiro:** maestro
- **Issue/PR:** #491 (aberta), #557 (PR #558, promoção), PR #504 (cenário no emulador, espera o OK do Tássio)
- **Status conhecido:** **parcial / não reproduzido.** A issue segue aberta.

### AC-TRE-06: a carta resolvida sai da tela, a errada volta para o fundo, e o monte diminui
- **Pedido:** "animação do quando for flash card ele sair da tela e sumir quando for resolvido e voltar pro fundo quando não for. E o monte ir diminuindo os cards" (2026-11-19)
- **Critério:**
  - Acerto: a carta sai voando.
  - Erro: a carta vai para baixo do monte.
  - O contador e a altura do monte diminuem a cada acerto.
- **Prova:** vídeo.
- **Roteiro:** maestro
- **Issue/PR:** #520 (PR #524)
- **Status conhecido:** entregue (PR).

### AC-TRE-07: cartas empilhadas de verdade, com a próxima já carregada por baixo
- **Pedido:** "pensei das posições estarem empilhadas e nao sair a do topo sem fundo … Vai precisar carregar a sequência do flash card antes" (2026-11-19)
- **Critério:** quando a carta de cima sai, a de baixo já mostra a posição, sem quadro vazio.
- **Prova:** vídeo quadro a quadro.
- **Roteiro:** maestro
- **Issue/PR:** #520 (PR #524)
- **Status conhecido:** entregue (PR).

### AC-TRE-08: o "por que" gira a carta e mostra a dica no verso
- **Pedido:** "Esse por que poderia ter o efeito de girar o card / Pra ver a dica escondida atrás dele" (2026-11-19)
- **Critério:** tocar em "Por quê" vira a carta em 3D e mostra a explicação no verso.
- **Prova:** vídeo.
- **Roteiro:** maestro
- **Issue/PR:** issue não identificada (inferido: #445 ou #456)
- **Status conhecido:** desconhecido.

### AC-TRE-09: depois do erro ou da dica, o app não joga o lance pela pessoa
- **Pedido:** "Depois do error e da dica ele ta resolvendo pra pessoa, não deveria, deveria esperar a pessoa fazer o movimento" (2026-11-19)
- **Critério:** depois de um erro ou de "Pedir ajuda", o tabuleiro espera o lance do jogador.
- **Prova:** unit e vídeo.
- **Roteiro:** unit e maestro
- **Issue/PR:** #489 (PR #492, #497)
- **Status conhecido:** entregue (PR).

### AC-TRE-10: animação de fim ao refazer depois do erro, e troca de carta fluida
- **Pedido:** "fazer denovo depois do erro e acertar tb deveria ter animação de final pra ficar mais fluido a troca do card" (2026-11-19)
- **Critério:** acertar uma carta refeita tem a mesma animação de acerto da primeira tentativa.
- **Prova:** vídeo.
- **Roteiro:** maestro
- **Issue/PR:** #520 (inferido)
- **Status conhecido:** desconhecido.

### AC-TRE-11: no treino guiado, o tabuleiro fica do lado estudado e os lances são animados
- **Pedido:** "no estudo da linha deveria ta com o tabuleiro virado na posição de onde a abertura explica a linha … e não parado assim" (2026-11-19)
- **Critério:** ao estudar uma linha das pretas, o tabuleiro fica com as pretas embaixo, e os lances da linha são animados.
- **Prova:** print e vídeo.
- **Roteiro:** maestro
- **Issue/PR:** #486 (PR #492)
- **Status conhecido:** entregue (PR).

### AC-TRE-12: pausa de animação antes do próximo passo da prática
- **Pedido:** "Muito rapido a finalização da prática tb. Precisa de um delay de animação depois da movimentação" (2026-11-19)
- **Critério:** depois do último lance, há uma pausa visível antes do próximo passo.
- **Prova:** vídeo.
- **Roteiro:** maestro
- **Issue/PR:** #478 (PR #484), inferido
- **Status conhecido:** entregue (PR).

### AC-TRE-13: o tabuleiro não "pula" na vertical a cada lance
- **Pedido:** "Está flicando o tabuleiro no alinhamento vertical quando vc faz os lances, devido o hide da parte de cima." (2026-11-19)
- **Critério:** a posição Y do tabuleiro é a mesma em todos os quadros do treino.
- **Prova:** vídeo ou série de prints com o mesmo offset.
- **Roteiro:** desktop-print
- **Issue/PR:** #519 (PR #523, #524)
- **Status conhecido:** entregue (PR).

### AC-TRE-14: treinar a linha em fases (lição, repetição com setas, sem setas, flashcards)
- **Pedido:** "a primeira vez vai ser dando a lição … três vezes … sem mostrar a dica, se ela errar … card vai ficar repetindo com vermelho até ele ficar verde" (2026-11-16, Code Review)
- **Critério:**
  - Fases nesta ordem: guiada com seta, 3 repetições sem seta, depois flashcards.
  - Carta errada volta em vermelho até ficar verde.
  - A sessão só termina com todas as cartas verdes.
- **Prova:** unit (motor de sessão) e vídeo.
- **Roteiro:** unit e maestro
- **Issue/PR:** #366 (PR #378, #381, #441), #445 (aberta)
- **Status conhecido:** parcial. #366 está fechada, mas o motor completo (#445) segue aberto.

### AC-TRE-15: o treino cobre as variantes e armadilhas, não só a primeira linha (inferido)
- **Pedido:** "Essa variante é a unica dessa abertura? … mostrar todas as variantes" (2026-11-19)
- **Critério:** a sessão guiada de uma abertura com 3 variantes treina as 3.
- **Prova:** unit
- **Roteiro:** unit
- **Issue/PR:** #467 (aberta), #485 (aberta)
- **Status conhecido:** não feito.

### AC-TRE-16: o Treino livre mostra os meus erros agrupados por tema
- **Pedido:** a revisão dos erros agrupada por tema TÁTICO (peças soltas, garfo, cravada, mate em 1), proposta no #337 para o Jogo livre, vai para a parte de Treinamento, "que é o lugar da revisão" (Mesa de aprovação, 2026-11-27). O desenho do #337 (quebra-cabeças por tema na aba Jogo livre) fica substituído por este item.
- **Critério:**
  - Com erros pendentes, o Treino livre abre numa lista de temas: uma linha por tema, com "n para revisar" (devidos hoje) ou "Em dia ✓", e os temas com mais posições devidas primeiro.
  - O tema é tático (Garfo, Cravada, Mate em 1...), nunca o título de uma lição: erro de quebra-cabeça usa as tags de tema do próprio puzzle (Lichess) traduzidas, e sem tags usa o motivo que o classificador acha na posição (por exemplo, Mate em 1), também nos quebra-cabeças das lições da trilha; erro de partida usa o motivo que o classificador de lances acha no lance que faltou (Garfo, Cravada, Mate em 1, Peça solta...); "Erro na partida"/"Erro grave na partida" (partida) ou "Tática" (quebra-cabeça) só quando a posição não tem motivo tático.
  - Voltar (botão da tela e Back do sistema) no meio da revisão de um tema volta à lista de temas, não sai do Treino livre; na lista, Voltar sai.
  - Depois de Voltar, tocar noutro tema abre as posições desse tema (nunca a que ficou aberta do tema anterior).
  - Com uma partida livre aberta, tocar num tema ou em "Revisar tudo" abre a revisão do mesmo jeito; a partida continua aberta e salva, e o relógio dela segue parado enquanto a revisão está aberta.
  - Temas escritos de formas diferentes (maiúsculas, espaços nas pontas) são um tema só.
  - Tocar num tema revisa só as posições devidas daquele tema; acabadas, volta para a lista.
  - "Revisar tudo (n)" revisa todas as devidas, como o Treino livre fazia, e n é a soma das linhas.
  - Sem nenhum erro registrado, vale o estado vazio do AC-TRE-01.
  - Posição dominada (acertou em dias diferentes) sai da contagem do tema.
- **Prova:** print (lista por tema, retrato e paisagem, fonte 1,3), unit e teste de tela do Voltar (botão e Back do sistema), do tema tocado depois do Voltar e da revisão com partida aberta.
- **Roteiro:** unit e desktop-print
- **Issue/PR:** #694 (reaproveita a ideia do #337, PR fechado sem merge)
- **Status conhecido:** entregue (PR da #694, 3ª rodada após o QA: tema tático nas lições da trilha, revisão com partida aberta, tema certo depois do Voltar). Erros já gravados antes desta versão mantêm o tema antigo até serem errados de novo.

### AC-TRE-17: treino e puzzles sem narração do lance do adversário
- **Pedido:** "no treino 'Pegue a peça sem defesa' a Sarah descreve a primeira ação e o comentário seguinte entra antes de terminar" (2026-11-29, #753)
- **Critério:** no treino e nos puzzles (lição de quebra-cabeça e revisão de erros) o balão não diz "O adversário jogou…", nem em texto nem em voz, enquanto o lance do adversário é jogado: o tabuleiro já mostra o lance. Fica só a fala da treinadora (pergunta, dica, ajuda, acerto).
- **Prova:** log e print. Sem linha `fala … ids=PUZZLE.adversario.1` no `ChessTier/Voice` durante o treino; o balão fica vazio (só o retrato da Sarah) até a vez da pessoa.
- **Roteiro:** unit e maestro
- **Issue/PR:** #753
- **Status conhecido:** entregue (PR do #753). Enquanto o adversário joga, o balão fica vazio. Substitui a fala `PUZZLE.adversario.1` do #623/#650 (mantida no catálogo, sem uso).

### AC-TRE-18: a lição de puzzles por tema usa o layout do desafio com o tutor
- **Pedido:** "o layout desse tutorial é antigo; não segue as telas revisadas do desafio com o tutor, que têm o busto da Sarah, a fala dela, 'Posição N de 10' e 'Dica'" (Tássio, 2026-11-30, #771)
- **Critério:** a lição por tema ("Peça pendurada" etc.) tem o mesmo layout do treino "Pegue a peça sem defesa": título e "Posição N de 10" na mesma linha, busto da Sarah com a fala dela, tabuleiro e botão "Dica". O tabuleiro fica sempre do lado de quem joga o puzzle, antes e depois do lance certo.
- **Prova:** print (lição por tema, antes do lance, acerto e erro, retrato, paisagem e fonte 1,3).
- **Roteiro:** desktop-print
- **Issue/PR:** #771
- **Status conhecido:** pedido novo. Exceção declarada ao AC-ACA-04 (Academia sem personagem): esta tela passa a ter a Sarah por pedido do Dono. O desafio diário e o ciclo mantêm o layout antigo.

### AC-TRE-19: Treino de hoje na Início, em sessão de passos
- **Pedido:** "um cartão grande 'Treino de hoje' [...] que abre uma sessão de 5–10 min montada para a pessoa: 1 revisão de erro antigo, o Puzzle do dia e 1 lição ou desafio do andar atual; progresso da sessão em passos (1/3, 2/3, 3/3) e tela de conclusão com celebração" (Tássio, 2026-12-19, estratégia de engajamento, fase 1)
- **Critério:**
  - A Início mostra, no topo, acima dos demais blocos, o cartão "Treino de hoje" com o passo atual ("Passo 1 de 3") e o botão para continuar.
  - A sessão tem até 3 passos, nesta ordem: revisão de um erro devido (MistakeLog), Puzzle do dia e lição (ou desafio, se aberto) do andar atual. Sem erro devido, a sessão tem 2 passos e diz "n de 2".
  - Cada passo concluído marca o passo; a sessão do dia é a mesma ao reabrir o app no mesmo dia.
  - Ao fechar o último passo, a tela de conclusão celebra (Celebration existente); com Reduzir movimento mostra o quadro final de uma vez; com o app mudo, sem som.
- **Prova:** print (cartão e passos, retrato, paisagem e fonte 1,3; conclusão) e unit (montagem e progresso da sessão).
- **Roteiro:** unit e desktop-print
- **Issue/PR:** #951
- **Status conhecido:** pedido novo.

### AC-TRE-20: fechar o Treino de hoje cumpre a meta do dia
- **Pedido:** "Fechar o Treino de hoje cumpre a meta do dia" (Tássio, 2026-12-19)
- **Critério:** a meta do dia é cumprida quando todos os passos do Treino de hoje estão feitos, e só então; o cartão da Início passa a "Treino de hoje concluído". Fechar duas vezes no mesmo dia conta uma vez só. A virada do dia é pelo fuso do aparelho (meia-noite local), com relógio injetável nos testes.
- **Prova:** unit (virada de dia, fuso, idempotência) e print do cartão concluído.
- **Roteiro:** unit e desktop-print
- **Issue/PR:** #951
- **Status conhecido:** pedido novo.

### AC-TRE-21: ofensiva de dias seguidos
- **Pedido:** "Ofensiva de dias seguidos: chama + número na Início" (Tássio, 2026-12-19). Substitui a decisão de 2026-11-18 ("não engaja", AC-AUL-25 e #448).
- **Critério:** cada dia com a meta cumprida soma 1 à ofensiva; passar um dia sem cumprir (sem congelar) zera a ofensiva; a Início mostra a chama e o número. O dado fica no aparelho, junto do progresso. O recorde é guardado.
- **Prova:** unit (soma, perda, mesmo dia, relógio voltando) e print (chama + número).
- **Roteiro:** unit e desktop-print
- **Issue/PR:** #951
- **Status conhecido:** pedido novo.

### AC-TRE-22: marcos da ofensiva e congelar
- **Pedido:** "marcos em 3, 7, 30 e 100 dias com celebração, 'congelar' ganho a cada 7 dias seguidos (máx. 2 guardados) que perdoa 1 dia perdido" (Tássio, 2026-12-19)
- **Critério:**
  - Chegar a 3, 7, 30 e 100 dias celebra o marco na tela de conclusão.
  - A cada 7 dias seguidos (7, 14, 21...) a pessoa ganha 1 congelar; guarda no máximo 2.
  - Um congelar perdoa 1 dia perdido: se faltou 1 dia e há congelar, a ofensiva continua e 1 congelar é gasto; faltaram n dias, gastam-se n congelares, e sem o bastante a ofensiva zera sem gastar nenhum.
  - A Início mostra quantos congelares estão guardados.
- **Prova:** unit (marcos, ganho, teto de 2, consumo, falta maior que o estoque) e print.
- **Roteiro:** unit e desktop-print
- **Issue/PR:** #951
- **Status conhecido:** pedido novo.

### AC-TRE-23: XP sem teto e nível de conta
- **Pedido:** "XP sem teto e nível de conta (o Elo continua em tanque por andar e para de recompensar quando enche)... Curva de nível crescente (ex.: nível n pede 100+40·n XP; documente)" (Tássio, 2026-12-19, engajamento fase 1)
- **Critério:**
  - A conta começa no nível 1 com 0 XP. Passar do nível n para o n+1 pede 100 + 40·n XP (140, 180, 220...); o XP total acumulado é 20·(n−1)·(n+5) para estar no nível n.
  - O XP não tem teto: continua somando com o Elo cheio e depois do último andar.
  - O XP é guardado no armazenamento local do progresso (chave `engagement_xp`) e sobrevive a fechar o app; valor corrompido ou negativo vira 0.
  - O Elo segue como estava (tanque por andar, sem ganho quando enche).
  - Subir de nível deixa um gancho de recompensa por nível (`LevelReward`, vazio nesta fase; o baú é da fase 2).
- **Prova:** unit (curva, limites de nível, persistência, sem teto).
- **Roteiro:** unit
- **Issue/PR:** #961
- **Status conhecido:** pedido novo.

### AC-TRE-24: fontes de XP por ação
- **Pedido:** "XP por ação: lance certo em lição/treino, lição vencida, estrela, Treino de hoje concluído, puzzle, partida no Jogo livre (vitória vale mais), ofensiva mantida" (Tássio, 2026-12-19)
- **Critério:**
  - Cada ação rende XP fixo: lance certo em lição ou treino 2, estrela 5, puzzle resolvido 15, lição vencida 30, Treino de hoje concluído 50, ofensiva mantida (meta do dia que estende a ofensiva) 10, partida no Jogo livre: vitória 40, empate 20, derrota 10.
  - Pergunta do plano no treino da Academia, resposta certa: 5 (AC-ACA-22). Lance errado não rende XP. Dev Mode não rende XP.
  - Cada ação rende uma vez só por ocorrência (o mesmo passo não paga duas vezes).
  - Refazer lição já concluída não paga lance certo nem puzzle: só rende XP quando MELHORA as estrelas (5 por estrela a mais, a diferença), uma vez por ocorrência (QA #967: anti-farm).
- **Prova:** unit (tabela de valores e cada gancho: lição, treino, puzzle, estrela, Treino de hoje, partida livre).
- **Roteiro:** unit
- **Issue/PR:** #961
- **Status conhecido:** pedido novo.

### AC-TRE-25: nível e XP na Início e celebrações
- **Pedido:** "Mostre na Início o nível e a barra de XP ao lado do Elo, e '+N XP' animado nas celebrações. Subir de nível tem celebração." Respeitar Reduzir movimento e o mudo (Tássio, 2026-12-19)
- **Critério:**
  - A Início mostra "Nível N" e a barra de XP (XP do nível / XP pedido) ao lado do Elo.
  - Ao ganhar XP numa celebração aparece "+N XP" animado (contando até N); com Reduzir movimento aparece o valor final de uma vez.
  - Subir de nível mostra uma celebração com o novo nível; o som respeita o mudo do app e o segundo plano.
  - Texto sem corte em retrato, paisagem e fonte 1,3.
- **Prova:** print (Início, "+N XP", subida de nível; retrato, paisagem e fonte 1,3).
- **Roteiro:** desktop-print
- **Issue/PR:** #961
- **Status conhecido:** pedido novo.

### AC-TRE-26: combo de acertos seguidos com som que sobe, vibração e indicador
- **Pedido:** "Combo de acertos seguidos dentro de lição/treino/puzzle: x2, x3… com indicador discreto, som que sobe de tom e vibração curta (háptico nos dois sistemas) a cada acerto, e quebra com erro." (Tássio, 2026-12-19, engajamento fase 1, #963)
- **Critério:** cada lance certo numa lição de puzzles, no treino da Academia ou no puzzle soma ao combo; o indicador "xN" aparece a partir de x2, discreto, em sobreposição no canto do tabuleiro (nunca disputa espaço com o título nem move o layout; o mesmo vale para "Lance brilhante!"); cada acerto toca um tom mais agudo que o anterior (escala maior, teto na oitava) e uma vibração curta (háptico do Compose, Android e iOS); um erro zera o combo (o melhor fica guardado). O som obedece ao mudo do app e ao app em primeiro plano; Reduzir movimento tira o pulo do indicador. O combo vale só dentro da tela: sair dela zera.
- **Prova:** unit (sobe e quebra, tom sobe e tem teto, WAV válido), teste de tela do indicador e print; a vibração e o som só o aparelho prova.
- **Roteiro:** unit e desktop-print
- **Issue/PR:** #963
- **Status conhecido:** pedido novo. Ligado à lição de puzzles (tela da lição) e ao fluxo do treino da Academia (estado `combo` do `TrainingFlow` pronto; indicador na tela do treino entrou no #979). Vibração vem de `LocalHapticFeedback` (sem `expect/actual` próprio); vale conferir no aparelho que o toque é perceptível.

### AC-TRE-27: lance brilhante
- **Pedido:** "Lance brilhante (o melhor lance quando era difícil) com destaque curto." (Tássio, 2026-12-19, engajamento fase 1, #963)
- **Critério:** o primeiro lance de um puzzle, jogado certo de primeira e sem dica, quando a posição vale pelo menos 150 pontos a mais que o rating de treino da pessoa, mostra "Lance brilhante!" por 1,8 s. Posição sem rating, lance depois de erro ou dica, ou posição fácil não brilham.
- **Prova:** unit (regra e facade) e log; o destaque na tela só o aparelho prova.
- **Roteiro:** unit
- **Issue/PR:** #963
- **Status conhecido:** pedido novo. Definição de "difícil" escolhida por mim (margem de 150 sobre o rating de treino): confirmar com o Tássio.

### AC-TRE-28: o passo "Lição do andar" do Treino de hoje abre a próxima lição direto
- **Pedido:** QA do lote #967 (2026-12-20): "o passo 3 do Treino de hoje abre a apresentação do andar e a lista de lições, não a próxima lição; deve abrir direto a próxima lição" (#969). Detalha o passo 3 do AC-TRE-19.
- **Critério:** com o tutor do andar já apresentado, tocar no passo abre a próxima lição (a mesma que o botão da lista abriria), sem passar pela lista; na primeira visita o onboarding vem antes (vídeo e apresentação da Sarah, AC-AUL-46), e com as 15 lições feitas segue a entrada do tutor (desafio). Fechar a lição fecha o passo.
- **Prova:** unit (`FloorStepTargetTest`); o fluxo no aparelho passa no qa-pr (Android e iOS).
- **Roteiro:** unit e qa-pr
- **Issue/PR:** #969
- **Status conhecido:** corrigido no PR.

### AC-TRE-29: o Puzzle do dia fica no nível do Elo da pessoa
- **Pedido:** "os cards do Treino de hoje começaram sugerindo as aulas da Sarah, mas não executou o vídeo da Sarah, não apresentou ela direito, só passou para aquele shield de apresentação dela. E o puzzle já começou muito difícil para o Elo 0: tem que ser puzzle equilibrado para o Elo da pessoa, para não aparecerem coisas muito sinistras para quem está começando. E manter o fluxo de entrada do jogo quando vai começar pela home." (Tássio, 2026-12-22, build 114, prints em qa-ios-20261222) Pedido literal (22/12): "o Puzzle do dia do Treino de hoje (e o da Academia) deixa de ser um só para todos: escolha determinística por dia DENTRO da faixa de rating do jogador (Elo atual do tanque; Elo 0–400 → puzzles fáceis, mate em 1 / peça solta, rating do puzzle perto do Elo + margem), sem repetir o já resolvido. Quem ainda não tem Elo (0) recebe os mais fáceis do banco."
- **Critério:**
  - O puzzle mira em Elo do tanque + 150 e sai dos 30 puzzles não resolvidos de rating mais próximo dessa meta; o dia escolhe um deles (mesmo dia e mesmo Elo, mesmo puzzle; dias diferentes, puzzles diferentes).
  - Elo 0 recebe os mais fáceis do banco (rating perto de 400, os de mate em 1 e peça solta); nunca um puzzle acima dessa faixa. Muda com o Elo.
  - Puzzle já resolvido limpo nunca volta como Puzzle do dia.
  - Vale para o passo do Treino de hoje e para o Puzzle do dia da Academia (AC-ACA-20).
  - O nível em táticas de quem nunca resolveu puzzle parte do Elo do tanque (mínimo 400), não de 1500; nunca "1501" para Elo 0 (#984). Quem já tem nível guarda o seu.
- **Prova:** unit (`DailyPuzzleEloTest`, `TacticsIndexTest`, `TacticsRatingSeedTest`), desktop no banco real (`TacticsPoolTest`, `TacticsPoolHeavyTest`).
- **Roteiro:** unit
- **Issue/PR:** #975 (PR #970), #984
- **Status conhecido:** corrigido no PR. Limite: o índice do banco não traz tema; "mate em 1 / peça solta" vem do rating mais baixo do banco (os de ~403 são `hangingPiece`/`mateIn1`), não de filtro por tema. Margem (150) e janela (30) escolhidas por mim: confirmar com o Tássio.

### AC-TRE-30: Treino de hoje de iniciante fecha a meta com Puzzle do dia e Lição do andar
- **Pedido:** Pedido do Tássio (2026-12-22): "Treino de hoje para iniciante: se não há erro para revisar, os 2 passos ficam Puzzle do dia (fácil) + Lição do andar (com onboarding), como no print; confira que fechar os dois cumpre a meta."
- **Critério:** sem erro devido, o treino tem 2 passos, Puzzle do dia (fácil, AC-TRE-29) e Lição do andar (com o onboarding do AC-AUL-46); fechar os dois cumpre a meta do dia (tela de conclusão e ofensiva).
- **Prova:** unit (`EngagementFacadeTest`).
- **Roteiro:** unit
- **Issue/PR:** #976 (PR #970)
- **Status conhecido:** já era assim; o teste agora trava.

### AC-TRE-31: Corrida de puzzles: 3 minutos, 3 vidas, pontuação, subindo de dificuldade
- **Pedido:** "Corrida de puzzles: 3 minutos, 3 vidas, puzzles na faixa do nível em táticas do jogador subindo de dificuldade, pontuação" (Tássio, 2026-12-23, engajamento fase 2, #978)
- **Critério:**
  - A corrida dura 3 minutos (relógio injetável nos testes) e termina também ao perder a 3ª vida; um lance errado tira 1 vida e passa para o próximo puzzle; não há dica nem "ver solução".
  - Os puzzles saem da faixa do nível em táticas da pessoa (de 250 abaixo a 450 acima), sem repetir os já resolvidos, em ordem crescente de rating: cada um é mais difícil ou igual ao anterior.
  - Pontuação: 10 pontos por puzzle resolvido, mais 5 por cada acerto seguido antes dele (até +25); errar zera a sequência.
  - Depois do fim do tempo, da última vida ou do último puzzle, nenhum lance conta.
  - Girar a tela ou trocar fonte/tema não reinicia a corrida: ela continua do mesmo ponto e o relógio segue o mesmo.
- **Prova:** unit (`RushLadderTest`, `PuzzleRushTest`) e teste de tela (`PuzzleRushScreenshotTest`).
- **Roteiro:** unit e desktop-print
- **Issue/PR:** #978
- **Status conhecido:** implementado no PR do #978 (aguarda QA e CI). Não paga XP nem mexe no nível em táticas ou nos puzzles resolvidos (decisão do PR: o pedido não os cita). Os erros entram no Treino livre como as demais táticas.

### AC-TRE-32: recorde pessoal guardado e celebração ao bater
- **Pedido:** "recorde pessoal guardado, celebração ao bater o recorde" (Tássio, 2026-12-23, #978)
- **Critério:**
  - O melhor placar fica guardado no armazenamento local e sobrevive a fechar o app; valor corrompido ou negativo vira 0.
  - Só um placar maior que o recorde (e maior que 0) é recorde novo; empate ou menor não muda nada.
  - Bater o recorde mostra a celebração "Novo recorde!" na tela final; sem recorde novo mostra só o placar e o recorde atual. Reduzir movimento tira a animação (a mensagem fica) e o som da celebração obedece ao mudo.
- **Prova:** unit (`RushRecordTest`) e teste de tela.
- **Roteiro:** unit e desktop-print
- **Issue/PR:** #978
- **Status conhecido:** pedido novo.

### AC-TRE-33: entrada pela Início e por Academia > Táticas
- **Pedido:** "entrada pela Início e pela Academia > Táticas" (Tássio, 2026-12-23, #978)
- **Critério:** a Início tem uma linha "Corrida de puzzles" (a `LinkRow` dos outros atalhos) e a tela Academia > Táticas tem o cartão largo do Ciclo com o mesmo atalho (o recorde aparece na faixa da intro, AC-LAY-19); os dois abrem a mesma corrida e voltar leva à tela de origem.
- **Prova:** teste de tela e print.
- **Roteiro:** desktop-print
- **Issue/PR:** #978
- **Status conhecido:** pedido novo.
### AC-TRE-34: tempos do ciclo aparecem como minutos e segundos
- **Pedido:** defeito achado em 24/12/2026, ao escrever um relógio para as Táticas: os tempos do ciclo Woodpecker saíam como "3:%2$02d", porque o formato com zero à esquerda não é trocado pelo texto de recurso.
- **Critério:** todo tempo das Táticas (ciclo feito, meta do próximo ciclo) aparece como m:ss, com dois dígitos nos segundos ("3:05").
- **Prova:** unit `TacticsClockTest`; tela `TacticsPlayTest`.
- **Roteiro:** unit e desktop
- **Issue/PR:** PR do histórico e da jornada, branch `feat/historico-e-jornada`
- **Status conhecido:** corrigido no PR. O id é 34 porque os PRs #998 e #999, abertos, usam do 31 ao 33.

### AC-TRE-35: abrir o app não refaz os lances dos 11.932 puzzles
- **Pedido:** defeito do QA do #1003 (25/12/2026): no aparelho lento, a leitura do banco na abertura ocupava um núcleo por 1 a 2 min, enchia o heap e contribuía para ANR.
- **Critério:**
  - Em produção a leitura do `puzzles.tsv` só separa colunas, converte rating e temas; nenhum lance é refeito (0 `replayMoves` durante o load). O `fen` (com o lance do adversário) é calculado só para o puzzle escolhido, uma vez.
  - O conjunto de puzzles visíveis é o mesmo de antes, e para o mesmo (conceito, rating, resolvidos) a escolha dá o mesmo id, fen e solução.
  - A validação completa (lance legal, linha inteira, rating, tema, id único) é teste sobre o asset real e falha se alguma linha for inválida.
  - `isLoading`/`awaitLoaded`/`awaitBank`/`failure` do `PuzzleBankLoader` mantêm o contrato; o load segue em `initialize()` (custo desprezível).
- **Prova:** unit `PuzzleBankTest.loadReplaysNothingAndOnlyThePickedPuzzleBuildsItsBoard`; sobre o asset real `PuzzleBankAssetTest` (`readingTheRealAssetReplaysNothing`, `everyRowOfTheRealAssetIsValidAndKept`, `newReadingPicksExactlyWhatTheOldOneDid`).
- **Roteiro:** unit
- **Issue/PR:** PR #1003 (QA)
- **Status conhecido:** corrigido no PR. Nenhuma linha do asset era descartada pela validação antiga (11.932 de 11.932), então o asset e o gerador não mudaram.

### AC-TRE-36: "1 puzzle resolvido" no singular no fim da Corrida
- **Pedido:** achado baixo do QA do PR #1003 (issue #1004, Refs #978): "o fim da corrida mostra '1 puzzles resolvidos'; o singular precisa de plural resource".
- **Critério:** o fim da corrida diz "1 puzzle resolvido" com um puzzle e "N puzzles resolvidos" nos demais casos (inclusive 0), por recurso de plural (`academy_rush_solved`). Nada muda em layout, fonte, espaçamento ou tabuleiro.
- **Prova:** unit de tela `PuzzleRushScreenshotTest` (`AC-TRE-36`; vermelho sem a correção, verde com ela).
- **Roteiro:** desktop-print
- **Issue/PR:** #1004
- **Status conhecido:** no PR.

### AC-TRE-37: a linha "Corrida de puzzles" do Início mostra o recorde salvo
- **Pedido:** achado baixo do QA do PR #1003 (issue #1004): "a linha 'Corrida de puzzles' no Início mostra sempre o texto fixo, mesmo com recorde salvo".
- **Critério:** com recorde salvo, a linha do Início (a `LinkRow` de sempre) diz "Recorde: N · 3 minutos, 3 vidas"; sem recorde, mantém o texto de antes. O recorde é lido de novo ao voltar para o Início depois de uma corrida.
- **Prova:** unit de tela `PuzzleRushDesignSystemScreenshotTest` (`AC-TRE-37`; vermelho sem a correção, verde com ela).
- **Roteiro:** desktop-print
- **Issue/PR:** #1004
- **Status conhecido:** no PR.
