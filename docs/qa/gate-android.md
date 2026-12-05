# Gate Android da versão (qabox-reg)

Meta: gate de ~30 min no emulador com o host em load ~50, só com o que é **próprio do Android**. O resto é coberto no desktop (PR: gate de prints; Regressivo: Cenarios*, tour, simulador). Antes o gate rodava todos os roteiros `.maestro/` e o `walk.sh` inteiro (4 a 6 h).

## Como rodar o gate

```bash
# emulador ligado, adb no PATH; o APK é o artefato apk-debug do SHA da versão
gh run download <run-id> -n apk-debug -D /tmp/apk-<sha>
scripts/qa/gate-android.sh -a /tmp/apk-<sha>/composeApp-debug.apk --sha <sha> -o /qa/main/gate-<data>
```

Saída em `-o`: `resultado.json` (formato dos resultados do QA: `sha`, `box`, `inicio`, `fim`, `veredito`, `casos[]` com `id`, `caso`, `resultado` = `ok` | `falha` | `nao_testado`, `evidencia`, `nota`), `resultado.md`, `shots/`, `voz/logcat.txt`, `logcat-sessao.txt`.
Código de saída: 0 tudo ok; 1 alguma falha; 3 só `nao_testado`; 2 uso/ambiente. **Só `aprovado` com todos os casos ok**: `nao_testado` (ex.: shake sem console de emulador) reprova com o motivo em `motivo_veredito`. Limite do gate: `--total-timeout` (padrão 1800 s); o que sobrar vira `nao_testado`.

