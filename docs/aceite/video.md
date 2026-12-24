# Vídeo de apresentação e Tela das Interações

Área do livro de aceite do ChessTier. Formato e status: [README](README.md). Estado por item: [status.json](status.json).

### AC-VID-01: o vídeo da Sarah abre no primeiro toque no card dela
- **Pedido:**
  - "A primeira vez que a pessoa clicar no card da Sarah, deve aparecer o vídeo de apresentação dela" (2026-11-15)
  - "saiu do clique de abertura no mapa" (2026-11-17)
- **Critério:** num perfil novo, tocar no card da Sarah no mapa toca o vídeo `intro.mp4`. Do segundo toque em diante, o vídeo não toca de novo.
- **Prova:** vídeo.
- **Roteiro:** maestro
- **Issue/PR:** #283, #282 (aberta, duplicada?), #397 (PR #414, #499)
- **Status conhecido:** entregue (PR).

### AC-VID-02: vídeo em tela cheia, com os controles só ao tocar
- **Pedido:**
  - "Esse vídeo, ele poderia aparecer full screen, tá? Só com um botãozinho de pular aqui transparente. E uma barra … só aparece a pessoa clicar" (2026-11-16, Code Review)
  - "o video continua não full screen" (2026-11-17)
- **Critério:** o vídeo ocupa a tela toda, sem faixa preta. "Pular", a barra e "Pausar" só aparecem ao tocar.
- **Prova:** print e vídeo.
- **Roteiro:** maestro
- **Issue/PR:** #363 (PR #385, #414), #638 (PR #661)
- **Status conhecido:** entregue. O walk de 27/11 confirmou "sem faixa preta".

### AC-VID-03: sem tela preta e sem vídeo parado na primeira abertura
- **Pedido:**
  - "Tem um bug de abertura na primeira vez do video que ele fica parado" (2026-11-17)
  - "Ainda está com bug de na primeira abertura da tela de video ela vir preta assim." (2026-11-19)
- **Critério:** com o app recém-instalado e o vídeo baixado, o vídeo começa em até 2 s, sem quadro preto. Sem o vídeo baixado, aparece um estado de espera claro, não uma tela preta.
- **Prova:** vídeo da primeira execução.
- **Roteiro:** maestro
- **Issue/PR:** #476 (PR #499, #542)
- **Status conhecido:** entregue (PR). Ele reportou duas vezes; falta a confirmação no aparelho.

### AC-VID-04: o vídeo não vai no APK; é baixado junto com os arquivos do tutor, em qualquer rede
- **Pedido:**
  - "Pode baixar quando baixa os arquivos do Tutor" (2026-11-15)
  - "Sim, mas pode deixar a opção livre" (2026-11-15, sobre baixar só no Wi-Fi)
  - "Verifica para mim se o vídeo não está subindo junto com a versão" (2026-11-19)
- **Critério:**
  - O AAB não contém o mp4.
  - O vídeo é baixado com o pacote da Sarah. Não fica preso ao Wi-Fi, ou há uma opção para isso.
  - Se a internet cair, o jogo segue sem o vídeo.
- **Prova:** log do download e lista de arquivos do AAB.
- **Roteiro:** unit e maestro
- **Issue/PR:** #311 (aberta), #509 (aberta; PR #514, #542)
- **Status conhecido:** parcial.

### AC-VID-05: a Tela das Interações aparece uma vez por personagem, com o tutor de busto
- **Pedido:**
  - "Essa tela após clicar na Aula 1 está reaparecendo desnecessáriamente … Era pra ter apenas uma tela de interação … só uma pra abrir o mapa interno depois do vídeo" (2026-11-20)
  - "Aprovo a Tela das Interações (busto)." (2026-11-19)
- **Critério:**
  - A tela aparece uma única vez, depois do vídeo, e leva ao mapa de dentro.
  - O retrato é de busto e preenche o topo.
  - Ela não reaparece ao abrir a lição 1.
- **Prova:** vídeo e print (desktop: `docs/pr-525/interacoes-sarah-busto-dia.png`; paisagem 866×363 dp: `docs/pr-525/interacoes-paisagem-*.png`).
- **Roteiro:** maestro; unit `IntroArtTest`, `IntroScreenshotTest` e `InteractionLandscapeScreenshotTest` (`AC-VID-05`)
- **Issue/PR:** #511 (aberta; PR #525)
- **Status conhecido:** entregue no PR #525 (busto HD da Sarah, `sarah_bust_hd`, a arte de perfil com o gato), falta a prova em vídeo no aparelho e a aprovação do Tássio.

### AC-VID-06: na partida, a Sarah aparece de busto ou rosto, não de corpo inteiro
- **Pedido:**
  - "Não é pra usar a foto de corpo da Sarah aqui na partida e sim a de busto dela." (2026-11-15)
  - "Coloca a foto dela de perfil de rosto e não de corpo" (2026-11-19)
