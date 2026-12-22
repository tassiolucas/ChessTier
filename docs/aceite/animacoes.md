# Animações, setas e destaques

Área do livro de aceite do ChessTier. Formato e status: [README](README.md). Estado por item: [status.json](status.json).

### AC-ANI-01: o lance do adversário desliza (sem teletransporte) depois de uma pausa
- **Pedido:**
  - "nesses jogos de bots e ensinamentos vamos colocar um delay de execução do movimento do adversário" (2026-11-16)
  - "tá dando uma teletransportada na peça" (2026-11-16, Code Review)
- **Critério:** antes do lance do bot há uma pausa visível, e a peça desliza até a casa. Vale para bots, lições e Academia.
- **Prova:** vídeo, com as escalas de animação em 1.
- **Roteiro:** maestro
- **Issue/PR:** #347 (PR #349, #387), #358 (PR #377, #387)
- **Status conhecido:** entregue (PR).

### AC-ANI-02: destaques e setas com cor de contraste por tabuleiro, não tudo laranja
- **Pedido:** "As cores de highlights estão funcionando apenas para o tabuleiro classico. Temos que fazer uma cor de contraste para cada tipo de tabuleiro. Até os dos treinadores. … Nem tudo deveria ser laranja." (2026-11-20)
- **Critério:** em cada um dos 11 conjuntos comuns e dos 12 dos tutores, o destaque passa no contraste mínimo contra as duas cores de casa.
- **Prova:** print de cada tabuleiro com o destaque e unit do contraste.
- **Roteiro:** desktop-print e unit
- **Issue/PR:** #529 (PR #534, #535)
- **Status conhecido:** entregue (1104).

### AC-ANI-03: seta de uma cor só, a que mais contrasta com a cor dominante do tabuleiro
- **Pedido:** "A seta de contraste ela deve ser toda de uma mesma cor que mais realça no tabulero de acordo com a cor majoritária do tabuleiro e não só ser o contrário." (2026-11-23)
- **Critério:** a seta tem uma cor uniforme, escolhida pela cor dominante do conjunto.
- **Prova:** print em 4 tabuleiros e unit.
- **Roteiro:** desktop-print e unit
- **Issue/PR:** #571 (PR #586, #660)
- **Status conhecido:** entregue (PR).

### AC-ANI-04: comemoração de Elo em diálogo centralizado e harmônico
- **Pedido:** "O bottomsheet de comemoração e mudança de elo poderia ser feito centralizado com a tela. E numa tela mais harmonica" (2026-11-23)
- **Critério:** a comemoração é um diálogo no centro da tela, não uma bottom sheet.
- **Prova:** print.
- **Roteiro:** desktop-print
- **Issue/PR:** #560 (PR #564)
- **Status conhecido:** entregue (1108).

### AC-ANI-05: som de comemoração "Futurista 2 · Level up"
- **Pedido:**
  - "O som pode gerar um mais futurista e clean 5 exemplos" (2026-11-19)
  - "Escolho o som da comemoração: Futurista 2 · Level up." (2026-11-19)
- **Critério:** a comemoração toca esse arquivo.
- **Prova:** log do recurso tocado e vídeo com áudio.
- **Roteiro:** maestro
- **Issue/PR:** #487 (PR #517)
- **Status conhecido:** entregue (1104).

### AC-ANI-06: tela de vitória e derrota contra morador sem o retrato no meio e sem as partes de mapa
- **Pedido:** "Tela de comemoração pode ser assim mas sem esse Profile no meio. E pode remover a parte do mapa." (2026-11-20)
- **Critério:** a tela de resultado não tem retrato central nem o trecho do caminho.
- **Prova:** print.
- **Roteiro:** desktop-print
- **Issue/PR:** #516 (aberta)
- **Status conhecido:** não feito. O design foi ajustado, mas o código está pendente.

### AC-ANI-07: estrelas azuis, da cor do design system (inferido)
- **Pedido:** "as estrelas estão ok mas elas poderiam ser azuis tb da cor do DS" (2026-11-19)
- **Critério:** as estrelas de progresso usam o azul primário.
- **Prova:** print.
- **Roteiro:** desktop-print
- **Issue/PR:** não identificada
- **Status conhecido:** desconhecido.

### AC-ANI-08: destaque do último lance e setas do tabuleiro não piscam no primeiro quadro de cada lance
- **Pedido:** "iOS: animação da Academia pisca (ficha de abertura)" (#924, 2026-12-13)
- **Critério:** ao mudar o destaque ou as setas (novo lance), o primeiro quadro desenhado mostra progresso 0 (nada), nunca o valor final da animação anterior; o desenho só segue o progresso depois que a animação daquele destaque/seta começou (mesma guarda do deslize, #358).
- **Prova:** unit (BoardSlideTest) e vídeo no iPhone.
- **Roteiro:** unit
- **Issue/PR:** #924
- **Status conhecido:** em correção; só o aparelho prova (validação do Tássio no iPhone).
