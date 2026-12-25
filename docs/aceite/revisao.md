# Revisão de partida

Área do livro de aceite do ChessTier. Formato e status: [README](README.md). Estado por item: [status.json](status.json).

### AC-REV-01: a revisão explica o melhor lance com o tutor
- **Pedido:** "A revisão poderia ter comentários que fazem sentido com a explicação do melhor lance com o tutor." (2026-11-23)
- **Critério:** em cada lance-chave da revisão, o tutor diz o que aconteceu (cena), por que o melhor lance era melhor (porquê) e a lição.
- **Prova:** print da revisão e unit do explicador.
- **Roteiro:** unit e desktop-print
- **Issue/PR:** #578 (PR #660, #662)
- **Status conhecido:** entregue (PR), com o defeito de voz do AC-REV-02.

### AC-REV-02: as três falas da revisão são ouvidas em sequência
- **Pedido:** "o máximo de naturalidade entre as falas e os balões" (2026-11-26), aplicado à revisão (inferido)
- **Critério:** cena, porquê e lição tocam inteiras, uma depois da outra, cada balão depois do áudio anterior.
- **Prova:** log com 3 `play` sem `cortada` entre eles. Junto, um vídeo.
- **Roteiro:** maestro
- **Issue/PR:** #650; o conserto está em andamento (pendência do walk de 27/11)
- **Status conhecido:** **regrediu.** É o bloqueio da versão em 27/11.

### AC-REV-03: "Revisar partidas" só aparece no Início quando há partida para revisar
- **Pedido:** "não mostrar aqui nem treino livre, nem revisar a partida se não tiver nada pra aparecer" (2026-11-16, Code Review)
- **Critério:** com um perfil novo, o Início não mostra "Revisar partidas" nem "Treino livre". Depois de uma partida, "Revisar partidas" aparece.
- **Prova:** prints dos dois estados.
- **Roteiro:** desktop-print
- **Issue/PR:** #355 (PR #370, #389, #429)
- **Status conhecido:** entregue (PR).

