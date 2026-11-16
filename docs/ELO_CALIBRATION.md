# Calibração de força do adversário por andar (#179, critério pendente da #290)

Ferramenta: `shared/src/jvmTest/.../engine/EloCalibrationTool.kt` (não é teste de regressão; só roda com `ELO_CALIBRATION=1`).
Script: `tools/elo/measure.sh`. Config travada por `FloorStrengthConfigTest`; estimador por `EloEstimateTest`.

## Método
- Partidas rápidas (50 ms por lance nos dois lados, 2 lances iniciais aleatórios, cores alternadas, máx. 200 plies = empate).
- Adversário do andar = `opponentSettings(Roster.challengeEngineElo)` (a força de "chefe" do andar), com o `WeakeningEngine` do app.
- Referência: Stockfish 16.1 (mesma versão do app) com `UCI_LimitStrength/UCI_Elo` = 1320 (mínimo do UCI_Elo).
- Abaixo de 1320 não há âncora externa: usamos uma **escada** de referências já medidas
  (Stockfish skill 0 + taxa de lances aleatórios, cada degrau medido contra o anterior). Documentado: o erro acumula a cada degrau.
- Elo = escala logística do score; intervalo = Wilson 95% (`estimateElo`). Varreduras sem vitórias saturam (limite do método).

Escada medida (skill 0): taxa 0 → ~1360 (1198–1529, vs 1320); 0.1 → ~900 (670–1137, vs 1320);
0.2 → ~650 e 0.3 → ~600 (vs 903); 0.5 → ~260 (59–457, vs 596); 0.7/1.0 → ≲0 (saturado). Curva em `randomMoveRateFor`.

## Antes (config anterior: Stockfish `Skill Level` = Elo/55, 800 ms no app)
| Andar | Faixa | Config | Resultado (N=8, vs UCI_Elo 1320) |
|---|---|---|---|
| 1 Sarah | 0–400 | skill 7 | 8/0/0, Elo ≥ ~1450 (forte demais) |
| 2 Raffi | 400–800 | skill 14 | 8/0/0, Elo ≥ ~1450 (forte demais) |

Causa: o Stockfish não joga abaixo de ~1300 sozinho (skill 0 ≈ 1360 neste método); a conversão Elo→skill nunca chegou perto da faixa.

## Depois (N=40, semente 179)
| Andar | Oponente | Faixa-alvo | Config | Referência (Elo) | V/E/D | Elo medido (95%) | Veredito |
|---|---|---|---|---|---|---|---|
| 1 | Sarah | 0–400 | skill 0, 41,8% lances aleatórios | escada 0.3 (596) | 7/7/26 | 417 (297–537) | na faixa (teto 400 dentro do intervalo) |
| 2 | Raffi | 400–800 | skill 0, 14% | escada 0.1 (903) | 11/2/27 | 756 (640–871) | na faixa |
| 3 | Carol | 800–1000 | skill 0, 7,8% | UCI_Elo 1320 | 5/1/34 | 1001 (850–1153) | na faixa |

## Não medido neste box (comando)
- Andares 4–7 (1000–1600): usam Maia/Lc0 (`go nodes 1`); precisam de `lc0` + pesos no JVM (`LC0_PATH`, `MAIA_WEIGHTS_PATH`) e uma âncora Stockfish ≥ 1320. A ferramenta só instancia Stockfish como referência; falta o lado Maia.
- Andares 8–12 (2000–3000): Stockfish `UCI_Elo` = teto da faixa; a referência seria o próprio UCI_Elo, então só mede a calibração do Stockfish (a 50 ms, abaixo do tempo de calibração oficial). Comando: `ELO_FLOORS=8,9,10,11,12 ELO_GAMES=40 tools/elo/measure.sh`.

```
export STOCKFISH_PATH=/caminho/stockfish   # 16.1
ELO_FLOORS=1,2,3 ELO_GAMES=40 ELO_OUT=docs/elo-run.md tools/elo/measure.sh
# degrau da escada: ELO_REF_RATE=0.3 ELO_REF_SKILL=0 ELO_REF_ELO=596 (referência = skill 0 + 30% aleatório)
# varredura: ELO_SKILL=0 ELO_RATE=0.4 (substitui a config do andar)
```

## Limites
Tempo fixo de 50 ms ≠ 800 ms do app (afeta só níveis com `UCI_Elo`; skill ≤ 20 limita a profundidade). Escada acumula erro; N=40 dá ±~120 Elo. Falta jogar contra a Sarah no aparelho (aprovação do Tássio).
