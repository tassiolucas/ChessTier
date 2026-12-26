# Partida e Chessnut

Área do livro de aceite do ChessTier. Formato e status: [README](README.md). Estado por item: [status.json](status.json).

### AC-PAR-01: reiniciar a partida não deixa um estado velho, e as brancas jogam
- **Pedido:**
  - "quando reinicio a partida fica assim"
  - "Ta no momento das pretas e nao ta jogando minhas brancas quando volto" (2026-11-14)
- **Critério:** com uma partida nova, inclusive com o Chessnut na posição inicial, a vez é das brancas, sem peça fantasma e sem histórico antigo.
- **Prova:** unit e vídeo.
- **Roteiro:** unit
- **Issue/PR:** #226 (PR #227), #230
- **Status conhecido:** entregue (PR). O reteste dele com o Chessnut nunca foi feito.

### AC-PAR-02: promoção com escolha de peça em partida, lições, táticas e revisão
- **Pedido:** promoção aprovada no aparelho ("OK!", 2026-11-14), com a observação de que o tutorial deve manter o sentido se a peça escolhida for outra
- **Critério:** em todo lugar onde há promoção aparece o seletor de peça, e uma escolha diferente da esperada não trava.
- **Prova:** unit e vídeo.
- **Roteiro:** unit e maestro
- **Issue/PR:** #185, #667 (PR #668), #666, #557 (PR #558), #175 (aberta)
- **Status conhecido:** entregue (PR). #175 segue aberta, provavelmente duplicada.

### AC-PAR-03: relógio que conta para a frente nos primeiros andares
- **Pedido:** "o tempo ta contanto certo de 0 pra frente" (2026-11-14, aprovado)
- **Critério:** no andar 1, o relógio conta para a frente e a partida não acaba por tempo.
- **Prova:** unit.
- **Roteiro:** unit
- **Issue/PR:** #191, #177 (aberta)
- **Status conhecido:** entregue (aprovado no aparelho em 14/11).