### AC-REV-04: nenhuma fala da Sarah cita cor de seta que não existe
- **Pedido:** a seta tem uma cor só, a que mais contrasta com o tabuleiro (2026-11-23, AC-ANI-03); a fala gravada da revisão dizia "A seta verde mostra o que era melhor."
- **Critério:** nenhuma fala do catálogo, e nenhum clipe gravado achado por um id do catálogo, cita cor de seta.
- **Prova:** unit `ArrowColourInSpeechTest` (vermelho com a fala antiga, verde sem ela).
- **Roteiro:** unit
- **Issue/PR:** #737
- **Status conhecido:** texto corrigido; a fala nova `REV.cena.custou.4` espera o lote 5 (#759). Até lá a cena "custou caro" usa `REV.cena.custou.2` e `.3`, já gravadas e sem cor.


### AC-REV-05: a revisão parada não aloca nem recompõe em loop
- **Pedido:** QA do #769 e do #777 (2026-12-01): na revisão parada o app alocava ~25 MB a cada 1,5 s e houve ANR ao girar para paisagem.
- **Critério:** com a fala da revisão já dita por inteiro (o cue com alinhamento continua no balão), o balão parado não pede quadro nem aloca sem parar: menos de 4 KiB por quadro.
- **Prova:** unit de tela `SyncedBubbleIdleTest` (vermelho: 7328 B/quadro; verde: 440 B/quadro).
- **Roteiro:** unit
- **Issue/PR:** #778
- **Status conhecido:** corrigido o loop de quadros do balão sincronizado com a voz; confirmar no aparelho (GC e rotação) no QA.

### AC-REV-06: ao pular para longe no histórico, o tabuleiro anima todos os lances do caminho, rápido e desacelerando
- **Pedido:** "ao ir ou voltar no histórico para um ponto distante (Anterior e Próximo dos lances-chave, as setas e os toques na barra de lances, o início e o fim), o tabuleiro anima todos os lances intermediários; começa rápida e vai desacelerando, até o último lance tocar na velocidade normal do jogo" (Tássio, 2026-11-30, issue #773)
- **Critério:** nos dois históricos (a partida com a barra de lances e a revisão com os lances-chave), cada salto de mais de um lance mostra os lances do caminho em sequência, e cada lance faz a peça deslizar. A velocidade começa alta e cai a cada lance; o último lance dura o mesmo que um lance normal do jogo (`AnimationSpeed.slideMs`). Um salto de N lances termina em no máximo cerca de 1,5 s, qualquer que seja N (acima de ~90 lances, vários lances dividem um quadro). Voltar anima de trás para frente.
- **Prova:** vídeo (`adb screenrecord`) de um salto longo para a frente e para trás, e unit com relógio virtual (duração total, ordem dos lances, velocidade decrescente).
- **Roteiro:** unit e maestro
- **Issue/PR:** #773
- **Status conhecido:** em desenvolvimento (PR da #773).

### AC-REV-07: toques repetidos seguem para o destino mais recente, sem recomeçar nem empilhar
- **Pedido:** "com debounce: se a pessoa tocar várias vezes seguidas, a animação segue para o destino mais recente sem recomeçar nem empilhar; quando os toques param, ela termina desacelerando até lá" (Tássio, 2026-11-30, issue #773)
- **Critério:** há uma única animação por vez; um toque novo só troca o destino. Depois de qualquer sequência de toques, o tabuleiro e a barra de lances mostram o mesmo lance e é o do último toque. Enquanto a animação anda, o tabuleiro não aceita lance novo.
- **Prova:** unit com relógio virtual (toques em sequência e invertendo o sentido) e vídeo de toques rápidos em "Próximo" e na barra.
- **Roteiro:** unit e maestro
- **Issue/PR:** #773
- **Status conhecido:** em desenvolvimento (PR da #773).

### AC-REV-08: captura, roque e promoção ficam certos durante a animação rápida
- **Pedido:** critério da issue #773: "capturas, roque e promoção ficam corretos na animação rápida" (Tássio, 2026-11-30)
- **Critério:** em cada lance do caminho a posição mostrada é exatamente a da partida naquele lance (peça capturada some, roque move torre e rei, promoção troca o peão pela peça) e, ao fim, é a do destino.
- **Prova:** unit sobre uma partida com captura, roque curto e longo, en passant e promoção, comparando cada posição da animação com a da partida.
- **Roteiro:** unit
- **Issue/PR:** #773
- **Status conhecido:** em desenvolvimento (PR da #773).

### AC-REV-09: com "reduzir animações" do sistema, o salto é direto
- **Pedido:** critério da issue #773: "'reduzir animações' do sistema desliga a animação, e o salto volta a ser direto" (Tássio, 2026-11-30)
- **Critério:** com "reduzir animações" ligado, qualquer salto no histórico mostra a posição do destino de uma vez, sem lances intermediários.
- **Prova:** unit (o andador vai direto ao destino) e log.
- **Roteiro:** unit
- **Issue/PR:** #773
- **Status conhecido:** em desenvolvimento (PR da #773).

### AC-REV-10: a revisão da partida oferece "Ver lição: <tema>" dos erros e motivos que apareceram
- **Pedido:** "na revisão da partida, oferecer 'Ver lição: <tema>' junto dos erros e motivos que apareceram na partida" (Tássio, 2026-11-30, #771)
- **Critério:** na revisão de uma partida, no lance-chave mostrado, cada tema com lição na Academia (peça pendurada, garfo, cravada, etc.) que apareceu como erro ou motivo daquele lance ganha um botão "Ver lição: <tema>", uma vez por tema; tocar abre a lição. Tema sem lição não gera botão. Voltar da lição devolve à revisão, no mesmo ponto.
- **Prova:** unit (os temas da revisão viram as lições, sem repetir) e print (revisão com o botão, retrato, paisagem e fonte 1,3).
- **Roteiro:** unit
- **Issue/PR:** #771
- **Status conhecido:** pedido novo; reaproveita a tabela motivo → lição do #579 (`AcademyLinks`).

### AC-REV-11: os lances-chave da revisão são só do jogador; erro do adversário vira "chance perdida"
- **Pedido:** "na revisão da partida, os lances-chave passam a ser SÓ do jogador (erros, acertos importantes, viradas). Erro do adversário só aparece como 'chance perdida' no lance seguinte do jogador (ex.: 'aqui o bispo dele ficou solto; dava para ganhar com …'), nunca como lance dele com sugestão para ele. Setas: só o lance do jogador e o melhor para o jogador." (Tássio, 2026-11-30, #772, print `4-revisao-lance-do-adversario`)
- **Critério:**
  1. Todo lance-chave da revisão é lance do jogador. Lance do adversário nunca é lance-chave, nem o erro dele, e a revisão nunca sugere lance para ele. Partida já salva com lance-chave do adversário abre a revisão sem ele.
  2. Quando o adversário erra e o lance seguinte do jogador não aproveita (não é o melhor lance e perde chance de vitória), esse lance do jogador é lance-chave e o card mostra a "chance perdida": o que o adversário deixou (ex.: "o bispo dele ficou solto") e o lance que ganhava ("dava para ganhar com Bxd5"). Se o jogador aproveita o erro, não há chance perdida.
  3. Setas da revisão: só o lance do jogador (âmbar) e o melhor lance para o jogador (verde). Nenhuma seta é de lance do adversário.
- **Prova:** unit (partida com erro do adversário não gera lance-chave dele; gera chance perdida no lance do jogador que não aproveitou; setas só do jogador) e print da revisão com a chance perdida (retrato, paisagem e fonte 1,3).
- **Roteiro:** unit
- **Issue/PR:** #772 (junto do PR #775, #771)
- **Status conhecido:** pedido novo; sai no mesmo PR da lição na revisão. Substitui, para a revisão, a regra antiga de sempre mostrar o lance decisivo dos dois lados (`KeyMomentPicker`, #578).

### AC-REV-12: a revisão abre também na partida sem lance-chave do jogador; o texto da chance diz o que o adversário deixou
- **Pedido:** QA do #825 (#831): na vitória rápida 1.e4 f6 2.d4 g5 3.Dh5#, "Revisar partidas" não fazia nada e o fim da partida não oferecia "Rever com a Sarah".
- **Critério:**
  1. Partida em que só o adversário errou abre a revisão com as chances aproveitadas (o lance do jogador que puniu o erro, com "Chance aproveitada: ..."). Partida sem nada a revisar mostra "Partida limpa, nada a revisar." no Início e no fim da partida; nunca um toque sem efeito.
  2. O texto da "chance perdida" diz o que o adversário deixou: peça solta, mate ou material de graça, usando a análise existente.
  3. Sem análise (motor falhou, rede do Stockfish ainda baixando ou sem conexão), a revisão diz que a análise ainda não está disponível, com o motivo, oferece "Tentar de novo" e nunca declara "Partida limpa" (QA do #834).
- **Prova:** unit `KeyMomentPickerTest`, `ReviewExplainerTest`, `FacadeReviewTest`, `ReviewWithoutAnalysisTest`, `ReviewAutoRefreshTest` (a revisão analisa sozinha quando a rede chega, #861), desktop `ReviewDetailCardTest`; print `free-match/revisao-chance-aproveitada` no gate; roteiro Maestro `ac-rev-12`.
- **Roteiro:** unit, desktop-print e maestro
- **Issue/PR:** #831
- **Status conhecido:** em revisão (PR da #831).

### AC-REV-13: o chip do lance atual aparece sempre inteiro na faixa de lances, em retrato e em paisagem
- **Pedido:** Dono, 25/12/2026, no PR #1000: na partida lance a lance em paisagem a faixa fica estreita e o chip do lance atual (ex.: "Dxf7#") aparece cortado pelo esmaecido da borda; em retrato está certo.
- **Critério:**
  1. O chip do lance atual fica inteiro dentro da área visível da faixa, fora do esmaecido das bordas, em retrato e em paisagem, no primeiro lance, no meio e no último, também com nomes longos ("Cbxd7+", "exd8=D#").
  2. Muda só a rolagem ou o espaço da faixa: fonte, cores, espaçamento do Design System, tabuleiro e outras telas ficam como estão.
- **Prova:** desktop `MoveBarActiveChipTest` (vermelho sem a correção, verde com ela); prints da partida lance a lance em retrato e paisagem, último lance e um do meio.
- **Roteiro:** desktop-print
- **Issue/PR:** PR #1000
- **Status conhecido:** no PR; falta a aprovação do Dono.
