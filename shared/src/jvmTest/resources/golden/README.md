# Partidas de ouro do tutor comentarista (#575)

As 3 partidas do Anexo C de `docs/specs/tutor-comentarista.md` (Lichess `L97oJWw4`, `RTKlY8qY`, `48pqG1UH`, partidas do bot `maia1`, termos CC0; nenhum nome de jogador).

| Arquivo | O que é |
|---|---|
| `games.json` | Os lances (UCI) de cada partida e as **análises gravadas** do Stockfish 17.1 (350 ms, 3 linhas, centipeões do ponto de vista das brancas) de cada posição que o pipeline pede: antes e depois de cada lance e a posição com a vez passada (ameaça). O CI não roda motor. |
| `falas.txt` | O que o `CommentaryDirector` diz em cada lance: `partida lance eu/ele evento intenção conceito detalhe`. É o ouro: o teste compara linha a linha. |
| `record.py` | Passo 2 da gravação (Stockfish → `games.json`). |

`GoldenGamesTest` (job `shared`, sem motor) refaz o que o `TrainingFacade` faz a cada lance (`AnalysisQueue` + `MoveClassifier` → `ThreatFinder` → `InsightBuilder`/`PositionRead` → `CommentaryDirector`), com o livro de aberturas completo instalado como no app, e confere `falas.txt`, os casos da seção 8.4 e as metas da seção 3.6.

## Quando o teste de falas quebra
Se a mudança no diretor é de propósito, regrave e **revise o diff** de `falas.txt` contra as tabelas da seção 8:

```
GOLDEN_UPDATE=$PWD/shared/src/jvmTest/resources/golden ./gradlew :shared:jvmTest --tests 'app.chesstier.GoldenGamesTest'
```

## Regravar as análises (só se o motor ou as partidas mudarem)
```
GOLDEN_PREPARE=/tmp/positions.tsv GOLDEN_SAN_DIR=/tmp/san ./gradlew :shared:jvmTest --tests 'app.chesstier.GoldenGamesPrepare'
python3 shared/src/jvmTest/resources/golden/record.py /tmp/positions.tsv /caminho/stockfish shared/src/jvmTest/resources/golden/games.json
```
`/tmp/san/san_<id>.txt` tem o SAN da partida numa linha (exportado do Lichess). A profundidade do Stockfish varia com a carga da máquina: grave com ela folgada e revise `falas.txt`.