| Passo | Caso no resultado.json | O que prova |
|---|---|---|
| instala (limpo; `--no-clean` atualiza por cima) | `GATE-instalar` | `adb install -r -g` e `pm path` |
| abre pelo ícone | `GATE-abrir` | "Boas-vindas" na tela |
| telas principais uma vez | `GATE-telas` | home, lessons-map, trail-sarah, academy, free-play, collectibles, progress: texto esperado do `mapa-de-telas.json` (sem lista duplicada). Lista alterável por `GATE_TELAS` |
| fala gravada da Sarah | `AC-VOZ-01`, `AC-VOZ-04`, `AC-VOZ-06`, `AC-VOZ-11` | no log `ChessTier/Voice`: `owner=sarah`, `motor=pack` (nunca `tts`), `play`, sem `miss`, `hasPack=true` (pacote baixado do R2). Reusa `voice_check.py` |
| sai e volta | `GATE-sair-e-voltar` | HOME e ícone: mesma tela, mesmo processo |
| gira | `GATE-girar` | `wm user-rotation lock 1/0` (espera até 15 s o `mRotation`): paisagem e retrato com a partida na tela, mesmo processo. A rotação **não recria** a Activity (`configChanges=orientation\|screenSize`); só mudar a fonte recria |
| mata o processo e reabre | `GATE-processo-morto` | `am kill` (cai para `force-stop`, registrado na nota): abre, com pid novo |
| rede do motor pronta antes de abrir | `GATE-motor-rede` | `scripts/qa/prepara-motor.sh` (#839): baixa as 2 redes do Stockfish no host (sha256), copia por `adb`/`run-as` para `files/engine-nets/`, grava `assets.heavyMode.v1=wifi+mobile` ("Wi-Fi e dados móveis") e imprime o alcance do R2 (host e emulador). `GATE_PREP_MOTOR=0` pula. No APK completo as redes embutidas bastam (a cópia é inofensiva); o que vale é o `GATE-analise` |
| análise disponível | `GATE-analise` | joga uma partida de verdade (mate do louco por `free-match?...&moves=f2f3,e7e5,g2g4,d8h4`, processo novo) e exige no logcat `ChessTier/Engine: analista pronto redes=N` **e** ao menos uma `Análise d=` (`engine_check.py`); depois abre `review/last` da partida salva. O analista roda **durante a partida**, não ao abrir a revisão; `review/last?lastGame=1` grava a partida pronta e nunca o aciona. Falha com o motivo (`rede aguardando wifi`, `rede falhou ...`, `analista sem rede`, `nenhum lance analisado`, sem sinal). `GATE_ANALISE_WAIT_S` (60). **Mínimo de redes (`--min-redes`)**: `N>=2` só vale no Stockfish *lean* (rede baixada sob demanda). O gate usa `MINR=2` se o APK tem `engines/lean-stockfish` (`unzip -l`) e `MINR=0` no APK debug com Stockfish completo, que loga `redes=0` e analisa normalmente. Pronto abaixo do mínimo falha dizendo `analista pronto com redes=N, abaixo do mínimo M`, não `nenhum sinal` |
| shake do Dev Mode | `AC-DEV-01` | `adb emu sensor`: aparece "Ligar o Dev Mode?", ligar mostra "DEV MODE". Sem `adb emu` (aparelho): `nao_testado` |
| logcat da sessão | `GATE-logcat` | zero `FATAL EXCEPTION` com `Process: chesstier.app,` e zero `ANR in chesstier.app` (de outro processo não conta) |

Investigação manual continua com `scripts/qa/walk.sh` (mapa de telas completo) e `scripts/qa/run-maestro.sh` (roteiros `.maestro/`): não mudaram, só deixaram de ser o gate.
Um gate por emulador: o script toma `flock` em `/tmp/gate-emulador.lock` (`GATE_LOCK`; espera `GATE_LOCK_WAIT_S`, padrão 600 s, e sai com 2 se o outro não terminar).
Teste do script (sem emulador, com adb de mentira): `python3 -I -m unittest discover -s scripts/qa` (`test_gate_android.py`).

## Classificação

(A) próprio do Android: áudio real ou voz sem TTS, ciclo de vida (sair e voltar, girar, processo morto), instalação/atualização, crash/ANR, sensor (shake), permissões, download real do R2.
(D) coberto por teste desktop (fluxo, texto, layout, navegação).

### Roteiros `.maestro/`

| Roteiro | O que prova | Classe | Onde fica |
|---|---|---|---|
| `ac-jog-01` | AC-JOG-01: setup tem Elo, motor, tabuleiro, relógio; a partida começa com a escolha | D | `FreeSetupAcJog01Test` (novo) |
| `ac-jog-07` | AC-JOG-07: barra inferior, sem "Retomar", relógio pausa ao voltar | D | `FreeMatchBackClockTest`, `FreeMatchBackPausesTest`, `FreeMatchLaunchScreenshotTest` |
| `ac-rev-02` | AC-REV-02: cena, porquê e lição em sequência, sem corte | D | `VoiceInitialPackTest`, `AppFacadeVoiceWalkTest.theReviewOfTheOldProfileSpeaksWithTheSarahPack` |
| `ac-voz-01` | AC-VOZ-01: Sarah nunca pelo TTS | A (uma fala real no gate) + D | gate `AC-VOZ-01`; desktop `AppFacadeVoiceWalkTest` (novo teste cita o id) |
| `ac-voz-03` | AC-VOZ-03: balão junto com o áudio (fala→play ≤ 1,2 s) | D | `SpeechQueueSyncTest`, `VoiceInitialPackTest`. A latência real do aparelho **não** é medida no gate (risco aceito) |
| `ac-voz-04` | AC-VOZ-04: 1ª fala e primeiros balões com `motor=pack`, cache frio | A (uma fala real) + D | gate `AC-VOZ-04`; desktop `AppFacadeVoiceWalkTest` (novo) |
| `ac-voz-05` | AC-VOZ-05: avançar corta a fala em ≤ 300 ms | D | `VoiceCutLatencyTest`, `VoiceTraceFacadeTest`. Latência real **não** medida no gate |
| `ac-voz-05-sem-corte` | AC-VOZ-05: sem toque, nenhuma fala cortada | D | `VoiceInitialPackTest` (seção 5) |
| `ac-voz-06` | AC-VOZ-06: pacote baixado ao entrar no mapa (`hasPack=true`) | A (download real do R2) | gate `AC-VOZ-06`; desktop só cobre a lógica (`InitialPackFamiliesTest`) |
| `ac-voz-07` | AC-VOZ-07: Jogo livre sem TTS e sem miss (roteiro já incompleto) | D | `CenariosVozTest`, `CenariosAberturaPadraoTest`, `VoiceOwnerInSceneTest` |
| `ac-voz-08` | AC-VOZ-08: toda fala da Sarah com id, sem balão mudo | D | `CenariosRevisaoTest`, `InitialPackFamiliesTest` |
| `ac-voz-11` | AC-VOZ-11: sem saudação pelo TTS | A (uma fala real) + D | gate `AC-VOZ-11`; desktop `AppFacadeVoiceWalkTest` (novo) |
| `ac-voz-12` | AC-VOZ-12: voz desligada, balões seguem | D | `VoiceRecreationTest`, `ForegroundSyncTest` |
| `jogo-livre-revisao` | fluxo: partida a partir de FEN e revisão da última partida | D | `FreeMatchLaunchScreenshotTest`, `MistakeReviewScreenshotTest` |
| `licao-11-partida` | partida da lição na `PlayScreen` (a tela órfã `LessonMatchScreen` foi removida com o conceito de moradores, #398) | D | `LessonMatchTest` (força e posição); sem print próprio |
| `paisagem-fonte13` | layout paisagem + fonte 1,3 (home, trilha, setup, academia) | D (layout) | gate de prints (`PrintGate*`: 800x360 e fonte 1,3). A rotação real é do gate (`GATE-girar`) |
| `paisagem-jogo-livre` | partida livre em paisagem + fonte 1,3 | D (layout) | `PrintGateJogoLivreScreenshotTest`; rotação real em `GATE-girar` |
| `primeiros-passos` | lição 1 bloqueada até concluir os Primeiros passos; voltar | D | `PrintGateLicoesScreenshotTest` (mapa: first-steps), `LessonPuzzlesRealResourcesTest` |
| `puzzle-1` | "Próxima posição" tocável durante a fala | D | `SolveFeedbackScreenshotTest`, `LessonPuzzleOpeningScreenshotTest` |

### Etapas do `walk.sh` (mapa de telas)

Todas as telas do mapa abrem por deeplink e conferem texto: é fluxo/texto/layout, coberto pelo gate de prints (`PrintGateMapTest` exige toda tela do mapa em `GateScreens`).

| Etapa / tela | Classe | Onde fica |
|---|---|---|
| `home`, `progress`, `help`, `free-play`, `free-setup`, `mistake-review`, `lessons-map`, `first-steps`, `trail-sarah`, `trail-raffi`, `academy`, `openings-list`, `tactics-*`, `area-*`, `collectibles`, `tutor-boards`, `tutor-videos` | D | gate de prints (texto, layout, retrato/paisagem/fonte 1,3). `home`, `lessons-map`, `trail-sarah`, `academy`, `free-play`, `collectibles` e `progress` ainda são abertas **uma vez** no aparelho pelo `GATE-telas` |
| `free-match`, `play-lesson` (fluxos com toque no tabuleiro/botão) | D | `FreeMatchFlowTest`, `LessonMatchTest` |
| `welcome` (abre pelo ícone) | A | `GATE-abrir` |
| `intro-video` ("Pular" do vídeo; pacote do vídeo baixado do R2) | A (download real do R2 e mídia) | **fora do gate**: baixa por minutos e não cabe nos 30 min; segue no `walk.sh --only intro-video` para investigação. Lacuna declarada |
| `tactics-daily`, `tactics-cycle` (espera 120 s: banco de puzzles) | D | `PuzzleBankResourceTest`, `LessonPuzzlesRealResourcesTest` |
| `board-picker`, `lesson-complete`, `exam`, `collectible-detail` (MANUAL, sem deeplink) | D | `BoardPickerScreenshotTest`, prints do mapa |
| detecção de crash/ANR a cada tela | A | `GATE-logcat` (sessão inteira) |
| relatório HTML com referência | — | só do `walk.sh` |

## Lacunas conhecidas (decisão de quem lê)

- Latência real fala→play (AC-VOZ-03) e corte em 300 ms (AC-VOZ-05) deixaram de ser medidas no aparelho; ficam só com o simulador desktop.
- `intro-video`: o download/reprodução real do vídeo não está no gate.
- Atualização por cima de uma versão antiga: `--no-clean` instala por cima do que já estiver no emulador, mas o gate não traz a versão anterior.
- Permissões: o gate instala com `-g` (concede tudo); o fluxo de pedido de permissão em tempo de execução não é percorrido.
