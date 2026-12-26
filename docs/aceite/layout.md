# Layout, paisagem, fonte e design system

Área do livro de aceite do ChessTier. Formato e status: [README](README.md). Estado por item: [status.json](status.json).

### AC-LAY-01: layout com o celular deitado (paisagem), com o tabuleiro pela altura
- **Pedido:**
  - "Vamos precisar de outra responsividade de layout no celular deitado." (2026-11-19)
  - "Partida e Tablet partida está zuado layout em paisagem." (2026-11-19)
  - "Layout de lado esta com alguns problemas de responsividade." (2026-11-23)
- **Critério:** em 640×360 e em tablet, o tabuleiro fica à esquerda, dimensionado pela altura, e o conteúdo fica à direita. Nada é cortado em nenhuma tela do mapa de telas.
- **Prova:** print de todas as telas em paisagem, com fonte 1,0 e 1,3.
- **Decisão do Dono (Mesa de 01/12, #734):** o balão longo da Sarah mostra **4 linhas também na fonte grande (1,3x)**, em retrato. O tabuleiro pode descer e o fim dele aparece rolando. A prova roda em 360x800 e em 411x914 dp (aparelho do QA) com barra de status e de navegação (`LongBubbleLayoutTest`, `SarahAreaTest`).
- **Roteiro:** desktop-print
- **Issue/PR:** #521 (aberta), #570 (PR #590), #670 (PR #673, #676), #734 (PR #750), #749 (botões do Relógio espremidos)
- **Status conhecido:** **parcial.**
  - O walk de 27/11 viu cortes com fonte 1,3: "…cada casa." em Primeiros passos, e Elo, Bullet e Blitz no Jogo livre.
  - A aprovação dele do #521 está pendente.
  - #749: em 640×360 com fonte 1,3, o Jogo livre e a configuração de partida mostravam o Relógio como uma faixa fina acima do "Começar a partida" fixo. Agora a coluna direita rola inteira (o Começar fica no fim dela) e Bullet/Blitz aparecem inteiros sem rolar. Re-QA do #751 (fonte 1,3): o corpo da aba é 360 − status − barra, não 360 − barra; título menor, Tabuleiro em uma linha e espaços de 8 dp em paisagem, e o teste simula status 24 dp e insets da barra. Teste: `FreeSetupClockLandscapeTest` (prints em `docs/design/749-relogio-paisagem/`).
  - #715: o gate de prints agora reprova qualquer palavra quebrada no meio (antes só texto de uma palavra). Corrigido: "Seguir jogando" com fonte 1,3. Aceitos em known-issues: faixas de Elo "1600–2000" ("160/0") em area-middlegame e tactics-hub, retrato.
  - #832 (QA do #827): lição em paisagem com fonte 1,3 com o tabuleiro além da altura. O gate de prints (grupo Licoes, 800x360 fonte 1,3) agora reprova tabuleiro de paisagem fora da altura da tela (`LayoutChecks.boardFits`; `LayoutChecksBoardFitsTest`, `LessonLandscapeBoardFitsTest`). Sem DEV MODE o tabuleiro cabe (barras simuladas, 800x360 e 914x411, fontes 1,0 e 1,3); o caso com a faixa DEV MODE sobre a fileira 1 foi tratado no #894 (abaixo).
  - #894 (QA do #891): com Dev Mode ligado a faixa vermelha era uma sobreposição e cobria o topo do conteúdo (linha 8 do tabuleiro em paisagem). Agora a faixa é a primeira linha da coluna principal (`DevBand`), reserva a altura dela e consome o inset do topo; o conteúdo começa abaixo, em retrato e paisagem, fontes 1,0 e 1,3. Teste: `LessonLandscapeBoardFitsTest` (AC-DEV-01 / AC-LAY-01; prints em `docs/design/894-dev-faixa/`).
  - #521 (desafio do tutor, aguarda QA no emulador e aprovação do Dono): partida do desafio contra o Raffi e tela "Desafiar Raffi" em 640×360 e 914×411 dp, fontes 1,0 e 1,3, dia e noite. A partida já cabia (tabuleiro à esquerda pela altura, resto à direita); a abertura tinha o botão "Desafiar" dentro da coluna que rola e, com a fala do Raffi (#900), ele saía da tela em 640×360 fonte 1,3 (42 de 72 px visíveis). Agora, em paisagem, a fala rola sozinha e o botão fica fixo no pé da coluna. Teste: `LandscapeChallengeScreenshotTest` (prints em `docs/design/521-paisagem-desafio/`); goldens `exam/abertura-da-prova-paisagem*` regravadas.
  - #734 (achados do QA do #714): a janela do balão longo da partida agora mostra 4 linhas em retrato, com fonte 1,0 e 1,3 (a área da Sarah cresce com a fonte, nunca com o texto); em paisagem a barra de lances vai para o topo do painel, sempre à vista (antes ficava no fim do painel, cortada com 1,0 e sob os botões ou sob a navegação inferior com 1,3). Teste: `LongBubbleLayoutTest`. Prints: goldens `free-match`, `free-play`, `play-lesson`, `mistake-review`, `first-steps` regravadas.

### AC-LAY-02: a Academia em paisagem não corta elementos
- **Pedido:** "Academia em paisagem ainda está cortando alguns elementos de tela." (2026-11-20)
- **Critério:** todas as telas da Academia em paisagem cabem sem corte.
- **Prova:** print.
- **Roteiro:** desktop-print
- **Issue/PR:** #521
- **Status conhecido:** parcial. A ficha foi corrigida; falta a aprovação dele.

### AC-LAY-03: botão comum é o azul padrão; nada de botão laranja
- **Pedido:**
  - "esse botão laranja foje do padrão aqui. Remover esse tipo de botão no PenPot. E ajustar esse DS. O botão comum é o Azul default." (2026-11-19)
  - "Bota esse botão azul como Padrão do Design System pelo amor de Deus" (2026-11-19)
- **Critério:** nenhuma tela tem um botão primário laranja. Um teste de print varre todas as telas atrás da cor do laranja em botão.
- **Prova:** print de todas as telas.
- **Roteiro:** desktop-print
- **Issue/PR:** #479 (PR #482)
- **Status conhecido:** entregue (PR). Ele precisou repetir o pedido no mesmo dia.

### AC-LAY-04: botões das bottom sheets em uma linha, sem quebrar palavra
- **Pedido:** "Corrigir e deixar em uma linha corrigindo os botoes nas bottomsheep" (2026-11-17)
- **Critério:** em "Seu jogo" e "Ajustes do jogo", com fonte 1,3, os botões ficam em uma linha e não quebram palavra.
- **Prova:** print.
- **Roteiro:** desktop-print
- **Issue/PR:** #396 (PR #413)
- **Status conhecido:** entregue (PR).

### AC-LAY-05: menus no design system, com troca de tabuleiro e ajustes centralizados
- **Pedido:** "Centralizar a troca de tabuleiro aqui no menu e no jogo … menu de opções de ajustes do jogo … velocidade de animação" (2026-11-16, Code Review)
- **Critério:** o menu do Início e o "Seu jogo" da partida têm a troca de tabuleiro e os ajustes, no design system.
- **Prova:** print.
- **Roteiro:** desktop-print
- **Issue/PR:** #357 (PR #377, #379, #387)
- **Status conhecido:** entregue (PR).

### AC-LAY-06: a barra de navegação tem Início, Jogo livre, Aulas, Academia e Colecionáveis
- **Pedido:** "Aqui pode ser a ordem Inicio Jogo Livre Aulas Academia Colecionáveis (ao invés de insígnas)" (2026-11-15)
- **Critério:** as 5 abas aparecem nessa ordem. Com fonte 1,3, "COLECIONÁVEIS" não é cortado e tem o mesmo tamanho das outras.
- **Prova:** print em retrato e em paisagem, com fonte 1,3.
- **Roteiro:** desktop-print
- **Issue/PR:** #286, #642 (PR #661)
- **Status conhecido:** parcial. O walk de 27/11 viu "COLECIONÁVEIS" com cerca de 60% do tamanho dos outros rótulos.

### AC-LAY-07: textos que não se sobrepõem
- **Pedido:** "Reverifique partes no projeto que o texto está misturando na visualização." (2026-11-15)
- **Critério:** zero colisão de textos nas telas do mapa, em retrato e em paisagem, com fonte 1,3.
- **Prova:** print, com uma checagem automática de sobreposição.
- **Roteiro:** desktop-print
- **Issue/PR:** não identificada (QA no Penpot)
- **Status conhecido:** desconhecido no app.

### AC-LAY-08: tipografia segue o Penpot (Newsreader e Archivo)
- **Pedido:** "Penpot governs typography" (resposta de 2026-11-14) e "pode colocar as fontes, sim" (2026-11-15)
- **Critério:** o `Theme.kt` usa Newsreader 500 e Archivo 700 com o tracking do design system.
- **Prova:** print comparado com a prancha.
- **Roteiro:** desktop-print
- **Issue/PR:** #239
- **Status conhecido:** fechada s/ PR.

### AC-LAY-09: modo noite com contraste em todas as telas novas (inferido)
- **Pedido:** inferido do roteiro de teste ("modo noite", 2026-11-14)
- **Critério:** todas as telas no tema noite passam no contraste AA.
- **Prova:** print.
- **Roteiro:** desktop-print
- **Issue/PR:** #419 (PR #421, #423, #428)
- **Status conhecido:** entregue (PR).

### AC-LAY-10: fotos dos personagens sem esticar e no tamanho padrão da tela
- **Pedido:**
  - "cuidado ao esticar a foto da Personagem" (2026-11-19)
  - "Cuidado com o padrão da tela e a formatação de tamanho das fotos" (2026-11-19)
- **Critério:** os retratos mantêm a proporção em todas as telas e tamanhos.
- **Prova:** print.
- **Roteiro:** desktop-print
- **Issue/PR:** não identificada (inferido: #511 e #644)
- **Status conhecido:** desconhecido.

### AC-LAY-11: a Sarah aparece maior na tela, com arte HD
- **Pedido:** "E a imagem da Sarah esta muito pequena ainda" (2026-11-25)
- **Critério:** o retrato na partida e nas lições tem pelo menos 128 dp, com arte de 512×772.
- **Prova:** print.
- **Roteiro:** desktop-print
- **Issue/PR:** #644 (PR #647)
- **Status conhecido:** entregue (1115).

### AC-LAY-12: o painel do momento de ensino não cobre o tabuleiro
- **Pedido:** inferido. O ledger diz "painel de ensino sem cobrir o tabuleiro".
- **Critério:** em 360×640, o painel não cobre as fileiras 1 e 2.
- **Prova:** print.
- **Roteiro:** desktop-print
- **Issue/PR:** #648 (PR #649)
- **Status conhecido:** entregue (PR).

### AC-LAY-13: o Início mostra o card do tutor só depois de entrar nas Aulas
- **Pedido:** "esse cara aqui poderia aparecer só depois que a pessoa clica nas aulas aqui e entra" (2026-11-16, Code Review)
- **Critério:** num perfil novo, o Início não mostra o card do tutor.
- **Prova:** print.
- **Roteiro:** desktop-print
- **Issue/PR:** #355 (PR #370, #389, #429)
- **Status conhecido:** entregue (PR).

### AC-LAY-14: ícone do app (a torre do Tássio)
- **Pedido:** "Não esquece de colocar o ícone do aplicativo pra mim." (2026-11-17)
- **Critério:** o launcher mostra a arte `ChessTier Icon.png` em todas as densidades, inclusive no ícone adaptativo.
- **Prova:** print do launcher.
- **Roteiro:** maestro
- **Issue/PR:** #375 (PR #383, #433)
- **Status conhecido:** entregue (PR).

### AC-LAY-15: seção "Ajuda e documentação" no menu de opções, com fontes, créditos e como os tutores ensinam
- **Pedido:** "o conteúdo de docs/conteudo/FONTES.md, PEDAGOGIA.md e CREDITS.md deve aparecer no app, numa seção Ajuda/Documentação do menu Opções, em linguagem para o jogador" (2026-11-28, Mesa de aprovação, sobre o #162)
- **Critério:**
  - O menu de ajustes (⋯ do Início) tem a linha "Ajuda e documentação", que abre uma tela própria; Voltar leva de volta ao Início.
  - A tela tem três seções em pt-BR, para o jogador: de onde vêm as aberturas e os quebra-cabeças (Lichess, domínio público CC0), os créditos, e como os tutores ensinam (os seis princípios de `PEDAGOGIA.md`, na mesma ordem).
  - A tela rola até o fim: o último parágrafo fica visível acima da barra de gestos, em retrato e paisagem, com fonte 1,3, de dia e de noite, sem texto cortado.
  - Nenhum texto é copiado de livro; todo o texto é nosso (regra de `FONTES.md`).
- **Prova:** print (retrato, paisagem e fonte 1,3, dia e noite, começo e fim da rolagem) e unit (conteúdo e navegação).
- **Roteiro:** desktop-print e unit
- **Issue/PR:** #695
- **Status conhecido:** entregue no PR do #695; prints em `docs/design/695-ajuda/`.

### AC-LAY-16: em paisagem com fonte 1,3 a linha "Você" com o relógio do jogador fica à vista
- **Pedido:** QA no emulador (issue #632, 2026-12-05): "em paisagem com fonte 1,3 a linha 'Você' com o relógio e a lista de lances ficam cortadas no fim da tela"
- **Critério:** em paisagem com painel largo (800 dp ou mais), fonte 1,3, dia e noite, com o painel de ensino aberto, a linha "Você" (vez e relógio do jogador) aparece inteira sem rolar, acima dos botões de escolha, logo abaixo da lista de lances. Com painel estreito (640 dp) a ordem não muda: o balão da Sarah continua à vista (AC-LAY-12).
- **Prova:** print (`docs/design/570-paisagem/partida-ensino-painel-914x411-fonte1,3x-dia.png`) e desktop-print (`LandscapeMatchScreenshotTest`, checagem `wholeTags = player-row`), mais emulador (QA).
- **Roteiro:** desktop-print
- **Issue/PR:** #632
- **Status conhecido:** corrigido no PR do #632 (precisa de QA no emulador, paisagem com fonte 1,3).

### AC-LAY-17: o Início tem 3 botões grandes para começar a jogar (Lições, Academia, Jogo livre)
- **Pedido:** "o jogo não está com cara de jogo, o menu iniciar precisa de algumas opções para a pessoa iniciar a jogar" (2026-12-19, iPad, TestFlight 111, print 1.jpg: 3 botões grandes abaixo das insígnias, "Iniciar Lições", "Ir para a Academia", "Iniciar Jogo Livre")
- **Critério:**
  - Abaixo das insígnias o Início mostra 3 botões grandes, no estilo do app: o principal (destacado) continua de onde a pessoa parou nas Lições ("Continuar: Lição N da Sarah", N = próxima lição; num perfil novo, "Iniciar Lições"), depois "Ir para a Academia" e "Iniciar Jogo Livre".
  - O principal abre a próxima lição; "Ir para a Academia" abre a aba Academia; "Iniciar Jogo Livre" abre a aba Jogo livre, já na preparação da partida, pronta para começar.
  - Em retrato, paisagem e fonte 1,3 (iPad e celular) os 3 botões aparecem inteiros, sem texto cortado e com alvo de toque de pelo menos 48 dp.
- **Prova:** print (retrato, paisagem e fonte 1,3, antes e depois) e unit (rótulo do principal e destino de cada toque).
- **Roteiro:** desktop-print e unit
- **Issue/PR:** #942
- **Status conhecido:** em andamento (PR do #942); falta conferir no iPad.

### AC-LAY-18: as telas novas da Academia (jogar antes de ler, capítulos, folha de boas-vindas) seguem o design system do Penpot
- **Pedido:** "Quero que pegue o padrão que está no Penpot e vamos adequar essas telas ao Design System do Penpot. Não quero nenhuma estilização, nem tabuleiro, nada novo. Quero o que já estamos seguindo como padrão." (2026-12-24, PR #997)
- **Critério:** a intro do treino, o primeiro lance, a pergunta do plano, o fim do treino, a folha "Como funciona" e a Ajuda usam só o que já existe: botão de texto do kit (tinta, sublinhado) em "ver mais" e "Mais na Ajuda", botão primário do kit em "Entendi", lista de linhas de 1 dp (título de ação + fala) nos capítulos, progresso em quadrados (sem estrelas), domínio em plaquinha na cor de apoio, quadrados 1-2-3 em tinta com texto em fala. Laranja não aparece em botão, título nem texto corrido dessas telas; nenhuma cor fixa, fonte, canto arredondado, imagem ou tabuleiro novo.
- **Prova:** print de cada estado (retrato, paisagem 640×360, fonte 1,3 e noite) ao lado da referência do Penpot (6b, 6d, 6h, 6i, 6n, 5b); `AcademyDsPr997ScreenshotTest` (varredura de pixels e de código atrás do laranja).
- **Roteiro:** desktop-print
- **Issue/PR:** #979 (PR #997)
- **Status conhecido:** pendente. Combo "x 2" da fase guiada reaproveita o `ComboBadge` que já existe na main (laranja nas lições); ficou como está.

### AC-LAY-19: a Corrida de puzzles segue o Design System do Penpot
- **Pedido:** "Quero que pegue o padrão que está no Penpot e vamos adequar essas telas ao Design System do Penpot. Não quero nenhuma estilização, nem tabuleiro, nada novo. Quero o que já estamos seguindo como padrão." (Tássio, 2026-12-24, PR #999)
- **Critério:**
  - Intro como o 6h: seta e plaquinha "TÁTICAS · CORRIDA" no cabeçalho, título, cartão com a regra, faixa de células (minutos, vidas, recorde) e um primário "Começar"; sem botão "Voltar" (a seta volta).
  - Jogo como o 7b: mesmo cabeçalho, relógio do kit (`GameClock`), vidas nos quadrados de progresso (cheio/contornado, com descrição para leitor de tela), pontos em texto de ação; o "Errou" e o "Certo" ficam num cartão, não em texto colorido solto. Sem coração nem outro glifo como ícone.
  - Fim como o 6n: confete de losangos só no recorde novo, título grande centralizado em tinta, cartões de pontos e recorde, primário "Jogar de novo" e secundário "Voltar".
  - Entradas: no hub de Táticas, o cartão largo do Ciclo (título, fala e seta); na Início, a `LinkRow` dos outros atalhos. Sem cartão próprio.
  - Só cores, fontes, cantos retos e componentes que já existem na main.
- **Prova:** teste de tela (`PuzzleRushDesignSystemScreenshotTest`) e prints ao lado das pranchas 6h, 7b, 6n, 6e e 5d (retrato, paisagem, fonte 1,3 e noite).
- **Roteiro:** desktop-print
- **Issue/PR:** #978 (PR #999)
- **Status conhecido:** em andamento (PR #999); aguarda a aprovação do Dono.


### AC-LAY-20: as telas do histórico seguem o Design System do Penpot, sem estilo novo
- **Pedido:** Dono, 24/12/2026: "Quero que pegue o padrão que está no Penpot e vamos adequar essas telas ao Design System do Penpot. Não quero nenhuma estilização, nem tabuleiro, nada novo. Quero o que já estamos seguindo como padrão."
- **Critério:**
  - A lista de partidas se chama "Revisar partidas" (título da tela e linha do Início, como em 5d e 7a). O cabeçalho é a seta de voltar com a plaquinha centralizada na mesma linha, e o título abaixo (5b, 6e).
  - Os números são a faixa de células do 6h (número e rótulo, linhas de 2 px, sem sombra), sem barra colorida, sem bolinha de cor e sem quadrado de letra. O filtro é o seletor segmentado do 6e, numa linha só, mesmo em 640×360 e com fonte 1,3. As linhas são as do Início (título de ação com o adversário, fala "Vitória · 7 lances · de brancas", › à direita, linha de 1 px).
  - A partida lance a lance usa o mesmo cabeçalho, o título, a fala com resultado, lances e cor, o tabuleiro de sempre, a barra de lances e os botões do kit (um primário). No Início há uma só linha "Revisar partidas" com "Última: vitória contra Sarah · 31 lances".
  - Só vale o que já existe: sem cor fixa, fonte ou tamanho novo, canto arredondado, sombra difusa, emoji ou glifo de ícone, e laranja só fora de botão, título e texto corrido.
- **Prova:** unit de tela `MatchDesignSystemScreenshotTest` (vermelho sem a adequação, verde com ela) e prints ao lado das referências do Penpot (retrato, paisagem 640×360, fonte 1,3 e noite); goldens `match-history` e `match-replay` regravadas.
- **Roteiro:** desktop-print
- **Issue/PR:** PR #1000
- **Status conhecido:** no PR; falta a aprovação do Dono.

### AC-LAY-21: o diálogo "Primeira partida" não encosta nas bordas e o aviso espera por ele
- **Pedido:** QA do #1002, issue #1008 (item 4): em paisagem com fonte 1,3 o diálogo encosta no rodapé e o aviso do desafio começava a ser escrito por baixo dele.
- **Critério:** o cartão do diálogo (`PaperDialog`) deixa uma margem acima e abaixo em janela baixa (paisagem 800×360, fonte 1,3), com o conteúdo rolando dentro dele; o aviso do desafio só começa a ser escrito depois que o diálogo fecha. Sem fonte, espaçamento ou componente novo.
- **Prova:** unit de tela `ChallengeNoticeFlowScreenshotTest` (`AC-LAY-21`; vermelho sem a correção, verde com ela).
- **Roteiro:** desktop-print
- **Issue/PR:** #1008
- **Status conhecido:** no PR.
