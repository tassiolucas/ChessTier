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
