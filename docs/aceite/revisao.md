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

### AC-REV-04: a revisão da partida oferece "Ver lição: <tema>" dos erros e motivos que apareceram
- **Pedido:** "na revisão da partida, oferecer 'Ver lição: <tema>' junto dos erros e motivos que apareceram na partida" (Tássio, 2026-11-30, #771)
- **Critério:** na revisão de uma partida, no lance-chave mostrado, cada tema com lição na Academia (peça pendurada, garfo, cravada, etc.) que apareceu como erro ou motivo daquele lance ganha um botão "Ver lição: <tema>", uma vez por tema; tocar abre a lição. Tema sem lição não gera botão. Voltar da lição devolve à revisão, no mesmo ponto.
- **Prova:** unit (os temas da revisão viram as lições, sem repetir) e print (revisão com o botão, retrato, paisagem e fonte 1,3).
- **Roteiro:** unit
- **Issue/PR:** #771
- **Status conhecido:** pedido novo; reaproveita a tabela motivo → lição do #579 (`AcademyLinks`).
