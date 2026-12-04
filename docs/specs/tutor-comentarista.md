# Tutor comentarista: spec do épico #561

Status: **aprovada para experimento (23/11/2026)**. Autor: arquiteto (devbox 3). Issue: #561. As issues de implementação da seção 9 foram abertas (I1–I13, "Parte do #561").

### Decisões do Tássio (23/11/2026)

Aprovadas com as recomendações das seções 0 e 10.

| # | Decisão | Resultado |
|---|---|---|
| D1 | Voz = catálogo de frases inteiras, sem casa/peça/nome no áudio | Aprovada |
| D2 | Frequência alvo ~1 fala a cada 4 meios-lances; alertas e erros graves sempre falam | Aprovada |
| D3 | Tutor joga como o adversário (1ª pessoa) | Aprovada |
| D4 | Dica de tática antes do lance só no modo "Sempre" | Aprovada |
| D5 | Sarah e Phael primeiro; os outros 10 tutores na etapa seguinte | Aprovada |
| D6 | Créditos da fase 1 (Sarah), após aprovar a amostra de 10 falas | Aprovada; gasto só com OK na amostra |
| D7 | Na revisão, o porquê só é falado se o motivo aparece na linha do motor (até 2 lances) | Aprovada |
| Q1 | Tutor sempre como adversário, inclusive no jogo livre | (a) sim |
| Q2 | Dica de tática antes do lance (T2) | (a) só no modo "Sempre" |
| Q3 | Gerar a amostra de 10 falas da Sarah antes do lote | Sim |
| Q4 | Phael: manter o banco atual e preencher lacunas | (a) |
| Q5 | Posição perdida | (b) silêncio da simulação; ajusta com o uso |
| Q6 | Lia só em texto nesta fase | Sim |
| Q7 | Nome do jogador fora do áudio (#98) | Sim |
Nada aqui foi implementado nem gerou crédito de voz. Os exemplos vêm do código atual rodando de verdade (seção 8 e Anexo C).

---

## 0. Resumo para decidir (uma página)

**O problema, em números.** Rodei o pipeline real do app (Stockfish, detectores, diretor, redator) em 3 partidas reais. Hoje o tutor fala em **67% a 72% dos lances**, e **uma em cada três falas é genérica** ("Boa jogada.", piada, dica de fase por relógio). A Sarah, que tem só o banco de opinião, usa o redator básico em **82% das falas**: "Boa: garfo.", "Atenção: peça solta.", "Olhe o lance do peão para e6." Em 2 das 3 partidas o tutor elogia ou faz piada com o jogador quase perdido. Isso é o "robótico" que você ouviu.

**O que proponho.**

1. **Ler a posição** (fase, material, chance de vitória, ameaça, motivo tático, abertura) uma vez por lance, num objeto só (`PositionRead`). Quase tudo já existe no código; falta juntar e duas regras novas (seção 2).
2. **Comentar por evento, não por lance.** 21 eventos com regra de detecção, prioridade e cooldown (seção 3). Alertas e erros graves sempre falam. O resto disputa uma janela. Meta: **~1 fala a cada 4 meios-lances (23% nas 3 partidas, hoje 67%)**, zero fala genérica.
3. **Citar o conceito e abrir a aula.** A revisão da partida ganha botões "Ver lição" para a Academia (seção 4; na partida não há botão, #771). Hoje só o garfo tem aula com conteúdo.
4. **Revisão que explica.** Em cada lance-chave: cena, porquê (o que o melhor lance fazia) e lição, mais um detalhe silencioso com setas e a linha do motor (seção 5).
5. **Voz: catálogo fechado de frases inteiras**, sem nome, peça nem casa no áudio (seção 6). **336 falas, 25.118 caracteres por voz.** Segmentos encadeados ficam de fora: é o que soa robótico.
6. **Personalidade:** o mesmo núcleo de frases para todos, mais **12 bordões por tutor** (clipes curtos de 2 a 4 palavras, com o tema do andar) tocados antes de 1 em cada 3 falas (seção 7).

**O que preciso da sua aprovação.**

| # | Decisão | Minha recomendação |
|---|---|---|
| D1 | Voz = catálogo de frases inteiras (336 falas), sem casa/peça/nome no áudio. Casa, peça e lance vão no **texto de detalhe silencioso** e nas setas. | Aprovar |
| D2 | Frequência alvo: ~1 fala a cada 4 meios-lances; alertas e erros graves sempre falam. Some o elogio genérico, a piada e a dica de fase por relógio. | Aprovar |
| D3 | O tutor continua **jogando como o adversário** (1ª pessoa: "meu cavalo…", "eu errei"), como o diretor já faz hoje. O catálogo foi escrito assim. | Confirmar |
| D4 | Dica de tática **antes** do lance só no modo "Sempre". | Aprovar |
| D5 | Ordem: Sarah e Phael primeiro; os outros 10 tutores recebem o núcleo mais os bordões deles na etapa seguinte. | Aprovar |
| D6 | Créditos da fase 1: **Sarah, 25,4 mil caracteres** (cerca de um quarto de um mês do Creator), depois de você aprovar uma amostra de 10 falas (~740 caracteres). Tabela de custo na seção 6.5. | Aprovar a amostra primeiro |
| D7 | Na revisão, o porquê só é falado se o motivo aparece na linha do motor (até 2 lances); senão a fala é a geral. | Aprovar |

Perguntas abertas na seção 10.

---

## 1. Como o tutor fala hoje (levantamento)

### 1.1 O caminho de um lance

```
GameLoop → AnalysisQueue (Stockfish, 3 linhas) → MoveClassifier (qualidade pela perda de chance de vitória)
        → InsightBuilder (detectores de conceito) → CoachDirector (decide intenção, prioridade, cooldown)
        → TemplateWriter (banco de frases por tutor) → SpeechQueue / VoicePack (TTS ou MP3 do R2)
```

Arquivos: `shared/.../analysis/MoveClassifier.kt`, `insight/InsightBuilder.kt`, `coach/director/CoachDirector.kt`, `coach/writer/TemplateWriter.kt`, `speech/SpeechQueue.kt`, `speech/pack/VoicePack*.kt`, `TrainingFacade.kt` (liga tudo).

### 1.2 O que o código faz e onde fica curto

| # | Fato (com onde está) | Por que atrapalha |
|---|---|---|
| 1 | `CoachDirector.playerMove` e `opponentMove` falam por **qualquer** conceito detectado, sem olhar a chance de vitória. Cooldowns: conceito 4 meios-lances, porquê 6, elogio genérico 6, dica de fase 16. | Fala em ~70% dos lances e elogia lance bom numa posição já perdida (ex.: "Mandou bem" com 5% de chance). |
| 2 | `PHASE_TIP`, `BANTER` e `PRAISE` sem conceito disparam por **relógio**, não por acontecimento. | É o que mais soa de robô: a dica de meio-jogo aparece no meio de um ataque. |
| 3 | `PhaseDetector`: abertura até o meio-lance 16; final com ≤ 12 peças **contando peões e reis**. | O final só é "reconhecido" tarde (na partida A, no meio-lance 82). |
| 4 | Os 12 tutores (Sarah incluída) só têm banco de **opinião, correção e peça pendurada** (`coach/<id>/pt-BR.json`: 154 falas na Sarah, ~110 a 126 nos outros). O resto cai no `BasicCoachWriter`. | "Boa: garfo.", "Partida encerrada.", "Olhe o lance do peão para e6." |
| 5 | `CoachPersonas` só conhece Lia, Phael e Sarah. `byId("raffi")` devolve a **Lia**. | Os outros 10 tutores não têm personalidade em código (traços, gênero). |
| 6 | O pacote de voz só cobre falas **sem slot** ou só com `{nome}` (#95 fase 1). Falas com peça/casa (20% das falas do Phael nas 3 partidas) vão para TTS. | #562 quer **tirar o TTS**: o que não está no catálogo fica mudo. |
| 7 | `OPPONENT_THREAT/CAPTURES_HANGING` fala "Cuidado agora! Levei seu peão…" **depois** da captura. | Alerta fora de hora. |
| 8 | `KeyMomentPicker` escolhe lances-chave só pela variação da chance de vitória. A fala da revisão (`REVIEW_MOMENT`) usa só o lance e o melhor lance, sem porquê (a razão `BetterWas` só existe para erro posicional). | Revisão da Sarah: "Olhe o lance do peão para e6." |
| 9 | `ThreatFinder` devolve `mate: Boolean`, sem o N do mate. O botão "O que ele ameaça?" sai (#559). | O alerta de ameaça precisa virar comentário e saber dizer "mate em dois". |
| 10 | **Não existe um "classificador de motivos de táticas" como classe.** O que existe: detectores (`TacticDetectors`, `PinSkewerDetector`: peça solta, garfo, cravada, espeto, ataque descoberto, xeque, ameaça de mate, mate), `LichessThemes` (13 temas do Lichess → `Concept`, usado nos puzzles) e `TacticsCatalog` (36 temas da Academia). | Os motivos só rodam sobre o lance **jogado** (e o melhor lance, só em erro). Para "tática disponível" falta rodar sobre o lance **da PV do motor**. |
| 11 | `OpeningNames`: "Defesa **Scandinavian**" e "Sistema Acelerado **London**" saem sem tradução. `ideas.json` tem 36 famílias, mas as falas usam texto com casas ("bispo em c4 mirando f7"). | Bug de tradução (issue pequena, seção 9) e frases sem casa para a voz. |

### 1.3 Números das 3 partidas (hoje x proposto)

Metodologia no Anexo C. Todas as falas "hoje" são as que o diretor e o redator do app produzem de fato, não texto inventado.

| Partida | Lances (plies) | Falas hoje (Sarah) | Falas hoje (Phael) | Falas propostas | Genéricas hoje (Sarah/Phael) | Falas com casa no texto hoje (Phael) | Elogio ou piada com o jogador quase perdido (Phael) |
|---|---|---|---|---|---|---|---|
| A (L97oJWw4) | 105 | 71 (68%) | 66 (63%) | 29 (28%) | 20 / 16 | 13 | 0 |
| B (RTKlY8qY) | 79 | 65 (82%) | 56 (71%) | 14 (18%) | 28 / 20 | 10 | 20 |
| C (48pqG1UH) | 85 | 58 (68%) | 57 (67%) | 20 (24%) | 22 / 20 | 13 | 6 |
| **Total** | 269 | 194 (72%) | 179 (67%) | 63 (23%) | 70 / 56 | 36 | 26 |

Leitura: "genéricas" = elogio sem conceito, piada, dica de fase por relógio e opinião genérica. "Com casa no texto" = fala com casa algébrica (e6, g2…), que hoje só sai por TTS. A coluna "proposto" é a simulação das regras desta spec sobre os mesmos dados (seção 8); a Sarah gera 82% de falas pelo redator básico (159 de 194).

---

## 2. Leitura da posição (ponto 1)

Um objeto por lance, `PositionRead`, montado em `shared/commonMain` a partir do que o app **já calcula**. Nada novo roda no motor além de uma análise que já existe (`AnalysisQueue` analisa antes e depois de cada lance, 3 linhas).

| Sinal | Campo | De onde vem | Regra |
|---|---|---|---|
| Fase | `phase`: ABERTURA, MEIO, FINAL | `MoveContext.phase` (hoje) → **nova regra** | ABERTURA: até o meio-lance 16. FINAL: **≤ 6 peças maiores e menores no tabuleiro (as duas cores), ou sem damas e ≤ 8** (a mesma ideia do divisor de fase do Lichess). MEIO: o resto. Troca de fase dispara o evento F1. |
| Saldo material | `materialPawns` (peões, sinal do jogador) | FEN (conta peças: P1 N3 B3 R5 Q9) | Classes: igual (< 1), pequena (1 a 2), clara (3 a 4), decisiva (≥ 5). |
| Chance de vitória | `winPct`, `swing` | `MoveAnalysis.winPctBefore/After` (fórmula do Lichess, já usada pelo classificador) | `swing` = chance depois − antes, **do ponto de vista do jogador**. Estado: ≤ 10 perdida · ≤ 30 pior · 30–70 equilibrada · ≥ 70 melhor · ≥ 90 ganha na prática. |
| Oscilação | `flips` | histórico de `winPct` | Conta quantas vezes o lado melhor mudou nos últimos 10 meios-lances (corte 45/55). ≥ 3 = gangorra (F4). |
| Ameaça do adversário | `threat` | `ThreatFinder` (null-move, ganho ≥ 200 cp hoje) | **Mudanças:** devolver `mateIn` (N do mate, hoje só `mate`); corte de alerta sobe para 300 cp; só alerta se o jogador está entre 30% e 90% e se há defesa (a melhor linha dele não é mate contra). |
| Motivo tático do lance jogado | `motifs` | `InsightBuilder` (detectores) | Já existe. |
| **Motivo tático disponível** | `availableMotif` | detectores rodados sobre `bestUci` (`InsightBuilder.build(fen, bestUci)`) | **Novo, mas barato**: o código já faz isso em `InsightBuilder.missed` para lances ruins. Passa a rodar também quando é a vez do jogador. Vale se a vantagem do melhor lance sobre a 2ª linha é ≥ 20 pontos de chance, ou se a PV tem mate em ≤ 3. |
| Mate em N | `mateIn` | `Eval.mate` da melhor linha | Já existe no motor. Alimenta T2 e A1. |
| Abertura | `opening` | `OpeningBook.mostSpecificName` + `OpeningIdeas` (36 famílias) | Já existe. Falta traduzir 2 nomes e escrever a fala sem casas (catálogo `NOME`). |
| Plano típico | `plans` | conceitos de estrutura/final (`StructureDetectors`, `StrategyDetectors`, `EndgameDetectors`) | Já existem: colunas aberta/semiaberta, posto avançado, par de bispos, sétima, peão isolado, rei exposto, casa fraca, peão passado, rei ativo, oposição, quadrado, rei na frente, Lucena, Philidor. |

**Classificador de motivos.** Proponho um `MotifClassifier` fino (uma função) que recebe `(fen, uci)` e devolve o motivo (`FORK`, `PIN`, `SKEWER`, `DISCOVERED`, `HANGING`, `MATE_THREAT`, `MATE_IN_N`) chamando os detectores que já existem, e **confirma o motivo na linha do motor**: o motivo só vale se aparece no 1º ou 2º lance da PV. Isso evita o "falso positivo" que vi nos exemplos (a cravada que o detector marca, mas o motor não usa). A relação com a Academia fica na tabela da seção 4 (`Motif → item da Academia`), que reaproveita `LichessThemes`/`TacticsCatalog`.

---

## 3. Do evento ao comentário (ponto 2)

### 3.1 Princípios

1. **No máximo uma fala por lance**, e só se houver o que dizer. Silêncio é parte do comentário.
2. **O porquê antes do quê** (guia de tom do Phael, seção 4): toda fala traz motivo, plano, ameaça ou regra.
3. **O estado da partida muda o tom.** Não se elogia lance que piorou a posição; em posição perdida o tutor apoia e ensina a resistir.
4. **Nada de relógio.** Dica de fase só entra quando a fase muda (F1) ou depois de ≥ 14 meios-lances de silêncio (F6).
5. **Sem repetição:** a mesma fala não volta em 30 meios-lances; o mesmo motivo respeita o cooldown.
6. **O tutor é o adversário** (decisão que o diretor já tem): lance dele = 1ª pessoa; lance do jogador = 2ª pessoa; posição = impessoal.

### 3.2 Eventos

Prioridade 0–100 (o app já usa 90+ como fala de prioridade alta na `SpeechQueue`). "Plies" = meios-lances. Os ids seguem os das tabelas da seção 8.

| Id | Evento | Quando dispara | Prio | Cooldown / limite | Família no catálogo |
|---|---|---|---|---|---|
| A1 | **Mate contra** | Depois do lance do tutor, `ThreatFinder` acha mate (`mateIn` 1 a 3) **e** o jogador tem defesa. | 98 | ≥ 4 plies entre dois; ignora a janela | `ALERTA.mate1/2/3` |
| A2 | **Ameaça** | Depois do lance do tutor, ameaça com ganho ≥ 300 cp, jogador entre 30% e 90% de chance, e ameaça nova. | 85 | limitador próprio de 6 plies (`ThreatAlertLimiter`) | `ALERTA.captura` |
| E1 | **Erro grave** | Lance do jogador MISTAKE/BLUNDER (perda ≥ 20 pontos), ou peça solta. A causa vem da razão: `AllowsReply` (captura, mate, garfo), `hangs_piece`, `BetterWas`; com `missed` usa a família de tática perdida. | 100 (blunder) / 95 | sempre fala; se o último erro foi há ≤ 4 plies e este não é blunder, silêncio | `ERRO.*`, `PERDIDA.*` |
| E2 | **Imprecisão** | INACCURACY (perda 10–20), com razão, e jogador > 25% de chance. | 70 | 8 plies | `ERRO.leve` |
| T1 | **Tática executada** | Lance do jogador com garfo, cravada, espeto, ataque descoberto, ameaça de mate, peça solta capturada ou mate; qualidade ≥ GOOD; não piorou a chance (≥ −3), e se o jogador está ≤ 25%, tem de ter subido ≥ 6. | 80 (mate 100) | 8 plies por motivo; pode vir logo depois de T2 | `TATICA.*` |
| T2 | **Tática disponível / mate pro** | Depois do lance do tutor, o melhor lance do jogador tem motivo tático (confirmado na PV) com vantagem ≥ 20 pontos, ou há mate em ≤ 3. Não revela a casa. | 70 / mate 92 | dica: 12 plies, máx. 3 por partida; mate: 10 plies. **Só no modo "Sempre".** | `DICA.*` |
| T3 | **Tática perdida** | Lance fraco com `missed` (peça solta ou garfo) ou mate disponível que foi deixado passar; chance do lance anterior > 5%. | 85 | — | `PERDIDA.*` |
| T4 | **Tática do tutor** | Lance do tutor com garfo, cravada, espeto, descoberto ou ameaça de mate, e a chance do jogador cai ≥ 8 pontos ou o material cai ≥ 3 em 2 lances. É lição, não susto. | 60 | 8 plies por motivo | `ADVERSARIO.*` |
| P1 | **Plano típico** | Lance do jogador com conceito de estrutura ou final (coluna, posto, bispos, sétima, isolado, rei exposto, casa fraca, peão passado, rei ativo, oposição, quadrado, Lucena, Philidor), qualidade não ruim. | 55 | 12 plies por conceito; máx. 2 por conceito por partida | `PLANO.*` |
| P2 | **Peão passado avança / coroação** | Peão passado chega à 6ª ou 7ª fileira; coroação. Só lance do jogador (promoção do tutor sai pelos alertas). **Final de rei e peão (#758, decisão do Tássio 30/11): se o mesmo lance cria a regra do quadrado, o P1 do quadrado fala primeiro e o aviso do peão fica para um lance seguinte, se ainda fizer sentido (AC-TUT-11).** | 60 / 85 | 10 / 4 plies | `PLANO.avanca`, `PLANO.coroa` |
| P4 | **Roque** | Primeiro roque de cada lado. | 45 (jogador) / 40 (tutor) | 1 por lado | `ROQUE.*` |
| P5 | **Troca** | Captura seguida de recaptura (2 plies) com material igual e ≥ 8 peças maiores e menores. Damas trocadas valem mais. A fala depende de quem está na frente (chance ≥ 65, ≤ 35, ou igual). | 40 / damas 60 | 10 plies | `TROCA.*` |
| P6 | **Nome da abertura** | Família nova pelo livro (`BOOK_OPENING`). Uma fala por família (36 do `ideas.json` mais Londres, Peão da Dama e Rei Cavalo). **O nome sai no lance em que a partida entra na família** (ex.: Rei Cavalo no 2.Cf3, Italiana no 3.Bc4, Ruy Lopez no 3.Bb5), mesmo logo depois do nome da família anterior; não espera a janela de rotina e não se repete enquanto a partida segue dentro da família (#740, AC-TUT-06). Classe L. | 60 | 1 por família | `NOME.*` |
| P7 | **Saiu do livro** | Primeiro lance do jogador depois que o livro acaba. | 45 | 1 por partida | `ABERTURA.saiu` |
| F1 | **Fase nova** | Muda a fase (regra da seção 2). | 50 | 1 por fase | `FASE.meio`, `FASE.final` |
| F2 | **Estado da partida** | A chance do jogador cruza 70% ou 30% pela primeira vez; histerese (reseta entre 40% e 60%). Se continua ≤ 15%, avisa de novo a cada 22 plies, com outra frase. | 55 / 50 | 16 / 22 plies | `ESTADO.melhor/pior` |
| F3 | **Virada** | Chance vai de ≤ 40 a ≥ 60 (ou o contrário) em ≤ 2 plies. Se E1, T1 ou T3 falou no mesmo lance, a virada **não** fala (a fala específica já explica). | 78 | 8 plies | `ESTADO.virada_boa/ruim` |
| F4 | **Gangorra** | ≥ 3 trocas de lado melhor em 10 plies. *(Regra especificada; não entrou na simulação da seção 8.)* | 45 | 1 por partida | `ESTADO.gangorra` |
| F5 | **Converter** | Chance ≥ 90% por 6 plies seguidos, fora da abertura, sem mate em ≤ 3. | 50 | 20 plies; máx. 2 | `ESTADO.converter` |
| F6 | **Dica de fase** | Só depois de ≥ 14 plies de silêncio e com a chance entre 15% e 85%. | 20 | — | `DICA_FASE.*` |
| G1 | **Fim da partida** | Resultado e motivo (mate, outro, empate, afogamento). | 90 | — | `FIM.*` |

**Eventos que somem** (viram silêncio): elogio genérico, `BANTER` solto, `PHASE_TIP` por relógio, `OPPONENT_INTENT` sobre o próprio lance sem motivo, e `OPPONENT_THREAT` sobre captura que já aconteceu (o erro do jogador já foi explicado em E1).

### 3.3 Arbitragem (quem fala quando vários eventos disparam no mesmo lance)

Cada evento tem uma **classe**. Vale o evento de maior prioridade entre os que passam na regra da sua classe:

| Classe | Eventos | Regra para falar |
|---|---|---|
| **A** (sempre) | E1, A1, T1-mate, T2-mate, G1 | Fala; só espera que a fala anterior termine (`SpeechPriority.HIGH` interrompe). |
| **L** (alerta, e nome da abertura) | A2, P6, P7 | ≥ 2 plies desde a última fala (só o intervalo mínimo, sem a janela de rotina). A2 tem ainda o limitador próprio de 6 plies; P6 tem o limite de uma fala por família (`namedFamilies`). **Por que P6 é L e não C (#740):** na rotina o nome do Rei Cavalo (ply 3) travava a Italiana (ply 5) por 4 plies e o jogador nunca ouvia o nome da abertura que de fato escolheu. Entrar na família é o único momento em que o nome faz sentido; atrasá-lo o torna falso. Se outro evento de maior prioridade falar no mesmo lance, P6 perde a vez e **não** é reenfileirado (a família continua sem nome até o próximo lance dela em que a regra passar). **P7 também é L (#742):** com o P6 no lance certo, o T2 do ply 8 passou a falar e a janela de rotina engolia o "saiu do livro" do ply 11 (e o F2 "difícil" do ply 23 por tabela); o P7 é uma vez por partida e só faz sentido logo depois da saída. |
| **B** (tático) | T1, T2, T3, E2, F3, P2-coroação | ≥ 2 plies desde a última fala (1 se T1 vem logo depois da dica T2 ou da lição T4) e **no máximo 3 em 12 plies**. |
| **C** (rotina) | T4, P1, P2, P4, P5, F1, F2, F5 | ≥ **janela** plies desde a última fala. Janela = 4 plies × frequência (**Pouco 8 · Normal 4 · Muito 2**; `CoachFrequency` já existe e o modo Automático continua decidindo pelos erros). |
| **F** (silêncio longo) | F6 | Só depois de ≥ 14 plies sem fala. |

Modos de ensino (`TeachMode`): **Sempre** = tudo; **Só erros graves** = classe A mais A2; **Nunca** = G1, A1, A2 e E1 (a D2 manda que "alertas e erros graves sempre falam"; o erro grave sempre falou, então nenhum modo cala A1, A2 e E1). A dica T2 só existe em "Sempre" (D4).

Eventos que dizem respeito à mesma ideia (mesmo motivo, mesmo conceito) respeitam o cooldown da tabela; a correção gradual de abertura (`GradualCorrection`: dama cedo, mesma peça, desenvolvimento) continua como está e usa as 118 falas de opinião da Sarah que já existem.

**Desvios da I2 (#574) em relação ao texto original da seção 3** (registrados; o primeiro foi aprovado pelo Tássio via D2, os outros dois são limites de escopo):

1. **Modo "Nunca".** Fala A1, A2 e E1, além de G1, conforme a D2. O texto anterior dizia "só G1 e A1".
2. **T3 por mate deixado passar não existe ainda.** A regra T3 cobre só peça solta e garfo (`missed`); o mate deixado passar precisa do mate da posição *antes* do lance, que hoje não chega ao diretor. Fica sem issue definida até alguém decidir onde essa leitura entra.
3. **O porquê de lance bom sai.** Não é um dos 21 eventos e não tem família no catálogo (seção 6), então não há como falá-lo sem TTS. Saíram junto `OPINION` genérica, `OPPONENT_SLIP`/`OPPONENT_INTENT`, `BANTER` e elogio genérico. O erro grave mantém o porquê (`AllowsReply`/`BetterWas`).

### 3.4 Estado e tom

| Estado do jogador (chance) | Tom | O que muda |
|---|---|---|
| Perdida (≤ 10) ou pior (≤ 30) | Apoio | Sem elogio de lance neutro; T1 só se o lance **melhorou** a posição (≥ +6). Ensina a resistir (xeques, ameaças, não trocar à toa). Bordão de "calma". |
| Equilibrada (30–70) | Neutro | Comenta plano, estrutura e motivo. |
| Melhor (≥ 70) | Conversão | Ensina a simplificar (trocas, rei seguro, peão passado). |

### 3.5 Como isso se encaixa no código atual

`CoachDirector` vira `CommentaryDirector` (mesmo contrato `onMove(insight) → UtteranceSpec?`), com os eventos da tabela como regras pequenas e testáveis (`EventRule`), a arbitragem da seção 3.3 e `PositionRead` como entrada. `Intent` ganha as chaves novas e perde as que somem; `AutoFrequency`, `GradualCorrection`, `ThreatAlertLimiter` e `TeachMode` são reaproveitados. A saída continua sendo uma intenção; **quem escolhe a frase é o catálogo (seção 6)**.

### 3.6 Metas mensuráveis (viram teste e critério de QA)

| Meta | Hoje (3 partidas) | Alvo |
|---|---|---|
| Falas por meio-lance | 67% a 72% | 20% a 30% |
| Falas genéricas | 31% a 36% | 0 |
| Elogio ou piada com o jogador ≤ 15% sem melhora | 26 (só Phael) | 0 |
| Falas com casa/peça no **áudio** | 20% (Phael) | 0 |
| Falas que citam motivo, plano, ameaça ou regra | não medido | ≥ 90% |
| Mesma fala repetida na mesma partida | Sarah 22 a 28 · Phael 3 a 5 | 0 |
| Alerta depois do fato ("Cuidado… levei seu peão") | 13 em 3 partidas (Phael) | 0 |

---

## 4. Ligação com a Academia (ponto 3)

**Como funciona (revisado em 30/11, #771).** A partida não tem botão de lição: a Sarah comenta, e nada abre a Academia no meio do jogo. O "Ver lição: Garfo" mora na **revisão da partida**: em cada lance-chave, junto do porquê, um botão por tema que apareceu naquele lance (motivo do melhor lance confirmado na linha do motor, conceitos do lance e conceitos que ele deixou passar), sem repetir tema e só com destino real (`ReviewLessons`). O áudio continua dizendo só o conceito pelo nome (`[[garfo]]`, que abre o glossário). O botão abre a Academia no item certo; voltar da lição devolve à revisão no mesmo momento. Nenhuma frase de áudio cita "a aula 3 do andar 2": o número da aula muda, o botão não.

A lição de puzzles por tema (`AcademyTacticsPlay("theme:<key>")`) usa o layout do desafio com o tutor: título e "Posição N de 10" na mesma linha, busto e fala da Sarah, tabuleiro, "Dica" (e "Ver a solução"). O tabuleiro fica do lado de quem joga o puzzle durante toda a posição; antes ele virava para as pretas depois do lance certo, porque o lado vinha do FEN vivo.

**De onde sai o destino.** Cadeia que o código já tem:

1. `Concept` → `Knowledge` (11 nós: garfo, cravada-espeto, descoberto, pecas-soltas, xeque-e-mate, coluna-aberta, trocas, rei-ativo, peao-passado, roque, desenvolvimento) → `introLessonId` → `LessonLibrary.find(id)`.
2. `Concept`/motivo → item da Academia (tabela abaixo).
3. Se o destino não existe ou ainda não tem conteúdo, **o chip não aparece** (hoje só `tatica-garfo` tem aula em `LessonLibrary`; a spec não promete aula que não existe).

| Motivo / conceito | Destino na Academia | `Destination` |
|---|---|---|
| Garfo, cravada, espeto, ataque descoberto, peça solta | Táticas, tema `fork`, `pin`, `skewer`, `discoveredAttack`, `hangingPiece` | `AcademyTacticsPlay("theme:<key>")` |
| Mate em N, ameaça de mate | Táticas, temas de mate (`mateIn1`…, `backRankMate`) | `AcademyTacticsPlay("theme:<key>")` |
| Coluna aberta / semiaberta | Meio-jogo, `fund-open-file` | `AcademyArea("middlegame", "fund-open-file")` |
| Posto avançado | Meio-jogo, `fund-outpost` | `AcademyArea("middlegame", "fund-outpost")` |
| Par de bispos | Meio-jogo, `imb-bishop-pair` | `AcademyArea("middlegame", "imb-bishop-pair")` |
| Peão isolado | Meio-jogo, `struct-iqp` | `AcademyArea("middlegame", "struct-iqp")` |
| Oposição, regra do quadrado, Lucena, Philidor | Finais, `opposition`, `square`, `lucena`, `philidor` | `AcademyArea("endgames", "<id>")` |
| Família de abertura (P6) | Ficha da abertura | `OpeningFicha(id)` (id pelo livro) |
| Sem item na Academia (roque, troca, rei ativo, peão passado…) | Aula de conceito do `Knowledge`, se existir | `Lesson` |

O botão "Treinar" que a #456 já põe nos temas continua sendo o passo seguinte dentro da Academia. O botão **nunca aparece durante a partida** (AC-JOG-14).

---

## 5. Revisão (ponto 4)

**Hoje:** `KeyMomentPicker` escolhe até 5 lances pela variação da chance e a fala é "Olhe o lance do peão para e6."

**Proposta:** cada lance-chave vira **três falas inteiras do catálogo**, na ordem, mais um **detalhe silencioso** na tela.

| Parte | O que é | Como escolhe | Família |
|---|---|---|---|
| 1. Cena | Quem fez o quê: seu acerto, sua perda, seu erro caro, escorregão meu, lance forte meu | `KeyMomentPicker.specFor` (já classifica: `player_gain`, `player_missed`, `player_costly`, `player_worse`, `opp_slip`, `opp_strong`) | `REV.cena.*` |
| 2. Porquê | O que o **melhor lance** fazia (captura, mate, garfo, cravada, espeto, descoberto, defender, desenvolver, centro, rei, coluna, peão passado, troca, atividade, lance único, mate em 1/2/3) | `MotifClassifier` sobre o lance da **PV** do motor (seção 2) + razões já existentes (`BetterWas`, `AllowsReply`, `Defends`, `ImprovesPiece`). **Só vale se o motivo aparece nos 2 primeiros lances da PV** (D7); senão fala a geral. Lance do tutor sem motivo claro fica sem porquê falado. | `REV.porque.*` |
| 3. Lição | A regra que sai daí, ligada ao motivo (conferir defesas, xeques-capturas-ameaças, rei ativo, simplificar quando está na frente…) | tabela motivo → lição | `REV.licao.*` |

**Detalhe silencioso** (texto no card, não falado, sem limite de caracteres, pode ter casa e lance):

- **Seta âmbar** no lance jogado (`ArrowStyle.PLAYED`) e, no melhor lance, **uma cor só, a do tema do tabuleiro** (`ArrowStyle.BEST`, a de maior contraste com o tabuleiro, escolha do Tássio em #571), **não verde**. A cor do tema fica; só nos tabuleiros em que ela seria parecida com o âmbar (matiz a menos de 40°, ou cinza/branco/preto sem 3:1 contra o âmbar) usa-se a melhor cor que não confunde (`BoardPalette.bestArrow`, teste `BestArrowDistinctTest`).
- **Pendência de áudio (#737):** a fala antiga `REV.cena.custou.1` ("A seta verde mostra o que era melhor.") saiu do catálogo, porque o clipe é achado pelo id e continuaria tocando "verde". A cena "custou caro" usa `REV.cena.custou.2` e `.3` (gravadas, sem cor). A fala nova `REV.cena.custou.4` ("A seta mostra o que era melhor.") entra com o MP3 no lote 5 (#759). Nenhuma fala cita cor de seta (`ArrowColourInSpeechTest`, AC-REV-04).
- **Linha do motor** do melhor lance (PV, até 5 lances em notação do jogador).
- **Linha de punição**: o que o tutor joga depois do seu lance (`MoveInsight.refutation`, 3 lances; ou a PV da posição seguinte).
- Chance de vitória antes e depois (barra, como o resto da revisão).

Assim o "plano, ameaça e por que o lance jogado é pior" aparece em três lugares que não competem: a **fala** diz a ideia (porquê e regra), a **seta** mostra onde, a **linha** mostra o que acontece. O resumo do começo e do fim da revisão (`REV.resultado.*`, `REV.foco.*`) segue o `PostGameSummary` de hoje. Exemplos reais na seção 8.

---

## 6. Voz (ponto 5)

### 6.1 Decisão: catálogo de frases inteiras

| Opção | Como é | Prós | Contras | Veredito |
|---|---|---|---|---|
| **A. Catálogo de frases inteiras** | Cada fala é um MP3 completo, sem nome, peça nem casa. | Entonação natural (o problema do "robótico"); um hash por fala; texto do balão = texto falado (#95); funciona offline com pacote base; a #562 pode tirar o TTS. | Cobertura limitada ao que foi escrito; custo cresce com o catálogo. | **Recomendada** |
| B. Segmentos encadeados | `[abertura] + [peça] + [casa] + [fecho]` como clipes. | Cobre qualquer lance; poucos clipes (6 peças + 64 casas). | Prosódia quebrada nas emendas (é o som de robô), concordância de gênero, 3 a 4 áudios por fala, sincronia do texto mais difícil. | Não |
| C. Síntese sob demanda | App pede ao ElevenLabs a frase pronta. | Cobre tudo. | Precisa de contas (#14), proxy, limite por usuário; custo recorrente; latência. | Fica para a fase 2 da #95, se um dia fizer falta |

**Regras do catálogo (viram teste de lint):**

1. Frase inteira, **40 a 110 caracteres**, uma ideia, 1 a 2 períodos. Máximo duro: 160.
2. **Sem nome, sem peça concreta ("cavalo"), sem casa, sem lance, sem algarismo** no áudio. Diz-se o **motivo** (garfo, cravada, mate em dois) e a **relação** ("uma peça só ataca duas"). Onde e qual peça vão na seta e no detalhe silencioso.
3. Sem flexão de gênero do jogador nem do tutor no núcleo (nada de "pronto", "obrigado"). O gênero só aparece nos bordões de cada tutor.
4. Termos do glossário marcados `[[termo]]` na primeira menção; a marca não é falada (`cleanForSpeech`).
5. Perspectiva fixa (D3): lance do tutor em 1ª pessoa, lance do jogador em 2ª, posição impessoal.
6. Registro "voz do app" do spec #368 (você, sem "pra/cê/né", nunca humilha), escrito para criança e adulto. O Phael tem o registro dele (seção 7).
7. Um **número** só entra como palavra por extenso e como **fala separada**: `mate em um`, `mate em dois`, `mate em três` são falas distintas, não um slot.
8. Cada fala tem id estável (`TATICA.garfo.2`); texto muda = hash novo = áudio novo (já é assim no `generate_pack.py`).

### 6.2 Tamanho do catálogo (núcleo, voz do app)

| Família | O que cobre | Falas | Caracteres | Média |
|---|---|---:|---:|---:|
| `ALERTA` | Alertas (antes do lance do jogador) | 10 | 720 | 72 |
| `ERRO` | Erro do jogador (explica a causa) | 25 | 1.976 | 79 |
| `TATICA` | Tática executada (o jogador acertou) | 27 | 1.794 | 66 |
| `DICA` | Tática disponível (dica antes do lance, sem revelar a casa) | 10 | 661 | 66 |
| `PERDIDA` | Tática perdida (o jogador deixou passar) | 12 | 896 | 74 |
| `ADVERSARIO` | Tática do adversário (lição, depois de acontecer) | 10 | 823 | 82 |
| `PLANO` | Plano típico e estrutura | 42 | 3.335 | 79 |
| `ROQUE` | Roque | 5 | 376 | 75 |
| `TROCA` | Trocas | 12 | 899 | 74 |
| `ABERTURA` | Abertura | 6 | 473 | 78 |
| `NOME` | Famílias de abertura (nome e ideia, sem casas) — uma fala por família | 39 | 3.616 | 92 |
| `FASE` | Mudança de fase e estado da partida | 34 | 2.463 | 72 |
| `FIM` | Fim de partida | 18 | 1.229 | 68 |
| `REVISAO` | Revisão (resultado, cena, porquê e lição; cada parte é uma fala inteira) | 86 | 5.857 | 68 |
| **Total núcleo** | | **336** | **25.118** | 74 |

- **Pacote base** (baixado antes da primeira partida): `ALERTA`, `ERRO`, `TATICA`, `DICA`, `PERDIDA`, `ADVERSARIO`, `ROQUE`, `TROCA`, `ABERTURA`, `FASE`, `FIM` = **169 falas, 12.310 caracteres**.
- **Sob demanda** (baixado quando a pessoa chega lá): `PLANO`, `NOME`, `REVISAO` = **167 falas, 12.808 caracteres**.
- **Cobertura:** em 3 partidas, as 63 falas propostas usaram 48 falas diferentes do núcleo. O catálogo tem 3 a 5 variações por evento frequente para que o mesmo evento, até 3 vezes numa partida, não repita. Eventos raros têm 1 a 2.
- O texto completo está no **Anexo A** (rascunho para o UX Writer, não é texto final).

### 6.3 Como o áudio toca

- Uma fala = **uma ou duas entradas do pacote**: o **bordão** (opcional, ver seção 7) e a **frase**. As duas são frases completas com pausa natural de ~250 ms entre elas; não é segmento encadeado dentro de uma frase.
- O texto do balão é exatamente o texto falado (princípio da #95). O **detalhe silencioso** aparece em linha menor sob o balão e nunca é falado.
- Hash e manifest continuam como estão: `sha256("<coachId>|<voiceVersion>|<texto limpo>")`. O pacote vira dois níveis (`base` e `sob-demanda`) para a #562.
- Quem **não** tem áudio de uma fala (pacote ainda não baixado, sem rede): mostra o texto e segue em silêncio. Sem TTS de fallback quando a #562 entrar.

### 6.4 Peso do pacote (estimativa a confirmar no primeiro lote)

96 kbps = 12 KB por segundo; fala em pt-BR ≈ 15 caracteres por segundo → **~0,8 KB por caractere**. Núcleo completo ≈ 20 MB por tutor; pacote base ≈ 10 MB. A #93/#562 já medem o peso real do R2; o primeiro lote da Sarah confirma.

### 6.5 Custo em créditos do ElevenLabs

Contagem é por caractere do **texto falado** (o texto limpo, sem `[[ ]]`). A conta de referência da #95 é "16 mil caracteres ≈ um sétimo do mês do Creator", ou seja, ~110 mil caracteres por mês. Confira o fator do modelo `eleven_v4` na conta antes de gerar (alguns modelos cobram a metade por caractere).

| Cenário | Caracteres | Em meses de Creator (~110 mil) |
|---|---:|---:|
| **Amostra de aprovação** (10 falas da Sarah) | ~740 | — |
| **Fase 1: Sarah** (núcleo + 12 bordões) | **25.372** | ~0,23 |
| Sarah, só pacote base + bordões | 12.564 | ~0,12 |
| Phael (até; falas que já têm áudio não regeram) | 25.312 | ~0,23 |
| Os 13 tutores (12 andares + Phael), núcleo + bordões | **329.478** | ~3 |
| Reserva de 20% para reescrever o que não agradar | +20% | — |

Recomendação: gerar **a Sarah primeiro**, ouvir, e só então decidir os outros. Os outros 11 podem começar só pelo **pacote base** (~12,5 mil caracteres cada).

---

## 7. Personalidade por tutor (ponto 6)

### 7.1 O que é igual e o que muda

| Camada | Igual para todos | Muda por tutor |
|---|---|---|
| Eventos, prioridades, cooldowns (seção 3) | Sim | — |
| Núcleo de frases (336 falas) | Mesmo texto | **A voz** (cada tutor lê com a própria voz) |
| **Bordões** (12 por tutor) | — | Sim: 4 de **acerto**, 4 de **alerta**, 4 de **calma**, com o tema do andar |
| Traços (`CoachVoice`: calor, humor, exigência) | — | Sim: já existem para Lia, Phael e Sarah; os outros 10 precisam entrar em `CoachPersonas` (hoje caem na Lia) |
| Registro do texto | "Voz do app" (#368) | Phael: registro próprio (guia dele) |

**Por que bordão e não um catálogo por tutor:** reescrever 336 falas por tutor custaria 12 vezes o texto e a revisão, sem mudar o conteúdo ensinado. O bordão dá a **cor do tutor** em 2 a 4 palavras e custa ~230 caracteres por tutor.

### 7.2 Como o bordão toca

- Antes de **1 em cada 3 falas**, nunca em duas seguidas, **combinando com o evento**: **acerto** em T1, P4, F2-melhor, F3-virada boa, G1-vitória; **alerta** em A1, A2, E1, E2, T3, T4; **calma** em F2-pior, F3-virada ruim, G1-derrota.
- Nunca em alerta de mate (A1) quando a classe A está interrompendo outra fala.
- É um MP3 curto próprio (hash próprio), pré-gerado como o resto.

### 7.3 Os 13 tutores

Traços de Sarah, Phael e Lia vêm do código (`CoachPersonas`). Os outros 10 são **proposta** para o Tássio ajustar: calor mais alto nos andares iniciais, exigência crescente com o Elo, humor ligado ao tema.

| Tutor | Andar / Elo | Tema (mapa) | Calor | Humor | Exigência | Registro |
|---|---|---|---:|---:|---:|---|
| Sarah | 1 · 0–400 | Gatos, Rua dos Gatos | 0,75 | 0,40 | 0,50 | voz do app |
| Raffi | 2 · 400–800 | Praia, caranguejos arqueiros | 0,70 | 0,50 | 0,45 | voz do app |
| Carol | 3 · 800–1000 | Laboratório, química | 0,70 | 0,45 | 0,55 | voz do app |
| Roberto | 4 · 1000–1200 | Ginásio, jogos de luta | 0,60 | 0,40 | 0,65 | voz do app |
| Lygia | 5 · 1200–1400 | Estádio, futebol | 0,65 | 0,55 | 0,55 | voz do app |
| Vitor | 6 · 1400–1600 | Mirante, drones | 0,55 | 0,40 | 0,60 | voz do app |
| Kamila | 7 · 1600–1800 | Biologia | 0,60 | 0,35 | 0,60 | voz do app |
| Laura | 8 · 1800–2000 | Dança e coletivo | 0,60 | 0,45 | 0,65 | voz do app |
| Thiele | 9 · 2000–2200 | Cachorros | 0,65 | 0,50 | 0,60 | voz do app |
| Igor | 10 · 2200–2400 | Aventura, exploração | 0,50 | 0,40 | 0,70 | voz do app |
| Raphael | 11 · 2400–2800 | Robôs e inteligências | 0,40 | 0,30 | 0,75 | voz do app |
| Fabiano | 12 · 2800–3000 | Estratégia e guerra | 0,35 | 0,20 | 0,80 | voz do app |
| Phael | coach | Amigo nerd, BH | 0,70 | 0,55 | 0,50 (o guia diz 0,40; a divergência com o código fica para corrigir) | guia do Phael |

**Sarah** (andar 1, público inclui criança): voz acolhedora e clara, "você", frases curtas, o gato aparece só no bordão. **Raffi a Fabiano**: o mesmo núcleo, com o bordão do tema e a **exigência** subindo (os andares altos usam menos elogio de rotina e mais regra; isso é traço, não texto novo). **Phael**: registro próprio (amigo que joga melhor: "tá", "pra", "vamo", "ih, respira"), escrito pelo guia dele; aproveita as 388 falas sem slot que já existem (30,7 mil caracteres) e só ganha as falas novas que faltarem.

Os 156 bordões estão no **Anexo B**. O guia de tom da Sarah (`docs/coach/sarah-guia-de-tom.md`) e os dos outros tutores ainda não existem: são parte da issue de catálogo (seção 9), no mesmo formato do guia do Phael.

---

## 8. Exemplos: 3 partidas reais, do começo ao fim (ponto 7)

**Origem.** Partidas públicas do Lichess (licença CC0) contra o bot Maia, escolhidas por terem os três finais que o tutor precisa saber comentar: vitória com final e mate (A), derrota por erro de peça (B) e derrota com virada de posição (C). O jogador de cada uma é anônimo (só o id do Lichess); não são partidas do Tássio. Cada lance passou pelo código **real** do app (classificador, detectores, diretor, redator, bancos da Sarah e do Phael) com Stockfish 17.1 a 350 ms e 3 linhas (o app no Android usa o Stockfish 16.1 a 250 ms; pequenas diferenças de avaliação são esperadas). Detalhes no Anexo C.

**Como ler as tabelas.** "Sua chance" é a chance de vitória do jogador depois do lance. Cada linha é um lance em que **o tutor de hoje ou o proposto fala** (mais até 4 falas de hoje que o proposto cala de propósito, marcadas com ⚠). Lance onde ninguém fala não aparece. **Hoje (Sarah)** é a Sarah como está no app; **Hoje (Phael)** é o Phael com o banco dele. **Proposto** é a simulação das regras da seção 3 com o catálogo do Anexo A, na voz da Sarah; texto em *itálico* = bordão; **negrito** = termo do glossário (abre a ficha). O código do evento (T1, E1…) é o da tabela 3.2.

### 8.1 Partida A: a vitória que passa pelo erro e termina em mate

[Lichess `L97oJWw4`](https://lichess.org/L97oJWw4). Você joga de **brancas**, Abertura Escocesa. No lance 7 você deixa um peão de graça (a chance cai de 80% para 41%) e se recupera com uma cravada e dois garfos, coroa o peão passado e dá mate no lance 53. **105 meios-lances; hoje a Sarah fala em 68%, o Phael em 63%; proposto 28%.**

| Lance | Situação | Hoje (Sarah) | Hoje (Phael) | Proposto (Sarah) |
|---|---|---|---|---|
| 3.d4 | você · book · sua chance 52% | Isso é a Abertura Escocesa. Brancas: abrir o centro com d4 e jogar com peças ativas. | Isso é Abertura Escocesa. Abertura de verdade, com ideia por trás de cada lance. Brancas: abrir o centro com d4 e jogar com peças ativas. | **P6** Essa é a Abertura Escocesa: as brancas abrem o centro cedo para jogar com as peças ativas. |
| 5.Dxd4 | você · book · sua chance 56% | Isso é a Abertura Escocesa, Variante Lolli. | Isso é Abertura Escocesa, Variante Lolli. Decorar lance importa menos que saber a ideia de cada um. | **P5** Troca equilibrada. O que importa agora é como ficou a estrutura dos peões. |
| 7.e6 | você · blunder · sua chance 41% | Posso te mostrar uma coisa? Esse lance tem uma resposta forte. | Seu peão ficou sem proteção em e6. Se a peça não tem defesa, o adversário captura sem custo. | **E1** Essa peça ficou sem ninguém defendendo. Peça solta é material de graça para quem ataca. |
| 7...fxe6 | ele · good · sua chance 44% | Atenção: peça solta. | ⚠ Cuidado agora! Levei seu peão, que estava sem proteção. Confere a defesa antes de mover. | (silêncio) |
| 9.O-O | você · excellent · sua chance 39% | Esse lance põe o rei em segurança, com a torre entrando em jogo. | Gostei. Esse lance põe o rei em segurança, com a torre entrando em jogo. | **F1** A abertura passou. No meio-jogo, procure o plano: qual peça sua está pior? Melhore ela. |
| 10.Bg5 | você · excellent · sua chance 38% | Boa: cravada. | **Cravada**! Meu cavalo não pode sair, porque senão a peça de trás fica exposta. | **T1** *Miau, olha só.* Isso é uma **cravada**: a peça da frente não pode sair porque deixaria a de trás exposta. |
| 12.Bc4 | você · good · sua chance 28% | Meio-jogo: ache o plano antes de mexer. | (silêncio) | **F2** A posição ficou difícil, mas ainda há jogo. Procure xeques e ameaças para complicar. |
| 13...d4 | ele · mistake · sua chance 44% | Opa, esse lance meu não foi dos melhores. | Eita, vacilei. Aproveita antes que eu conserte. | **A2** Cuidado: estou de olho numa peça sua. Veja qual é e quem a defende. |
| 16.Bxe6+ | você · best · sua chance 50% | Boa: peça solta. | Eu achei que ia escapar. Meu peão estava sem defesa e você não perdoou. | **T1** *Pulo certeiro.* Bem visto. Minha peça estava sem defesa, e material de graça a gente aceita. |
| 18.Tfe1 | você · inaccuracy · sua chance 50% | Esse lance perde força. | Esse lance enfraquece a posição. Vale olhar as casas que ele deixa sem proteção. | **P1** Torre em coluna aberta chega longe: nenhum peão atrapalha o caminho até o campo adversário. |
| 19...Dc6 | ele · best · sua chance 69% | Hmm, deixa eu pensar nessa. | (silêncio) | **A2** Tem uma peça sua na minha mira. Defenda, afaste ou troque, mas não ignore. |
| 20...Dxe6 | ele · inaccuracy · sua chance 83% | Atenção: peça solta. | Levei seu bispo. Era uma **peça solta**. | **T2** Tem uma tática boa nessa posição. Procure xeques, capturas e peças soltas. |
| 21.Cg6+ | você · only_move · sua chance 83% | Boa: garfo. | Garfo, e eu sem saída. Seu cavalo pegou minha torre e meu rei, bonito. | **T1** Isso é um **garfo**: uma peça só ataca duas. Eu salvo uma e você leva a outra. |
| 21...Rg8 | ele · best · sua chance 84% | (silêncio) | (silêncio) | **A1** Atenção: tenho mate em dois se você não reagir. Procure como tirar o rei da mira. |
| 23...Rxf8 | ele · good · sua chance 93% | (silêncio) | (silêncio) | **F2** *Ronrom de aprovação.* Você está melhor agora. Evite pressa: troque peças e mantenha o rei seguro. |
| 26.Te1 | você · excellent · sua chance 95% | Boa: ameaça de mate. | Ameaça de mate! Preciso defender agora, senão o rei cai. | **T1** Boa. Esse lance ameaça o mate, e agora eu preciso me defender. |
| 27...Bxe7 | ele · best · sua chance 88% | Atenção: peça solta. | ⚠ Peça sem defesa vira alvo. Seu bispo era justamente isso. | (silêncio) |
| 29.Td1 | você · best · sua chance 88% | torre para d1: torre na coluna semiaberta. | Sua torre na coluna d pressiona o peão adversário daquela coluna, e isso dá trabalho pra defender. | **P1** Coluna semiaberta: a torre pressiona o peão adversário que ainda está ali. |
| 29...Bxc4 | ele · excellent · sua chance 89% | Atenção: peça solta. | ⚠ Cuidado agora! Levei seu peão, que estava sem proteção. Confere a defesa antes de mover. | (silêncio) |
| 31.Df5+ | você · best · sua chance 94% | Boa: garfo. | **Garfo**! Sua dama ataca o bispo e o rei ao mesmo tempo. Não dá pra defender os dois. | **T1** *Esse foi de gata esperta.* Que garfo. Dois alvos num só lance, e eu não consigo defender os dois. |
| 32.Dxb5 | você · best · sua chance 94% | Boa: peça solta. | Boa captura! Meu bispo estava sem defesa. Material de graça não se deixa passar. | **T1** Olho bom. **Peça solta** é o erro mais comum, e você aproveitou. |
| 34.Dxh7 | você · excellent · sua chance 95% | Boa: peça solta. | Levou meu peão. Sempre vale conferir o que tá desprotegido, dos dois lados do tabuleiro. | **P1** O peão ficou **peão isolado**: nenhum peão vizinho o protege, então só peça pode defendê-lo. |
| 35.Df5+ | você · best · sua chance 100% | Boa: garfo. | Esse é o motivo do **garfo**: uma peça só ameaça duas, e o outro lado só mexe uma por vez. | **T1** *Miau, olha só.* Boa. O garfo funciona porque eu só movo uma peça por vez. |
| 36...c5 | ele · excellent · sua chance 100% | (silêncio) | (silêncio) | **T2** Existe um mate em três. Vale calcular os xeques com calma. |
| 38.Dxb6 | você · excellent · sua chance 100% | Boa: peça solta. | Boa captura! Meu peão estava sem defesa. Material de graça não se deixa passar. | **T1** Boa captura. Conferir quem defende o quê dos dois lados é o hábito que mais rende. |
| 40.Td7+ | você · best · sua chance 100% | torre para d7: torre na sétima fileira. | Torre na sétima é pressão constante: o adversário precisa defender tudo ao mesmo tempo. | **P1** Torre na sétima fileira ataca os peões que ficaram em casa e aperta o rei. |
| 42.Dxb3 | você · best · sua chance 100% | dama para b3: isolar um peão adversário. | Peão isolado só peça pode defender, e isso deixa o adversário amarrado à defesa dele. | **P1** Peão isolado é alvo. Quem o ataca prende as peças de quem defende. |
| 43.Dxc4 | você · best · sua chance 100% | Boa: peça solta. | Bem visto! Quem defende o quê é a primeira coisa a olhar, e você olhou. | **T1** Você viu primeiro. Peça sem defesa é presente. |
| 45.Txf6+ | você · excellent · sua chance 100% | Xeque com ideia. Agora o adversário tem de responder, e você escolhe o ritmo. | Boa. Lance com ideia: melhora a peça e não deixa fraqueza. É assim que se constrói posição. | **F5** Vantagem grande. Troque peças, proteja o rei e empurre o peão passado. |
| 48.a6 | você · best · sua chance 100% | Muito bem. Continue pensando assim. | Muito bem. Você cobriu os pontos fracos e manteve o plano, e isso aparece lá na frente. | **P2** O peão passado chegou perto da coroação. Quem defende precisa se preocupar com ele. |
| 49...Rf6 | ele · excellent · sua chance 100% | (silêncio) | (silêncio) | **T2** A posição pede cálculo: tem mate em três para quem procurar os xeques. |
| 53.Dc8# | você · excellent · sua chance 100% | Boa: xeque-mate. | Mate! Você me pegou direitinho. O rei não tinha pra onde ir. | **T1** *Pulo certeiro.* Xeque-mate! Meu rei não tem para onde ir. Belo jogo. |

**Revisão (os 5 lances-chave de hoje, na Sarah, contra a revisão proposta):**

| Momento | Hoje (Sarah) | Proposto (três falas, na ordem) | Detalhe na tela (texto silencioso + setas) |
|---|---|---|---|
| 7. e6 (player_costly) | Olhe o lance do peão para e6. | 1. Esse lance custou caro. A seta mostra o que era melhor.<br>2. O lance jogado deixava uma peça sem defesa. O melhor mantinha tudo protegido.<br>3. Para levar daqui: antes de mover, confira quem defende o quê. | Jogado (seta âmbar): e6. Melhor (seta na cor do tema): g4. Linha do motor: g4 Dh4 Be3 c5 Dd1. Depois do lance jogado, a minha linha forte é: dxe6 Dxd8+ Rxd8 g3 b6. Chance de vitória 79.9% → 41.3%. |
| 13...d4 (opp_slip) | Olhe o lance do peão para d4. | (fora da revisão falada: sem motivo claro; fica só a seta e o texto) | Jogado: d4. Melhor: a5. Chance 19.9% → 44.0%. |
| 17...Dd6 (opp_slip) | Olhe o lance da dama para d6. | (fora da revisão falada: sem motivo claro; fica só a seta e o texto) | Jogado: Dd6. Melhor: De8. Chance 50.1% → 62.3%. |
| 18...Tbe8 (opp_slip) | Olhe o lance da torre para e8. | (fora da revisão falada: sem motivo claro; fica só a seta e o texto) | Jogado: Tbe8. Melhor: d3. Chance 50.4% → 71.9%. |
| 20...Dxe6 (opp_slip) | Olhe o dama capturando em e6. | 1. Aqui eu escorreguei, e você ganhou terreno.<br>2. O melhor lance atacava duas peças de uma vez, um **garfo**. Ele salvava uma só.<br>3. Para levar daqui: cada tática tem desenho. Reconheça o garfo, a cravada, o espeto. | Jogado (seta âmbar): Dxe6. Melhor (seta na cor do tema): Dxg2+. Linha do motor: Dxg2+ Dxg2 Bxg2 Rxg2 Txe6. Chance de vitória 68.8% → 82.7%. |

*Antes e depois, em uma frase:* hoje o jogador ouve "Boa: garfo." e "Olhe o lance do peão para e6."; no proposto ouve **por que** o garfo funciona, sabe que o erro foi deixar a peça solta, tem o botão da aula do garfo e vê a seta do melhor lance na revisão. O fim: hoje "Bela vitória." (e a revisão abre com "Partida encerrada."); proposto: "Xeque-mate! Meu rei não tem para onde ir. Belo jogo." e a revisão abre com "Você venceu. Vamos ver os lances que decidiram, começando pelo seu melhor."

### 8.2 Partida B: a derrota por uma peça solta no lance 8

[Lichess `RTKlY8qY`](https://lichess.org/RTKlY8qY). Você joga de **pretas**, Defesa Escandinava. No lance 8 o cavalo fica sem defesa (a chance cai de 46% para 11%) e a partida está decidida; o tutor ainda faz um garfo e um espeto e dá mate no lance 40. **79 meios-lances; hoje a Sarah fala em 82%, o Phael em 71%; proposto 18%.**

| Lance | Situação | Hoje (Sarah) | Hoje (Phael) | Proposto (Sarah) |
|---|---|---|---|---|
| 2...Dxd5 | você · book · sua chance 43% | Isso é a Defesa Scandinavian, Variante Mieses-Kotrč. | Isso é Defesa Scandinavian, Variante Mieses-Kotrč. Abertura de verdade, com ideia por trás de cada lance. | **P6** Essa é a Defesa Escandinava: as pretas desafiam o peão central logo no começo, com a dama em jogo cedo. |
| 4...Bf5 | você · good · sua chance 39% | Tudo bem, o bispo está em jogo. Da próxima vez, procure uma casa mais ativa. | Abertura: tira as peças menores antes de mexer a dama de novo. Desenvolvimento, centro e roque. | **P7** A partir daqui saímos da teoria. Jogue pelas ideias: centro, peças e rei seguro. |
| 7.O-O | ele · excellent · sua chance 46% | Esse lance põe o rei em segurança, com a torre entrando em jogo. | Repara: ele põe o rei em segurança, com a torre entrando em jogo. | **P4** Eu fiz o roque: rei protegido e torre ativa. Agora meu jogo no centro fica mais fácil. |
| 8...Ce5 | você · blunder · sua chance 11% | Posso te mostrar uma coisa? Esse lance tem uma resposta forte. | Posso te mostrar uma coisa? Seu cavalo ficou sem proteção, e eu posso levar. Peça solta é o primeiro risco. | **E1** Essa peça ficou sem ninguém defendendo. Peça solta é material de graça para quem ataca. |
| 9.Cxe5 | ele · best · sua chance 11% | Atenção: peça solta. | ⚠ Cuidado agora! Levei seu cavalo, que estava sem proteção. Confere a defesa antes de mover. | (silêncio) |
| 9...Cf6 | você · best · sua chance 11% | (silêncio) | ⚠ Boa. Lance com ideia: melhora a peça e não deixa fraqueza. É assim que se constrói posição. | (silêncio) |
| 10...Bg4 | você · good · sua chance 7% | Esse lance ameaça a dama na casa d1. | Gostei. Esse lance ameaça a dama na casa d1. | **F2** *Calma, um passo de cada vez.* A posição ficou difícil, mas ainda há jogo. Procure xeques e ameaças para complicar. |
| 11.Cxg4 | ele · best · sua chance 7% | Atenção: peça solta. | ⚠ Capturei seu bispo, que ninguém defendia. Peça solta é o erro mais comum. | (silêncio) |
| 12...gxf6 | você · best · sua chance 8% | Hmm, deixa eu pensar nessa. | Bonito. Lance simples e eficiente é o que mais ganha partida. | **P5** Quem está atrás deve evitar muitas trocas. Mantenha as peças para criar problemas. |
| 13...Bb4 | você · good · sua chance 4% | Boa: cravada. | ⚠ Cravada. Agora meu cavalo não pode sair, e eu fico sem lance bom. | (silêncio) |
| 15.Cfd5+ | ele · best · sua chance 3% | Atenção: garfo. | Meu cavalo pegou seu bispo e seu rei de uma vez. Uma pena pra você. | **T4** Eu fiz um **garfo**. Da próxima vez, olhe onde uma peça minha alcança duas das suas. |
| 16.Cxb4 | ele · excellent · sua chance 2% | Atenção: peça solta. | Levei seu bispo. Era uma **peça solta**. | **A1** *Bigode atento.* Atenção: tenho mate em dois se você não reagir. Procure como tirar o rei da mira. |
| 21...Dxe8 | você · best · sua chance 2% | Bom lance. | (silêncio) | **F2** Está mais complicado agora. Defenda com atenção e espere uma chance. |
| 24.Dxd8+ | ele · excellent · sua chance 3% | Atenção: xeque. | **Xeque** de minha dama. Responde: mexe o rei, bloqueia ou captura. | **F1** Poucas peças no tabuleiro: é o final. O rei vira peça de ataque. |
| 32...Txb2 | você · best · sua chance 4% | Boa: peça solta. | Eu achei que ia escapar. Meu peão estava sem defesa e você não perdoou. | **P1** Torre na sétima fileira ataca os peões que ficaram em casa e aperta o rei. |
| 34...Re7 | você · best · sua chance 4% | Bom lance. | Se eu fosse você, olhava duas vezes. Não que eu esteja fazendo nada, né. | **F2** O jogo apertou. Respire, proteja o que está solto e crie problemas para mim. |
| 36.Bb3 | ele · excellent · sua chance 4% | Esse lance ameaça a torre na casa a2 e controla a casa d5. | Ele jogou com ideia: o lance dele ameaça a torre na casa a2 e controla a casa d5. | **A1** Tem um mate em dois no ar, e é meu. Olhe os meus xeques antes de mover. |
| 39...Rf6 | você · excellent · sua chance 0% | Gostei do lance. A posição está firme. | (silêncio) | **P1** No final o rei vira peça de ataque. Traga ele para o centro e perto dos peões. |

**Revisão:**

| Momento | Hoje (Sarah) | Proposto (três falas, na ordem) | Detalhe na tela (texto silencioso + setas) |
|---|---|---|---|
| 5. d3 (opp_slip) | Olhe o lance do peão para d3. | (fora da revisão falada: sem motivo claro; fica só a seta e o texto) | Jogado: d3. Melhor: Df3. Chance 38.8% → 46.6%. |
| 8...Ce5 (player_costly) | Olhe o lance do cavalo para e5. | 1. Esse lance custou caro. A seta mostra o que era melhor.<br>2. O lance jogado deixava uma peça sem defesa. O melhor mantinha tudo protegido.<br>3. Para levar daqui: antes de mover, confira quem defende o quê. | Jogado (seta âmbar): Ce5. Melhor (seta na cor do tema): a6. Linha do motor: h6 Bb5 Ce7 Ce4 Bd6. Depois do lance jogado, a minha linha forte é: Txe5 Bd6 Te1 Cf6 Cb5. Chance de vitória 45.8% → 10.9%. |

*Antes e depois:* esta é a partida em que o tutor de hoje mais erra o tom. O Phael fez 20 elogios ou piadas com você praticamente perdido ("Bonito. Lance simples e eficiente é o que mais ganha partida.") e a Sarah falou em 82% dos lances. No proposto o tutor erra pelo lado do silêncio: fala o erro, **apoia** quando a posição aperta ("Calma, um passo de cada vez"), avisa do mate em dois quando ainda dá para evitar e ensina o final. A revisão mostra o lance 8 com a seta do melhor lance e a linha em que o cavalo cai.

### 8.3 Partida C: a posição que vira e desvira

[Lichess `48pqG1UH`](https://lichess.org/48pqG1UH). Você joga de **pretas** contra o Sistema Londres. A posição oscila: o tutor erra no lance 27 e você chega a 88%, deixa passar uma peça de graça no lance 28 (cai a 62%) e deixa uma torre solta no lance 30 (de 68% para 11%). Termina em mate no lance 43. **85 meios-lances; hoje a Sarah fala em 68%, o Phael em 67%; proposto 24%.**

| Lance | Situação | Hoje (Sarah) | Hoje (Phael) | Proposto (Sarah) |
|---|---|---|---|---|
| 2...c6 | você · excellent · sua chance 46% | Abertura: peças menores primeiro, depois o roque. | Abertura tranquila: luta pelo centro, tira as peças e faz o roque. O resto vem depois. | **P7** A partir daqui saímos da teoria. Jogue pelas ideias: centro, peças e rei seguro. |
| 8.O-O | ele · good · sua chance 45% | Esse lance põe o rei em segurança, com a torre entrando em jogo. | Repara: ele põe o rei em segurança, com a torre entrando em jogo. | **P4** *Miau, olha só.* Eu fiz o roque: rei protegido e torre ativa. Agora meu jogo no centro fica mais fácil. |
| 9.dxc5 | ele · good · sua chance 50% | Meu lance: peões dobrados. | Dobrei meus peões. Estrutura pior, mas ganho em atividade. | **A2** Cuidado: estou de olho numa peça sua. Veja qual é e quem a defende. |
| 11...exd5 | você · best · sua chance 49% | Meio-jogo: ache o plano antes de mexer. | Meio-jogo: antes de lançar o ataque, acha o plano. Qual peça sua tá pior? Melhora ela. | **P5** Troca equilibrada. O que importa agora é como ficou a estrutura dos peões. |
| 13.e5 | ele · good · sua chance 49% | Esse lance ameaça o cavalo na casa f6. | O lance dele ameaça o cavalo na casa f6. Vale entender a ideia do outro lado. | **A2** *Bigode atento.* Tem uma peça sua na minha mira. Defenda, afaste ou troque, mas não ignore. |
| 15...C7f6 | você · inaccuracy · sua chance 38% | Esse lance dá ao adversário uma resposta forte. | Presente aceito: meu bispo leva seu peão em f5. | **E2** Dá para jogar melhor aqui, mas nada grave. Vale ver a ideia do outro lance depois. |
| 16.Bxf5 | ele · best · sua chance 37% | Atenção: peça solta. | ⚠ Capturei seu peão, que ninguém defendia. Peça solta é o erro mais comum. | (silêncio) |
| 17...Bb7 | você · good · sua chance 27% | Está em jogo. Repare se de b7 ele consegue fazer alguma coisa. | Esse lance faz duas coisas: ele defende o cavalo na casa d5 e põe o bispo em jogo. | **F2** A posição ficou difícil, mas ainda há jogo. Procure xeques e ameaças para complicar. |
| 18.Ce5 | ele · best · sua chance 27% | (silêncio) | (silêncio) | **A1** *Cuidado com a pata.* Atenção: tenho mate em dois se você não reagir. Procure como tirar o rei da mira. |
| 19...Cxd5 | você · inaccuracy · sua chance 39% | Havia uma peça solta para aproveitar em d5. | Boa captura: seus dois bispos agora trabalham em equipe. Agora abre a posição, que bispo gosta de linha livre. | **T3** Tinha uma peça solta para pegar. Primeiro olhe o que está sem defesa nos dois lados. |
| 20...Cf4 | você · excellent · sua chance 50% | Boa: ataque descoberto. | Eu vi a peça saindo e vi o ataque vindo, mas já era tarde. | **T1** Isso é um **ataque descoberto**: ao mover uma peça, outra passa a atacar. São duas ameaças num lance. |
| 22...Bd6 | você · mistake · sua chance 44% | Posso te mostrar uma coisa? Esse lance tem uma resposta forte. | Olha só: esse lance abre uma porta pro adversário. Quer ver qual? | **E1** *Gato no telhado, olha.* Esse lance custou caro. Vamos ver o que mudou na posição. |
| 24...Dxd6 | você · best · sua chance 49% | Muito bem. Continue pensando assim. | Muito bem. Você cobriu os pontos fracos e manteve o plano, e isso aparece lá na frente. | **P5** Trocaram peças parecidas. Veja qual lado ficou com a posição mais ativa. |
| 26.Ch5 | ele · good · sua chance 44% | Esse lance ameaça a torre na casa f4. | Repara: ele ameaça a torre na casa f4. | **A2** Estou ameaçando ganhar material. Olhe o que o meu último lance passou a atacar. |
| 28.Df4 | ele · good · sua chance 87% | (silêncio) | (silêncio) | **F2** *Miau, olha só.* Você está melhor agora. Evite pressa: troque peças e mantenha o rei seguro. |
| 28...Bxg2 | você · mistake · sua chance 62% | Posso te mostrar uma coisa? Esse lance tem uma resposta forte. | Posso mostrar? Meu peão em g2 dava pra capturar. É a primeira coisa a procurar no tabuleiro. | **E1** Dava para levar uma peça de graça. Confira as defesas dos dois lados a cada lance. |
| 30.h4 | ele · inaccuracy · sua chance 68% | (silêncio) | Fica de olho: o lance dele ameaça a torre na casa g5. | **A2** Uma peça sua está em perigo. Pergunte: quem a protege? |
| 30...Tf8 | você · blunder · sua chance 11% | Atenção: a torre está sem defesa e sob ataque. Proteja ou mexa. | Agora minha dama leva sua torre em g5. Antes de mover, vale perguntar o que fica sem defesa. | **E1** *Bigode atento.* Essa peça ficou sem ninguém defendendo. Peça solta é material de graça para quem ataca. |
| 31.Dxg5 | ele · only_move · sua chance 11% | Atenção: peça solta. | ⚠ Cuidado agora! Levei sua torre, que estava sem proteção. Confere a defesa antes de mover. | (silêncio) |
| 31...Dxg5 | você · best · sua chance 11% | Boa jogada. Cada lance com um motivo, é assim que se joga. | ⚠ Boa! Cada lance seu tem um motivo, e dá pra ver. | (silêncio) |
| 32...Te8 | você · good · sua chance 8% | torre para e8: torre na coluna semiaberta. | Sua torre na coluna e pressiona o peão adversário daquela coluna, e isso dá trabalho pra defender. | **P1** Coluna semiaberta: a torre pressiona o peão adversário que ainda está ali. |
| 33...g6 | você · best · sua chance 10% | Bom lance. | ⚠ Meio-jogo pede plano. Olha o rei, os peões e as peças fracas dos dois lados. | (silêncio) |
| 34...Rf7 | você · inaccuracy · sua chance 0% | Meio-jogo: ache o plano antes de mexer. | (silêncio) | **T3** Minha peça estava desprotegida. Na próxima, olhe isso antes de planejar. |
| 36...Rf7 | você · excellent · sua chance 0% | Esse lance ameaça o cavalo na casa e8. | Olha só: o lance ameaça o cavalo na casa e8. Tá jogando com ideia. | **F2** *Respire fundo, a gente resolve.* Está mais complicado agora. Defenda com atenção e espere uma chance. |

**Revisão:**

| Momento | Hoje (Sarah) | Proposto (três falas, na ordem) | Detalhe na tela (texto silencioso + setas) |
|---|---|---|---|
| 19. Bxd5 (opp_slip) | Olhe o bispo capturando em d5. | 1. Aqui eu escorreguei, e você ganhou terreno.<br>2. O melhor lance prendia uma peça com uma **cravada**. Peça presa vira alvo.<br>3. Para levar daqui: cada tática tem desenho. Reconheça o garfo, a cravada, o espeto. | Jogado (seta âmbar): Bxd5. Melhor (seta na cor do tema): Bf3. Linha do motor: Bf3 Dc8 Te1 Te8 Cd3. Chance de vitória 26.3% → 50.0%. |
| 22...Bd6 (player_costly) | Olhe o lance do bispo para d6. | 1. Esse lance custou caro. A seta mostra o que era melhor.<br>2. O melhor lance criava uma ameaça e forçava a resposta. Iniciativa vale ouro.<br>3. Para levar daqui: procure primeiro xeques, depois capturas, depois ameaças. | Jogado (seta âmbar): Bd6. Melhor (seta na cor do tema): Dd5. Linha do motor: Dd5 Cf3 Taf8 Te1 Txf3. Depois do lance jogado, a minha linha forte é: Db3 Dc7 e7+ c4 Cxc4. Chance de vitória 70.8% → 43.9%. |
| 27. Dg4 (opp_slip) | Olhe o lance da dama para g4. | (fora da revisão falada: sem motivo claro; fica só a seta e o texto) | Jogado: Dg4. Melhor: Cg3. Chance 44.3% → 81.1%. |
| 28...Bxg2 (player_missed) | Olhe o bispo capturando em g2. | 1. Aqui havia uma jogada melhor, e ela pedia olhar o que estava na mesa.<br>2. O melhor lance levava uma peça de graça. Peça sem defesa é material parado na mesa.<br>3. Para levar daqui: antes de mover, confira quem defende o quê. | Jogado (seta âmbar): Bxg2. Melhor (seta na cor do tema): Txg2+. Linha do motor: Txg2+ Rf1 Tf8 b3 Txf4. Depois do lance jogado, a minha linha forte é: Te5 Txe5 Dxe5 Bf3 Cg3. Chance de vitória 86.8% → 62.4%. |
| 30...Tf8 (player_costly) | Olhe o lance da torre para f8. | 1. Foi aqui que a partida mudou contra você. Veja o lance que seguraria a posição.<br>2. A ideia era uma cravada: a peça da frente não podia sair sem custo.<br>3. Para levar daqui: cada tática tem desenho. Reconheça o garfo, a cravada, o espeto. | Jogado (seta âmbar): Tf8. Melhor (seta na cor do tema): Tg6. Linha do motor: Tg6 Df7+ Dxf7 exf7+ Rxf7. Depois do lance jogado, a minha linha forte é: Dxg5 Dc7 e7 Te8 Cf5. Chance de vitória 67.9% → 11.3%. |

*Antes e depois:* aqui aparecem as falas de **estado** (F2): o tutor avisa quando você passa a estar melhor (lance 28) e quando a posição aperta. Os dois erros do lance 28 e do lance 30 são explicados pela causa (peça de graça deixada, torre solta), não por "Posso te mostrar uma coisa? Esse lance tem uma resposta forte."

### 8.4 O que os três exemplos mostram sobre as regras

- Os **alertas** (A1, A2) pegam o que importa (mate evitável, ameaça nova) e calam quando a posição já está perdida e não há o que evitar. Antes eram 13 "Cuidado agora!" depois do fato (só no Phael).
- A **dica** T2 funciona como par: o tutor avisa "tem uma tática boa", você acha o garfo, e T1 confirma no lance seguinte (A: 20...Dxe6 do tutor, depois 21.Cg6+ seu).
- A simulação **achou falhas na minha primeira versão das regras** (alertas em posição perdida, teto de táticas cortando o melhor lance da partida, aviso de coroação do tutor com tom de festa). Elas estão corrigidas na tabela da seção 3; os mesmos casos viram **testes de ouro** (seção 9).
- Limites que o exemplo B mostra: uma partida muito desequilibrada dá poucas falas. É de propósito, mas o Tássio pode preferir mais conversa em posição perdida (pergunta Q5).

---

## 9. Issues de implementação sugeridas

Cada issue segue o processo da fábrica (plano com fases, teste antes do código, uma fase por sessão). Tamanho: P (≤ 3 fases), M (4 a 6), G (7 a 8). "Modelo/esforço" é sugestão; esforço alto onde há dado, voz paga ou risco de regressão.

| # | Issue | Escopo | Depende de | Tam. |
|---|---|---|---|---|
| I1 | **`PositionRead` e `MotifClassifier`** | Fase nova (regra de peças), material, estado/oscilação a partir da chance de vitória, `Threat.mateIn`, motivo sobre a PV com confirmação nos 2 primeiros lances. Tudo em `shared/commonMain`, com testes. | — | M |
| I2 | **`CommentaryDirector`: eventos e arbitragem** | Eventos da seção 3.2 como regras testáveis, classes A/L/B/C/F, janela por frequência, modos de ensino, metas da seção 3.6. Reaproveita `AutoFrequency`, `GradualCorrection`, `ThreatAlertLimiter`. Troca `CoachDirector` sem mudar o contrato. | I1 | G |
| I3 | **Testes de ouro das 3 partidas** | As 3 partidas do Anexo C com **análises gravadas** (sem Stockfish no CI) como fixture: o teste roda `PositionRead` + diretor e confere as falas esperadas e as metas. | I1, I2 | P |
| I4 | **Catálogo v1 da Sarah + guia de tom** | As 336 falas do Anexo A revisadas pelo UX Writer, em JSON (nova seção `eventos` no `pt-BR.json`), `docs/coach/sarah-guia-de-tom.md`, teste de lint das regras 6.1 (tamanho, sem casa/algarismo/gênero, termos no glossário, ids únicos). | — | M |
| I5 | **Redator por catálogo e `VoiceLine`** | `CatalogWriter` (frase + bordão + detalhe silencioso), variação sem repetição em 30 plies, sem slots; integra com `BankLoadingWriter`; fala = uma ou duas entradas do pacote; texto do balão = texto falado. | I2, I4 | M |
| I6 | **Revisão explicada** | `ReviewExplainer`: cena, porquê (via `MotifClassifier` na PV), lição, detalhe silencioso com setas âmbar/verde, linha do motor e linha de punição. Substitui `REVIEW_MOMENT` do banco antigo. | I1, I4, I5 | M |
| I7 | **"Ver lição" (Academia)** | Tabela motivo → `Destination` da seção 4, botão na revisão (não na partida, #771), só aparece com destino real, teste de que todo destino existe. | I2 | P |
| I8 | **Voz: gerar o catálogo da Sarah** | `generate_pack.py` lê o novo formato, família por família, `--dry-run` com custo; amostra de 10 falas para o Tássio; geração em dois pacotes (base e sob demanda) e publicação no R2. **Gasta crédito: só com OK do Tássio.** Integra a #562. | I4 | M |
| I9 | **Tradução de abertura** | Corrigir "Scandinavian" e "London" em `OpeningNames`; conferir as 36 famílias do `ideas.json` e os 3 nomes extras. | — | P |
| I10 | **Catálogo do Phael** | Reaproveitar as 388 falas sem slot, escrever só as lacunas no registro do guia dele, 12 bordões. | I4 | M |
| I11 | **Personalidades e bordões dos outros 10 tutores** | `CoachPersonas` completa (traços, gênero), 12 bordões por tutor (Anexo B revisado), guia de tom de cada um. Pode ser quebrada por andar. | I4 | M |
| I12 | **Limpeza e #559** | Remover `PHASE_TIP` por relógio, `BANTER` solto, `PRAISE` genérico, `OPPONENT_THREAT` pós-captura, o botão "O que ele ameaça?" e o fluxo de ameaça; teste de que o tabuleiro aceita lance depois de cada fala. | I2 | P |
| I13 | **Ferramenta de laboratório** | Transformar o teste descartável do Anexo C em `tools/commentary-lab` (roda no devbox com Stockfish, fora do CI) e relatório de métricas da seção 3.6 para o QA. | I2 | P |

**Ordem sugerida:** I9, I4 e I1 em paralelo → I2 e I3 → I5, I7, I12 → I6 → I8 (depois do OK de custo) → I10 e I11. A #562 (voz da Sarah) e esta spec se encontram em I8; a #559 vira I12.

---

## 10. Perguntas abertas para o Tássio

| # | Pergunta | Opções | Recomendação |
|---|---|---|---|
| Q1 | O tutor **sempre joga como adversário** (1ª pessoa), inclusive no jogo livre contra bot? | (a) sim, como hoje; (b) no jogo livre vira treinador em 3ª pessoa | (a); (b) dobra o catálogo |
| Q2 | A **dica de tática antes do lance** (T2) deve existir? | (a) só no modo "Sempre"; (b) com chave própria; (c) nunca | (a) |
| Q3 | Aprova gerar a **amostra de 10 falas da Sarah** (~740 caracteres) antes do lote? | sim / não | sim |
| Q4 | **Phael**: manter o banco atual e só preencher as lacunas, ou migrar tudo para o catálogo? | (a) preencher lacunas; (b) migrar | (a) |
| Q5 | Em **posição perdida**, prefere mais conversa (mais apoio) ou o silêncio da simulação? | (a) mais conversa (janela 2); (b) como está | (b), e ajusta com o uso |
| Q6 | **Lia** fica só em texto nesta fase? | sim / não | sim |
| Q7 | O **nome do jogador** continua fora do áudio (#98)? | sim / não | sim |

**Riscos.** (1) Os limiares (300 cp, 20 pontos, janelas) foram calibrados em 3 partidas; os testes de ouro e a ferramenta de laboratório (I3, I13) existem para recalibrar com partidas de verdade do Tássio. (2) O catálogo é **rascunho**: o texto final é do UX Writer e a aprovação de voz depende de ouvir a amostra. (3) O motivo confirmado na PV depende da qualidade do motor do aparelho (Stockfish 16.1 a 250 ms); o fallback é a fala geral. (4) Só um aula de conceito (`tatica-garfo`) tem conteúdo hoje: o chip aparece conforme as aulas forem escritas.

---

## Anexo A: catálogo núcleo (rascunho para o UX Writer)

Registro "voz do app" (#368). Texto falado já limpo dos `[[ ]]`: o número de caracteres é o do texto limpo. Perspectiva: lance do tutor em 1ª pessoa, do jogador em 2ª. Os ids são estáveis.


#### `ALERTA` · Alertas (antes do lance do jogador)

| Id | Texto falado | Car. |
|---|---|---:|
| `ALERTA.mate1.1` | Cuidado: eu tenho xeque-mate no próximo lance se você deixar. Defenda o rei agora. | 82 |
| `ALERTA.mate1.2` | Estou ameaçando mate em um. Antes de qualquer plano, resolva isso. | 66 |
| `ALERTA.mate2.1` | Atenção: tenho mate em dois se você não reagir. Procure como tirar o rei da mira. | 81 |
| `ALERTA.mate2.2` | Tem um mate em dois no ar, e é meu. Olhe os meus xeques antes de mover. | 71 |
| `ALERTA.mate3.1` | Seu rei corre perigo: vejo um mate em três. Abra uma saída ou tire as peças da mira. | 84 |
| `ALERTA.captura.1` | Cuidado: estou de olho numa peça sua. Veja qual é e quem a defende. | 67 |
| `ALERTA.captura.2` | Tem uma peça sua na minha mira. Defenda, afaste ou troque, mas não ignore. | 74 |
| `ALERTA.captura.3` | Estou ameaçando ganhar material. Olhe o que o meu último lance passou a atacar. | 79 |
| `ALERTA.captura.4` | Uma peça sua está em perigo. Pergunte: quem a protege? | 54 |
| `ALERTA.captura.5` | Hora de olhar a defesa. Meu lance criou uma ameaça de captura. | 62 |

#### `ERRO` · Erro do jogador (explica a causa)

| Id | Texto falado | Car. |
|---|---|---:|
| `ERRO.captura.1` | Esse lance deixa uma peça sua de graça. Eu posso levá-la sem perder nada. | 73 |
| `ERRO.captura.2` | Repare: depois desse lance eu capturo uma peça sua. Peça sem defesa é convite. | 78 |
| `ERRO.captura.3` | Agora eu tenho uma captura boa. Antes de mover, confira o que cada peça sua protege. | 84 |
| `ERRO.captura.4` | Aqui o material escapou: o lance abriu uma captura para mim. Dá para tentar de novo. | 84 |
| `ERRO.mate.1` | Esse lance me deixa dar xeque-mate. Quando o rei está exposto, olhe os meus xeques primeiro. | 92 |
| `ERRO.mate.2` | Cuidado, essa posição permite o mate. Antes de mover, procure todos os meus xeques. | 83 |
| `ERRO.mate.3` | Eu consigo o mate depois desse lance. Veja o que pode proteger o rei. | 69 |
| `ERRO.garfo.1` | Depois desse lance eu faço um [[garfo]]: uma peça minha ataca duas das suas e você salva uma. | 89 |
| `ERRO.garfo.2` | Olhe o garfo que eu ganhei. Dois alvos na mesma jogada, e só dá para salvar um. | 79 |
| `ERRO.garfo.3` | Esse lance deixou duas peças suas no alcance de uma só peça minha. É o desenho do garfo. | 88 |
| `ERRO.posicional.1` | Não perdeu peça, mas o outro lance fazia mais pela sua posição. Compare com a ideia dele. | 89 |
| `ERRO.posicional.2` | Esse lance é jogável, mas existia um melhor. Vale ver o que ele fazia pelas suas peças. | 87 |
| `ERRO.posicional.3` | A posição piorou um pouco aqui. Olhe o que o outro lance melhorava. | 67 |
| `ERRO.posicional.4` | Quando não há tática, costuma ganhar quem melhora a peça mais parada. Esse lance não fez isso. | 94 |
| `ERRO.solta.1` | Essa peça ficou sem ninguém defendendo. Peça solta é material de graça para quem ataca. | 87 |
| `ERRO.solta.2` | Atenção: sua peça está solta. Antes de cada lance, olhe quem defende o quê. | 75 |
| `ERRO.solta.3` | Uma peça sua ficou desprotegida e eu ataco. Dá para defender ou tirar de lá. | 76 |
| `ERRO.solta.4` | Peça solta de novo. Respire e use este hábito: antes de mover, confira as defesas. | 82 |
| `ERRO.geral.1` | Esse lance custou caro. Vamos ver o que mudou na posição. | 57 |
| `ERRO.geral.2` | Aqui a posição virou contra você. Olhe com calma o que eu passei a ter. | 71 |
| `ERRO.geral.3` | Esse foi um lance pesado. Calma: errar faz parte e a gente aprende rápido com o erro. | 85 |
| `ERRO.leve.1` | Dá para jogar melhor aqui, mas nada grave. Vale ver a ideia do outro lance depois. | 82 |
| `ERRO.leve.2` | Um lance um pouco fraco. Nada de pânico, a posição ainda se sustenta. | 69 |
| `ERRO.leve.3` | Não foi o melhor, mas dá para seguir. Guarde a ideia para a revisão. | 68 |
| `ERRO.leve.4` | Pequena imprecisão. Continue com calma e procure a peça mais parada. | 68 |

#### `TATICA` · Tática executada (o jogador acertou)

| Id | Texto falado | Car. |
|---|---|---:|
| `TATICA.garfo.1` | Isso é um [[garfo]]: uma peça só ataca duas. Eu salvo uma e você leva a outra. | 74 |
| `TATICA.garfo.2` | Que garfo. Dois alvos num só lance, e eu não consigo defender os dois. | 70 |
| `TATICA.garfo.3` | Boa. O garfo funciona porque eu só movo uma peça por vez. | 57 |
| `TATICA.garfo.4` | Garfo certeiro. Procure sempre peças minhas que ficam na mesma mira. | 68 |
| `TATICA.cravada.1` | Isso é uma [[cravada]]: a peça da frente não pode sair porque deixaria a de trás exposta. | 85 |
| `TATICA.cravada.2` | Boa cravada. Peça presa vira alvo: agora ataque ela de novo. | 60 |
| `TATICA.cravada.3` | A cravada deixou minha peça sem liberdade. Quem fica preso perde opções. | 72 |
| `TATICA.espeto.1` | Isso é um [[espeto]]: a peça valiosa sai da frente e a de trás fica no ataque. | 74 |
| `TATICA.espeto.2` | Bom espeto. Eu preciso mover a peça mais importante e perco a de trás. | 70 |
| `TATICA.espeto.3` | O espeto é o contrário da cravada. Aqui a peça valiosa fica na frente e é forçada a sair. | 89 |
| `TATICA.descoberto.1` | Isso é um [[ataque descoberto]]: ao mover uma peça, outra passa a atacar. São duas ameaças num lance. | 97 |
| `TATICA.descoberto.2` | Muito bem. O ataque descoberto cria um problema que eu não resolvo de uma vez. | 78 |
| `TATICA.descoberto.3` | Boa ideia: você abriu a linha da peça de trás. Duas ameaças ao mesmo tempo dão trabalho. | 88 |
| `TATICA.solta.1` | Bem visto. Minha peça estava sem defesa, e material de graça a gente aceita. | 76 |
| `TATICA.solta.2` | Olho bom. [[Peça solta]] é o erro mais comum, e você aproveitou. | 60 |
| `TATICA.solta.3` | Boa captura. Conferir quem defende o quê dos dois lados é o hábito que mais rende. | 82 |
| `TATICA.solta.4` | Você viu primeiro. Peça sem defesa é presente. | 46 |
| `TATICA.ameaca.1` | Boa. Esse lance ameaça o mate, e agora eu preciso me defender. | 62 |
| `TATICA.ameaca.2` | Ameaça de mate: eu perco a iniciativa e tenho de responder. | 59 |
| `TATICA.ameaca.3` | Quem ameaça o rei escolhe o ritmo. Bom lance. | 45 |
| `TATICA.mate.1` | Xeque-mate! Meu rei não tem para onde ir. Belo jogo. | 52 |
| `TATICA.mate.2` | Mate! Você terminou a partida com precisão. | 43 |
| `TATICA.mate.3` | Xeque-mate. Nenhuma saída, nenhuma defesa. Parabéns. | 52 |
| `TATICA.mate.4` | É mate. Cada lance dessa sequência tinha um motivo. | 51 |
| `TATICA.material.1` | Boa sequência: você saiu ganhando material. | 43 |
| `TATICA.material.2` | Esse lance rendeu material. Quando a tática funciona, vale guardar o desenho. | 77 |
| `TATICA.material.3` | Você calculou direito e ficou na frente. Agora é manter a calma. | 64 |

#### `DICA` · Tática disponível (dica antes do lance, sem revelar a casa)

| Id | Texto falado | Car. |
|---|---|---:|
| `DICA.geral.1` | Tem uma tática boa nessa posição. Procure xeques, capturas e peças soltas. | 74 |
| `DICA.geral.2` | Antes de mover, olhe de novo: existe um lance forte aqui para você. | 67 |
| `DICA.geral.3` | Calma e olhar atento: a posição tem um golpe escondido. O que está sem defesa? | 78 |
| `DICA.geral.4` | Tem uma oportunidade aqui. Comece pelos lances que dão xeque ou capturam. | 73 |
| `DICA.mate1.1` | Tem mate em um nessa posição. Procure o xeque que não deixa saída. | 66 |
| `DICA.mate1.2` | O meu rei está sem saída: existe um lance que dá mate agora. | 60 |
| `DICA.mate2.1` | Tem mate em dois aqui. Pense primeiro nos xeques. | 49 |
| `DICA.mate2.2` | Dá para dar mate em dois lances. Qual xeque tira as minhas saídas? | 66 |
| `DICA.mate3.1` | Existe um mate em três. Vale calcular os xeques com calma. | 58 |
| `DICA.mate3.2` | A posição pede cálculo: tem mate em três para quem procurar os xeques. | 70 |

#### `PERDIDA` · Tática perdida (o jogador deixou passar)

| Id | Texto falado | Car. |
|---|---|---:|
| `PERDIDA.solta.1` | Tinha uma peça solta para pegar. Primeiro olhe o que está sem defesa nos dois lados. | 84 |
| `PERDIDA.solta.2` | Dava para levar uma peça de graça. Confira as defesas dos dois lados a cada lance. | 82 |
| `PERDIDA.solta.3` | Minha peça estava desprotegida. Na próxima, olhe isso antes de planejar. | 72 |
| `PERDIDA.garfo.1` | Tinha um [[garfo]] aqui: uma peça atacava duas de uma vez. Procure peças minhas na mesma mira. | 90 |
| `PERDIDA.garfo.2` | Deixou passar um garfo. Cavalos e damas fazem isso o tempo todo. | 64 |
| `PERDIDA.garfo.3` | Existia um lance que atacava duas peças. Lembre do desenho do garfo. | 68 |
| `PERDIDA.mate.1` | Tinha um mate disponível. Quando o rei adversário está apertado, procure os xeques primeiro. | 92 |
| `PERDIDA.mate.2` | Havia um xeque-mate. Comece sempre pelos xeques, depois capturas, depois ameaças. | 81 |
| `PERDIDA.mate.3` | Passou um mate batido. Sem estresse: faça a lista de xeques toda vez. | 69 |
| `PERDIDA.geral.1` | Existia uma tática nessa posição. Vamos ver na revisão qual era. | 64 |
| `PERDIDA.geral.2` | Dava para ganhar material aqui. Quem procura xeques e capturas acha. | 68 |
| `PERDIDA.geral.3` | Tinha mais para tirar dessa posição. A revisão mostra o lance. | 62 |

#### `ADVERSARIO` · Tática do adversário (lição, depois de acontecer)

| Id | Texto falado | Car. |
|---|---|---:|
| `ADVERSARIO.garfo.1` | Eu fiz um [[garfo]]. Da próxima vez, olhe onde uma peça minha alcança duas das suas. | 80 |
| `ADVERSARIO.garfo.2` | Esse foi um garfo meu. Dá para evitar mantendo as peças protegidas e longe da mesma mira. | 89 |
| `ADVERSARIO.cravada.1` | Eu criei uma [[cravada]]. Quando uma peça fica presa, vale atacar de volta ou desfazer a linha. | 91 |
| `ADVERSARIO.cravada.2` | Sua peça ficou presa: ela não sai sem deixar outra cair. Tire o rei ou a dama dessa linha. | 90 |
| `ADVERSARIO.espeto.1` | Foi um [[espeto]]: sua peça valiosa foi forçada a sair e a de trás ficou exposta. | 77 |
| `ADVERSARIO.espeto.2` | Cuidado com peças valiosas alinhadas. É nesse desenho que eu ganho material. | 76 |
| `ADVERSARIO.descoberto.1` | Eu fiz um [[ataque descoberto]]: mexi uma peça e outra passou a atacar. | 67 |
| `ADVERSARIO.descoberto.2` | Duas ameaças ao mesmo tempo. Dá para evitar vendo o que está atrás da peça que eu posso mover. | 94 |
| `ADVERSARIO.mate.1` | Criei uma ameaça de mate. Quando isso acontece, resolva o rei antes de qualquer plano. | 86 |
| `ADVERSARIO.mate.2` | Foi uma ameaça de mate minha. Procure sempre uma casa de fuga para o rei. | 73 |

#### `PLANO` · Plano típico e estrutura

| Id | Texto falado | Car. |
|---|---|---:|
| `PLANO.colunaaberta.1` | Torre em coluna aberta chega longe: nenhum peão atrapalha o caminho até o campo adversário. | 91 |
| `PLANO.colunaaberta.2` | Coluna aberta é estrada de torre. Quem a ocupa primeiro ganha pressão. | 70 |
| `PLANO.colunaaberta.3` | Quando as colunas se abrem, a torre sai do canto e vira peça de ataque. | 71 |
| `PLANO.semiaberta.1` | Coluna semiaberta: a torre pressiona o peão adversário que ainda está ali. | 74 |
| `PLANO.semiaberta.2` | A torre numa coluna semiaberta aponta direto para um peão do adversário. Procure atacá-lo mais. | 95 |
| `PLANO.posto.1` | Cavalo em [[posto avançado]]: nenhum peão adversário consegue tirá-lo de lá. | 72 |
| `PLANO.posto.2` | Um posto avançado vale ouro. A peça fica forte e nenhum peão consegue expulsá-la. | 81 |
| `PLANO.posto.3` | Cavalo bem colocado vale mais que cavalo na borda. Esse fica difícil de incomodar. | 82 |
| `PLANO.bispos.1` | O par de bispos é uma vantagem: um de cada cor de casa, cobrindo o tabuleiro todo. | 82 |
| `PLANO.bispos.2` | Com os dois bispos, abrir a posição ajuda. As linhas livres favorecem quem os tem. | 82 |
| `PLANO.bispos.3` | Ficar com o par de bispos costuma valer um pouco mais que o par de cavalos. | 75 |
| `PLANO.setima.1` | Torre na sétima fileira ataca os peões que ficaram em casa e aperta o rei. | 74 |
| `PLANO.setima.2` | A sétima fileira é território ótimo para a torre. Ali ela incomoda tudo. | 72 |
| `PLANO.setima.3` | Torre na sétima: os peões do outro lado ficam presos à defesa e o rei tem pouco espaço. | 87 |
| `PLANO.isolado.1` | O peão ficou [[peão isolado]]: nenhum peão vizinho o protege, então só peça pode defendê-lo. | 88 |
| `PLANO.isolado.2` | Peão isolado é alvo. Quem o ataca prende as peças de quem defende. | 66 |
| `PLANO.reiexposto.1` | O escudo de peões do rei se abriu. Peças atacando por ali ficam bem mais fortes. | 80 |
| `PLANO.reiexposto.2` | Rei sem peões na frente é rei em risco. Quem ataca ganha tempo e linhas. | 72 |
| `PLANO.reiexposto.3` | Quando o escudo some, o rei fica exposto. Esse é o momento de trazer mais peças. | 80 |
| `PLANO.casafraca.1` | Uma casa fraca perto do rei: nenhum peão adversário a protege mais. Peça ali incomoda muito. | 92 |
| `PLANO.casafraca.2` | Casa fraca é uma casa que nenhum peão do outro lado alcança mais. Uma peça sua ali pesa. | 88 |
| `PLANO.passado.1` | Isso criou um [[peão passado]]: nenhum peão adversário o barra. No final ele vale ouro. | 83 |
| `PLANO.passado.2` | Peão passado é um trunfo. Proteja e empurre quando o caminho estiver livre. | 75 |
| `PLANO.passado.3` | Agora existe um peão que só peça consegue parar. Um plano claro para o final. | 77 |
| `PLANO.avanca.1` | O peão passado chegou perto da coroação. Quem defende precisa se preocupar com ele. | 83 |
| `PLANO.avanca.2` | Peão avançado cria ameaça por si só: a peça adversária fica presa a parar a coroação. | 85 |
| `PLANO.avanca.3` | Quanto mais perto de coroar, mais o peão passado pesa. Mantenha ele protegido. | 78 |
| `PLANO.coroa.1` | Peão coroado! A dama nova muda o jogo de vez. | 45 |
| `PLANO.coroa.2` | Promoção. Um peão que chega ao fim do tabuleiro vira peça, e essa foi a dama. | 77 |
| `PLANO.coroa.3` | Coroação feita. Toda a partida levava a este plano: peão passado empurrado até o fim. | 85 |
| `PLANO.reiativo.1` | No final o rei vira peça de ataque. Traga ele para o centro e perto dos peões. | 78 |
| `PLANO.reiativo.2` | Com poucas peças, o rei deixa de correr perigo e passa a ajudar. Esse lance o ativa. | 84 |
| `PLANO.reiativo.3` | Rei ativo vale uma peça nos finais. Bom lugar para ele. | 55 |
| `PLANO.oposicao.1` | A oposição: os reis ficam frente a frente e quem precisa mover cede espaço ao outro. | 84 |
| `PLANO.oposicao.2` | Tomar a oposição ajuda quem tem peão: o rei adversário não consegue passar. | 75 |
| `PLANO.quadrado.1` | A regra do quadrado diz se o rei alcança o peão. Imagine o quadrado até a última fileira. | 89 |
| `PLANO.quadrado.2` | Se o rei adversário não entra no quadrado do peão, o peão coroa sem ajuda. | 74 |
| `PLANO.reifrente.1` | Rei na frente do próprio peão abre caminho e atrapalha o rei adversário. | 72 |
| `PLANO.reifrente.2` | O rei na frente do peão decide muitos finais. Aqui ele está bem colocado. | 73 |
| `PLANO.peaotorre.1` | Peão de torre é traiçoeiro: se o rei de quem defende chega ao canto, o final costuma empatar. | 93 |
| `PLANO.lucena.1` | É a ponte da [[posição de Lucena]]: com peão na sétima e o rei na frente, a torre faz a ponte e protege dos xeques. | 111 |
| `PLANO.philidor.1` | É a defesa de Philidor: a torre fica na terceira fileira e o defensor busca o empate. | 85 |

#### `ROQUE` · Roque

| Id | Texto falado | Car. |
|---|---|---:|
| `ROQUE.eu.1` | Bom [[roque]]: o rei sai do centro e a torre entra no jogo. Dois ganhos de uma vez. | 79 |
| `ROQUE.eu.2` | Rei seguro e torre em jogo. Roque feito na hora certa. | 54 |
| `ROQUE.eu.3` | Esse roque protege seu rei e liga as torres. Ótimo para quem quer jogar sem susto. | 82 |
| `ROQUE.ele.1` | Eu fiz o roque: rei protegido e torre ativa. Agora meu jogo no centro fica mais fácil. | 86 |
| `ROQUE.ele.2` | Roque meu. Isso tira o meu rei da linha de fogo e mostra onde posso atacar. | 75 |

#### `TROCA` · Trocas

| Id | Texto falado | Car. |
|---|---|---:|
| `TROCA.frente.1` | Quem está na frente ganha com trocas: com menos peças, quem está atrás tem menos recursos. | 90 |
| `TROCA.frente.2` | Boa hora de trocar. A vantagem pesa mais quando o tabuleiro esvazia. | 68 |
| `TROCA.frente.3` | Troca de peças ajuda quem lidera. Simplifique e mantenha o controle. | 68 |
| `TROCA.atras.1` | Quem está atrás deve evitar muitas trocas. Mantenha as peças para criar problemas. | 82 |
| `TROCA.atras.2` | Cuidado com trocar demais quando a posição está pior. Procure complicar. | 72 |
| `TROCA.atras.3` | Troca nem sempre ajuda: quem está atrás precisa de peças para atacar de novo. | 77 |
| `TROCA.igual.1` | Troca equilibrada. O que importa agora é como ficou a estrutura dos peões. | 74 |
| `TROCA.igual.2` | Trocaram peças parecidas. Veja qual lado ficou com a posição mais ativa. | 72 |
| `TROCA.igual.3` | Depois de uma troca, confira o que mudou: quem ganhou espaço, quem ficou com a coluna aberta. | 93 |
| `TROCA.damas.1` | As damas saíram. Sem elas o rei fica menos exposto, e a técnica pesa mais. | 74 |
| `TROCA.damas.2` | Troca de damas muda o jogo: finais e estrutura passam a mandar. | 63 |
| `TROCA.damas.3` | Sem as damas, o plano é outro: ative o rei e procure peões fracos. | 66 |

#### `ABERTURA` · Abertura

| Id | Texto falado | Car. |
|---|---|---:|
| `ABERTURA.livro.1` | Essa linha é uma abertura conhecida. Mais que decorar, vale entender a ideia de cada lance. | 91 |
| `ABERTURA.livro.2` | Você está na teoria. Quando um lance tem nome, existe uma razão por trás. | 73 |
| `ABERTURA.livro.3` | Abertura com nome, com muito jogo atrás. Foque no centro, nas peças e no roque. | 79 |
| `ABERTURA.saiu.1` | A partir daqui saímos da teoria. Jogue pelas ideias: centro, peças e rei seguro. | 80 |
| `ABERTURA.saiu.2` | Fora do livro agora. Sem decorar, o que ajuda é desenvolver e proteger o rei. | 77 |
| `ABERTURA.saiu.3` | A teoria acabou. Faça perguntas simples: qual peça minha ainda não jogou? | 73 |

#### `NOME` · Famílias de abertura (nome e ideia, sem casas) — uma fala por família

| Id | Texto falado | Car. |
|---|---|---:|
| `NOME.01` | Essa é a Abertura Italiana: as brancas miram o ponto fraco do roque preto e preparam o centro. | 94 |
| `NOME.02` | Esse é o Ruy Lopez: pressão sobre o cavalo que defende o peão central, uma abertura clássica. | 93 |
| `NOME.03` | Essa é a Defesa Siciliana: as pretas trocam o peão lateral por um central e jogam pela coluna aberta. | 101 |
| `NOME.04` | Essa é a Defesa Francesa: as pretas fecham o centro e depois atacam a base da cadeia de peões. | 94 |
| `NOME.05` | Esse é o Gambito da Dama Recusado: as pretas seguram o centro com firmeza e desenvolvem sem pressa. | 99 |
| `NOME.06` | Essa é a Abertura Inglesa: as brancas controlam o centro de longe, com o peão da ala da dama. | 93 |
| `NOME.07` | Esse é o Gambito do Rei Aceito: as brancas oferecem um peão para abrir linhas contra o rei. | 91 |
| `NOME.08` | Essa é a Defesa Índia do Rei: as pretas deixam o centro para as brancas e atacam por trás depois. | 97 |
| `NOME.09` | Essa é a Caro-Kann: uma defesa sólida que prepara o centro sem prender o bispo. | 79 |
| `NOME.10` | Essa é a Nimzo-Índia: as pretas prendem o cavalo para controlar o centro sem ocupá-lo com peões. | 96 |
| `NOME.11` | Essa é a Semi-Eslava: as pretas montam uma estrutura firme no centro e preparam um contra-ataque. | 97 |
| `NOME.12` | Essa é a Defesa Holandesa: as pretas lutam pelo controle de uma casa central com o peão do flanco. | 98 |
| `NOME.13` | Essa é a Benoni: as pretas aceitam uma estrutura desigual em troca de jogo ativo nas colunas laterais. | 102 |
| `NOME.14` | Esse é o Gambito da Dama Aceito: as pretas aceitam o peão e devolvem o material para ganhar o centro. | 101 |
| `NOME.15` | Essa é a Grünfeld: as pretas deixam as brancas ocuparem o centro e depois o atacam com as peças. | 96 |
| `NOME.16` | Essa é a Índia da Dama: as pretas controlam o centro com o bispo na grande diagonal. | 84 |
| `NOME.17` | Essa é a Defesa Alekhine: as pretas provocam o avanço dos peões brancos para atacá-los depois. | 94 |
| `NOME.18` | Essa é a Abertura Escocesa: as brancas abrem o centro cedo para jogar com as peças ativas. | 90 |
| `NOME.19` | Esse é o Gambito do Rei Recusado: as pretas não aceitam o peão e jogam pelo centro. | 83 |
| `NOME.20` | Essa é a Defesa Eslava: as pretas sustentam o centro com peões e mantêm o bispo livre. | 86 |
| `NOME.21` | Essa é a Defesa Petrov: as pretas respondem com simetria e contra-atacam o peão central. | 88 |
| `NOME.22` | Esse é o Jogo dos Quatro Cavalos: desenvolvimento simples, sem pressa de abrir o centro. | 88 |
| `NOME.23` | Essa é a Abertura Zukertort: desenvolvimento flexível, sem comprometer a estrutura de peões cedo. | 97 |
| `NOME.24` | Essa é a Defesa Escandinava: as pretas desafiam o peão central logo no começo, com a dama em jogo cedo. | 103 |
| `NOME.25` | Essa é a Defesa Philidor: as pretas sustentam o centro com solidez e abrem mão de espaço. | 89 |
| `NOME.26` | Essa é a Abertura Réti: as brancas controlam o centro com peças, sem ocupá-lo com peões. | 88 |
| `NOME.27` | Essa é a Abertura de Viena: as brancas desenvolvem o cavalo e preparam o avanço do peão do bispo. | 97 |
| `NOME.28` | Essa é a Abertura do Bispo: desenvolvimento rápido, mirando o ponto fraco do roque. | 83 |
| `NOME.29` | Essa é a Defesa Pirc: as pretas deixam as brancas ocuparem o centro e depois o atacam. | 86 |
| `NOME.30` | Essa é a Abertura Catalã: o bispo fica na grande diagonal, pressionando o centro e a ala da dama. | 97 |
| `NOME.31` | Essa é a Abertura Bird: as brancas controlam uma casa central com o peão do flanco do rei. | 90 |
| `NOME.32` | Essa é a Defesa Tarrasch: as pretas aceitam um peão isolado em troca de atividade das peças. | 92 |
| `NOME.33` | Esse é o Ataque Trompowsky: as brancas atacam o cavalo cedo com o bispo, sem esperar a abertura. | 96 |
| `NOME.34` | Esse é o Ataque da Torre: um esquema sólido com o bispo fora da cadeia de peões. | 80 |
| `NOME.35` | Essa é a Abertura Ponziani: as brancas preparam o avanço do peão da dama com um peão de apoio. | 94 |
| `NOME.36` | Esse é o Jogo do Centro: as brancas abrem o centro cedo e trazem a dama para o jogo. | 84 |
| `NOME.37` | Esse é o Sistema Londres: um esquema sólido, com o bispo fora da cadeia de peões e jogo tranquilo. | 98 |
| `NOME.38` | Essa é a Abertura do Peão da Dama: as brancas ocupam o centro com um peão e desenvolvem com calma. | 98 |
| `NOME.39` | Essa é a Abertura do Rei Cavalo: as brancas desenvolvem o cavalo e atacam o peão central das pretas. | 100 |

#### `FASE` · Mudança de fase e estado da partida

| Id | Texto falado | Car. |
|---|---|---:|
| `FASE.meio.1` | A abertura passou. No meio-jogo, procure o plano: qual peça sua está pior? Melhore ela. | 87 |
| `FASE.meio.2` | Meio-jogo: agora a pergunta é onde atacar. Olhe o rei, as colunas e os peões fracos. | 84 |
| `FASE.meio.3` | Entramos no meio-jogo. Táticas aparecem: procure xeques, capturas e ameaças. | 76 |
| `FASE.final.1` | Poucas peças no tabuleiro: é o final. O rei vira peça de ataque. | 64 |
| `FASE.final.2` | No final, cada peão conta. Procure o peão passado e ative o rei. | 64 |
| `FASE.final.3` | Fase de final. Menos peças, menos perigo de mate e mais técnica. | 64 |
| `ESTADO.melhor.1` | Você está melhor agora. Evite pressa: troque peças e mantenha o rei seguro. | 75 |
| `ESTADO.melhor.2` | Posição boa para você. Procure o caminho mais simples para converter. | 69 |
| `ESTADO.melhor.3` | Você ficou na frente. Calma: vantagem se transforma com paciência. | 66 |
| `ESTADO.pior.1` | A posição ficou difícil, mas ainda há jogo. Procure xeques e ameaças para complicar. | 84 |
| `ESTADO.pior.2` | Está mais complicado agora. Defenda com atenção e espere uma chance. | 68 |
| `ESTADO.pior.3` | O jogo apertou. Respire, proteja o que está solto e crie problemas para mim. | 76 |
| `ESTADO.pior.4` | Calma, ainda não acabou. Quem defende bem costuma ganhar chances. | 65 |
| `ESTADO.virada_boa.1` | A partida virou a seu favor. Continue com calma para não devolver. | 66 |
| `ESTADO.virada_boa.2` | Virou! Agora a vantagem é sua. Evite riscos. | 44 |
| `ESTADO.virada_boa.3` | Boa virada. Agora cuidado com as minhas ameaças. | 48 |
| `ESTADO.virada_ruim.1` | O jogo virou para o meu lado, mas você ainda pode lutar. Defenda com calma. | 75 |
| `ESTADO.virada_ruim.2` | A vantagem passou para mim. Respire e proteja as peças soltas. | 62 |
| `ESTADO.virada_ruim.3` | A posição mudou de dono. Ainda dá para lutar: procure xeques e ameaças. | 71 |
| `ESTADO.gangorra.1` | Partida de gangorra: os dois erram e acertam. Calcule dois lances antes de mover. | 81 |
| `ESTADO.gangorra.2` | O jogo está oscilando. Nesses momentos, quem confere as defesas a cada lance sai na frente. | 91 |
| `ESTADO.converter.1` | Vantagem grande. Troque peças, proteja o rei e empurre o peão passado. | 70 |
| `ESTADO.converter.2` | Hora de converter: simplifique e evite complicações. Cada troca ajuda. | 70 |
| `ESTADO.converter.3` | A vantagem é grande. Jogue lances seguros, um de cada vez. | 58 |
| `DICA_FASE.abertura.1` | Na abertura, três coisas: controlar o centro, tirar as peças menores e fazer o roque. | 85 |
| `DICA_FASE.abertura.2` | Peça em jogo vale mais que peça parada. Cavalos e bispos primeiro, dama depois. | 79 |
| `DICA_FASE.abertura.3` | Evite mexer a mesma peça duas vezes na abertura sem motivo. Cada lance deve trazer uma peça nova. | 97 |
| `DICA_FASE.meio.1` | No meio-jogo, escolha um plano: onde estão as fraquezas do outro lado? Aponte as peças para lá. | 95 |
| `DICA_FASE.meio.2` | Antes de mover, faça três perguntas: o que eu ameaço, o que está solto, qual peça está pior. | 92 |
| `DICA_FASE.meio.3` | Peça ativa vale mais que peça parada. Qual das suas está pior colocada? | 71 |
| `DICA_FASE.meio.4` | Procure colunas abertas e casas fracas. É assim que o meio-jogo se ganha. | 73 |
| `DICA_FASE.final.1` | No final, empurre o peão passado com o rei por perto. | 53 |
| `DICA_FASE.final.2` | Traga o rei para o jogo: no final ele é uma peça forte. | 55 |
| `DICA_FASE.final.3` | Final: conte os lances até a coroação, os seus e os meus. Quem chega primeiro decide. | 85 |

#### `FIM` · Fim de partida

| Id | Texto falado | Car. |
|---|---|---:|
| `FIM.vitoria_mate.1` | Xeque-mate, vitória sua. Quando quiser, a gente revê os lances decisivos. | 73 |
| `FIM.vitoria_mate.2` | Mate dado e partida ganha. Parabéns, foi bem jogado. | 52 |
| `FIM.vitoria_mate.3` | Vitória! A revisão mostra onde você acertou e como repetir. | 59 |
| `FIM.vitoria_mate.4` | Boa partida. Você chegou ao mate com um plano. Vale rever o caminho. | 68 |
| `FIM.vitoria.1` | Vitória sua. Depois dê uma olhada na revisão: ela mostra o que funcionou. | 73 |
| `FIM.vitoria.2` | Partida ganha. Quando quiser, revejo os lances decisivos com você. | 66 |
| `FIM.vitoria.3` | Você venceu. Bom plano, boa calma. | 34 |
| `FIM.derrota_mate.1` | Essa foi minha, mas teve lance bom seu. Vamos rever onde a partida virou? | 73 |
| `FIM.derrota_mate.2` | Xeque-mate meu. Perder ensina: a revisão mostra o ponto em que dá para melhorar. | 80 |
| `FIM.derrota_mate.3` | Não foi hoje. Vamos ver juntos o lance que decidiu? | 51 |
| `FIM.derrota_mate.4` | Partida difícil. Quer rever os lances-chave e achar o que ajuda na próxima? | 75 |
| `FIM.derrota.1` | Essa ficou comigo. Dá para aprender bastante: vamos rever os lances-chave? | 74 |
| `FIM.derrota.2` | Perdemos essa. Respire e vamos à revisão: sempre sai uma lição. | 63 |
| `FIM.derrota.3` | Dessa vez não deu. Reveja o lance que mudou o jogo e tente de novo. | 67 |
| `FIM.empate.1` | Empate. Nenhum dos dois deu vantagem fácil, e isso já diz muito do seu jogo. | 76 |
| `FIM.empate.2` | Partida empatada. Boa defesa. Na revisão vemos se dava para ir além. | 68 |
| `FIM.empate.3` | Pontos divididos. Quando quiser, a revisão mostra onde estava a chance. | 71 |
| `FIM.afogamento.1` | Afogado: o rei não está em xeque, mas não tem lance. Empate. Fique de olho nisso quando estiver na frente. | 106 |

#### `REVISAO` · Revisão (resultado, cena, porquê e lição; cada parte é uma fala inteira)

| Id | Texto falado | Car. |
|---|---|---:|
| `REV.resultado.vit.1` | Você venceu. Vamos ver os lances que decidiram, começando pelo seu melhor. | 74 |
| `REV.resultado.vit.2` | Vitória sua. Antes de comemorar, veja o que funcionou, para repetir na próxima. | 79 |
| `REV.resultado.der.1` | Essa foi minha, mas dá para aprender muito. Vamos pelos lances que mudaram o jogo. | 82 |
| `REV.resultado.der.2` | Perder faz parte. A revisão mostra onde a posição virou e como evitar. | 70 |
| `REV.resultado.emp.1` | Empate. Vamos ver os momentos em que dava para ir além. | 55 |
| `REV.resultado.emp.2` | Partida equilibrada. Os lances-chave mostram onde estava o desequilíbrio. | 73 |
| `REV.cena.ganho.1` | Aqui você foi bem: esse lance subiu muito a sua chance. | 55 |
| `REV.cena.ganho.2` | Esse foi o seu melhor momento. Veja o que o lance fez pela posição. | 67 |
| `REV.cena.ganho.3` | Boa jogada. Olhe o que ela criou. | 33 |
| `REV.cena.perdido.1` | Aqui havia uma jogada melhor, e ela pedia olhar o que estava na mesa. | 69 |
| `REV.cena.perdido.2` | Esse é um lance-chave: existia uma oportunidade que passou. | 59 |
| `REV.cena.perdido.3` | A posição oferecia mais. Vamos ver o que era. | 45 |
| `REV.cena.custou.4` (pendente de áudio, lote 5; substitui `.1`) | Esse lance custou caro. A seta mostra o que era melhor. | 55 |
| `REV.cena.custou.2` | Foi aqui que a partida mudou contra você. Veja o lance que seguraria a posição. | 79 |
| `REV.cena.custou.3` | Um lance pesado. O melhor era outro, e a revisão mostra por quê. | 64 |
| `REV.cena.deslize.1` | Aqui eu escorreguei, e você ganhou terreno. | 43 |
| `REV.cena.deslize.2` | Eu errei nesse lance. Veja o que deixei para você. | 50 |
| `REV.cena.deslize.3` | Um lance fraco meu abriu a porta. Vamos ver como aproveitar. | 60 |
| `REV.cena.forte.1` | Aqui eu joguei bem. Vale entender a ideia para reconhecer da próxima vez. | 73 |
| `REV.cena.forte.2` | Um bom lance meu. Veja o que passei a ameaçar. | 46 |
| `REV.cena.forte.3` | Esse foi um lance forte meu. A ideia aparece em muitas partidas. | 64 |
| `REV.cena.pior.1` | A posição piorou aqui. Vamos ver o que o lance melhor fazia. | 60 |
| `REV.cena.pior.2` | Esse lance deixou a posição mais difícil. Compare com a alternativa. | 68 |
| `REV.porque.captura.1` | O melhor lance levava uma peça de graça. Peça sem defesa é material parado na mesa. | 83 |
| `REV.porque.captura.2` | O lance melhor capturava material sem risco. Procure sempre o que está sem defesa. | 82 |
| `REV.porque.mate.1` | O melhor lance dava xeque-mate ou preparava o mate. Os xeques são o primeiro lugar para olhar. | 94 |
| `REV.porque.mate.2` | Havia um caminho para o mate. Em posições abertas, conte todos os xeques. | 73 |
| `REV.porque.garfo.1` | O melhor lance atacava duas peças de uma vez, um [[garfo]]. Ele salvava uma só. | 75 |
| `REV.porque.garfo.2` | A ideia era um garfo: uma peça mirando duas. Procure essas duplas na mesma linha. | 81 |
| `REV.porque.cravada.1` | O melhor lance prendia uma peça com uma [[cravada]]. Peça presa vira alvo. | 70 |
| `REV.porque.cravada.2` | A ideia era uma cravada: a peça da frente não podia sair sem custo. | 67 |
| `REV.porque.espeto.1` | O melhor lance fazia um [[espeto]]: a peça valiosa sai e a de trás cai. | 67 |
| `REV.porque.espeto.2` | A ideia era um espeto, o contrário da cravada. A peça forte é forçada a sair. | 77 |
| `REV.porque.descoberto.1` | O melhor lance era um [[ataque descoberto]]: mexer uma peça e liberar outra. | 72 |
| `REV.porque.descoberto.2` | A ideia era abrir a linha de uma peça de trás. Duas ameaças num lance só. | 73 |
| `REV.porque.solta.1` | O lance jogado deixava uma peça sem defesa. O melhor mantinha tudo protegido. | 77 |
| `REV.porque.solta.2` | A peça ficou solta, e é o primeiro tipo de erro a eliminar. O melhor lance a protegia. | 86 |
| `REV.porque.ameaca.1` | O melhor lance criava uma ameaça e forçava a resposta. Iniciativa vale ouro. | 76 |
| `REV.porque.ameaca.2` | A ideia era ameaçar algo: quem ameaça decide o ritmo. | 53 |
| `REV.porque.defende.1` | O melhor lance defendia o que estava em perigo. Primeiro proteger, depois atacar. | 81 |
| `REV.porque.defende.2` | A peça atacada precisava de ajuda. O melhor lance a protegia. | 61 |
| `REV.porque.desenvolve.1` | O melhor lance colocava uma peça nova no jogo. Peça parada não ajuda. | 69 |
| `REV.porque.desenvolve.2` | A ideia era desenvolver: quanto antes as peças entram, melhor. | 62 |
| `REV.porque.centro.1` | O melhor lance disputava o centro. Dali as peças alcançam os dois lados. | 72 |
| `REV.porque.centro.2` | A ideia era o controle do centro. Quem manda no meio joga com mais folga. | 73 |
| `REV.porque.rei.1` | O melhor lance cuidava do rei: segurança antes de aventura. | 59 |
| `REV.porque.rei.2` | O rei precisava de proteção. O melhor lance dava isso. | 54 |
| `REV.porque.coluna.1` | O melhor lance punha a torre numa coluna aberta, onde ela é mais forte. | 71 |
| `REV.porque.coluna.2` | A ideia era usar a coluna aberta. Torre ativa vale mais que torre no canto. | 75 |
| `REV.porque.passado.1` | O melhor lance empurrava o peão passado. Peão livre é trunfo no final. | 70 |
| `REV.porque.passado.2` | A ideia era avançar o peão passado, apoiado pelo rei. | 53 |
| `REV.porque.troca.1` | O melhor lance trocava peças. Quem está na frente ganha quando o tabuleiro esvazia. | 83 |
| `REV.porque.troca.2` | A ideia era simplificar com uma troca. Menos peças, menos risco. | 64 |
| `REV.porque.atividade.1` | O melhor lance deixava uma peça mais ativa. Em posição parecida, ganha quem tem peças mais ativas. | 98 |
| `REV.porque.atividade.2` | O lance melhor melhorava a peça mais parada. Esse costuma ser o plano certo. | 76 |
| `REV.porque.unica.1` | Era o único lance que segurava a posição. Em momentos assim, só uma defesa funciona. | 84 |
| `REV.porque.unica.2` | Aqui havia só uma boa defesa. Achar lances únicos é treino de cálculo. | 70 |
| `REV.porque.mate1.1` | Tinha mate em um. Cheque sempre os xeques antes de qualquer plano. | 66 |
| `REV.porque.mate2.1` | Tinha mate em dois. Primeiro o xeque, depois a rede que fecha as saídas. | 72 |
| `REV.porque.mate3.1` | Existia um mate em três. Calcule os xeques até o fim. | 53 |
| `REV.porque.geral.1` | O melhor lance fazia mais pelas peças e pela segurança do rei. A diferença era pequena, mas contou. | 99 |
| `REV.porque.geral.2` | Os dois lances parecem parecidos, mas o melhor deixava a posição mais firme. | 76 |
| `REV.plano.1` | O plano da posição era melhorar a peça mais parada e manter o rei seguro. | 73 |
| `REV.plano.2` | O plano pedido era atacar o ponto fraco do outro lado com as peças em jogo. | 75 |
| `REV.plano.3` | O plano era simples: proteger o que estava solto e só depois atacar. | 68 |
| `REV.plano.4` | Aqui o plano era trocar as minhas peças que mais incomodavam. | 61 |
| `REV.plano.5` | O plano era usar a coluna que se abriu para a torre. | 52 |
| `REV.plano.6` | O plano era empurrar o peão passado com apoio do rei. | 53 |
| `REV.licao.1` | Para levar daqui: antes de mover, confira quem defende o quê. | 61 |
| `REV.licao.2` | Para levar daqui: procure primeiro xeques, depois capturas, depois ameaças. | 75 |
| `REV.licao.3` | Para levar daqui: uma peça parada é uma peça a melhorar. | 56 |
| `REV.licao.4` | Para levar daqui: olhe a minha resposta antes de mover, não só o seu plano. | 75 |
| `REV.licao.5` | Para levar daqui: no final, o rei é peça de ataque. | 51 |
| `REV.licao.6` | Para levar daqui: quando estiver na frente, simplifique. | 56 |
| `REV.licao.7` | Para levar daqui: quando estiver atrás, procure ameaças e não troque à toa. | 75 |
| `REV.licao.8` | Para levar daqui: todo lance tem uma razão. Diga a sua antes de jogar. | 70 |
| `REV.licao.9` | Para levar daqui: o centro é o coração do tabuleiro. | 52 |
| `REV.licao.10` | Para levar daqui: segurança do rei primeiro, aventura depois. | 61 |
| `REV.licao.11` | Para levar daqui: cada tática tem desenho. Reconheça o garfo, a cravada, o espeto. | 82 |
| `REV.licao.12` | Para levar daqui: calma e conta dos lances do outro lado valem mais que pressa. | 79 |
| `REV.foco.pecasolta.1` | Para a próxima, o foco é peça solta: antes de mover, confira as defesas. | 72 |
| `REV.foco.garfo.1` | Para a próxima, o foco é garfo: procure peças minhas na mesma mira. | 67 |
| `REV.foco.abertura.1` | Para a próxima, o foco é a abertura: centro, peças e roque. | 59 |
| `REV.foco.final.1` | Para a próxima, o foco é o final: rei ativo e peão passado. | 59 |
| `REV.foco.calculo.1` | Para a próxima, o foco é calcular: xeques, capturas e ameaças, nessa ordem. | 75 |
| `REV.foco.geral.1` | Para a próxima, o foco é jogar com calma e conferir a defesa a cada lance. | 74 |

---

## Anexo B: bordões (12 por tutor)

Clipes curtos tocados antes de 1 em cada 3 falas, combinando com o evento (seção 7.2). Rascunho para o UX Writer e para a aprovação do Tássio; o tema de cada andar vem do mapa (`briefs/curriculo-12-tutores.md`).

| Tutor | Tema | Acerto | Alerta | Calma | Car. |
|---|---|---|---|---|---:|
| Sarah (andar 1) | Gatos, rua, sol | Miau, olha só. · Pulo certeiro. · Ronrom de aprovação. · Esse foi de gata esperta. | Orelha em pé. · Bigode atento. · Cuidado com a pata. · Gato no telhado, olha. | Calma, um passo de cada vez. · Sem pressa, a gente pensa. · Respire fundo, a gente resolve. · Gato cai de pé, você também. | 254 |
| Raffi (2) | Praia, caranguejos arqueiros | Flecha certeira. · Alvo acertado. · Boa pescaria. · Mira firme. | Olha a onda chegando. · Pinça pronta. · Alvo à vista, cuidado. · Maré mudou. | Maré baixa, respire. · Passo de lado também chega. · Areia fofa, passo firme. · A onda volta. | 205 |
| Carol (3) | Laboratório, química | Reação perfeita. · Mistura certa. · Resultado ótimo. · Hipótese confirmada. | Cuidado com a mistura. · Reação instável. · Atenção ao experimento. · Perigo de explosão. | Equilíbrio químico, calma. · Refaça o experimento. · Todo erro vira dado. · Respire, anote e tente de novo. | 244 |
| Roberto (4) | Ginásio, jogos de luta | Golpe limpo. · Ponto para você. · Combo bonito. · Esquiva perfeita. | Guarda alta. · Atenção ao contra-ataque. · Olha o gancho. · Cuidado com o canto do ringue. | Respire, próximo round. · Levantou, tá valendo. · Volte para o centro do ringue. · Gongo, recomece. | 229 |
| Lygia (5) | Estádio, futebol | Lance de craque. · Passe certeiro. · Gol à vista. · Jogada ensaiada. | Marcação cerrada. · Olha o contra-ataque. · Cuidado com a linha. · Defesa atenta. | Segundo tempo é longo. · Recupere a posse, calma. · Respire, dá para virar. · Jogo é jogo. | 212 |
| Vitor (6) | Mirante, drones | Voo estável. · Rota perfeita. · Pouso suave. · Câmera na posição. | Radar apitando. · Cuidado com o vento. · Obstáculo à frente. · Sinal fraco, atenção. | Reestabilizando. · Ajuste de rota. · Calma, sem pânico no controle. · Bateria ainda tem carga. | 216 |
| Kamila (7) | Biologia | Adaptou bem. · Boa seleção natural. · Simbiose perfeita. · Instinto aguçado. | Predador à vista. · Cadeia alimentar em risco. · Cuidado, camuflagem. · Ecossistema instável. | Todo organismo se adapta. · Evolução leva tempo. · Respire, o ambiente muda. · Sobrevive quem se adapta. | 246 |
| Laura (8) | Dança e coletivo | No ritmo. · Passo bonito. · Coreografia certa. · Bis. | Cuidado com o compasso. · Olha o tropeço. · Atenção ao par. · Fora do tempo. | Respire e retome o ritmo. · Ensaio também é dança. · Um passo atrás, dois à frente. · Recomeçamos no compasso. | 212 |
| Thiele (9) | Cachorros | Bom garoto. · Faro apurado. · Osso garantido. · Rabo abanando. | Alerta de latido. · Olha o rastro. · Cuidado com o portão. · Orelha em pé. | Respire, passeio tranquilo. · Quem cai levanta e sacode. · Calma, a gente volta ao rastro. · Todo cão tem seu dia. | 223 |
| Igor (10) | Aventura, exploração | Tesouro encontrado. · Missão cumprida. · Chave certa. · Caminho aberto. | Cuidado, armadilha. · Escudo erguido. · Porta suspeita. · Monstro à vista. | Todo herói recomeça. · Salvo no último checkpoint. · Respire, o mapa ainda guia. · Ainda tem vida para gastar. | 228 |
| Raphael (11) | Robôs e inteligências | Cálculo concluído. · Sequência validada. · Resultado ótimo. · Lógica limpa. | Alerta do sistema. · Erro detectado. · Ameaça identificada. · Sistema sob pressão. | Reiniciando com calma. · Atualizando a estratégia. · Falha corrigida, siga em frente. · Processando alternativas. | 243 |
| Fabiano (12) | Estratégia e guerra | Manobra limpa. · Posição tomada. · Avanço seguro. · Vitória tática. | Flanco desguarnecido. · Atenção ao cerco. · Linha de frente em risco. · Reforço necessário. | Retirada também é estratégia. · Reagrupar e seguir. · A guerra não acaba num lance. · Respire e reorganize. | 238 |
| Phael (coach) | Amigo nerd, BH | Boa ideia. · Pô, esse eu curti. · Show. · Tá massa. | Ih, olha só. · Opa, cuidado. · Respira e olha. · Peraí, confere. | Calma, a gente chega lá. · Beleza, vamo ver. · Escorreguei feio também. · Tranquilo, é só ver o que rolou. | 194 |

---

## Anexo C: como as partidas foram rodadas

- **Partidas:** exportadas pela API pública do Lichess (partidas do bot `maia1`, termos CC0). Ids: `L97oJWw4`, `RTKlY8qY`, `48pqG1UH`. O jogador é o lado que não é o bot. Nenhum nome de jogador entra neste documento.
- **"Hoje":** um teste JVM **descartável** (não está neste PR) que, para cada lance, chama o código de produção: `AnalysisQueue` + `MoveClassifier` (com um adaptador UCI para o Stockfish 17.1, 350 ms, 3 linhas) → `InsightBuilder.build` → `CoachDirector` (configurado como o app: `teachMode=ALWAYS`, `frequency=NORMAL`, `opinions=true` só para a Sarah) → `TemplateWriter` com o banco real de `coach/<id>/pt-BR.json` e `OpeningIdeaWriter`, `BasicCoachWriter` como queda. Também `KeyMomentPicker` e `PostGameSummary` para a revisão. Não passa pelo `TrainingFacade` (portanto não inclui `teachAllowed`, descarte da `SpeechQueue` nem o botão de ameaça).
- **"Proposto":** um script que aplica as regras das seções 2 e 3 sobre a mesma saída (qualidade, avaliação, conceitos, material, ameaça via `ThreatFinder`, melhor lance e motivo do melhor lance) e escolhe falas do Anexo A em rodízio. **Não há código de produção ainda**: a simulação prova que as regras são implementáveis com os dados que o app já tem e dá os números da seção 1.3.
- **Limites:** 3 partidas contra um bot, 1 jogador cada; Stockfish de desktop; os bordões entram a cada 3ª fala por regra fixa na simulação; a escolha do porquê na revisão usa o motivo do detector sem a confirmação na PV (que é parte do I1). O texto do catálogo é rascunho.
- **Reproduzir:** a ferramenta de laboratório (I13) guarda o teste, as 3 partidas e as análises.
