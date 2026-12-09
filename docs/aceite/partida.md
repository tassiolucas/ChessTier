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
