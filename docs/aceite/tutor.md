# Tutor e comentários

Área do livro de aceite do ChessTier. Formato e status: [README](README.md). Estado por item: [status.json](status.json).

### AC-TUT-01: tutor menos robótico, com comentário semântico em tempo real
- **Pedido:** "Estou sentindo que o tutor está muito robótico e eu preciso que ele tenha uma explicação mais semântica do jogo, em relação à tática, meio de jogo … conteúdo didático que tem na academia" (2026-11-23)
- **Critério:** nas 3 partidas de ouro, o tutor comenta pelo menos um motivo tático, um plano de meio de jogo e a fase do jogo. Os comentários não repetem a mesma frase em 10 lances, e há pelo menos um chip "Ver aula" que leva à Academia.
- **Prova:** unit (testes de ouro, #575) e um vídeo de uma partida.
- **Roteiro:** unit e maestro
- **Issue/PR:** #561 (épico, fechado em 2026-12-21): PR #567, #587, #591, #595, #600, #606, #615, #636, #660, #844–#873. #573, #576, #581, #583, #585 fechadas; #631 aberta.
- **Status conhecido:** entregue (2026-12-21, faxina do board); falta o OK do Dono nas 3 partidas de ouro.
  - Entregues: o diretor, a leitura de posição, o catálogo, o chip, a tradução de abertura (#581), as personalidades dos outros tutores (#583, ver AC-TUT-10) e o laboratório do comentarista (#585, PR #872).
  - #631: a frase do momento de ensino já é do catálogo da Sarah (`ENSINO.captura|ganho|mate|resposta.1-2`, com tag e expressão, 8 clipes no pacote `sarah/1`; nada novo para o lote 5). `SarahVoiceCoverageTest` agora trava que toda chave de `TeachingMoments.KEYS` exista no catálogo. O falso "peça de graça" numa troca de damas igual **não reproduziu**: `ExchangeBalanceEdgeCasesTest` (dama por dama com recaptura de peão, cavalo e bispo) fica como guarda. Se aparecer de novo, o QA anexa o PGN da partida.

### AC-TUT-02: opinião a cada 3 lances, com correção gradual
- **Pedido:** comentário de opinião a cada 3 lances; "se por volta de 5 lances o desenvolvimento estiver errado, a primeira correção aparece … se pendurar uma peça, comenta na hora" (2026-11-14, roteiro anotado)
- **Critério:**
  - Numa partida de 15 lances sem erro grave, há de 4 a 6 comentários de opinião.
  - Peça pendurada é comentada no mesmo lance.
  - A correção não se repete por 3 lances seguidos.
- **Prova:** unit (cenário do diretor) e log das falas por lance.
- **Roteiro:** unit (`OpinionCommentsTest`, ids `acTut02_*`); no emulador, `adb logcat` com `OPINIAO.*` numa Italiana (coach=sarah, "Muito").
- **Issue/PR:** #241 (aberta; PR #339, #252, correção do QA de 09/12), #183 (aberta)
- **Status conhecido:** corrigido, falta o QA no emulador. O QA de 09/12 (main 4321930b) não viu nenhum `OPINIAO.*`: a reescrita do diretor (#574) deixou de emitir `Intent.OPINION` (só a correção gradual e a peça pendurada sobraram). Volta como candidato de baixa prioridade (15, abaixo de qualquer evento da spec), a cada 3 lances do jogador (frequência escala: pouco 6, normal 3, muito 1), sem ocupar a janela das falas de evento e só em lance sem erro grave. A correção gradual já estava ok no emulador. Limite: com erro grave no lance (ex.: 2.Qh5 = `ERRO.posicional`), a opinião não fala; o erro tem prioridade.

### AC-TUT-03: seletor de frequência do coach no menu, com modo automático pelos erros
- **Pedido:** "A frequência do coach pode ser colocada de acordo com o que o usuário pediu ou a quantidade de erros. A gente pode fazer um seletor no menu" (2026-11-15)
- **Critério:** o menu de ajustes tem um seletor de frequência (com a opção automática). Ao trocar, muda a quantidade de falas por partida.
- **Prova:** print do menu e unit.
- **Roteiro:** desktop-print e unit
- **Issue/PR:** #259 (PR #339, #429)
- **Status conhecido:** entregue (PR).

### AC-TUT-04: "Prazer em te conhecer" uma vez só, depois variedade de aberturas de partida
- **Pedido:** "A abertura desse prazer poderia ser uma vez só. Mas ela poderia ter uma gama de comentários iniciais de inicio de partida" (2026-11-17)
- **Critério:** a saudação "Prazer em te conhecer" só sai na primeira partida do perfil. Da segunda em diante, a saudação sai de um conjunto variado e não se repete em duas partidas seguidas.
- **Prova:** unit e log das 3 primeiras partidas.
- **Roteiro:** unit
- **Issue/PR:** #438 (PR #440, #464)
- **Status conhecido:** entregue (PR).

### AC-TUT-05: sem aviso de "tabuleiro não conectado" no começo da partida
- **Pedido:** remover o texto e a fala de "tabuleiro não conectado"; "a conexão do tabuleiro é opcional" (2026-11-14, roteiro anotado)
- **Critério:** a partida começa sem esse texto e sem essa fala.
- **Prova:** print da tela de início da partida e log.
- **Roteiro:** desktop-print
- **Issue/PR:** #240 (PR #429), #178 (aberta)
- **Status conhecido:** entregue (PR). #178 segue aberta e é provavelmente duplicada.

### AC-TUT-06: nome e ideia da abertura ditos pelo tutor
- **Pedido:** "nome da ideia da abertura não rolou" (2026-11-14)
- **Critério:** ao jogar 1.e4 e5 2.Cf3 Cc6 3.Bc4, o tutor diz o nome (Italiana) e a ideia, na voz da Sarah.
- **Prova:** log com a fala de NOME com `motor=pack`. Junto, um vídeo.
- **Roteiro:** maestro
- **Issue/PR:** #228 (fechada), #637 (aberta), #581 (aberta), #740
- **Status conhecido:** **não confirmado.**
  - Ele nunca ouviu no aparelho em 14/11.
  - Hoje os nomes de abertura estão fora do catálogo de voz.

### AC-TUT-07: o relógio do tutor para durante a escolha seguir ou voltar
- **Pedido:** "o relógio do treinador continua contando quando há a escolha de seguir jogando ou voltar o lance" (2026-11-14, roteiro anotado)
- **Critério:** com a escolha na tela, os dois relógios ficam parados.
- **Prova:** unit e vídeo.
- **Roteiro:** unit
- **Issue/PR:** #242 (PR #244)
- **Status conhecido:** entregue (PR).

### AC-TUT-08: tirar o botão "O que ele ameaça?"
- **Pedido:** "Nao entendi esse botão de ameaças, achei ele desnecessário e ainda buga o layout pois as vezes nao da pra voltar a jogar com as peças." (2026-11-23)
- **Critério:** o botão não existe na partida com o tutor, e as peças sempre respondem ao toque.
- **Prova:** print.
- **Roteiro:** desktop-print
- **Issue/PR:** #559 (PR #565)
- **Status conhecido:** entregue (versão 1108).

### AC-TUT-09: motor de reações do tutor (expressões da Sarah)
- **Pedido:** "Quero que faça um motor de reações para os Tutores e coloque essas reações de acordo com o que for acontecendo no jogo e com as expressões do treinador." (2026-11-24)
- **Critério:**
  - Os 10 estados de expressão mudam conforme o evento: erro, acerto, xeque, vitória, derrota e pensando.
  - Fora do quebra-cabeça, a expressão também muda (#639).
- **Prova:** unit (`ReactionEngine`) e vídeo.
- **Roteiro:** unit e maestro
- **Issue/PR:** #622 (PR #624, #625, #630)
- **Status conhecido:** entregue (PR). Sobras na #639 ("expressão fora do puzzle", "posição 12 repetindo").

### AC-TUT-10: personalidade dos outros tutores (inferido)
- **Pedido:** inferido do pedido do motor de reações "para os Tutores" e do épico do tutor comentarista
- **Critério:** cada um dos outros 11 tutores tem catálogo e bordões próprios.
- **Prova:** unit
- **Roteiro:** unit
- **Issue/PR:** #583 (fechada; PR #844–#866 uma persona por andar, #868 lote, #870, #871, #873), #127 (aberta)
- **Status conhecido:** entregue (2026-12-21, faxina do board). As 12 personas (andares 2–12) estão na main desde 04–05/12 (PR #844–#873). Os testes `*PersonalidadeTest` e `CoachPersonasRegistroLoteTest` citam este id. Falta o OK do Dono no aparelho.

### AC-TUT-11: nos finais de rei e peão, a regra do quadrado vem antes do peão passado
- **Pedido:** decisão do Tássio na Mesa de 30/11/2026 (issue #758): nos finais de rei e peão, o tutor fala a regra do quadrado primeiro e só depois, se ainda fizer sentido, o aviso do peão passado na 7ª. Antes só falava do peão.
- **Critério:**
  - No lance que cria a regra do quadrado (rei adversário fora do quadrado) e também avança o peão passado, a fala é a do quadrado (P1), não a do peão (P2).
  - Nos lances seguintes, o aviso do peão passado na 7ª volta a falar (P2), depois do quadrado.
  - Sem regra do quadrado no lance, o aviso do peão passado fala como antes.
- **Prova:** unit (`KingPawnCommentaryOrderTest`, posições de rei e peão) e cenário do simulador `final-rei-e-peao` (`CenariosFinalTest`).
- **Roteiro:** unit e simulador (regressão)
- **Issue/PR:** #758
- **Status conhecido:** em PR.

### AC-TUT-12: a Sarah se apresenta uma vez só (submapa); o tutorial do zero não repete
- **Pedido:** "O banner está aparecendo 2 vezes quando entra na tela de submapa e quando clica no primeiro desafio. Ainda mais depois que a pessoa pula o tutorial do zero, está aparecendo 2 vezes. Vamos tirar esse segundo banner, deixar ela aparecendo só uma vez e esse olá, eu sou a Sara só nesse banner. Quando for o tutorial do zero, não precisa de se apresentar de novo. Ela pode só explicar de uma vez que ela vai ensinar ali do zero e que se a pessoa não quiser, ela pode pular. Só fazer o teste ali e pular para ela começar o jogo." (2026-12-03)
- **Critério:**
  - A apresentação da Sarah ("Oi! Eu sou a Sarah...") aparece uma única vez: no banner do submapa.
  - Tocar no primeiro desafio (Primeiros passos / tutorial do zero) não mostra um segundo banner nem repete a apresentação, nem depois de pular o tutorial.
  - Abrir qualquer lição (a Lição 1 depois de pular os Primeiros passos incluída), uma ou várias vezes, nunca mostra o banner de apresentação (reprovação do QA no #802).
  - O tutorial do zero abre com uma fala só: ela vai ensinar do zero e quem já sabe pode pular. Pular leva direto à primeira lição ou jogo.
- **Prova:** unit (`SarahApresentaUmaVezTest`; `SarahApresentaAoAbrirLicaoTest`: pular os Primeiros passos e abrir a Lição 1 duas vezes, nenhuma apresentação) e print da abertura do tutorial (retrato, paisagem e fonte 1,3).
- **Roteiro:** unit e desktop-print
- **Issue/PR:** PR desta entrega (Refs #527, #779)
- **Status conhecido:** em PR.

### AC-TUT-13: o Raffi é enérgico, falante e divertido
- **Pedido:** Tássio, 08/12/2026: "o Raffi passa a ser enérgico, falante e divertido" (issue #900).
- **Critério:**
  - O guia (`docs/coach/raffi-guia-de-tom.md`), os traços de `CoachPersonas.Raffi` (calor 0,85, humor 0,80, exigência 0,35) e a spec dizem a mesma coisa.
  - As falas do catálogo do Raffi (lições, eventos de partida, bordões e as cinco strings dele em `tutor_lines.xml`) têm energia: exclamação com moderação (no máximo uma por fala), falas mais longas e imagens do andar (arco e flecha, caranguejos arqueiros, maré, praia), nos limites que o guia declara.
  - O conteúdo didático de cada lição não muda; as regras de catálogo do guia da Sarah seguem valendo; nada de gato ou rua (é da Sarah); a apresentação continua só no banner (AC-TUT-12).
- **Prova:** unit (`RaffiTomEnergicoTest`, catálogo conferido contra o guia; vermelho sem a correção, verde com ela) e print desktop das falas novas (banner, lição, desafio) em `docs/design/900-raffi-tom`.
- **Roteiro:** unit e desktop-print
- **Issue/PR:** #900
- **Status conhecido:** em PR.

### AC-TUT-14: Lia e Phael cancelados; a Sarah é o tutor padrão e nenhum tutor herda as falas pessoais dela
- **Pedido:** Tássio, 25/12/2026: "o Dono cancelou os tutores Phael e Lia" (issues #88, #89 e #99).
- **Critério:**
  - Não existe mais persona, personagem, retrato, banco de falas, pacote de voz nem preset de voz da Lia ou do Phael; o tutor Raphael fica.
  - O tutor padrão é a Sarah em todo default e fallback (`CoachPersonas.byId`, `CoachCharacters.byId`, `LocalCoach`, diretor de falas do `TrainingFacade`, perfil novo).
  - Perfil salvo com `lia` ou `phael` abre com a Sarah, sem crash e sem perder Elo, partidas, nome nem opções.
  - Cada tutor do registro (`Roster`) tem persona e banco próprios; tutor sem persona própria fala com o texto neutro do redator básico (ou em silêncio), nunca com as falas pessoais da Sarah (gatos, nome dela).
  - Nada muda em layout, fonte, espaçamento ou tabuleiro.
- **Prova:** unit (`TutoresCanceladosTest`, `CoachProfileTest`, `MainSaveMigrationTest`; vermelho sem a correção, verde com ela) e print das telas que citam o tutor (retrato, paisagem e fonte 1,3).
- **Roteiro:** unit e desktop-print
- **Issue/PR:** #88, #89, #99
- **Status conhecido:** em PR.

### AC-TUT-15: o perfil de Lia ou Phael é gravado como Sarah ao abrir o save
- **Pedido:** QA do lote #1003, issue #1010 (item 2): `lia` e `phael` eram trocados só em memória; o arquivo continuava com os ids antigos até a próxima gravação.
- **Critério:** ao abrir o save, o perfil com `lia` ou `phael` é regravado com `sarah` na hora, mexendo só no campo do tutor (Elo, partidas, nome, opções e campos desconhecidos ficam como estavam); outros tutores não são tocados.
- **Prova:** unit `RemovedCoachSaveMigrationTest` (`AC-TUT-15`; vermelho sem a correção, verde com ela).
- **Roteiro:** unit
- **Issue/PR:** #1010
- **Status conhecido:** no PR.
