# Aulas, mapa e tutores

Área do livro de aceite do ChessTier. Formato e status: [README](README.md). Estado por item: [status.json](status.json).

### AC-AUL-01: modo Aulas com 12 tutores, cada um com 15 lições e o desafio final; sem modo história (RPG)
- **Pedido:**
  - "sai o RPG e entra os 12 tutores … você está aprendendo xadrez com os tutores, só isso" (2026-11-15)
  - "Não, não está aprovado. Achei muito complexo. Vamos … tirar essas telas aí de RPG" (2026-11-15)
- **Critério:**
  - O mapa mostra os 12 tutores.
  - Cada tutor tem 15 lições e um desafio final.
  - Não existe tela de passagem de história.
- **Prova:** print do mapa e da lista.
- **Roteiro:** desktop-print
- **Issue/PR:** #276 (PR #277, #415, #549), #285 (épico, fechado em 2026-12-21), #270 (fechada, recusado)
- **Status conhecido:** entregue para a Sarah. Os andares 2–12 estão fechados (#300 fechada, PR #334; 2026-12-21).

### AC-AUL-02: conteúdo das lições pela literatura e pelo Elo (do início aos finais)
- **Pedido:** "Vamos estruturar certinho as aulas de acordo com o Elo Ratings os conteúdos do LiChess e de acordo com a literatura … inicio, abertura, meio de jogo e finais." (2026-11-15)
- **Critério:** o currículo dos 12 tutores cobre as faixas de Elo e as 4 fases, com o banco de posições por tema e faixa.
- **Prova:** unit (o banco carrega o tema e a faixa de cada lição).
- **Roteiro:** unit
- **Issue/PR:** #289, #290–#300 (fechadas)
- **Status conhecido:** entregue (2026-12-21, faxina do board). O andar 12 (#300) saiu no PR #334 (aulas e prova dos andares 9–12), com #329, #333, #335 e o commit 27e106a8 (dívida de lições 8/4/3 para todos os tutores). Falta o OK do Dono.

### AC-AUL-03: mapa com uma frase-dica do lugar, sem citar o tema do tutor
- **Pedido:** "pode ter uma frase ou palavras dicas envolvendo os lugares … mas não precisa citar o tema em si" (2026-11-15)
- **Critério:** cada card do mapa tem o nome do lugar e uma frase curta, sem o tema.
- **Prova:** print.
- **Roteiro:** desktop-print
- **Issue/PR:** #287
- **Status conhecido:** fechada s/ PR.

### AC-AUL-04: o jogo começa na Aula 0 (Primeiros passos); pular é opcional
- **Pedido:** "o jogo DEVE começar na Aula 0 e ai o usuário pode opitar de pular … o jogo PRECISA ensinar às pessoas que não sabem xadrez a jogar do 0." (2026-11-20)
- **Critério:**
  - Um perfil novo cai em Primeiros passos.
  - Existe a opção "Já sei jogar", que pula para a lição 1.
  - Primeiros passos ensina o tabuleiro, como cada peça anda e o valor das peças (inclusive "a dama é a mais poderosa").
  - (#938) Trocar o tamanho da fonte (recria a Activity) não faz o balão da Sarah sumir, na abertura nem na tela final; o balão volta em texto, sem repetir o áudio.
- **Prova:** vídeo do fluxo novo e print de cada passo.
- **Roteiro:** maestro
- **Issue/PR:** #527 (PR #539, #549, #555), #477 (aberta, duplicada?)
- **Status conhecido:** entregue (PR). A #477 segue aberta.

### AC-AUL-05: na Aula 0, as peças são arrastadas e o tabuleiro funciona como o da partida
- **Pedido:** "A tela da Aula 0 não da pra segurar e arrastar as peças." (2026-11-20)
- **Critério:** arrastar e tocar funcionam na Aula 0.
- **Prova:** vídeo.
- **Roteiro:** maestro
- **Issue/PR:** #527 (PR #539)
- **Status conhecido:** entregue (PR).

### AC-AUL-06: montagem guiada da posição inicial, com tabuleiro vazio e bandeja de peças
- **Pedido:** "Poderia ter o tabuleiro vazio com os indicadores de onde colocar as peças e as peças soltas abaixo para a pessoa … arrastar" (2026-11-20)
- **Critério:**
  - O passo da posição inicial mostra o tabuleiro vazio com as marcas e a bandeja.
  - Só avança com todas as peças nas casas certas.
- **Prova:** vídeo.
- **Roteiro:** maestro
- **Issue/PR:** #527 (PR #539)
- **Status conhecido:** entregue (PR).

### AC-AUL-07: tirar a tela "Você já sabe jogar!"
- **Pedido:** "Remova essa tela. Ficou horroroso" (2026-11-20)
- **Critério:** essa tela não existe. Depois do teste, o app vai direto para a lista com a lição 1 liberada.
- **Prova:** vídeo.
- **Roteiro:** maestro
- **Issue/PR:** #527
- **Status conhecido:** entregue (PR).

### AC-AUL-08: a Sarah é a primeira tutora (substitui o "Tutor Tássio" e o "Sarah só no fim")
- **Pedido:** "Vamos voltar para o esquema que a Sarah é a primeira tutora." (2026-11-21)
- **Critério:** o andar 1 é conduzido pela Sarah. Não aparece "Tutor Tássio" nem "Professor".
- **Prova:** print das lições.
- **Roteiro:** desktop-print
- **Issue/PR:** #548 (PR #549, #550, #618, #625). Substitui a #528 (aberta, deve ser fechada como substituída).
- **Status conhecido:** entregue (1106).

### AC-AUL-09: o mapa de dentro mostra só os números e os nomes das lições; o último card é "Desafio do(a) <Tutor(a)>"
- **Pedido:** "mudar esse mapa interno para só os números (sem o conceito de Aula nem Prova) Só o nome das lições … 'Dia de Prova' podemos mudar para Desafio do(a) Tutor(a)." (2026-11-21)
- **Critério:** nenhum card traz "Aula" ou "Prova", e o card 16 é "Desafio da Sarah".
- **Prova:** print.
- **Roteiro:** desktop-print
- **Issue/PR:** #548 (PR #550)
- **Status conhecido:** entregue (1106).

### AC-AUL-10: o mapa de dentro em pilha de cards (a trilha foi recusada)
- **Pedido:** "Mapa Interno RECUSADO não quero esse layout, prefiro manter o atual de vários cards um em cima do outro." (2026-11-20)
- **Critério:** a lista é uma pilha vertical de cards do design system: desativado em cinza, sem pontilhado.
- **Prova:** print.
- **Roteiro:** desktop-print
- **Issue/PR:** #516, #361 (PR #391)
- **Status conhecido:** entregue (pilha e cards).

### AC-AUL-11: os moradores (NPCs) aparecem no mapa de dentro como desafios, com tipos variados
- **Pedido:**
  - "Mapa de dentro deve continuar nesse formato de pilha mas precisa dos NPCs aqui e das aulas separadas entre quebra cabeças e desafios e meio de jogos e jogos do 0 com NPCs com elos menores" (2026-11-20)
  - "ainda não está aparecendo os desafios do mapa de dentro … os personagens NPCs" (2026-11-19)
- **Critério:** a pilha intercala cards de morador com nome, retrato (vazio por enquanto) e tipo (quebra-cabeça, meio de jogo ou partida do zero), com o Elo menor que o do tutor.
- **Prova:** print e unit da composição.
- **Roteiro:** desktop-print e unit
- **Issue/PR:** #516 (aberta), #368 (fechada; PR #415, #418)
- **Status conhecido:** **não feito.** Ele relatou duas vezes que os NPCs não aparecem, e a #516 espera a composição do andar 1.

### AC-AUL-12: nomes dos cards: "Jogo contra <personagem>" e "Desafio da/do <personagem>"
- **Pedido:** "Jogo contra (personagem) quando for jogos do 0 e meio de jogo / Desafio da (personagem) Quando for quebra cabeças" (2026-11-20)
- **Critério:** os títulos dos cards seguem essa regra.
- **Prova:** print.
- **Roteiro:** desktop-print
- **Issue/PR:** #516 (aberta)
- **Status conhecido:** não feito. Aguarda a composição do andar 1.

### AC-AUL-13: a imagem dos moradores fica com o espaço vazio até o Tássio criar
- **Pedido:** "Vou criar as imagens dele assim como dos demais NPCs apenas deixe os lugares das fotos vazios" (2026-11-20)
- **Critério:** os cards de morador têm um espaço de retrato neutro, sem foto da Sarah.
- **Prova:** print.
- **Roteiro:** desktop-print
- **Issue/PR:** #516, #398–#411 (abertas)
- **Status conhecido:** não feito.

### AC-AUL-14: lista de lições rola livremente, mesmo com o foco na próxima
- **Pedido:** "O foco não está deixando eu escrolar a tela livremente de aula." (2026-11-21)
- **Critério:** ao abrir a lista com o foco na lição 7, é possível rolar até a 1 e até a 16.
- **Prova:** vídeo.
- **Roteiro:** maestro
- **Issue/PR:** #546 (PR #552)
- **Status conhecido:** entregue (1106).

### AC-AUL-15: sem inversão do tabuleiro ao acertar nas lições
- **Pedido:** "Tira essa funcionalidade de inverter o tabuleiro quando acerta nas Aulas, deixa parado na perspectiva do jogador mesmo." (2026-11-20)
- **Critério:** ao acertar, a orientação do tabuleiro não muda.
- **Prova:** vídeo.
- **Roteiro:** maestro
- **Issue/PR:** #493 (PR #506, #515)
- **Status conhecido:** entregue (1104).

### AC-AUL-16: quebra-cabeça da lição sem "teletransporte" para outra posição
- **Pedido:** "quando faz um desafio da Aula ele teletransporta pra outras posições e fica esperando passar a posição resolvida." (2026-11-19)
- **Critério:** depois do acerto, a posição seguinte entra por animação, sem saltos.
- **Prova:** vídeo.
- **Roteiro:** maestro
- **Issue/PR:** #493 (PR #506)
- **Status conhecido:** entregue (PR).

### AC-AUL-17: cada lição começa na sua própria posição
- **Pedido:** "Bug. Começa a Aula 2 com a tela da Aula 1 final resolvida." (2026-11-19)
- **Critério:** a lição N abre na posição 1 da lição N, e as lições 1, 2 e 3 não começam no mesmo puzzle.
- **Prova:** unit e print.
- **Roteiro:** unit
- **Issue/PR:** #536 (PR #538)
- **Status conhecido:** entregue (PR).

### AC-AUL-18: lição já resolvida pode ser refeita, sem valer Elo
- **Pedido:** "depois que vc resolve o quebra cabeça de uma aula ele fica com essa tela em branco. Deveria ser possivel refazer mas sem valer Elo point." (2026-11-19)
- **Critério:** abrir uma lição concluída permite refazê-la, e o Elo não muda.
- **Prova:** unit e vídeo.
- **Roteiro:** unit e maestro
- **Issue/PR:** #512 (PR #515)
- **Status conhecido:** entregue (PR).

### AC-AUL-19: tela de conclusão no fim da lição e volta ao mapa com a próxima liberada
- **Pedido:** "Essa tela final das aulas tá horrorosa, colocar tela de conclusão aqui e voltar pro mapa com proxima aula liberada" (2026-11-20)
- **Critério:** a conclusão mostra a comemoração e o Elo, e no mapa a lição seguinte aparece liberada.
- **Prova:** vídeo.
- **Roteiro:** maestro
- **Issue/PR:** #531 (PR #537)
- **Status conhecido:** entregue (1104).

### AC-AUL-20: a dica do quebra-cabeça ajuda de verdade
- **Pedido:**
  - "A dica não ajuda em nada. Não está dando informação registre esse bug" (2026-11-20)
  - "A Dica não ta funcionando pra nada." (2026-11-19)
- **Critério:** a dica nunca mostra "O tema é: .". Ela destaca a peça ou a casa, ou dá o tema com conteúdo.
- **Prova:** print e unit.
- **Roteiro:** unit e desktop-print
- **Issue/PR:** #480 (PR #490), #63 (fechada)
- **Status conhecido:** entregue (PR). Não foi revalidado pelo Tássio depois da 1104.

### AC-AUL-21: animação de acerto e pausa antes da próxima posição do quebra-cabeça
- **Pedido:** "Ao resolver o quebra cabeça já vai para o proximo, deveria ter uma animação delay de acerto!" (2026-11-19)
- **Critério:** depois do acerto, aparece uma animação e uma pausa de pelo menos 1 s antes da próxima posição.
- **Prova:** vídeo.
- **Roteiro:** maestro
- **Issue/PR:** #478 (PR #484)
- **Status conhecido:** entregue (PR).

### AC-AUL-22: highlight antes, e não depois, do pedido de mover
- **Pedido:** "Primeiro pede pra mover depois da o highlight no tabuleiro? não faz sentido algum isso" (2026-11-19)
- **Critério:** a casa ou a peça destacada aparece junto com a instrução, nunca depois do lance.
- **Prova:** vídeo.
- **Roteiro:** maestro
- **Issue/PR:** não identificada (inferido: #527 ou #478)
- **Status conhecido:** desconhecido.

### AC-AUL-23: a Sarah nas 15 lições do mapa dela, com falas e reações
- **Pedido:** "Vamos retomar a sara para as 15 partes dentro do mapa dela. E ai vamos casar isso com as falas dela." (2026-11-24)
- **Critério:** em cada uma das 15 lições, a Sarah aparece, fala na voz dela e reage.
- **Prova:** vídeo de 3 lições (puzzle, meio de jogo e partida) e log `motor=pack`.
- **Roteiro:** maestro
- **Issue/PR:** #623 (PR #625)
- **Status conhecido:** entregue (1112/1113).

### AC-AUL-24: as lições de partida retomam do FEN
- **Pedido:** inferido do pedido da 24/11 ("deixar o jogo bem dinamico")
- **Critério:** ao sair de uma lição de partida no meio e voltar, ela retoma a mesma posição.
- **Prova:** unit
- **Roteiro:** unit
- **Issue/PR:** #639 (PR #661)
- **Status conhecido:** entregue (PR).

### AC-AUL-25: Elo próprio por tutor (faixas), e só o desafio final libera a faixa
- **Pedido:**
  - "faltou o sistema de Elo Rating do personagem" (2026-11-17)
  - "Fica de fora isso não engaja. Melhor manter só a dinâmica do Elo Rating geral do usuário" (2026-11-18, sobre a streak)
- **Critério:**
  - O Elo começa em 0 e sobe estudando e jogando.
  - O teto é a faixa do tutor até vencer o desafio.
  - O medidor e a insígnia aparecem.
  - ~~Não há streak diária.~~ (substituído em 2026-12-19: há ofensiva de dias seguidos, ver AC-TRE-21 e AC-TRE-22)
- **Prova:** unit e print do medidor.
- **Roteiro:** unit e desktop-print
- **Issue/PR:** #367 (PR #372, #378, #415, #418, #441), #412 (PR #416, #417), #448 (fechada)
- **Status conhecido:** entregue (PR).

### AC-AUL-26: Academia e lições não punem o Elo; bot no jogo pune (inferido)
- **Pedido:** "A academia não deveria tirar o Hello Rate … No jogo, se ela enfrentar um bot e perder, ela vai perder" (2026-11-16, Code Review)
- **Critério:** uma derrota na Academia ou na lição não baixa o Elo; uma derrota contra bot no jogo baixa.
- **Prova:** unit
- **Roteiro:** unit
- **Issue/PR:** #367
- **Status conhecido:** desconhecido. Depende do AC-JOG-10.

### AC-AUL-27: Dia da prova e Desafio do tutor contra o tabuleiro dele, liberando o próximo andar
- **Pedido:** "E aí enfrentar a Sarah por completo" (2026-11-15)
- **Critério:**
  - O desafio final usa o tabuleiro da Sarah.
  - A vitória mostra a insígnia e libera o andar 2.
- **Prova:** vídeo.
- **Roteiro:** maestro
- **Issue/PR:** #288
- **Status conhecido:** fechada s/ PR.

### AC-AUL-28 (substituído): o Tutor Tássio conduz o andar 1
- **Pedido:**
  - "Coloque o Tutor Tássio aqui e vamos tratar com ele até chegar na Sarah" (2026-11-20)
  - "PARE DE USAR A SARAH PARA TODAS AS TELAS" (2026-11-20)
- **Status conhecido:** **substituído** pelo AC-AUL-08 em 2026-11-21. Não reimplementar.


### AC-AUL-29: o primeiro lote da árvore só tem conceitos com detector ou com detector a caminho
- **Pedido:** "Primeiro lote: só os conceitos que já têm detector ([ok]) ou detector a caminho ([#68]/[#69]); os [—] ficam para o lote 2." (Mesa de aprovação, 2026-11-28, decisão 1 das 4 perguntas do currículo da #60)
- **Critério:**
  - A árvore tem 40 nós: Abertura 5, Tática 12, Estratégia 16, Finais 7 (os 13 antigos mantêm o id; 27 novos).
  - Nenhum nó que continua `[—]` no `docs/conteudo/CURRICULO.md` está na árvore. `rei-e-peao`, `lucena` e `philidor` já têm detector no código (regra do Tássio: "só os que têm detector"), viraram `[ok]` e entram no lote 1.
  - `profilaxia` e `seguranca-do-rei` ficam sem o pré-requisito `rotina-pensamento` enquanto ele for lote 2.
  - O grafo é íntegro: ids únicos, sem ciclo, todo pré-requisito existe, todo conceito existe em `Concept`, as 4 trilhas não estão vazias.
  - Todo nó tem `puzzleThemes` e `introLessonId` (id reservado para a #67) únicos.
- **Prova:** unit (`KnowledgeTreeLote1Test`).
- **Roteiro:** unit
- **Issue/PR:** #60
- **Status conhecido:** entregue no PR do lote 1 (40 nós). Lote 2 (os `[—]` restantes) segue na #60.

### AC-AUL-30: conceito sem detector aparece como "praticado só por exercício"
- **Pedido:** "Os conceitos sem detector aparecem na árvore como 'praticados só por exercício'." (Mesa de aprovação, 2026-11-28, decisão 2)
- **Critério:**
  - O nó sem conceito e sem oposto (detector ainda a caminho) é marcado `exerciseOnly` e visível na árvore.
  - Partida nenhuma apresenta, pratica ou domina esse nó; ele também não trava os nós que dependem dele.
  - Na tela de progresso o nó mostra o texto "praticado só por exercício".
- **Prova:** unit e print da tela de progresso.
- **Roteiro:** unit e desktop-print
- **Issue/PR:** #60
- **Status conhecido:** entregue no PR do lote 1.

### AC-AUL-31: as ideias por abertura saem da árvore e vão para a #58
- **Pedido:** "As ideias por abertura (ideias-e4, ideias-d4, defesas-contra-e4, gambito, armadilhas-abertura) vão para a #58." (Mesa de aprovação, 2026-11-28, decisão 3)
- **Critério:** os 5 ids não existem na árvore e a #58 recebeu um comentário com a lista e o texto de cada um.
- **Prova:** unit (os ids ausentes) e o comentário na #58.
- **Roteiro:** unit
- **Issue/PR:** #60, #58
- **Status conhecido:** entregue no PR do lote 1.

### AC-AUL-32: maestria dos nós novos: 2 partidas na tática, 3 no resto
- **Pedido:** "Maestria: 2 partidas para os conceitos de tática, 3 para o resto." (Mesa de aprovação, 2026-11-28, decisão 4)
- **Critério:** todo nó novo da trilha Tática tem `gamesToMaster` 2 e todo nó novo das outras trilhas tem 3. Os 13 nós antigos ficam como estavam (#49).
- **Prova:** unit.
- **Roteiro:** unit
- **Issue/PR:** #60
- **Status conhecido:** entregue no PR do lote 1.

### AC-AUL-33: tela de progresso com as 4 trilhas
- **Pedido:** "Tela de progresso com as 4 trilhas" (plano pós-aprovação do currículo, #60; aprovado em 2026-11-28)
- **Critério:**
  - A tela mostra Abertura, Tática, Estratégia e Finais, cada uma com seus nós e o estado (bloqueado, apresentado, praticando, dominado).
  - Nós `exerciseOnly` mostram "praticado só por exercício".
  - Abre pelo menu do Início ("Meu progresso") e pelo alvo de dev `progress`.
- **Prova:** print (retrato, dia e noite).
- **Roteiro:** desktop-print
- **Issue/PR:** #60
- **Status conhecido:** entregue no PR do lote 1.

### AC-AUL-34: perfil novo mostra os nós sem pré-requisito como "Disponível", não "Bloqueado"
- **Pedido:** achado do QA do #697: "Perfil novo: todos os nós aparecem 'Bloqueado', inclusive os sem pré-requisito. Os raiz deveriam aparecer disponíveis." (issue #699, 2026-11-28)
- **Critério:**
  - Num perfil novo (livro vazio), todo nó sem pré-requisito aparece "Disponível" em "Meu progresso".
  - Nó com pré-requisito ainda não dominado continua "Bloqueado"; ao dominar o pré-requisito, o nó passa a "Disponível".
  - Exceção, regra do motor (AC-AUL-30): pré-requisito praticado **só por exercício** (sem detector em partida, ex.: Desvio, Contar atacantes) conta como cumprido, senão o nó dependente ficaria bloqueado para sempre. Por isso Atração e Sobrecarga aparecem "Disponível" num perfil novo mesmo com o pré-requisito sem "Dominado".
  - O cartão do nó dependente diz isso na tela: "Libera com: Desvio (exercícios)" (o pré-requisito de exercício leva "(exercícios)"; nó sem pré-requisito de exercício não ganha a linha).
  - Os 4 estados têm cor e ícone próprios, em dia e noite: Bloqueado (cinza, cadeado), Disponível (azul, círculo), Praticando (laranja, meio círculo; "Apresentado" usa o mesmo estilo), Dominado (verde, visto). Texto do selo com contraste ≥ 4,5:1 e selo contra o cartão ≥ 3:1.
  - Nó já apresentado, praticando ou dominado mantém o estado dele.
  - O estado gravado no livro não muda (só a exibição): o motor de maestria segue apresentando o nó pela regra de hoje.
- **Prova:** unit (cartão, estados e contraste em `ProgressTextsTest`; disponibilidade em `KnowledgeAvailabilityTest`) e print do QA (cores e ícones em dia e noite).
- **Roteiro:** unit
- **Issue/PR:** #699
- **Status conhecido:** em desenvolvimento.

### AC-AUL-35: "Libera com" sem ambiguidade e partida de FEN não conta conceito de abertura
- **Pedido:** achados baixos do QA do #702: "'Libera com: Garfo, Contar atacantes e defensores (exercícios)' faz o '(exercícios)' parecer valer para os dois; marcar por item." e "Partida iniciada de FEN de meio-jogo conta 'Desenvolver as peças' por lances que não são de abertura; o detector deveria ignorar posições que não começam na inicial." (issue #705, 2026-11-28)
- **Critério:**
  - No cartão "Libera com", cada pré-requisito leva a própria marca quando a lista mistura os dois tipos: "(partidas)" para o que se pratica em partida e "(exercícios)" para o praticado só por exercício. Ex.: "Libera com: Garfo (partidas), Contar atacantes e defensores (exercícios)".
  - Lista só com pré-requisito de exercício e um item só continuam como em AC-AUL-34 ("Libera com: Desvio (exercícios)"); sem pré-requisito de exercício, o cartão não ganha a linha.
  - Partida que começa de um FEN diferente da posição inicial (lição de partida, "jogar a partir daqui", trilha) não marca nenhum conceito da trilha de abertura: Desenvolver peças menores, Controlar o centro, Rocar, Dama cedo demais, Mesma peça duas vezes e Lance de teoria. Partida da posição inicial segue marcando como antes (inclusive quando o FEN informado é o da posição inicial).
- **Prova:** unit (`ProgressTextsTest` e `OpeningFromFenTest`).
- **Roteiro:** unit
- **Issue/PR:** #705
- **Status conhecido:** em desenvolvimento. O início a frio de ~70 s após `pm clear` com semente (item 3 da issue) é investigação no aparelho, fora deste critério.

### AC-AUL-36: a trilha nunca fica sem saída: parada bloqueada diz que está bloqueada, falha de carga oferece "Tentar de novo"
- **Pedido:** issue #704 (2ª ocorrência, QA do #713): "Não há quebra-cabeças disponíveis agora" nos puzzles 2 e 3 da trilha com instalação limpa no emulador.
- **Critério:**
  - Os quebra-cabeças da trilha vêm de arquivos embutidos no app (`files/lessons`), sem download nem filtro por Elo: rede e Wi-Fi não interferem.
  - Puzzle 2 ou 3 aberto numa instalação limpa (por atalho de debug ou tela antiga) sem ter feito a lição anterior está **bloqueado**: a tela mostra "Esta lição ainda está bloqueada. Termine a anterior para abri-la." e o botão Voltar. Nunca "Não há quebra-cabeças disponíveis".
  - Parada liberada cujo pacote de posições não carregou (leitura falhou, primeira abertura) mostra "Não há quebra-cabeças disponíveis agora…" **com o botão "Tentar de novo"**; ao tocar, a posição abre assim que o pacote carrega. Pacote ausente não fica guardado: a nova tentativa lê de novo.
  - Parada liberada com pacote ok abre a posição como antes.
  - Abertura a frio com o banco de puzzles ainda carregando em segundo plano (sem pacote da lição): a tela mostra "Carregando os quebra-cabeças…", nunca "Não há quebra-cabeças disponíveis"; ao terminar o carregamento a posição abre sozinha. A mensagem de vazio (com "Tentar de novo") só aparece depois que o carregamento terminou de verdade. (Pista do QA do #754.)
  - "Carregando os quebra-cabeças…" nunca fica preso: se o progresso muda enquanto a tela espera o banco (a espera é cancelada e recomeçada), o estado de carregando sai junto com a espera e, ao fim da carga, a posição abre (`loadingStateIsNotStuckWhenTheEffectRestartsDuringTheBankLoad`).
  - Nenhuma tela sem saída (#1023): em nenhum instante a tela da lição fica sem tabuleiro, sem "Carregando os quebra-cabeças…" e sem explicação com botão. Enquanto o pacote da lição está sendo lido, a tela já diz "Carregando os quebra-cabeças…" (`screenSaysLoadingWhileThePackIsStillBeingRead`). Se a posição aberta some depois (a rodada é encerrada fora da tela), a tela mostra a mesma mensagem de indisponível com "Tentar de novo", e o botão reabre a posição (`runEndedAfterTheStopWasOpenedOffersRetryAndReopens`); isso não aparece na passagem normal entre duas posições, quadro a quadro (`normalStepBetweenPositionsNeverShowsTheUnavailableNotice`). Se o teste de abertura falhar, a mensagem traz o estado da tela (carregando, bloqueada, indisponível, tentar de novo, tabuleiro) e a posição atual da fachada.
- **Prova:** unit (`TrailPuzzleLockedTest`, `LessonPuzzleUnavailableTest`).
- **Roteiro:** unit
- **Issue/PR:** #704, #1023
- **Status conhecido:** em desenvolvimento. Não há fallback para outro tema: sem pacote e sem banco, a saída é a mensagem com nova tentativa.

### AC-AUL-37: todo quebra-cabeça de uma lição exercita o tema do título, em todos os tutores
- **Pedido:** issue #800 (Tássio, 03/12): "o tutorial comanda a torre e o bispo e a dama [...] não estão de acordo com o quebra-cabeça correspondente [...] o submapa deve ter os quebra-cabeças de acordo com os temas".
- **Critério:**
  - Cada posição aberta por uma parada de quebra-cabeça tem uma solução que usa o tema do título, conferida com a regra de xadrez (não pelo rótulo da posição). Andar 1 (Sarah): torre/bispo/dama andando na linha; cavalo/rei/peão (inclui a captura em diagonal do peão); captura de peça sem defesa; peça atacada que a solução protege; saída do xeque; mate da dama; mate na última fileira; promoção.
  - Andares 2 a 12: o pacote só carrega a etiqueta de um tema numa posição cuja solução mostra o tema pela regra de xadrez (garfo ataca 2 peças de valor; cravada e espeto com a peça de trás alinhada; mate em 2/3/4/5 se confirma; mate do corredor na última fileira; promoção para peça menor; en passant; xeque descoberto e duplo; peça solta; os finais só com as peças daquele final; etc.). Posição que não passa perde a etiqueta, e a que não serve a nenhuma parada do andar sai do pacote. Temas de procedência (partida de mestres, Super GM) não têm regra de tabuleiro: só a etiqueta, e o PR lista quais.
  - Títulos sem etiqueta do Lichess têm etiqueta própria derivada por regra (desesperada, xeque como resposta, peão de torre na 7ª, peça sobrecarregada) ou posições geradas e provadas por solver exato (oposição, casas-chave e oposição a distância: rei e peão contra rei).
  - **Não existe sorteio fora do tema:** tema sem posições no banco do andar não abre "qualquer quebra-cabeça"; a parada mostra a mensagem de indisponível (AC-AUL-36) e um teste reprova o tema sem banco suficiente (posições pedidas pela parada).
  - Toda parada tem posições de tema em número igual ou maior que o `positions` dela, sem contar as de outras paradas do mesmo andar.
  - Na Sarah, o jogador joga de brancas e o tabuleiro fica do lado dele.
- **Prova:** unit (`LessonPuzzlesFollowThemeTest`, `LessonPacksFollowThemeTest`, `LessonThemeCoverageTest`); ferramenta de manutenção `PackCuratorTool`.
- **Roteiro:** unit e desktop-print
- **Issue/PR:** #800
- **Status conhecido:** entregue; falta o vídeo no aparelho. Sem regra de xadrez por falta de fonte: Lucena, Philidor, triangulação, casas correspondentes, tempos de reserva e "torre contra bispo ou cavalo" (ver tabela do PR).

### AC-AUL-38: as partidas curtas e inteiras do submapa estão de acordo com os temas daquele tutor
- **Pedido:** issue #800 (mesmo pedido: "o jogo de acordo com os temas que aparecem nessas fases").
- **Critério:**
  - Cada partida curta começa de uma posição legal, fora de xeque, em que o tema do título está em jogo, conferido no tabuleiro (valor das peças: cavalo a mais com captura a pesar; roque: os dois reis com direito a roque; afogado: dama contra rei só com lance que afoga; peão isolado, bispos de cores iguais ou opostas, final de torre, rei e peão vencido, e assim por tutor), e o jogador joga de brancas.
  - O que o tutor fala ao abrir cada partida (curta ou inteira) cita o título; as falas da Sarah (abertura e subtítulo de cada partida) falam do tema e não prometem o que a partida não faz.
  - Cada partida inteira que leva o nome de uma abertura tem essa abertura no catálogo de treino do app. As de repertório do jogador (Laura) e as de estratégia não nomeiam uma abertura.
- **Prova:** unit, um teste por tutor (`LessonGamesFollowThemeTest`, nomes `AC-AUL-38 <tutor>`).
- **Roteiro:** unit
- **Issue/PR:** #800
- **Status conhecido:** entregue; falta o vídeo no aparelho. A partida inteira ainda começa da posição inicial: nada obriga o tutor a jogar a abertura do título (decisão de produto pendente, ver o PR).

### AC-AUL-39: fora da lição, o nome e o retrato são do tutor do andar, não da Sarah
- **Pedido:** issue #170 ("o treinador do momento é o personagem do andar"), critério 4 e demais telas da jornada.
- **Critério:** nas telas da jornada fora da lição (Treino livre/revisão de erros, Desafio de tema, partida, "Rever com <tutor>" e as duas telas da Insígnia: a de conquista e o detalhe em Colecionáveis), o nome e o rosto são do tutor do andar atual; a Sarah só no andar 1 e em Primeiros passos. Andar sem arte cai no retrato padrão, nunca na Sarah.
- **Prova:** unit (`TutorForFloorTest`, `MistakeReviewScreenshotTest`, `TacticsPlayTest`, `InsigniaTutorPortraitTest`, nomes `ac_aul_39_*`) e print do andar 2 e do detalhe da Insígnia (golden `collectible-detail`).
- **Roteiro:** unit
- **Issue/PR:** #170
- **Status conhecido:** entregue; QA no emulador (4321930b) achou a Insígnia sem retrato e o PR da #170 (2ª rodada) a corrige; falta QA. A arte dos outros tutores depende do #127.


### AC-AUL-40: o Raffi tem a mesma cor em todas as imagens
- **Pedido:** Tássio, 07/12/2026: "o retrato de perfil (tela Desafiar Raffi) tem a pele laranja/morena e o busto e as reações têm outra cor"; trocar o conjunto inteiro pelo conjunto novo, gerado de uma vez (pele clara, roupa de arqueiro e pescador).
- **Critério:** busto, busto HD, corpo inteiro, perfil, as 10 reações e as duas insígnias do Raffi vêm do mesmo conjunto: a cor média da pele (rosto) é a mesma em todas, dentro de uma tolerância pequena, e é a pele clara do conjunto novo, não a laranja do antigo. Os nomes dos arquivos e o registro não mudam.
- **Prova:** unit (`TutorArtFramingTest`, nome `ac_aul_40_*`) e print do Raffi na partida, na lição e no desafio.
- **Roteiro:** unit
- **Issue/PR:** #890
- **Status conhecido:** entregue (PR do #890); falta conferir no aparelho.

### AC-AUL-41: todos os tutores têm o tamanho e o enquadramento da Sarah
- **Pedido:** Tássio, 07/12/2026: "as reações do Raffi aparecem num tamanho diferente das da Sarah na partida e na lição. Todos os tutores têm de ficar iguais à Sarah: mesmo tamanho na tela, mesmo enquadramento (cabeça e ombros na mesma escala e posição) em busto, reações e perfil".
- **Critério:** cada tutor com arte tem busto, busto HD, perfil e as 10 reações com a mesma dimensão em pixels da Sarah e o personagem no mesmo enquadramento (margens, posição e escala da cabeça e dos ombros dentro de uma tolerância medida na Sarah); as silhuetas dos tutores sem arte seguem o mesmo enquadramento e ocupam a mesma caixa na tela. Tutor novo que não bate com a Sarah reprova o teste.
- **Prova:** unit (`TutorArtFramingTest`, nomes `ac_aul_41_*`) e print desktop lado a lado Sarah x Raffi na partida, na lição e no desafio.
- **Roteiro:** unit
- **Issue/PR:** #890
- **Status conhecido:** entregue (PR do #890); falta conferir no aparelho.

### AC-AUL-42: na conclusão de Primeiros passos a foto da Sarah aparece uma vez só
- **Pedido:** Tássio, 14/12/2026 (print no iPhone da tela "Primeiros passos completos!"): "Essa parte a foto ficou repetida, não precisa disso."
- **Critério:** a tela "Primeiros passos completos!" mostra a Sarah só pelo retrato ao lado do balão de fala; não há imagem grande de destaque com a mesma foto entre o título e o balão. Vale para Android e iOS (código comum). Outras telas de conclusão (fim de lição, andar, insígnia) não repetem a foto do mesmo tutor.
- **Prova:** unit (`FirstStepsFinishNoRepeatedPhotoTest`, nome `ac_aul_42_*`) e print antes/depois da tela (retrato, paisagem e fonte 1,3).
- **Roteiro:** desktop-print
- **Issue/PR:** #933
- **Status conhecido:** corrigido no PR do #933; falta o QA no emulador e conferir no iPhone.

### AC-AUL-43: as 12 posições de "Como andam torre, bispo e dama" têm objetivo claro e nenhuma peça sem função
- **Pedido:** Tássio, 19/12/2026 (iPad, build 111, Posição 3 de 12: torre f2, reis c4/f4, dama b5, peão c7): "Não achei esse exercício interessante. Por que o peão?" Pedido de revisão: as 12 posições, cada uma com objetivo claro e sem peça sem função; trocar as fracas.
- **Critério:**
  - São 12 posições, 4 para cada uma de torre, bispo e dama.
  - O objetivo de cada uma é pegar a peça de maior valor que a peça da lição alcança (o alvo vale 3 ou mais, nunca peão), é a única melhor captura e a peça não é perdida logo depois.
  - Toda peça que não é rei tem função: é o alvo, uma captura alternativa, uma peça que bloqueia o caminho ou uma isca (vale mais que o alvo mas está fora das linhas da peça).
  - Vale para Android e iOS (dado comum, `floor-01-built.tsv`).
- **Prova:** unit (`PieceLinesPositionsPurposeTest`, nomes `ac_aul_43_*`) e print antes/depois das posições.
- **Roteiro:** unit
- **Issue/PR:** #955
- **Status conhecido:** corrigido no PR do #955; falta conferir no aparelho.

### AC-AUL-44: nos desafios de Primeiros passos a Sarah tem falas próprias para cada peça
- **Pedido:** Tássio, 19/12/2026 (iPad, build 111, "Desafio do bispo"): "Essa parte é sempre repetitiva porque ela repete as mesmas frases para peças diferentes". Pedido de revisão: falas próprias para cada peça/desafio (torre, bispo, dama, cavalo, rei, peão), com variações para acerto e erro, sem repetir a mesma frase entre peças, na voz da Sarah.
- **Critério:**
  - Cada uma das 6 peças tem fala própria de abertura, de dica, de acerto (2 variantes) e de erro (2 variantes).
  - Nenhuma frase se repete entre peças, nem trocando só o nome da peça.
  - Tocar numa casa que a peça não alcança faz a Sarah dar a fala de erro daquela peça; terminar o desafio dá a de acerto.
  - As falas seguem o guia de tom (`docs/coach/sarah-guia-de-tom.md`). Falas novas ficam só em texto (strings, fora do catálogo de voz) até o Tássio revisar a lista (`docs/voz/pendentes-desafios-por-peca.md`); sem geração de áudio.
  - Vale para Android e iOS (código comum).
- **Prova:** unit (`ChallengeSpeechPerPieceTest` e `FirstStepsTest`, nomes `ac_aul_44_*`) e print antes/depois do desafio.
- **Roteiro:** unit
- **Issue/PR:** #956
- **Status conhecido:** corrigido no PR do #956; o áudio novo espera a lista revisada pelo Tássio.


### AC-AUL-45: estrelas por lição (1 a 3), melhor marca guardada e total do andar
- **Pedido:** "Cada lição/quebra-cabeça termina com 1 a 3 estrelas: 1 = concluiu, 2 = sem dica, 3 = sem dica e sem erro (e no tempo, onde houver relógio). Mostre as estrelas na conclusão (animação uma a uma com som), no mapa/lista de lições (por lição) e o total do andar; refazer uma lição pode melhorar as estrelas (guarda a melhor)." (Tássio, 2026-12-19, engajamento fase 1, #963)
- **Critério:** ao terminar a última posição de uma lição de puzzles, as estrelas são 1 (concluiu), 2 (nenhuma dica usada em nenhuma posição) ou 3 (sem dica e sem erro; onde houver relógio, também dentro do tempo). Dicas e erros somam sobre todas as posições da lição. A conclusão mostra as estrelas acendendo uma a uma, cada uma com um tom mais agudo (mudo do app e app em segundo plano silenciam; Reduzir movimento mostra as estrelas finais de uma vez). A lista de lições mostra as estrelas de cada lição concluída e "★ n/m" do andar. Refazer a lição (as 10 posições) guarda a melhor marca e nunca a diminui. Fica salvo localmente junto do progresso ("lesson-stars.v1"), sem servidor; JSON inválido começa vazio e entradas fora de 1..3 são descartadas.
- **Prova:** print (conclusão com estrelas, lista com estrelas por lição e total, retrato, paisagem e fonte 1,3), unit (regra, melhor marca, persistência, linha do tempo) e teste de tela da animação uma a uma e do Reduzir movimento.
- **Roteiro:** unit e desktop-print
- **Issue/PR:** #963
- **Status conhecido:** pedido novo. Entregue só para lições de quebra-cabeças (as partidas da trilha e a Academia ainda não dão estrelas: sem relógio e sem dica definidos). Lições concluídas antes deste item aparecem com 0 estrelas até serem refeitas. O relógio entra na regra (`withinTime`) mas nenhuma lição tem relógio hoje.

### AC-AUL-46: qualquer caminho da Início para as aulas segue o fluxo de entrada da Sarah
- **Pedido:** "os cards do Treino de hoje começaram sugerindo as aulas da Sarah, mas não executou o vídeo da Sarah, não apresentou ela direito, só passou para aquele shield de apresentação dela. E o puzzle já começou muito difícil para o Elo 0: tem que ser puzzle equilibrado para o Elo da pessoa, para não aparecerem coisas muito sinistras para quem está começando. E manter o fluxo de entrada do jogo quando vai começar pela home." (Tássio, 2026-12-22, build 114, prints em qa-ios-20261222) Pedido literal (22/12): "qualquer caminho da Início para as aulas respeita o onboarding: se a pessoa ainda não viu a apresentação da Sarah, toca o vídeo de abertura da Sarah e a apresentação completa (o mesmo fluxo da aba Lições na primeira vez) e depois Primeiros passos; só quem já passou por isso vai direto à lição."
- **Critério:**
  - Cartão Treino de hoje > "Lição do andar", botão "Iniciar Lições" e atalho "Continuar: Lição N" da Início passam pelo mesmo portão (`lessonsGate`): com a Sarah ainda não apresentada, abre o vídeo de abertura, depois a apresentação completa e depois "Primeiros passos" (a mesma sequência da aba Lições na primeira vez).
  - Quem já viu o vídeo/apresentação (ou já começou as lições) vai direto à lição; na segunda vez não há vídeo nem apresentação.
  - Tutor de outro andar não apresentado abre o banner dele (como o cartão do tutor).
  - O vídeo e a apresentação não repetem a cada abertura: terminar o vídeo ou o banner marca o tutor como apresentado.
- **Prova:** unit (`LessonsGateTest`, `EngagementFacadeTest`: primeira abertura pela Início cai no vídeo, a segunda vai direto) e qa-pr do fluxo de primeira abertura (instalação limpa, iOS e Android).
- **Roteiro:** unit e qa-pr
- **Issue/PR:** #974 (PR #970)
- **Status conhecido:** corrigido no PR. Antes, o passo do Treino de hoje abria o banner sem o vídeo e "Iniciar Lições"/"Continuar" pulavam a apresentação.

### AC-AUL-47: a dica de erro das lições que misturam peças fala da peça da posição
- **Pedido:** QA do lote #967 (20/12/2026), Lição 2 (cavalo, rei e peão), posição de rei: o erro mostrava "Quase. Lembre: o cavalo pula em L, o rei anda uma casa e o peão vai para a frente."
- **Critério:** nas lições 1 (torre, bispo, dama) e 2 (cavalo, rei, peão), errar uma posição mostra a fala de erro da peça que a posição pede mover (duas variantes por peça, alternando a cada tentativa), nunca a de outra peça nem a frase única da lição. Temas que não são de peças mantêm a fala da lição. Vale para Android e iOS (código comum).
- **Prova:** unit (`ErrorHelpFollowsThePieceTest`, nomes `ac_aul_47_*`) e tela (`ErrorHelpFollowsThePieceScreenshotTest`) com print em `docs/evidence/ac-aul-47`.
- **Roteiro:** unit e desktop-print
- **Issue/PR:** #968
- **Status conhecido:** corrigido no PR do #968; falas em texto (strings do #956), sem áudio novo.

### AC-AUL-49: do andar 2 em diante o Início continua a lição do tutor do andar
- **Pedido:** Tássio, 24/12/2026: "Quero terminar de desenvolver até o último Treinador mesmo sem ter vídeos nem imagens." Levantamento do pedido: no andar 2 o Início mostrava o Raffi com "Lição 4 de 15" (o progresso da Sarah) e o botão "Continuar: Lição 4 da Sarah".
- **Critério:** O botão principal e o card do andar leem o progresso do tutor do andar atual: "Continuar: Lição N do/da <tutor>" abre a próxima lição dele; com as 15 feitas, o botão vira "Desafio do/da <tutor>" e o card diz que o desafio está aberto. O artigo acompanha o tutor (da Sarah, do Raffi). Quem já passou do andar 1 nunca vê "Iniciar Lições".
- **Prova:** unit `HomeUiStateTest` (nomes com AC-AUL-49); tela `HomePlayButtonsTest.acAul49FromFloorTwoOnTheMainButtonNamesTheTutorOfTheFloor`; golden `home/com-progresso` regravada de propósito (antes: Raffi com a lição da Sarah; depois: "Continuar: Lição 1 do Raffi").
- **Roteiro:** unit e desktop-print
- **Issue/PR:** PR do histórico e da jornada, branch `feat/historico-e-jornada`
- **Status conhecido:** no PR; falta o QA no aparelho com perfil no andar 2.

### AC-AUL-50: toda lição de todo tutor tem a sua linha de dica na lista
- **Pedido:** Tássio, 24/12/2026: terminar o jogo até o último treinador antes dos conteúdos. Levantamento: só Sarah e Raffi tinham a linha de dica embaixo do título de cada lição; nos andares 3 a 12 a lista mostrava o título com uma linha vazia.
- **Critério:** As 15 lições dos 12 tutores têm a sua linha de dica, escrita a partir do título da lição e da fala de abertura do tutor: minúscula, sem ponto final, e as partidas dizem se são "partida curta" ou "partida completa". Nenhuma lição de um mesmo tutor repete a linha de outra. Tutor desconhecido fica sem linha, nunca com a de outro tutor.
- **Prova:** tela `LessonStopSubtitlesTest` (as 180 chaves existem, seguem o formato e não se repetem no mesmo tutor).
- **Roteiro:** desktop
- **Issue/PR:** PR do histórico e da jornada, branch `feat/historico-e-jornada`
- **Status conhecido:** no PR; textos provisórios nossos, para revisão de conteúdo junto das falas (#127).

### AC-AUL-51: a jornada vai até o último tutor e o Início diz quando ela acabou
- **Pedido:** Tássio, 24/12/2026: "terminar de desenvolver até o último Treinador mesmo sem ter vídeos nem imagens para a gente poder avançar no desenvolvimento do jogo e poder terminar ele antes mesmo dos conteúdos."
- **Critério:** Com o que o jogo já tem (sem vídeo e sem arte nova), os 12 andares se percorrem em sequência: em cada um, o Início nomeia o tutor do andar, as 15 lições abrem o desafio, a vitória entrega a insígnia e abre o andar seguinte. Depois do último (Fabiano), o botão principal vira "Jornada concluída: rever os andares" e leva ao mapa, e o card do andar diz "Os 12 andares vencidos". Desafio perdido mantém o andar e o botão continua oferecendo o desafio.
- **Prova:** unit `JourneyToTheLastTutorTest` (percorre os 12 andares pelas regras) e `HomeUiStateTest` (AC-AUL-51); tela `HomePlayButtonsTest.acAul51JourneyDoneSendsTheMainButtonToTheMap`.
- **Roteiro:** unit e desktop
- **Issue/PR:** PR do histórico e da jornada, branch `feat/historico-e-jornada`
- **Status conhecido:** no PR; falta jogar a jornada no aparelho (o Dev Mode abre os andares). Vídeo e arte dos 10 tutores seguem no #127.

### AC-AUL-52: nenhuma dica nem título da lista de lições aparece cortado, quebrado ou com reticências
- **Pedido:** Tássio, 24/12/2026: "Regularizar pelo menos a formatação para não haver problema com a truncagem do texto no card."
- **Critério:** Nas listas de lições dos andares 3 a 12 (as 150 dicas e os títulos), nenhum texto do card aparece cortado, com reticências ou com palavra quebrada no meio, em celular pequeno (320x568 e 568x320), em retrato e paisagem, com fonte 1,0 e 1,3: o card cresce com o texto. Quando a palavra mais longa do texto não cabe ao lado do botão/estrelas/nível, essa coluna desce para baixo do texto. Fonte, tamanhos, cores e espaçamentos são os que já existem (o rótulo "PARTIDA COMPLETA" ganha 4 dp de ar até o título). Quando um texto do card quebra, as linhas ficam juntas, na entrelinha do Design System do Penpot: 1,3 × o tamanho da fonte nos textos (Newsreader) e 1,25 × nos rótulos (Archivo Narrow); antes herdavam os 26 sp do estilo base e as linhas ficavam afastadas e coladas no título. O rótulo nunca invade o título.
- **Prova:** tela `LessonCardsNeverCutTest` (`AC-AUL-52`: percorre as 150 dicas nos três estados de linha nos 4 casos e usa a medida do gate de prints; e mede a entrelinha da dica, do título e do rótulo quebrados e a folga entre rótulo e título) e goldens `trail-sarah` e `trail-raffi` regravadas de propósito (4 dp sob o rótulo do tipo da lição). Prints da pior dica em `docs/screenshots/aul-52-dicas-sem-corte`.
- **Roteiro:** desktop
- **Issue/PR:** PR do histórico e da jornada, branch `feat/historico-e-jornada`
- **Status conhecido:** no PR; falta o QA no aparelho pequeno.

### AC-AUL-48: a dica do rei "longe demais" só aparece quando o lance é de fato longe
- **Pedido:** QA do lote #993 (22/12/2026), Lição 2 posição 1: a fala "Essa casa está longe demais para ele" aparecia ao mover o rei para uma casa vizinha (g7→h8). A fala tem de olhar a distância do lance.
- **Critério:** errar com o rei para uma casa vizinha nunca mostra "longe demais"; mostra uma fala própria de passo de uma casa (duas variantes, alternando). "Longe demais" só segue um lance de mais de uma casa. Vale para Android e iOS (código comum).
- **Prova:** unit (`KingFarHelpTest`, `ac_aul_48_*`) e tela (`ErrorHelpFollowsThePieceScreenshotTest`, dois erros seguidos) com print em `docs/evidence/ac-aul-48` (antes/depois).
- **Roteiro:** unit e desktop-print
- **Issue/PR:** #994
- **Status conhecido:** corrigido no PR do #994; falas em texto, sem áudio novo.

### AC-AUL-53: o Raffi aparece em todo o app com a arte oficial (camisa jeans azul, barba ruiva, caranguejo no ombro)
- **Pedido:** Dono (Tássio), 25/12/2026: aprovou o conjunto novo do Raffi (camisa jeans azul, barba ruiva, caranguejo no ombro); a arte antiga (colete) está errada e sai por completo. Os 14 arquivos finais entram como vieram: sem reencodar, recortar nem gerar arte.
- **Critério:** as 10 reações (512x692), busto (409x287), busto HD (720x787), corpo inteiro (299x448) e perfil (409x448) do Raffi são os do conjunto aprovado, e cada expressão resolve para o próprio arquivo. Em todo lugar que mostra o Raffi (partida, lição, apresentação e Tela das Interações / dia da prova, elenco do Jogo livre, Início, insígnia e detalhe em Colecionáveis) o rosto aparece inteiro, sem corte na cabeça nem no caranguejo, com a base do retrato encostada na moldura como a da Sarah e sem esticar. As miniaturas quadradas (elenco do Jogo livre) deslocam a janela para a direita só para o Raffi, para caber cabeça e caranguejo. Nenhuma outra arte antiga do Raffi fica no app nem nos prints de referência. Fonte, espaçamento, tabuleiro e layout não mudam.
- **Prova:** unit (`TutorArtFramingTest` e `TutorArtTest`, nomes `ac_aul_53_*`; vermelho com a arte antiga e com o recorte central, verde com a nova) e prints em `docs/screenshots/raffi-oficial` (celular pequeno 320x568 e normal 360x800, retrato e paisagem, dia e noite).
- **Roteiro:** unit e desktop-print
- **Issue/PR:** PR `feat/raffi-arte-oficial`
- **Status conhecido:** entregue no PR; falta conferir no aparelho. O corpo inteiro (`raffi_full_body`) só aparece na cena sem busto HD; o perfil (`raffi_profile`) não é usado por nenhuma tela hoje.

