# Peso do app: o que está no APK e o que baixa do R2 (AC-REL-11, AC-REL-10)

Pedido do Tássio (28/11): "Pode colocar tudo que for pesado no CloudFlare e aí, caso o usuário permita, ele escolhe se vai ser no 5G ou no Wi-Fi."

## Regra única de download pesado

Opções > "Baixar conteúdo pesado": **Só no Wi-Fi** (padrão) ou **Wi-Fi e dados móveis**. A escolha fica em `AssetSettings.mode` e é lida **na hora de baixar** por uma única regra, `HeavyDownloadGate` (Wi-Fi ou Ethernet **sem tarifa**; hotspot e Wi-Fi marcado como "com franquia" contam como dados móveis).

| Download pesado | Classe | Em dados móveis com "Só no Wi-Fi" |
|---|---|---|
| Redes do motor (Maia, NNUE do Stockfish, #509) | `EngineNets` | `WaitingForWifi`; joga com o motor básico e o aviso da tela de jogo diz como mudar |
| Vídeo de apresentação e pacotes de tutor | `PackAssetStore` | `WaitingForWifi`; o vídeo é pulado |
| Pacote de tablebase (Finais) | `PackAssetStore` | idem; a Finais usa o oráculo online leve |
| Pacotes de treino | `TrainingPackRepository` | usa o cache ou o pacote embutido |
| Vozes (MP3 e alinhamento) | `VoicePackRepository` (`heavyAllowed`) | não baixa; a fala fica só em texto; Opções avisa (`heldForWifi`) |

Os construtores de `EngineNets` e `TrainingPackRepository` **não têm mais valor padrão** para o portão: quem criar um download novo é obrigado a decidir. Consultas leves não passam pelo portão: manifestos JSON (`assets.json`, manifest de voz, ~0,4 MB) e a API de tablebase online (poucos bytes por lance).

## Inventário (tamanhos medidos em 28/11)

### Dentro do APK (arm64-v8a)

| Item | Tamanho | Fica no APK? | Por quê |
|---|---|---|---|
| `libstockfish.so` com NNUE embutida (build sem NDK) | 70,4 MB | **não, sai** | a build leve (`-DNNUE_EMBEDDING_OFF`) vira o padrão quando há NDK: ver "O que mudou". Sobra o binário (~1,5 MB, estimado; o CI mede no resumo do job `apk`) |
| `liblc0.so` (Lc0, sem a rede de 18,6 MB) | ~2,8 MB (estimado: 21,4 MB − 18,6 MB) | sim | binário executável só roda a partir da pasta de libs do app (Android bloqueia executar o que se baixa); não dá para ir ao R2 |
| `classes*.dex` (código, com R8 no release) | ~40 MB no debug (somando os dex) | sim | é o app |
| Pacote inicial de voz da Sarah (`assets/voz-inicial`, 185 falas) | 10,4 MB (mp3) | **sim, de propósito** | ver abaixo |
| `lessons/*.tsv` (andares 1 a 10 + índice de táticas) | 2,6 MB | sim | texto, ~1 MB comprimido; ver "Candidatos" |
| `puzzles.tsv` | 1,2 MB | sim | banco de puzzles offline; abre sem rede |
| `openings/` | 0,66 MB | sim | livro e lista de aberturas, usados na partida |
| `training/` | 0,30 MB | sim | pacotes mínimos de treino embutidos (a rede só atualiza) |
| `coach/`, `academy/`, `sound/` | 0,35 + 0,05 + 0,03 MB | sim | pequenos |
| `drawable/` (Sarah, tutores, peças) | 6,0 MB | sim | arte da primeira tela; já em webp onde dá |
| `font/` | 0,7 MB | sim | tipografia do design system |

### No R2 (baixa sob demanda, sha256 conferido)

| Item | Tamanho | Observação |
|---|---|---|
| NNUE grande do Stockfish (`stockfish/nn-b1a57edbea57`) | 65,4 MB | já estava no R2; agora o APK deixa de levá-la mesmo |
| NNUE pequena (`nn-baff1ede1f90`) | 3,5 MB | idem |
| Redes Maia 1100 a 1900 (9 arquivos) | 1,25 a 1,33 MB cada, 11,6 MB no total | só a do nível escolhido baixa |
| Vídeo `sarah/intro.mp4` | 6,9 MB | já saiu do APK (#311) |
| Tablebase Syzygy 3-4 peças (35 arquivos) | 1,3 MB | Finais |
| Pacotes de treino (69) | 0,30 MB | |
| Vozes da Sarah (659 falas, pacote completo) | 41,3 MB (29,5 MB do lote `base`) | só o que falta além do pacote inicial |

## Por que o pacote inicial de voz (#687) fica no APK

- A primeira abertura (boas-vindas, mapa, primeiros passos, abertura da partida, revisão) **nunca pode depender de rede**: a Sarah não usa o TTS do sistema (#612), então sem esse pacote ela entraria muda ou só em texto justamente na primeira impressão.
- Com o padrão novo "Só no Wi-Fi", quem instala e abre o app em dados móveis **não baixaria nada**; o pacote inicial é o que garante a voz nesse caso.
- Custo: 10,4 MB no APK. O teste `InitialPackFamiliesTest` mantém o orçamento em 12 MB e confere as famílias.
- O restante das falas (31 MB) baixa do R2, sob a regra de Wi-Fi.

## O que mudou nesta entrega

1. **Opção e regra única** (acima), padrão "Só no Wi-Fi", aplicada a motor, voz, vídeo, tablebase e treino.
2. **Stockfish leve por padrão**: `composeApp/build.gradle.kts` liga `engineNetsOnDemand` sozinho quando há NDK (o GitHub-hosted tem); `-PengineNetsOnDemand=false` volta ao binário completo. Tira ~69 MB do APK/AAB (a NNUE já estava no R2). Sem NDK (máquina local sem NDK), a build segue completa e avisa.
3. **Fallback sem travar**: em dados móveis com "Só no Wi-Fi", o motor joga com o motor básico e mostra "Sem Wi-Fi: jogando com o motor básico…"; a voz fica só em texto com aviso nas Opções; o vídeo é pulado.

## R8 (AC-REL-10)

`release` roda com `isMinifyEnabled` e `isShrinkResources` (regras em `composeApp/proguard-rules.pro`: serialização, `Res` do Compose, avisos do Ktor). Medido sem NDK (Stockfish completo): APK 96,5 → 84,7 MB, dex 41 → 8 MB. Smoke: `scripts/ci/smoke-release.sh` (workflow `release-smoke.yml`). Mudou regra de keep: rodar o workflow Emulador com `variant=release`.

## Candidatos que ficaram no APK (decisão e custo)

- `lessons/floor-02..10.tsv` (~2,4 MB, ~0,9 MB comprimido): não é essencial na primeira abertura, mas mover exige um carregador de conteúdo novo (manifesto, cache, estado "baixando" na trilha) e quem abre a trilha offline fica sem aula. O ganho (~1 MB no AAB) não paga o risco agora; **issue de acompanhamento sugerida**.
- `puzzles.tsv` (1,2 MB): idem, e o treino precisa abrir sem rede.
- `liblc0.so`: não pode sair (regra do Android para executáveis).

## Limites conhecidos

- **iOS**: o app iOS não tem detector de rede; baixa o vídeo/pacote de assets (`iosAssetStore`, Caches/assets) e o MP3 da voz sem portão de Wi-Fi (`heavyAllowed` padrão `true`). Falta ligar o `NWPathMonitor` num PR próprio, antes de publicar no iOS (#921, #922).
- O tamanho final do AAB só se confirma no resumo do job `apk` do CI (`measure-size.sh`); sem NDK aqui, não montei o APK leve localmente.
