# Mapa das telas liberadas (QA)

Fonte da verdade do regressivo no emulador (qabox-reg, #593). O JSON é lido por `scripts/qa/walk.sh`; este arquivo é a leitura humana. Ao mudar um, mude o outro (a contagem e os ids são conferidos no teste).

Telas e fluxos mapeados: **32**, das quais **26** abrem por deeplink (`chesstier-debug://open/<alvo>` com `--ez skipWelcome true`, só no build debug; semente e alvos novos em [atalhos.md](atalhos.md)) e **5** são manuais (sem deeplink, o walk só registra `MANUAL`).

Aprovação: pendente: fabrica/reports/aprovacoes.json não existe neste repositório (pedir ao Gestor); 'origem' vem das issues citadas em docs/design e no código.

## Início

| Tela | Como chegar (dev) | Estados | Referência aprovada | Origem |
|---|---|---|---|---|
| Boas-vindas / escolha do tabuleiro (`welcome`) | Instalação limpa (pm clear), abrir pelo ícone, sem skipWelcome; Rolar até 'Começar' | primeira abertura | a anexar | #346 |
| Início (`home`) | `home` | primeira abertura, com progresso, nível e XP ao lado do Elo | docs/screenshots/961-xp-nivel/inicio-depois-360x800-dia.png | #548, #961 |
| Treino de hoje (sessão em passos e conclusão) (`today-workout`) | `today` | sessão (passos), concluído | docs/screenshots/951-treino-de-hoje/sessao-passo-2-360x800-dia.png | #951 |
| Meu progresso (`progress`) | `progress` | sem progresso, com progresso | docs/design/60-progresso/progresso-day.png | #60 |
| Histórico de partidas (`match-history`) | `history` | sem partidas, com partidas | composeApp/src/desktopTest/goldens/prints/match-history/com-partidas-retrato.png | AC-PAR-06 |
| Partida do histórico, lance a lance (`match-replay`) | Histórico de partidas > tocar numa partida (precisa de uma partida salva) (manual) | - | composeApp/src/desktopTest/goldens/prints/match-replay/partida-retrato.png | AC-PAR-07 |
| Escolha do tabuleiro (`board-picker`) | Início > menu de configurações > Tabuleiro (manual) | - | a anexar | #346 |
| Ajuda e documentação (`help`) | `help` | começo, fim da rolagem | docs/design/695-ajuda/ajuda-retrato-dia.png | #695 |

## Jogo livre

| Tela | Como chegar (dev) | Estados | Referência aprovada | Origem |
|---|---|---|---|---|
| Jogo livre (`free-play`) | `free-play` | - | a anexar | #35 |
| Preparar a partida (motor, Elo, cor, tabuleiro, relógio) (`free-setup`) | `free-play/setup` | Elo no slider, bottom sheet de adversário e dificuldade (#790), fonte 1.3x | docs/design/544-elo-slider/free-setup-544-360-day.png | #544 |
| Partida (lance e resposta do motor) (`free-match`) | `free-play` + Tocar 'Começar a partida'; Se aparecer 'Primeira partida', tocar 'Começar'; Jogar e2-e4 e esperar a resposta | - | docs/design/board-highlights/board-highlights-day.png | #35, #771 |
| Treino livre (revisão dos erros) (`mistake-review`) | `free-play/review` | vazio, por tema, com posição, revisão de hoje concluída | docs/screenshots/569-treino-livre/posicao-360x640-dia.png | #569 |

## Lições

| Tela | Como chegar (dev) | Estados | Referência aprovada | Origem |
|---|---|---|---|---|
| Lições (os 12 andares) (`lessons-map`) | `lessons` | - | docs/design/lessons-slice3/5b-aulas-day.png | #301 |
| Vídeo de apresentação da Sarah (`intro-video`) | `lessons/1` | baixando, tocando, erro | a anexar | #283, #476, #509, #638 |
| Primeiros passos (`first-steps`) | `lessons/first-steps` | nova, pulou | docs/design/527-primeiros-passos/lista-nova-dia.png | #527 |
| Trilha da Sarah (15 lições) (`trail-sarah`) | `lessons/trail` | - | docs/design/lessons-slice2/trail-day.png | #301 |
| Trilha do Raffi (andar 2) (`trail-raffi`) | `lessons/trail/raffi` | bloqueada, aberta | docs/design/548-desafio/exam-row-raffi-open-day.png | #548 |
| Lição de quebra-cabeças (resolver) (`play-lesson`) | `lessons/trail` + Rolar a trilha até a primeira linha (Primeiros passos) e tocar no 'Jogar' dela; a Lição 1 fica bloqueada até concluir Primeiros passos; Confirmar a intro 'Vamos do zero.' | sem dica, dica 1..3, acerto, erro | docs/design/aula1-477/1-abertura.dia.png, docs/design/478-solve-feedback/celebrating-day-1x.png | #477, #478 |
| Conclusão da lição (`lesson-complete`) | Resolver todas as posições de uma lição (manual) | - | docs/design/531-lesson-complete/conclusao-dia.png | #531 |
| Prova do andar (desafio contra o tutor) (`exam`) | Chegar ao fim da trilha (modo dev libera o desafio); Tocar a linha da prova (manual) | - | docs/design/exam-day/5h-prova-day.png, docs/design/548-desafio/exam-row-sarah-locked-day.png | #548 |

## Academia

| Tela | Como chegar (dev) | Estados | Referência aprovada | Origem |
|---|---|---|---|---|
| Academia (`academy`) | `academy` | boas-vindas, continuar de onde parou | docs/screenshots/412/academy-home-day.png | #301, #412 |
| Aberturas (lista) (`openings-list`) | `academy/openings` | - | docs/screenshots/412/openings-6c-day.png | #303 |
| Táticas (temas, desafio do dia, ciclo) (`tactics-hub`) | `academy/tactics` | - | a anexar | #304 |
| Tática por tema (fork) (`tactics-theme`) | `academy/fork` | - | composeApp/src/desktopTest/goldens/prints/tactics-theme/tema-fork-retrato.png | #304, #547, #771 |
| Desafio do dia (`tactics-daily`) | `academy/daily` | - | a anexar | #304 |
| Ciclo Woodpecker (`tactics-cycle`) | `academy/cycle` | - | a anexar | #304 |
| Meio de jogo (`area-middlegame`) | `academy/area/middlegame` | Em breve | a anexar | #301 |
| Finais (`area-endgames`) | `academy/area/endgames` | Em breve | a anexar | #301 |

## Colecionáveis

| Tela | Como chegar (dev) | Estados | Referência aprovada | Origem |
|---|---|---|---|---|
| Colecionáveis (insígnias) (`collectibles`) | `collectibles` | - | docs/design/collectibles/8a-collectibles-day.png | #301 |
| Tabuleiros dos tutores (`tutor-boards`) | `collectibles/boards` | - | docs/design/495/8a-collectibles-boards-day.png | #495 |
| Vídeos dos tutores (`tutor-videos`) | `collectibles/videos` | - | docs/design/532/532-videos-day.png | #532 |
| Detalhe da insígnia (`collectible-detail`) | Tocar numa insígnia conquistada (precisa de progresso) (manual) | - | docs/design/collectibles/8b-collectible-detail-day.png | #301 |

## Fora do mapa (sem deeplink e sem passos automatizáveis)

- Ficha e treino de uma abertura (`academy-opening:<id>`): ids vêm do catálogo, falta alvo `academy/openings/<id>`.
- Partida contra um tutor (prova do andar até o fim), conquista (`badge-earned`), celebração de Elo: dependem de progresso; cobrir com estado salvo semeado quando houver.

## Regra de manutenção

Toda issue de UI aprovada acrescenta ou atualiza a entrada da tela em `mapa-de-telas.json` no mesmo PR: `id`, `aba`, `dev` (acrescente o alvo em `LaunchTarget` e em `LaunchTargetTest` se faltar), `expect` (texto que prova a tela; obrigatório em toda tela não manual), `espera` (opcional: segundos para o expect aparecer, em telas lentas como o Desafio do dia), `ref` (print aprovado em `docs/`) e `origem` (issue/aprovação). `python3 -I -m unittest discover -s scripts/qa` e `QaScreenMapTest` reprovam id repetido, aba sem tela, print inexistente e deeplink que não resolve.

## Rodar o walk

Investigação manual. O gate da versão é o `scripts/qa/gate-android.sh` (ver `gate-android.md`).

```bash
scripts/qa/walk.sh -a composeApp/build/outputs/apk/debug/composeApp-debug.apk -o /tmp/walk   # emulador ligado, adb no PATH
scripts/qa/walk.sh --only collectibles                                                          # uma tela
scripts/qa/walk.sh --validate | --list                                                          # sem emulador
```

Saída em `-o`: `shots/<id>.png`, `video/<id>.mp4` (fluxos), `logcat.txt`, `results.tsv`, `report.md` e `report.html` (print atual ao lado da referência). Crash (buffer `crash` do logcat) e ANR (`ANR in`, diálogo "not responding") reprovam a tela; sai com código 1 se alguma tela reprovou.
