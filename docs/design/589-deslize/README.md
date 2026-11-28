# #589 — prova do deslize (relógio do Compose)

O emulador não captura uma animação de 260 ms, então os quadros vêm do relógio de teste do Compose
(`mainClock.autoAdvance = false`), avançado a 0, 65, 130, 195 e 260 ms contados a partir do quadro em que o tabuleiro
anuncia o início do deslize. Nada depende de tempo real: toda execução gera os mesmos quadros.
Gerador: `TrainingSlideFramesScreenshotTest` (`./gradlew :composeApp:desktopTest --tests '*TrainingSlideFramesScreenshotTest*'`,
saída em `composeApp/build/screenshots/589-deslize`). Cada folha tem os 5 quadros; os quadros soltos estão ao lado.

| Folha | O que mostra |
|---|---|
| `01-fase1-lance-do-jogador` | lance do jogador na fase 1 (e2-e4 desliza de e2 a e4) |
| `02-fase1-lance-do-adversario` | resposta do adversário, para comparar (mesma duração e curva) |
| `03-os-dificeis-lance-do-jogador` | lance do jogador em "Os difíceis" |
| `04-flash-card-lance-do-jogador` | lance do jogador no flash card (recorte do tabuleiro da frente da pilha) |
| `05-jogar-de-novo-volta` | "Jogar de novo": o peão do erro desliza de volta de a3 a a2 |
| `06-arrasto-errado-sem-deslize` | arrasto de lance ERRADO solto à mão: o peão fica em a3 nos 5 quadros (só as setas do erro animam) |

Notas: em t = 0 a peça ainda não foi desenhada (primeiro quadro do deslize); os testes exigem que os quadros de 0 a 195 ms
sejam todos diferentes entre si nas folhas 01–05, ou seja, que a peça esteja num ponto novo a cada marca.
