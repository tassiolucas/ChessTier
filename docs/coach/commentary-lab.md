# Laboratório do comentarista (#585)

Roda o **diretor e o redator reais** do tutor (spec #561, I13) sobre uma partida ou um PGN e mostra, lance a lance, o que cada tutor diria: **momento** (lance), **fala** e **motivo** (evento, intenção, conceito e detalhe). Serve para revisar volume e conteúdo das falas sem jogar no emulador. É ferramenta de dev: não roda no CI de PR (sem `LAB_GAME`/`LAB_PGN` o ponto de entrada não faz nada).

## Uso

```
tools/commentary-lab/run.sh <id-de-partida-de-ouro | arquivo.pgn> [white|black]
```

| Entrada | O que precisa |
|---|---|
| `L97oJWw4`, `RTKlY8qY` ou `48pqG1UH` (as 3 partidas de ouro do Anexo C) | Nada: usa as análises gravadas (`shared/src/jvmTest/resources/golden/games.json`), sem Stockfish. |
| `partida.pgn` | Stockfish no devbox: `LAB_STOCKFISH=/caminho/stockfish` (ou `STOCKFISH_PATH`). Config do Anexo C: 3 linhas, 350 ms. O jogador é o 2º argumento (`white` por padrão). |

Variáveis opcionais: `LAB_COACHES` (padrão `sarah,phael`; aceita qualquer id de `CoachPersonas`), `LAB_MOVETIME` (ms por posição), `LAB_OUT` (arquivo do relatório; padrão `shared/build/commentary-lab/<partida>.txt`).

## O relatório

Uma seção por tutor, uma linha por meio-lance (silêncio aparece como `·`):

```
lance | quem | evento | intenção | motivo | fala
3.d4 | eu | P6 | NAME_OPENING | BOOK_OPENING | Essa é a Abertura Escocesa: ...
4...Nxd4 | ele | T2 | HINT_TACTIC | hanging | Tem uma oportunidade aqui. ...
```

- `quem`: `eu` é o lance do jogador, `ele` o do tutor.
- `evento`: o da seção 3.2 da spec (A1, E1, T1, P6...); `-` nas falas fora do lance.
- `motivo`: conceito em foco, detalhe e tipo da razão do porquê, quando há.
- `fala`: o texto do balão (sem as marcas `[[termo]]`), pelo mesmo redator do app: catálogo da Sarah, banco de frases dos demais, redator básico como queda. Não inclui as ideias de abertura (`OpeningIdeaWriter`, carregadas pela UI).

No fim de cada tutor vêm as **metas da seção 3.6** (falas por meio-lance, genéricas, elogio com o jogador ≤ 15% sem melhora, repetição em 30 meios-lances, eventos com razão explícita) e quantas falas do diretor ficaram sem texto no redator.

## Limites

- O diretor roda com seed fixa (`Random(1)`), então o relatório é repetível; a variação do texto no app muda.
- Não passa pelo `TrainingFacade` (sem fila de voz, sem janela de apresentação do tutor): mostra o que o diretor quer dizer, não o que chega ao ouvido.
- O Stockfish do devbox pode divergir do que roda no Android (16.1, 250 ms); pequenas diferenças de avaliação são esperadas.

## Onde está o código

`shared/src/jvmTest/kotlin/app/chesstier/lab/` (`CommentaryLab`, `UciAnalysisEngine`, `CommentaryLabRun`, testes em `CommentaryLabTest`). O laço do pipeline é o `replayMoves` de `GoldenGamesTest.kt`, compartilhado com os testes de ouro.