- **Critério:** a partida e as lições usam a arte de busto ou rosto.
- **Prova:** print.
- **Roteiro:** desktop-print
- **Issue/PR:** #243 (PR #263), #644 (PR #647)
- **Status conhecido:** entregue (PR).

### AC-VID-07: a apresentação do tutor (5g) usa a foto de corpo inteiro
- **Pedido:** "Aqui poderia ter a foto do personagem / De corpo inteiro" (2026-11-16, Code Review)
- **Critério:** a tela de apresentação do tutor usa a arte de corpo inteiro.
- **Prova:** print.
- **Roteiro:** desktop-print
- **Issue/PR:** #362 (PR #384)
- **Status conhecido:** entregue (PR). Pode conflitar com o AC-VID-05 (busto). O Tássio precisa dizer qual vale onde.

### AC-VID-08: apresentação do chefe sem "Pular" nem "Treinar primeiro", só com "Desafiar"
- **Pedido:** "a tela ali de apresentação … não tirou pular e nem o treinar primeiro … para colocar só o desafiar, quando for o chefe" (2026-11-14)
- **Critério:** a apresentação do tutor tem um botão único, "Desafiar <Nome>".
- **Prova:** print.
- **Roteiro:** desktop-print
- **Issue/PR:** #238
- **Status conhecido:** fechada s/ PR.

### AC-VID-09: o vídeo da Sarah começa em poucos segundos no iPad, sem esperar o pacote inteiro
- **Pedido:** "No iOS está demorando absurdamente, mesmo no wifi" (2026-12-19, TestFlight 111, tela "Preparando o vídeo…", print 4.jpg)
- **Critério:**
  - Sem o arquivo no cache, o vídeo toca por streaming da URL do R2 (Range) assim que o manifest responde, sem esperar baixar e verificar o pacote inteiro.
  - O pacote continua baixando e sendo verificado em segundo plano; da vez seguinte o vídeo toca do arquivo local. O vídeo em exibição não é trocado no meio.
  - Com o arquivo em cache, toca dele e não baixa de novo. Sem rede, aparece o erro com "Pular".
  - Vale no iOS e no Android (código comum).
- **Prova:** log `ChessTier/Video` com o tempo até o 1º quadro (streaming) e vídeo no iPad.
- **Roteiro:** unit `IntroVideoStreamingTest` (`AC-VID-09`); iPad (só o aparelho prova o tempo)
- **Issue/PR:** #947
- **Status conhecido:** em PR. Relacionado ao AC-VID-03 (espera clara) e ao AC-VID-04 (download com o pacote).

### AC-VID-10: o vídeo mostra carregamento quando trava e começa com buffer mínimo
- **Pedido:** QA do #948 (19/12): com rede limitada o vídeo congela no 1º quadro sem indicador; 1º quadro em 4,5 a 12,9 s (17,1 s a ~50 KB/s).
- **Critério:**
  - Depois do 1º quadro, se o player esperar dados (rebuffer ou seek), aparece um indicador de carregamento; ele some quando volta a tocar. Não aparece pausado, terminado ou com erro.
  - O player começa com 0,5 s de buffer (retomada 1,5 s), não os 2,5 s padrão. O mp4 tem moov no início (faststart) e o R2 responde Range.
- **Prova:** log `IntroVideo`/`ChessTier/Video` com o tempo até o 1º quadro, no aparelho real.
- **Roteiro:** unit `IntroVideoRebufferTest` (`AC-VID-10`); aparelho (só ele prova o tempo)
- **Issue/PR:** #959
- **Status conhecido:** em PR. Medido fora do aparelho: 6.889.384 B, 43,1 s, 1,28 Mbps, 480x848 H.264+AAC, moov no início, Range ok. Versão leve depende de decisão de produto (pergunta na issue).

### AC-VID-11: o aviso de erro do vídeo fica legível sem rede
- **Pedido:** QA do lote #993 (22/12/2026): sem rede, "Não foi possível abrir o vídeo agora." ficava sobre o último quadro colorido, ilegível; pôr fundo escuro/véu atrás do texto.
- **Critério:** o texto de erro (e o de carregamento) do vídeo de apresentação aparece sobre um véu escuro, com contraste suficiente sobre qualquer quadro. Vale para Android e iOS (código comum).
- **Prova:** tela (`IntroVideoErrorVeilScreenshotTest`, `ac_vid_11_*`: o fundo claro sai escuro sob o véu) com print em `docs/evidence/ac-vid-11` (antes/depois).
- **Roteiro:** desktop-print
- **Issue/PR:** #994
- **Status conhecido:** corrigido no PR do #994.
