---
name: validar
description: Valida uma issue do ChessTier em Review sem o aparelho - checkout da branch, critérios da issue, suíte e simulador de partidas (linha do tempo, log e prints), cenários novos quando faltar cobertura e veredicto critério por critério. Use quando o Tássio disser /validar, pedir para testar ou validar uma issue ou PR, ou antes de pedir que ele teste no aparelho.
---

# /validar — validar uma issue sem o aparelho

Repositório `tassiolucas/ChessTier`; use `gh api` (REST), GraphQL não funciona.
Se a skill `ub-mode` existir no projeto, carregue antes: o critério para julgar testes é o dela.

O objetivo é que o Tássio só teste no aparelho o que **só** o aparelho prova. Tudo o mais chega validado, com evidência.

## Ferramentas

- **Simulador de partidas** — `composeApp/src/desktopTest/kotlin/app/chesstier/sim/`. Roteiros contra a `TrainingFacade` real,
  com o Chessnut simulado (`SimulatedChessnutBoard`) ou só a tela. Cada cenário grava em `composeApp/build/simulador/<cenário>/`:
  `linha-do-tempo.md` (legível), `log.jsonl` e prints `NN-nome.png` da UI real em tamanho de celular. Grava mesmo quando falha.
  Com Chessnut simulado, o print tem à direita o tabuleiro físico: peças como estão na mesa, LEDs e conexão.
- Catálogo atual (`Cenarios*Test.kt`): Jogar (#1), Conexão, Arrumação (inclui bagunças aleatórias com semente),
  Lances (roques, en passant, capturas, promoção), Manuseio, Oponente, Fim e Voltar lance. Antes de escrever cenário novo,
  veja se um parecido já existe e estenda.
- Rodar só o simulador: `./gradlew :composeApp:desktopTest --tests 'app.chesstier.sim.*'`
- No CI, a pasta sobe como artefato `simulador` em todo PR:
  `gh api repos/tassiolucas/ChessTier/actions/runs/<id>/artifacts` e baixe o zip pelo `archive_download_url`.
- Emulador Android no CI: ver issue #36 (quando existir, os artefatos `logcat`, prints e vídeo entram na análise).

### DSL do roteiro

```kotlin
@Test
fun nomeDoCenario() = simular(
    "nome-do-cenario",
    chessnut = SimulatedChessnutBoard(placement = inicial, connected = false), // omita para jogar só na tela
    sessaoSalva = ActiveGameSession(movesUci = listOf("e2e4", "e7e5")),        // opcional
    oponente = listOf("b8c6"),                                                  // lances do oponente, em ordem
) {
    abrirJogar()                          // initialize + restoreLastSession
    novaPartida(PlayerColor.WHITE)
    tocar("g1f3")                         // lance na tela
    conectar(); desconectar()             // Chessnut liga / cai
    mover("Cf3", "g1" to "", "f3" to "N") // mexe peças no Chessnut de uma vez e espera assentar
    gestos("roque", "e1" to "", "g1" to "K", "h1" to "", "f1" to "R", intervaloMs = 120) // uma casa por vez, como a mão
    jogar("e2e4"); executarOponente("e7e5") // atalhos (Roteiros.kt); comecarNoChessnut() abre e começa no tabuleiro
    pausa(1_000)                          // deixa o tempo real correr
    arrumar("posição inicial", inicial)   // coloca uma posição inteira
    voltarLance()
    esperar("o que deve acontecer") { leds == setOf("b8", "c6") } // tempo real, falha com mensagem
    conferir("agora") { !partidaAtiva }
    print("momento")                      // print da UI real
    nota("observação livre")
}
```
Leitura: `lances`, `leds`, `naTela`, `partidaAtiva`, `disse("trecho")`, `eventos("tipo")`, `posicaoNoChessnut`,
`facade` (qualquer estado da facade). Posições: `Posicoes.apos(...)`, `girar`, `diferencas`, `bagunca(tipo, semente)`.

Defeito achado e ainda não corrigido: abra a issue e marque o cenário com `defeitoConhecido = "#n"`. Ele roda, grava
"⚠️ defeito conhecido" e não derruba a suíte; quando o defeito for corrigido, o cenário passa e falha pedindo para tirar a marca.

## Passos

1. **Branch e critérios.** Ache o PR da issue (`gh api "repos/tassiolucas/ChessTier/pulls?state=open"`) e leia a issue
   (`gh api repos/tassiolucas/ChessTier/issues/<n> --jq .body`). Os critérios de aceite são o gabarito.
2. **Worktree fora do repositório**: `git worktree add /home/claude/wt/validar-<n> <branch>`. Trabalhe só nela.
3. **Suíte**, uma Gradle por vez (2 CPUs): `ANDROID_HOME=<sdk> ./gradlew :shared:jvmTest :composeApp:desktopTest --no-daemon -Dorg.gradle.workers.max=1`,
   depois `:composeApp:assembleDebug` num comando separado (junto, o `dexBuilderDebug` estoura a memória).
4. **Cobertura por cenário.** Para cada critério, ache o cenário que o prova. Se não houver, escreva um em
   `sim/Cenarios<Área>Test.kt`. Cenário que passa é **commitado na branch** da issue (`test: cenário … (#n)`): vira regressão.
   Cenário que falha **não** é commitado nem "consertado" em silêncio: vira evidência no veredicto.
5. **Ler as evidências.** Abra a `linha-do-tempo.md` de cada cenário relevante e **abra cada print com Read**, descrevendo o que
   aparece. Procure também o que ninguém pediu: falas repetidas ou brigando, avisos fora de ordem, LEDs sobrando, estados
   intermediários estranhos. Achado fora do escopo vira issue nova (`/explore`), não remendo na branch.
6. **Veredicto** em `/home/claude/testes/issue-<n>/relatorio.md` e comentado na issue:
   - tabela critério → CUMPRIDO / PARCIAL / NÃO CUMPRIDO, com a evidência (cenário, linha da linha do tempo, print);
   - veredicto final: APROVADO / APROVADO COM RESSALVA / REPROVADO;
   - **só no aparelho** (lista curta e concreta): Chessnut real por BLE, voz (TTS), CPU/bateria/aquecimento, sensação das
     animações e do toque. É isso que o Tássio vai testar.
7. **Limpeza**: `git worktree remove --force /home/claude/wt/validar-<n>`.

Não mude rótulos nem mergeie: aceitar é decisão do Tássio. Para o Tássio, responda com o veredicto, os prints mais
importantes (envie os arquivos) e a lista do que ele precisa testar no aparelho.
