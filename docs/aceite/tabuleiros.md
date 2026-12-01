# Tabuleiros e Colecionáveis

Área do livro de aceite do ChessTier. Formato e status: [README](README.md). Estado por item: [status.json](status.json).

### AC-TAB-01: boas-vindas com a escolha do tabuleiro na primeira execução
- **Pedido:** "a pessoa deveria escolher o tabuleiro dela de jogo/estudo logo na primeira execução do jogo. Faça uma tela de bemvindo para essa escolha" (2026-11-16)
- **Critério:**
  - No primeiro uso aparece a tela de boas-vindas com a grade de conjuntos, com o Clássico pré-selecionado.
  - A tela rola, e o botão "Começar" fica visível em 360×640 e no Android 16.
- **Prova:** print em 360×640 e vídeo.
- **Roteiro:** desktop-print e maestro
- **Issue/PR:** #346 (PR #350), #475 (aberta: "não rola; botão Começar fica fora da tela")
- **Status conhecido:** **parcial.** O bug de rolagem segue aberto ("Teve problema de UX acho que a tela não ta scrolável", 19/11).

### AC-TAB-02: o tabuleiro do tutor só aparece no jogo contra ele; no resto, vale o tabuleiro do jogador
- **Pedido:**
  - "o tabuleiro da Sarah deve aparecer só no jogo contra ela" (2026-11-16)
  - "durante as fases, você jogar com o seu perfil de tabuleiro salvo, e não o tabuleiro do desafiador" (2026-11-15)
- **Critério:** as lições, o Jogo livre e a Academia usam o tabuleiro escolhido. O Desafio da Sarah usa o tabuleiro dela.
- **Prova:** print das 4 telas.
- **Roteiro:** desktop-print
- **Issue/PR:** #346 (PR #350), #268 (PR #429)
- **Status conhecido:** entregue (PR).

### AC-TAB-03: o Clássico preto e branco é o tabuleiro inicial
- **Pedido:** "Deveria ser o clássico, o primeiro clássico preto e branco … como o primeiro tabuleiro que a pessoa vê" (2026-11-15)
- **Critério:** um perfil novo começa com o Clássico.
- **Prova:** print.
- **Roteiro:** desktop-print
- **Issue/PR:** #268 (PR #429)
- **Status conhecido:** entregue (PR).

### AC-TAB-04: na troca de tabuleiro, o toque já escolhe e fecha, sem botão
- **Pedido:**
  - "Na seleção de tabuleiro poderia clicar nele e ja selecionar sem precisar ficar clicando pra salvar" (2026-11-19)
  - "a seleção dos tipos de tabuleiros ainda é uma tela que tem botão no fundo quando deveria ser só uma bottomSheet de clique direto" (2026-11-20)
- **Critério:**
  - É uma bottom sheet sem o botão "Usar X".
  - Tocar num conjunto aplica o tabuleiro e fecha a sheet.
  - Vale para todos os pontos de entrada: Início, partida e Ajustes.
- **Prova:** vídeo de cada entrada.
- **Roteiro:** maestro
- **Issue/PR:** #508 (PR #510)
- **Status conhecido:** entregue (1104), aprovado por ele ("Aprovo a escolha de tabuleiro sem botão", 19/11). Ele relatou de novo na 1103, antes do PR entrar.

### AC-TAB-05: as peças ficam certas e com contraste ao trocar de conjunto (ex.: Tinteiro)
- **Pedido:** "Bug de peças na mudança de tipo de tabuleiro" (2026-11-20)
- **Critério:**
  - Ao trocar para cada conjunto, todas as peças aparecem e a imagem do conjunto é a correta (o cavalo de b8 está inteiro).
  - As peças pretas são visíveis na casa escura.
- **Prova:** print de cada conjunto na posição inicial.
- **Roteiro:** desktop-print
- **Issue/PR:** #530 (PR #534)
- **Status conhecido:** entregue (PR).

### AC-TAB-06: Colecionáveis > Tabuleiros só com os 12 dos tutores, ganhos ao vencê-los, com prévia
- **Pedido:** "Aqui não deveria ter os tabuleiros comuns. Deveria ser so os colecionáveis dos 12 tutores desafiados depois de vencer eles … E poderia mostrar as previas" (2026-11-19)
- **Critério:**
  - Há 12 cards, travados até vencer o tutor, cada um com prévia do estilo.
  - Nenhum conjunto comum aparece.
- **Prova:** print.
- **Roteiro:** desktop-print
- **Issue/PR:** #495 (PR #505)
- **Status conhecido:** entregue (PR), aprovado por ele ("Aprovo a tela de tabuleiros dos tutores em Colecionáveis", 19/11).

### AC-TAB-07: Colecionáveis > Vídeos numa tela própria, com os liberados e os bloqueados
- **Pedido:**
  - "Tela de videos deveria ter Uma outra tela como as de tabuleiros mas com os videos que vão sendo liberados" (2026-11-20)
  - "galeria de vídeos que a pessoa já viu" (2026-11-16, Code Review)
- **Critério:** a tela lista os vídeos. Os vistos tocam; os não vistos aparecem ocultos. Bloqueado com tutor ainda não vencido mostra "Libere vencendo X"; tutor já vencido sem filme mostra "Vídeo em breve" (#732; semente floor=3: Raffi e o 3º tutor).
- **Prova:** print.
- **Roteiro:** desktop-print
- **Issue/PR:** #532, #369 (PR #382), #732
- **Status conhecido:** pendente de prova. Tela própria "Vídeos" (12 cards, "N de M liberados", cadeado e "Libere vencendo X"), card de entrada em "Coleções"; o card solto saiu. #369 entregou a galeria genérica, substituída.

### AC-TAB-08: insígnia da Sarah com a arte real, liberada no Dev Mode
- **Pedido:** "a insígnia da Sara não fica liberada no Dev Mode … não aparece a insígnia dela liberada" (2026-11-15)
- **Critério:** com o Dev Mode ligado, os Colecionáveis mostram a insígnia da Sarah com a arte real.
- **Prova:** print.
- **Roteiro:** maestro
- **Issue/PR:** #267 (PR #429), #310 (PR #336)
- **Status conhecido:** entregue (PR).