### AC-PAR-04: o momento de ensino sobrevive a mudar fonte ou tema
- **Pedido:** QA no emulador (issue #632, 2026-11-24): "com o momento de ensino pendente, mudar a fonte do sistema recria a Activity: os botões somem, o relógio da Sarah continua correndo e ela não joga"
- **Critério:** com o momento de ensino aberto, mudar fonte ou tema mantém os botões de escolha, o relógio parado e a vez; ao escolher, a Sarah joga e o relógio de quem joga volta a correr na vez dele (QA de 05/12: congelava).
- **Prova:** unit (`TeachingSurvivesRecreationTest`, `TeachingSurvivesRecreationScreenTest`) e emulador.
- **Roteiro:** unit
- **Issue/PR:** #632 (PR #633)
- **Status conhecido:** o facade foi corrigido no PR #633; o teste de tela da recriação é novo. QA de 05/12 (main 96e47701): o relógio do jogador congelava após a recriação com o painel aberto (a marca de segundo plano era limpa sem devolver o relógio); corrigido no PR do #632, testes `acPar04*` em `TeachingSurvivesRecreationTest`. Precisa de QA no emulador.

### AC-PAR-05: partida perdida (ou ganha) por tempo diz que foi por tempo na revisão, nunca "Partida limpa"
- **Pedido:** critério 3 da issue #177: "Resultado por tempo aparece no fim de partida e na revisão". QA no emulador (main 4321930b): no andar 4 o relógio zerou, a partida acabou ("0-1 · tempo esgotado"), mas "Revisar partidas" respondeu "Partida limpa, nada a revisar."
- **Critério:** partida encerrada pelo relógio, mesmo sem lance a revisar, mostra "Você perdeu por tempo..." / "Você venceu por tempo..." / empate por material insuficiente no Início ("Revisar partidas") e no fim da partida; com lance a revisar, a tela de revisão diz "tempo esgotado" no placar e o card do Início traz a frase de tempo. "Partida limpa" fica só para partida que não acabou por tempo.
- **Prova:** unit `FacadeReviewTest.acPar05AGameLostOnTimeWithNothingToReviewSaysTimeNotClean` e `...WithKeyMomentSaysTimeInTheOpenReviewAndOnHome`, tela `HomeTimeNoteTest` (vermelho sem a correção, verde com ela) e emulador (andar 4, deixar zerar, Início > Revisar partidas).
- **Roteiro:** unit
- **Issue/PR:** #177
- **Status conhecido:** em revisão; falta o QA no emulador.

### AC-PAR-06: histórico de partidas com resultado, adversário, dia e os números do topo
- **Pedido:** Tássio, 24/12/2026: "Quero implementar um histórico das partidas."
- **Critério:** O Início mostra a linha "Revisar partidas" ("Última: vitória contra Sarah · 31 lances") e, depois da primeira partida terminada, ela abre a lista (antes, abre a revisão da última). A tela chama-se "Revisar partidas" (AC-LAY-20). A tela lista toda partida guardada (até 500), da mais nova para a mais antiga, agrupada por dia do aparelho ("Hoje", "Ontem", data), com o resultado escrito na fala da linha ("Vitória · 4 lances · de brancas"), contra quem foi (lição N do tutor, desafio, jogo livre com o nível do motor), número de lances e a cor jogada. No topo: total, aproveitamento, vitórias, empates e derrotas, a sequência de vitórias atual e o recorde. Os filtros (todas, vitórias, empates, derrotas) trocam a lista e não mexem nos números do topo. Sem partida, a tela convida a jogar. Partida salva antes desta mudança entra no histórico (sem modo salvo, vale o que o registro já diz).
- **Prova:** unit `MatchHistoryTest` (16), `HistoryDestinationTest` (5), `LaunchTargetTest`; tela `MatchHistoryScreenTest` (nomes `acPar06*`); gate de prints `match-history` (vazio pelo deeplink `history`, com partidas com o dia fixo).
- **Roteiro:** unit e desktop-print
- **Issue/PR:** PR do histórico e da jornada, branch `feat/historico-e-jornada`
- **Status conhecido:** no PR; falta o QA no aparelho (jogar duas partidas, conferir a lista, os filtros e a virada do dia).

### AC-PAR-07: partida do histórico abre lance a lance e leva à revisão dela
- **Pedido:** Tássio, 24/12/2026: histórico das partidas (mesmo pedido do AC-PAR-06); o histórico só serve se der para rever a partida.
- **Critério:** Tocar numa partida do histórico abre a partida na posição final, com a barra de lances para ir e voltar (notação em português) e o último lance marcado no tabuleiro, do lado em que a pessoa jogou. Embaixo, a entrada da revisão daquela partida: com lances-chave, o número deles e o botão de revisar (com o tutor, ou sem ele no jogo livre); partida limpa diz que é limpa; partida sem análise oferece "Tentar de novo". Partida curta de lição passa a guardar a posição de partida, então também abre lance a lance; as salvas antes disso, sem a posição, dizem que os lances não dão para rever em vez de mostrar um tabuleiro errado.
- **Prova:** unit `MatchReplayTest` (5); tela `MatchHistoryScreenTest` (nomes `acPar07*`); gate de prints `match-replay`.
- **Roteiro:** unit e desktop-print
- **Issue/PR:** PR do histórico e da jornada, branch `feat/historico-e-jornada`
- **Status conhecido:** no PR; falta o QA no aparelho (abrir uma partida de lição curta nova e uma antiga).

### AC-PAR-09: no desafio contra o tutor a IA erra como humano
- **Pedido:** "o erro intencional hoje troca o lance do motor por um lance legal aleatório (40–60% nos andares baixos), sem salvaguarda [...] não ignorar mate em 1 iminente e sortear entre lances 'não catastróficos' na maior parte das vezes, para a IA errar como humano" (QA do PR #182, issue #176; Dono decidiu fazer em 2026-12-25)
- **Critério:** no desafio do tutor (não no Jogo livre nem nas lições): (1) a IA nunca ignora um mate em 1 que ela pode dar; (2) quando o adversário ameaça mate em 1 e existe lance que evita, ela evita; (3) os erros intencionais saem, na maioria, entre lances plausíveis que não perdem material à toa, e só uma minoria (10%) sai de qualquer lance legal. A força continua dentro da faixa do andar.
- **Prova:** unit `HumanChallengeTest` (`acPar09*`, semente fixa; vermelho sem a correção, verde com ela).
- **Roteiro:** unit
- **Issue/PR:** #176
- **Status conhecido:** em revisão. O percentual de erro por faixa não mudou (curva do #179); mudou só qual lance sai quando ela erra.

### AC-PAR-10: força do desafio dentro da faixa do andar e ajustada pela partida
- **Pedido:** "Força da IA dentro da faixa do andar, adaptativa (começa no meio da faixa e ajusta pelo desempenho), sempre dentro dos limites" (issue #176); "fixar por teste a faixa dos andares 2–4 (Raffi, Carol, Roberto)"
- **Critério:** Sarah 0–400, Raffi 400–800, Carol 800–1000, Roberto 1000–1200; a força começa no meio da faixa, sobe com lances bons, desce com erros e nunca sai da faixa; a troca de força no meio da partida (`applyAdaptiveStrength`) reinicia o motor com o Elo ganho.
- **Prova:** unit `AdaptiveStrengthTest`, `HumanChallengeTest.acPar10*` (faixas 2–4 e `applyAdaptiveStrength` na fachada).
- **Roteiro:** unit
- **Issue/PR:** #176 (PR #194 e este)
- **Status conhecido:** em revisão.

### AC-PAR-08: aviso curto antes do primeiro lance do desafio
- **Pedido:** "Desafio contra a Sarah · nível 0–400 · ela ajusta a força conforme a partida" e o que conta para vencer (issue #176)
- **Critério:** antes do primeiro lance, o balão do tutor mostra, em três páginas curtas (uma só era cortada pelo balão, sobretudo em fonte 1,3): "Desafio contra a/o <Nome> · nível <mín>–<máx>", "Ela/Ele ajusta a força conforme a partida." e "Vença para conquistar o andar."; nome e pronome seguem o tutor; usa o balão e o tabuleiro que já existem, com a foto do próprio tutor, e nada é cortado em retrato, paisagem e fonte 1,3.
- **Prova:** unit `ChallengeNoticeScreenshotTest` (`acPar08*`, textos exatos das três páginas) e 18 prints (Sarah e Raffi, 3 páginas, retrato, paisagem e fonte 1,3) em `docs/design/176-aviso-desafio/`.
- **Roteiro:** unit e emulador (ver o aviso na partida real)
- **Issue/PR:** #176
- **Status conhecido:** em revisão; a tela real só o aparelho prova.

### AC-PAR-11: o relógio fica parado enquanto o aviso do desafio está aberto
- **Pedido:** QA do #1002, issue #1008 (item 1): no andar 10, 10:00 virou 8:26 em cerca de 90 s lendo o aviso de três páginas.
- **Critério:** na partida de desafio, o relógio não anda enquanto o aviso está aberto (antes de a última página ser tocada e de o primeiro lance ser jogado) e passa a correr quando ele fecha. Fora do aviso (partida comum, Jogo livre) a regra do relógio não muda.
- **Prova:** unit de tela `ChallengeNoticeFlowScreenshotTest` (`AC-PAR-11`; vermelho sem a correção, verde com ela).
- **Roteiro:** desktop-print
- **Issue/PR:** #1008
- **Status conhecido:** no PR; o aparelho confirma o tempo real.

### AC-PAR-12: a página do aviso sobrevive à rotação
- **Pedido:** QA do #1002, issue #1008 (item 2): girar o aparelho com o aviso aberto voltava para a página 1.
- **Critério:** a página que a pessoa está lendo no balão volta inteira (sem ser digitada de novo) depois de girar o aparelho ou trocar a fonte.
- **Prova:** unit de tela `ChallengeNoticeFlowScreenshotTest`: `AC-PAR-12 the page of the notice stays when the same screen is rotated to landscape and back` (a mesma composição de `PlayScreen` trocada de retrato para paisagem e de volta, nas páginas 2 e 3, relógio parado e toque final fechando o aviso; vermelho sem a correção, verde com ela) e `AC-PAR-12 the page of the notice survives a recreation of the activity (theme, font)` (recriação real, com `SaveableStateRegistry`). A rotação não recria a Activity (`configChanges`), por isso a página mora em `MatchContent`, acima da troca de layout.
- **Roteiro:** desktop-print
- **Issue/PR:** #1008
- **Status conhecido:** no PR.

### AC-PAR-13: o menu da partida abre por toque curto e longo
- **Pedido:** QA do #1002, issue #1008 (item 3): "o menu da partida não abriu por toque no emulador; confirmar se é do emulador ou do app antes de corrigir".
- **Critério:** o botão de opções do cabeçalho da partida abre o menu por toque curto e por toque longo.
- **Prova:** unit de tela `ChallengeNoticeFlowScreenshotTest` (`AC-PAR-13`): passa também sem nenhuma mudança de código, ou seja, o código não tem o defeito; o caso do emulador não foi reproduzido (ver o PR).
- **Roteiro:** desktop-print
- **Issue/PR:** #1008
- **Status conhecido:** sem correção; teste de guarda no PR.

### AC-PAR-14: o último toque no aviso do desafio não abre falas fora de contexto
- **Pedido:** QA do lote #1003, issue #1010 (item 1): o toque na última página abria "Falas da treinadora" com falas fora de contexto, e o título dizia "treinadora" também para o Raffi e o Roberto.
- **Critério:** o toque na última página do aviso fecha o aviso (e o relógio passa a correr); não abre a lista de falas. A lista de falas, aberta pelo menu, tem o nome do tutor do andar no título ("Falas do Raffi", "Falas da Sarah") e no botão do menu.
- **Prova:** unit de tela `ChallengeNoticeFlowScreenshotTest` (`AC-PAR-14`; vermelho sem a correção, verde com ela).
- **Roteiro:** desktop-print
- **Issue/PR:** #1010
- **Status conhecido:** no PR.

### AC-PAR-15: a mesma contagem de lances no cabeçalho, na linha e na barra do histórico
- **Pedido:** QA do lote #1003, issue #1010 (item 3): o cabeçalho dizia "2 lances" e a barra "Lance 2 de 4" na mesma partida.
- **Critério:** a contagem é a da barra: um lance por lance de cada lado. A linha da lista, o cabeçalho da partida e a linha "Última:" do Início usam o mesmo número que o "Lance N de M" da barra.
- **Prova:** unit `MatchHistoryTest` e `HomeUiStateTest`; unit de tela `MatchHistoryScreenTest` (`acPar15*`; vermelho sem a correção, verde com ela).
- **Roteiro:** unit e desktop-print
- **Issue/PR:** #1010
- **Status conhecido:** no PR. Decisão a confirmar pelo Dono: contar os dois lados (como a barra) em vez de "lances completos".
