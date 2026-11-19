# Variantes das aberturas — relatório de investigação (#485)

Refs #485. Só relatório e script de análise; nenhum código de produto mudou.

## 1. Resumo

- **Fonte de nomes/PGN/ECO:** `lichess-org/chess-openings` (CC0), o mesmo commit já fixado no repo (`3ba6b20…`, que ainda é o `master`). Por âncora de ficha, os 47 escopos juntam **2.681 entradas** do TSV, **889 variantes de 1º nível** e **2.009 de 2º nível** (escopos de fichas aninhadas se sobrepõem: Evans e Dois Cavalos estão dentro da Italiana, por exemplo).
- **Popularidade por faixa de Elo:** o *explorer* da Lichess devolve **HTTP 401** sem token, então **não foi usado**. No lugar entrou o **dump mensal de partidas da Lichess (CC0)**: os primeiros 600 MB de `lichess_db_standard_rated_2026-09` = **1.831.445 partidas** (<1200: 252 mil · 1200–1599: 558 mil · 1600–1999: 689 mil · 2000+: 332 mil). Dá para refazer com mais volume (seção 8).
- **O que existe hoje:** 47 fichas com 31 variações e 48 pacotes com 82 linhas (865 lances, 436 porquês). As linhas são, na prática, 1 principal + 1–3 extras por abertura. Só **37 das 231 variantes do corte proposto** já são tocadas por alguma linha existente.
- **Corte proposto:** variantes de 1º nível com **≥2%** das partidas da abertura na faixa de Elo do tutor, **máx. 8, mín. 3** por abertura → **231 variantes** (média ≈5 por abertura), das quais **194 a produzir** (11 delas "por lances", sem nome no Lichess). Com a linha principal, isso cobre **≈91% das partidas** (ponderado por partidas).
- **Volume:** ≈**231 linhas, ≈3.760 lances no total, ≈2.670 lances novos (≈1.340 porquês do aluno)**; hoje são 865 lances e 436 porquês. Em bytes: ≈2,6 KB/linha ⇒ **≈0,6 MB** a mais no R2 (hoje 211 KB nos 48 pacotes).
- **Plano:** lote 0 (motor, formato, ferramenta, renomear "Desenvolvimento típico") + 6 lotes de conteúdo por família (53 / 20 / 28 / 25 / 49 / 19 linhas), cada um com `PackClaimCheck` e o motor como portão.
- **"Desenvolvimento típico" não é variante:** aparece em **10 fichas** (`fichas.json`) e **9 pacotes**; proposta na seção 7.

## 2. Fontes, licenças e método

| Fonte | Uso | Licença / condição | Situação |
|---|---|---|---|
| `lichess-org/chess-openings` (`a–e.tsv`: ECO, nome, PGN) | nomes, ECO, PGN, árvore de variantes | **CC0-1.0** (verificado na API do GitHub). Já vendorizado em `composeResources/files/openings/openings.tsv`, regenerado por `tools/openings/fetch.sh` | usado |
| Dump de partidas `database.lichess.org` | popularidade por faixa (só cabeçalhos de Elo e os primeiros lances) | **CC0** (a página do banco declara a licença CC0) | usado (amostra de 600 MB) |
| Explorer da Lichess (`explorer.lichess.ovh`) | popularidade "pronta" | sem token a resposta é **401 Authorization Required**; termos de uso em app não conferidos | **não usado**. Só vale a pena se o Tássio quiser criar um token e conferirmos os termos; o dump CC0 dispensa isso |

Método (`tools/variants/`, idempotente: mesma entrada ⇒ mesma saída):

1. `sample-stats.mjs` lê o dump (zstd, direto no Node), usa o **Elo médio** da partida para a faixa e classifica cada partida **pelos lances**, com a entrada mais funda do TSV que é prefixo da partida. Para cada ficha ainda conta as **continuações** (árvore de até +12 meios-lances depois da âncora).
2. `analyze.mjs` cruza com `fichas.json` e `training/openings/*.json` e regenera as tabelas deste arquivo (entre os marcadores). `--catalog arquivo.tsv` exporta o catálogo completo de variantes (não versionado). `anchors.json` guarda, por ficha, os lances que definem o conceito da abertura (a linha-base da ficha costuma ser só um exemplo mais fundo).

Como reproduzir:

```
curl -r 0-599999999 -o /tmp/dump.pgn.zst https://database.lichess.org/standard/lichess_db_standard_rated_2026-09.pgn.zst
node --max-old-space-size=4096 tools/variants/sample-stats.mjs /tmp/dump.pgn.zst /tmp/stats.json
node tools/variants/analyze.mjs /tmp/stats.json
```

Limitações que mudam como ler os números:

- **Sem transposição.** A classificação é pela ordem de lances. Escopos que dependem de ordem têm pouca amostra (Scheveningen, só 39 partidas, porque quase todos chegam por 2...d6).
- **Amostra é o começo do mês** (≈2% do dump) e inclui todos os ritmos. Elo é o da Lichess, que **não é igual** ao do app; as faixas servem de ordem de grandeza.
- **Faixa-alvo** = faixas da Lichess que cruzam `eloMin–eloMax` do pacote. Dez aberturas ficaram com menos de 1.000 partidas na faixa-alvo (Dragão, Scheveningen, Sveshnikov, Semi-Eslava, Índia da Dama, Bogo-Índia, Catalã, Benoni, Benko, Londres). Para decidir o corte ali, usar mais dados (seção 8).
- **Nomes do Lichess:** `Normal Variation`, `Main Line`, `Closed` etc. são nomes técnicos; o tradutor `OpeningNames` (#58) precisa cobrir os nomes do corte antes de chegar ao usuário.

## 3. Achados

1. **Variantes existem, o app mostra quase nenhuma.** São 889 variantes de 1º nível nos 47 escopos; as fichas mostram 31 variações e os pacotes 81 linhas extras (nimzo-india-rubinstein é um 48º pacote sem ficha). A `larsen` tem 1 principal + "Desenvolvimento típico", e o Lichess lista 11 variantes de 1º nível para a Larsen (Moderna 29% e Clássica 26% das partidas na faixa-alvo).
2. **Elo muda o menu.** Exemplos da mesma amostra (parte das partidas da abertura, <1200 → 2000+): Espanhola/Morphy 7% → 24%, Espanhola/Fechada 0,1% → 6,5%, Francesa/Tarrasch 0,2% → 7%, Francesa/Winawer 0,3% → 3%, Inglesa/King's English 43% → 17%, Inglesa/Anglo-Índia 7% → 21%, Najdorf/Yates 26% → 5%. Daí o corte ser por **faixa do tutor** e não global.
3. **Onde o Lichess não dá nomes** (Londres 100% "sem variante", Moderna 91%, Alapin 88%, Philidor 84%, Colle 81%, Rossolimo 80%, Ataque Índio do Rei 77%), a variedade está nas continuações por lances (Tabela B2). Nessas, 11 linhas do corte são "por lances".
4. **Aberturas aninhadas.** Evans e Dois Cavalos são subárvores da Italiana (e a Italiana lista os dois), Alapin/Rossolimo/Smith-Morra/Najdorf… estão dentro da Siciliana. O corte da ficha-mãe não deve repetir as filhas; cada ficha ganha só variantes que não são outra ficha (a produção deve usar `anchors.json` para evitar duplicata).
5. **ECO das fichas ≠ ECO da âncora do Lichess** em várias (ex.: `espanhola` C84 vs C60, `francesa` C11 vs C00, `siciliana-rossolimo` B31 vs B30). Não é erro de conteúdo; o ECO da ficha é o da linha-base. Vale revisar quando as fichas passarem a listar variantes.
6. **"Desenvolvimento típico"** (10 fichas, 9 pacotes) é uma linha-exemplo sem nome de teoria; ver seção 7.

## 4. Proposta de corte

**Regra.** Para cada abertura, ordenar as variantes de 1º nível pela participação nas partidas da faixa-alvo do tutor (Elo do pacote):

1. entram as com **≥2%**, **no máximo 8**;
2. **mínimo 3**: completar com as seguintes com ≥0,5%; se ainda faltar (Londres, Rossolimo, Budapeste…), completar com as continuações mais jogadas por lances (Tabela B2), marcadas como "por lances";
3. variantes com gambito ou armadilha clássica que fiquem entre 1% e 2% entram como **bônus** (regra proposta, **não contada** nos 231); cenário amplo (≥1%, máx. 12) = **287** variantes, +56 sobre o corte básico.

**Resultado:** 231 variantes (Tabela D): Abertas 67, Siciliana 26, Semiabertas 32, 1.d4 d5 e sistemas 27, Índias 57, Flanco 22. Cobertura ponderada por partidas: 57% só com variantes, **91% com a linha principal**. As baixas (Philidor 13%, Moderna 5%, Londres 0%, Alapin 11%) são aberturas em que o Lichess quase não tem nomes; a Tabela B2 mostra a cobertura por lances.

**Profundidade.** Cada variante é uma linha **completa desde o lance 1** (o aluno treina o caminho inteiro) e vai até **o fim do nome da variante + 3 lances**, com mínimo de **8 lances (16 meios-lances)** e máximo de **12 lances (24 meios-lances)**. Não passar disso: a Tabela B2 mostra a cobertura por lances caindo rápido com a profundidade (as partidas se dispersam). Média resultante: ≈16 meios-lances por linha; ≈11,6 lances novos por linha sobre o prefixo já existente.

**Ordem de estudo** (dentro de cada abertura):

1. linha principal (a que a ficha já tem);
2. variantes por popularidade na faixa do tutor (a mais jogada primeiro);
3. gambitos e armadilhas (as já catalogadas permanecem; entram no fim);
4. variantes raras (≥1%), se o cenário amplo for adotado.

O treino guiado das variantes (#467) só destrava depois de dominar a principal, e cada variante seguinte destrava depois da anterior.

## 5. Formato de conteúdo (esquema v1 + guia)

**Variante = mais uma `PackLine` no mesmo pacote** `v1/training/openings/<id>.json` (sem esquema novo): `id` = `var-<slug>`, `name` em pt-BR, `moves` completos desde o início, todo lance do aluno com `why`, `plan`, `tags`, e `reply` quando houver (o gate `TrainingPackCheck` já exige `why` frase ≥20 caracteres, `plan` e `tags`). `lines[0]` continua sendo a principal, porque `toFicha()` trata `lines.drop(1)` como variações.

Pontos do código que o formato precisa respeitar (verificados):

- **`TrainingPackReader` usa `ignoreUnknownKeys = false`.** Qualquer campo novo no JSON v1 faz o app atual devolver `null` para o pacote inteiro. Por isso o **guia da variante** não entra no mesmo arquivo: vai em um arquivo irmão **`<id>.guide.json`** (opcional, `schema: 1`), lido só por quem sabe lê-lo. Apps antigos nem baixam.
- **`toFicha()` devolve `null` se alguma linha tiver `startFen`.** Logo, as variantes saem do lance 1 (sem `startFen`) para a ficha continuar a existir.
- **`TrainingCards.of` gera 1 cartão por lance do aluno em cada linha.** Com o prefixo repetido haveria cartões idênticos; o motor deve **deduplicar por (FEN, lance)**, e o treino guiado de uma variante deve começar no ponto de desvio.

**Guia da variante** (`<id>.guide.json`, uma entrada por `lineId`): `{ lineId, kind: "main|variant|trap", parent, branchAt (ply de desvio), when (quando acontece), whatChanges (o que muda no plano), traps[] (armadilhas dos dois lados), forWhom (para quem é), eco, popularity (faixas, vindas do script) }`. Texto pt-BR próprio (regras de #57); o `popularity` é calculado, nunca escrito à mão.

**Produção mais barata:** gerar o esqueleto da linha (SAN do TSV + prefixo copiado da principal) por script e escrever à mão só os porquês dos lances novos; o prefixo reaproveita os textos da principal. Estimativa: ≈1.340 porquês novos (não 3.760).

## 6. Estimativa de volume

| Cenário | Variantes | Linhas novas | Lances novos | Porquês novos |
|---|---:|---:|---:|---:|
| Hoje | 31 var. de ficha | 82 linhas | 865 | 436 |
| **Corte básico (≥2%, 3–8)** | **231** | **194 a produzir** (+37 já tocadas, a revisar) | ≈2.670 | ≈1.340 |
| Amplo (≥1%, máx. 12) | 287 | ≈250 | ≈3.350 | ≈1.680 |

Peso no R2: ≈2,6 KB/linha ⇒ ≈0,6 MB no básico, ≈0,75 MB no amplo, mais os `*.guide.json` (≈0,4 KB por variante).

## 7. "Desenvolvimento típico"

Não é variante: é uma sequência-exemplo "depois da linha-base" (a própria ficha da Larsen diz isso). Está em `fichas.json` (10 fichas) e em 9 pacotes: `larsen`, `bird`, `colle`, `london`, `trompowsky`, `budapeste`, `caro-kann`, `ataque-indio-rei`, `siciliana-alapin`, e `siciliana-rossolimo` na ficha. Proposta: (a) tirar o nome "Desenvolvimento típico" das listas de variantes; (b) o conteúdo vira a **continuação da linha principal** (mais lances na `principal`) ou é descartado quando já existe variante real equivalente; (c) a vaga de cada uma é ocupada pela 1ª variante do corte (Tabela D). O gate pode proibir esse nome em novos pacotes.

## 8. Plano de produção em lotes

**Lote 0 — base, sem conteúdo (1 issue de motor + 1 de ferramenta + 1 de conteúdo):**
- ferramenta `tools/variants` → gerador de esqueletos de linha e catálogo (esta PR já deixa a base);
- reader/loader do `*.guide.json`, ordenação `kind/parent/branchAt`, dedup de cartões, destravar variantes após a principal (liga com **#467** e com o guia das variantes, cujas perguntas pendentes com o Tássio precisam ser respondidas antes da tela: ordem das variantes, o que mostrar para quem ainda não dominou a principal, se gambitos entram na trilha);
- repetir `sample-stats.mjs` com **≥5 GB** (≈15 milhões de partidas) para as 10 aberturas com amostra pequena e para fixar as faixas por tutor;
- renomear/realocar "Desenvolvimento típico" (seção 7) e revisar ECO das fichas;
- confirmar nomes em pt-BR dos 231 nomes do corte no `OpeningNames` (#58).

**Lotes de conteúdo** (verificação por lote: `TrainingPackCheck` + `PackClaimCheck` (`ShippedPackClaimsTest`) + treino no motor por 1 sessão guiada de cada linha nova):

| Lote | Fichas | Variantes no corte | A produzir |
|---|---|---:|---:|
| L1 — 1.e4 e5 | italiana, gambito-evans, dois-cavalos, espanhola, escocesa, ponziani, quatro-cavalos, petrov, philidor, vienense, gambito-rei, gambito-danes (12) | 67 | 53 |
| L2 — Siciliana | najdorf, dragão, scheveningen, sveshnikov, alapin, rossolimo, smith-morra (7) | 26 | 20 |
| L3 — Semiabertas | francesa, caro-kann, pirc, moderna, escandinava, alekhine (6) | 32 | 28 |
| L4 — 1.d4 d5 e sistemas | gambito-dama-aceito/recusado, eslava, semi-eslava, london, colle, trompowsky (7) | 27 | 25 |
| L5 — Índias e afins | grunfeld, india-rei, nimzo-india, india-dama, bogo-india, catala, benoni-moderna, gambito-benko, holandesa, budapeste (10) | 57 | 49 |
| L6 — Flanco | inglesa, reti, bird, larsen, ataque-indio-rei (5) | 22 | 19 |

Ordem sugerida: **L1 e L3** primeiro (concentram ≈85% das partidas da amostra nessas aberturas: 197 mil e 287 mil, contra 19–76 mil nos demais), depois L6, L4, L2, L5. Cada lote vira **1 issue de conteúdo por ficha** (11–12 linhas no máximo por PR) com o mesmo critério de aceite: variantes do corte da Tabela D presentes, todo lance do aluno com porquê, gates verdes, guia preenchido.

## 9. Ligação com outras issues

- **#467** — sessão guiada usa só a primeira linha: pré-requisito do treino guiado das variantes.
- **#58** — nomes pt-BR do livro de aberturas: necessário para os 231 nomes.
- **#57** — fontes e pedagogia dos textos; os guias seguem as mesmas regras (texto próprio).
- **Guia das variantes / treino guiado das variantes (destrava após a principal):** perguntas pendentes com o Tássio listadas no lote 0; este relatório fornece o menu (Tabela D) e a participação por faixa para a tela.

## 10. Tabelas geradas

Geradas por `tools/variants/analyze.mjs` a partir de `stats.json`; não editar à mão.

<!-- TABELA:INICIO -->
### Tabela A — variantes nomeadas (chess-openings, CC0) e o que já existe

"Entradas" = linhas do TSV que estendem a âncora; "Var. 1º nível" = nomes distintos logo abaixo da âncora; "Var. 2º nível" = idem um nível abaixo. "Hoje" = variações da ficha + linhas do pacote; "cobertas" = variantes de 1º nível que alguma delas toca (por prefixo de lances).

| Ficha | ECO | Âncora no Lichess | Entradas | Var. 1º nível | Var. 2º nível | Prof. máx. (lances) | Hoje: ficha/pacote | Cobertas | Linhas do pacote hoje |
|---|---|---|---:|---:|---:|---:|---|---:|---|
| italiana | C50 | C50 Italian Game: Giuoco Piano | 118 | 18 | 77 | 14 | 2/4 | 2 | Abertura Italiana (Giuoco Piano); Pianissimo; Ataque Møller; Mate de Légal |
| gambito-evans | C51 | C51 Italian Game: Evans Gambit | 51 | 36 | 48 | 13 | 0/1 | 1 | Gambito Evans |
| dois-cavalos | C55 | C55 Italian Game: Two Knights Defense | 58 | 30 | 52 | 13 | 1/2 | 1 | Defesa dos Dois Cavalos; Linha principal com Cg5 |
| espanhola | C84 | C60 Ruy Lopez | 235 | 34 | 176 | 18 | 2/3 | 3 | Abertura Espanhola (Ruy Lopez); Variante da Troca; Defesa Berlinense |
| escocesa | C45 | C44 Scotch Game | 59 | 34 | 51 | 13 | 1/2 | 1 | Abertura Escocesa; Escocesa com 4...Bc5 |
| ponziani | C44 | C44 Ponziani Opening | 16 | 10 | 13 | 6 | 0/1 | 1 | Abertura Ponziani |
| quatro-cavalos | C48 | C47 Four Knights Game | 42 | 7 | 28 | 11 | 1/2 | 2 | Quatro Cavalos; Escocesa de Quatro Cavalos |
| petrov | C42 | C42 Petrov's Defense | 56 | 18 | 45 | 10 | 0/1 | 1 | Defesa Petrov (Russa) |
| philidor | C41 | C41 Philidor Defense | 42 | 17 | 35 | 10 | 0/1 | 1 | Defesa Philidor |
| vienense | C29 | C25 Vienna Game | 58 | 23 | 51 | 10 | 0/2 | 2 | Abertura Vienense; Frankenstein-Drácula |
| gambito-rei | C34 | C30 King's Gambit | 190 | 70 | 171 | 11 | 1/2 | 2 | Gambito do Rei; Contragambito Falkbeer |
| gambito-danes | C21 | C21 Danish Gambit | 8 | 7 | 8 | 5 | 0/1 | 1 | Gambito Danês |
| siciliana-najdorf | B90 | B90 Sicilian Defense: Najdorf Variation | 40 | 21 | 28 | 12 | 2/3 | 2 | Siciliana, Variante Najdorf; Ataque Inglês; Peão envenenado |
| siciliana-dragao | B70 | B70 Sicilian Defense: Dragon Variation | 34 | 4 | 23 | 12 | 1/2 | 1 | Siciliana, Variante Dragão; Ataque Iugoslavo |
| siciliana-scheveningen | B80 | B80 Sicilian Defense: Scheveningen Variation | 10 | 8 | 9 | 10 | 1/2 | 0 | Siciliana, Variante Scheveningen; Ataque Keres |
| siciliana-sveshnikov | B33 | B33 Sicilian Defense: Lasker-Pelikan Variation | 10 | 5 | 9 | 11 | 1/2 | 1 | Siciliana, Variante Sveshnikov; Linha principal |
| siciliana-alapin | B22 | B22 Sicilian Defense: Alapin Variation | 13 | 5 | 11 | 9 | 1/2 | 1 | Siciliana Alapin (2.c3); Desenvolvimento típico |
| siciliana-rossolimo | B31 | B30 Sicilian Defense: Nyezhmetdinov-Rossolimo Attack | 8 | 4 | 8 | 6 | 1/2 | 1 | Siciliana Rossolimo (3.Bb5); Rossolimo com troca em c6 |
| smith-morra | B21 | B21 Sicilian Defense: Smith-Morra Gambit | 28 | 2 | 23 | 9 | 0/1 | 1 | Gambito Smith-Morra |
| francesa | C11 | C00 French Defense | 214 | 47 | 147 | 10 | 2/3 | 3 | Defesa Francesa; Variante Winawer; Variante da Troca |
| caro-kann | B15 | B10 Caro-Kann Defense | 110 | 45 | 81 | 12 | 2/3 | 1 | Defesa Caro-Kann; Desenvolvimento típico; Variante do Avanço |
| pirc | B07 | B07 Pirc Defense | 24 | 8 | 18 | 7 | 0/1 | 0 | Defesa Pirc |
| moderna | B06 | B06 Modern Defense | 44 | 26 | 42 | 6 | 0/1 | 1 | Defesa Moderna |
| escandinava | B01 | B01 Scandinavian Defense | 48 | 25 | 45 | 7 | 1/2 | 3 | Defesa Escandinava; Escandinava com 2...Cf6 |
| alekhine | B04 | B02 Alekhine Defense | 56 | 20 | 53 | 11 | 0/1 | 1 | Defesa Alekhine |
| gambito-dama-aceito | D26 | D20 Queen's Gambit Accepted | 61 | 21 | 43 | 13 | 0/1 | 1 | Gambito da Dama Aceito |
| gambito-dama-recusado | D53 | D30 Queen's Gambit Declined | 126 | 46 | 96 | 14 | 1/3 | 2 | Gambito da Dama Recusado; Variante da Troca; Armadilha do Elefante |
| eslava | D17 | D10 Slav Defense | 109 | 43 | 77 | 15 | 0/1 | 1 | Defesa Eslava |
| semi-eslava | D43 | D43 Semi-Slav Defense | 21 | 9 | 18 | 11 | 0/1 | 0 | Defesa Semi-Eslava |
| grunfeld | D85 | D80 Grünfeld Defense | 53 | 14 | 43 | 14 | 0/1 | 1 | Defesa Grünfeld |
| india-rei | E92 | E61 King's Indian Defense * | 96 | 23 | 73 | 14 | 1/2 | 2 | Defesa Índia do Rei; Variante Sämisch |
| nimzo-india | E48 | E20 Nimzo-Indian Defense | 103 | 16 | 53 | 11 | 1/2 | 2 | Defesa Nimzo-Índia; Variante Clássica |
| india-dama | E17 | E12 Queen's Indian Defense | 59 | 18 | 42 | 10 | 0/1 | 1 | Defesa Índia da Dama |
| bogo-india | E11 | E11 Bogo-Indian Defense | 13 | 11 | 13 | 7 | 0/1 | 1 | Defesa Bogo-Índia |
| catala | E06 | E00 Catalan Opening | 34 | 6 | 14 | 11 | 0/1 | 1 | Abertura Catalã |
| benoni-moderna | A60 | A60 Benoni Defense: Modern Variation | 23 | 7 | 15 | 11 | 0/1 | 0 | Defesa Benoni Moderna |
| gambito-benko | A57 | A57 Benko Gambit | 24 | 21 | 22 | 11 | 0/1 | 1 | Gambito Benko |
| holandesa | A81 | A80 Dutch Defense | 70 | 34 | 56 | 9 | 0/1 | 1 | Defesa Holandesa |
| budapeste | A52 | A51 Indian Defense: Budapest Gambit | 11 | 1 | 4 | 4 | 1/3 | 1 | Gambito Budapeste; Desenvolvimento típico; Mate do cavalo em d3 |
| london | D02 | D02 Queen's Pawn Game: London System | 4 | 0 | 1 | 6 | 2/2 | 0 | Sistema Londres; Desenvolvimento típico |
| colle | D05 | D04 Queen's Pawn Game: Colle System | 12 | 3 | 4 | 8 | 1/2 | 0 | Sistema Colle; Desenvolvimento típico |
| trompowsky | A45 | A45 Trompowsky Attack | 10 | 5 | 9 | 7 | 1/2 | 0 | Ataque Trompowsky; Desenvolvimento típico |
| inglesa | A29 | A10 English Opening | 202 | 40 | 115 | 10 | 0/1 | 1 | Abertura Inglesa |
| reti | A09 | A09 Réti Opening | 15 | 7 | 11 | 7 | 0/1 | 0 | Abertura Réti |
| bird | A03 | A02 Bird Opening | 27 | 20 | 26 | 5 | 1/2 | 1 | Abertura Bird; Desenvolvimento típico |
| larsen | A01 | A01 Nimzo-Larsen Attack | 15 | 11 | 12 | 3 | 1/2 | 1 | Abertura Larsen (1.b3); Desenvolvimento típico |
| ataque-indio-rei | A07 | A07 King's Indian Attack | 21 | 9 | 10 | 8 | 1/2 | 0 | Ataque Índio do Rei; Desenvolvimento típico |

(* = a âncora não tem entrada própria no TSV; usada a mais funda que a precede.)

### Tabela B — popularidade (amostra CC0 do Lichess, 1.831.445 partidas; faixas = média dos dois Elos)

Partidas por faixa na amostra: <1200: 252.438 · 1200-1599: 558.282 · 1600-1999: 688.566 · 2000+: 332.159. "Faixa-alvo" = faixas do Lichess que cruzam o intervalo de Elo do pacote. Percentuais = parte das partidas da abertura na faixa-alvo. "≥2% (cobre)" = nº de variantes de 1º nível com ≥2% das partidas da abertura e a parte acumulada que elas cobrem; "n80" = nº de variantes (da mais à menos jogada) para acumular 80%.

| Ficha | Elo do pacote | Partidas na faixa-alvo | Sem variante | ≥5% | ≥2% (cobre) | ≥1% (cobre) | n80 | Mais jogadas (parte) | Faltam hoje (≥2%) |
|---|---|---:|---:|---:|---:|---:|---:|---|---|
| italiana | 600–1799 | 18.936 | 28% | 4 | 5 (66%) | 7 (69%) | 16 | Classical Variation 27%; Giuoco Pianissimo 23%; Four Knights Game › Italian Variation 6.8%; Rosentreter Gambit 5.3%; Evans Gambit 4.7%; Greco's Attack 1.6% | Giuoco Pianissimo 23%; Four Knights Game › Italian Variation 6.8%; Rosentreter Gambit 5.3%; Evans Gambit 4.7% |
| gambito-evans | 1000–1799 | 1.084 | 17% | 4 | 8 (74%) | 13 (81%) | 13 | McDonnell Defense 26%; Evans Gambit Declined 17%; Anderssen Variation 12%; Pierce Defense 8.1%; Main Line 3.5%; Harding Variation 3.0% | McDonnell Defense 26%; Evans Gambit Declined 17%; Anderssen Variation 12%; Main Line 3.5%; Harding Variation 3.0%; Compromised Defense 2.5%; Stone-Ware Variation 2.1% |
| dois-cavalos | 600–1799 | 20.612 | 16% | 5 | 10 (78%) | 13 (83%) | 12 | Modern Bishop's Opening 16%; Four Knights Game › Italian Variation 16%; Giuoco Pianissimo 15%; Polerio Defense 8.0%; Knight Attack 6.5%; Fried Liver Attack 4.6% | Modern Bishop's Opening 16%; Four Knights Game › Italian Variation 16%; Giuoco Pianissimo 15%; Knight Attack 6.5%; Fried Liver Attack 4.6%; Traxler Counterattack 3.8%; Scotch Game › Scotch Gambit 3.1%; Fritz Variation 2.6%; Ponziani-Steinitz Gambit 2.1% |
| espanhola | 1000–2199 | 30.367 | 4.8% | 6 | 8 (89%) | 10 (92%) | 6 | Steinitz Defense 21%; Berlin Defense 20%; Classical Variation 14%; Morphy Defense 12%; Exchange Variation 8.9%; Cozio Defense 5.3% | Steinitz Defense 21%; Classical Variation 14%; Morphy Defense 12%; Cozio Defense 5.3%; Bird Variation 4.8%; Schliemann Defense 2.6% |
| escocesa | 1000–1799 | 29.362 | 61% | 2 | 5 (33%) | 6 (35%) | 30 | Scotch Gambit 12%; Classical Variation 8.9%; Schmidt Variation 4.6%; Göring Gambit 3.9%; Haxo Gambit 3.3%; Lolli Variation 1.9% | Scotch Gambit 12%; Schmidt Variation 4.6%; Göring Gambit 3.9%; Haxo Gambit 3.3% |
| ponziani | 1000–1399 | 3.576 | 51% | 1 | 1 (44%) | 3 (48%) | 10 | Jaenisch Counterattack 44%; Neumann Gambit 1.8%; Ponziani Countergambit 1.8%; Romanishin Variation 0.6%; Caro Gambit 0.3%; Spanish Variation 0.3% | — |
| quatro-cavalos | 600–1399 | 6.377 | 53% | 3 | 4 (43%) | 5 (45%) | 7 | Spanish Variation 19%; Scotch Variation Accepted 13%; Scotch Variation 7.8%; Halloween Gambit 3.4%; Gunsberg Variation 1.8%; Naroditsky Variation 0.8% | Scotch Variation 7.8%; Halloween Gambit 3.4% |
| petrov | 1000–1799 | 23.049 | 18% | 5 | 5 (75%) | 7 (78%) | 10 | Three Knights Game 34%; Italian Variation 19%; Modern Attack 8.3%; Stafford Gambit Accepted 7.6%; Damiano Variation 5.8%; Stafford Gambit 1.8% | Three Knights Game 34%; Italian Variation 19%; Modern Attack 8.3%; Stafford Gambit Accepted 7.6%; Damiano Variation 5.8% |
| philidor | 600–1399 | 21.751 | 84% | 1 | 1 (11%) | 2 (12%) | 16 | Exchange Variation 11%; Nimzowitsch Variation 1.2%; Lopez Countergambit 0.9%; Hanham Variation 0.9%; Morphy Gambit 0.8%; Steinitz Variation 0.4% | Exchange Variation 11% |
| vienense | 1000–1399 | 17.978 | 25% | 5 | 6 (72%) | 7 (73%) | 18 | Max Lange Defense 29%; Falkbeer Variation 15%; Anderssen Defense 8.7%; Stanley Variation 8.7%; Vienna Gambit 7.9%; Vienna Gambit › with Max Lange Defense 3.4% | Max Lange Defense 29%; Falkbeer Variation 15%; Anderssen Defense 8.7%; Vienna Gambit › with Max Lange Defense 3.4% |
| gambito-rei | 1000–1799 | 21.141 | 17% | 5 | 10 (68%) | 14 (74%) | 23 | King's Gambit Declined › Queen's Knight Defense 26%; King's Gambit Declined › Falkbeer Countergambit 7.6%; King's Gambit Accepted › King's Knight's Gambit 7.2%; King's Gambit Accepted › MacLeod Defense 6.2%; King's Gambit Accepted › Fischer Defense 5.1%; King's Gambit Accepted › Schallopp Defense 3.3% | King's Gambit Declined › Queen's Knight Defense 26%; King's Gambit Accepted › King's Knight's Gambit 7.2%; King's Gambit Accepted › MacLeod Defense 6.2%; King's Gambit Accepted › Schallopp Defense 3.3%; King's Gambit Accepted › Cunningham Defense 3.3%; King's Gambit Declined › Classical Variation 3.0%; King's Gambit Declined › Petrov's Defense 3.0%; King's Gambit Accepted › Modern Defense 3.0% |
| gambito-danes | 600–1399 | 2.673 | 25% | 3 | 4 (73%) | 5 (75%) | 7 | Danish Gambit Accepted 60%; Danish Gambit Accepted › Classical Defense 5.5%; Danish Gambit Accepted › Copenhagen Defense 5.2%; Danish Gambit Declined › Sörensen Defense 2.8%; Danish Gambit Accepted › Chigorin Defense 1.6%; Danish Gambit Accepted › Schlechter Defense 0.5% | Danish Gambit Accepted › Classical Defense 5.5%; Danish Gambit Accepted › Copenhagen Defense 5.2%; Danish Gambit Declined › Sörensen Defense 2.8% |
| siciliana-najdorf | 1400–2199 | 3.926 | 33% | 5 | 7 (59%) | 10 (63%) | 19 | English Attack 20%; Lipnitsky Attack 10%; Yates Variation 8.4%; Opocensky Variation 7.9%; Scheveningen Variation 5.9%; Adams Attack 4.1% | Lipnitsky Attack 10%; Yates Variation 8.4%; Opocensky Variation 7.9%; Scheveningen Variation 5.9%; Adams Attack 4.1%; Amsterdam Variation 2.4% |
| siciliana-dragao | 1400–1799 | 806 | 76% | 2 | 2 (20%) | 4 (24%) | 4 | Yugoslav Attack 11%; Classical Variation 9.6%; Levenfish Variation 1.9%; Fianchetto Variation 1.2% | Classical Variation 9.6% |
| siciliana-scheveningen | 1400–1799 | 39 | 85% | 2 | 2 (15%) | 2 (15%) | 6 | Classical Variation 10%; Sozin Attack 5.1%; Fianchetto Variation 0.0%; Vitolins Variation 0.0%; Keres Attack 0.0%; Matanovic Attack 0.0% | Classical Variation 10%; Sozin Attack 5.1% |
| siciliana-sveshnikov | 1400–2199 | 875 | 41% | 4 | 4 (58%) | 4 (58%) | 5 | Sveshnikov Variation 27%; Exchange Variation 15%; Schlechter Variation 9.3%; Retreat Variation 6.9%; Bird Variation 0.7% | Exchange Variation 15%; Schlechter Variation 9.3%; Retreat Variation 6.9% |
| siciliana-alapin | 1000–1799 | 7.979 | 88% | 1 | 2 (11%) | 2 (11%) | 4 | Barmen Defense 7.9%; Smith-Morra Declined 3.2%; Anti-Alapin Gambit 0.5%; Stoltz Attack 0.1% | Barmen Defense 7.9% |
| siciliana-rossolimo | 1000–1799 | 3.603 | 80% | 1 | 1 (19%) | 1 (19%) | 4 | Fianchetto Variation 19%; Brooklyn Retreat Defense 0.2%; San Francisco Gambit 0.0%; Gurgenidze Variation 0.0% | — |
| smith-morra | 1000–1799 | 3.852 | 16% | 2 | 2 (84%) | 2 (84%) | 2 | Smith-Morra Gambit Accepted 68%; Smith-Morra Gambit Declined 17% | Smith-Morra Gambit Declined 17% |
| francesa | 1000–2199 | 109.363 | 7.6% | 5 | 9 (76%) | 15 (85%) | 12 | Knight Variation 27%; Advance Variation 10%; Exchange Variation 9.6%; Normal Variation 8.8%; Queen's Knight 8.4%; La Bourdonnais Variation 4.1% | Knight Variation 27%; Advance Variation 10%; Normal Variation 8.8%; Queen's Knight 8.4%; La Bourdonnais Variation 4.1%; King's Indian Attack 3.5%; Tarrasch Variation 2.5%; Steinitz Attack 2.5% |
| caro-kann | 1000–1799 | 77.810 | 52% | 3 | 5 (37%) | 9 (43%) | 42 | Advance Variation 15%; Exchange Variation 9.5%; Hillbilly Attack 7.9%; Breyer Variation 2.9%; Panov Attack 2.0%; Accelerated Panov Attack 1.9% | Exchange Variation 9.5%; Hillbilly Attack 7.9%; Breyer Variation 2.9%; Panov Attack 2.0% |
| pirc | 1400–1799 | 2.755 | 31% | 4 | 4 (67%) | 4 (67%) | 8 | Classical Variation 33%; Byrne Variation 18%; Austrian Attack 11%; Kholmov System 6.4%; Sveshnikov System 0.8%; 150 Attack 0.3% | Classical Variation 33%; Byrne Variation 18%; Austrian Attack 11%; Kholmov System 6.4% |
| moderna | 1400–1799 | 26.138 | 91% | 0 | 1 (2.5%) | 3 (5.4%) | 20 | Three Pawns Attack 2.5%; Standard Line 1.5%; Mongredien Defense 1.4%; Standard Defense 0.9%; Bishop Attack 0.6%; Two Knights Variation 0.4% | Three Pawns Attack 2.5% |
| escandinava | 600–1399 | 60.187 | 35% | 5 | 5 (60%) | 6 (61%) | 24 | Mieses-Kotrč Variation 22%; Valencian Variation 12%; Main Line 10%; Zukertort Opening › Tennison Gambit 8.4%; Modern Variation 7.2%; Gubinsky-Melts Defense 1.3% | Mieses-Kotrč Variation 22%; Valencian Variation 12%; Zukertort Opening › Tennison Gambit 8.4% |
| alekhine | 1400–1799 | 10.992 | 46% | 4 | 7 (46%) | 10 (50%) | 20 | Two Pawns Attack 13%; Scandinavian Variation 10%; Normal Variation 7.3%; Maróczy Variation 5.8%; Krejcik Variation 3.5%; Mokele Mbembe 3.1% | Two Pawns Attack 13%; Scandinavian Variation 10%; Normal Variation 7.3%; Maróczy Variation 5.8%; Krejcik Variation 3.5%; Mokele Mbembe 3.1%; Brooklyn Variation 2.5% |
| gambito-dama-aceito | 1000–1799 | 12.759 | 39% | 3 | 5 (57%) | 6 (58%) | 20 | Old Variation 23%; Central Variation 19%; Saduleto Variation 8.8%; Normal Variation 4.2%; Accelerated Mannheim Variation 2.2%; Rosenthal Variation 1.4% | Old Variation 23%; Central Variation 19%; Saduleto Variation 8.8%; Normal Variation 4.2%; Accelerated Mannheim Variation 2.2% |
| gambito-dama-recusado | 1000–2199 | 16.950 | 47% | 3 | 6 (46%) | 8 (49%) | 37 | Normal Defense 20%; Queen's Knight Variation 12%; Semi-Slav Defense › Accelerated Move Order 5.9%; Modern Variation 3.7%; Harrwitz Attack 2.2%; Tarrasch Defense 2.2% | Queen's Knight Variation 12%; Semi-Slav Defense › Accelerated Move Order 5.9%; Harrwitz Attack 2.2%; Tarrasch Defense 2.2% |
| eslava | 1000–1799 | 9.480 | 69% | 2 | 2 (22%) | 5 (27%) | 34 | Exchange Variation 12%; Modern Line 11%; Three Knights Variation 1.9%; Slav Gambit 1.2%; Semi-Slav Defense 1.1%; Quiet Variation 0.9% | Exchange Variation 12%; Modern Line 11% |
| semi-eslava | 1400–2199 | 252 | 77% | 2 | 4 (16%) | 6 (20%) | 9 | Queen's Gambit Declined 5.2%; Queen's Gambit Declined › Cambridge Springs Defense 5.2%; Botvinnik Variation 3.2%; Anti-Moscow Gambit 2.8%; Moscow Variation 2.0%; Semi-Slav Defense Accepted 2.0% | Queen's Gambit Declined 5.2%; Queen's Gambit Declined › Cambridge Springs Defense 5.2%; Botvinnik Variation 3.2%; Anti-Moscow Gambit 2.8% |
| grunfeld | 1400–2199 | 1.593 | 18% | 4 | 6 (81%) | 6 (81%) | 6 | Exchange Variation 43%; Three Knights Variation 19%; Stockholm Variation 8.0%; Brinckmann Attack 5.8%; Russian Variation 2.8%; Lutikov Variation 2.0% | Three Knights Variation 19%; Stockholm Variation 8.0%; Brinckmann Attack 5.8%; Russian Variation 2.8%; Lutikov Variation 2.0% |
| india-rei | 1400–2199 | 5.304 | 35% | 4 | 6 (56%) | 11 (62%) | 20 | Normal Variation 31%; Four Pawns Attack 7.7%; Sämisch Variation 6.4%; Orthodox Variation 5.2%; Makogonov Variation 3.2%; Smyslov Variation 2.4% | Normal Variation 31%; Four Pawns Attack 7.7%; Makogonov Variation 3.2%; Smyslov Variation 2.4% |
| nimzo-india | 1400–2199 | 3.303 | 15% | 5 | 10 (83%) | 10 (83%) | 9 | Classical Variation 19%; Three Knights Variation 17%; Leningrad Variation 14%; Sämisch Variation 9.8%; Rubinstein System 6.4%; Kmoch Variation 4.7% | Three Knights Variation 17%; Leningrad Variation 14%; Sämisch Variation 9.8%; Rubinstein System 6.4%; Kmoch Variation 4.7%; Spielmann Variation 3.7%; St. Petersburg Variation 2.3%; Dilworth Gambit 2.1% |
| india-dama | 1400–1799 | 156 | 17% | 5 | 8 (79%) | 10 (83%) | 9 | Kasparov Variation 31%; Fianchetto Variation 20%; Capablanca Variation 7.1%; Classical Variation 6.4%; Spassky System 5.8%; Miles Variation 3.8% | Kasparov Variation 31%; Fianchetto Variation 20%; Capablanca Variation 7.1%; Classical Variation 6.4%; Spassky System 5.8%; Miles Variation 3.8%; Kasparov-Petrosian Variation 2.6%; Petrosian Variation 2.6% |
| bogo-india | 1400–1799 | 203 | 36% | 4 | 6 (61%) | 7 (63%) | 9 | Exchange Variation 28%; Nimzowitsch Variation 10%; Grünfeld Variation 9.9%; Retreat Variation 6.9%; Wade-Smyslov Variation 3.9%; Vitolins Variation 2.5% | Exchange Variation 28%; Grünfeld Variation 9.9%; Retreat Variation 6.9%; Wade-Smyslov Variation 3.9%; Vitolins Variation 2.5% |
| catala | 1400–2199 | 455 | 56% | 2 | 2 (40%) | 4 (43%) | 5 | Open Defense 26%; Closed 13%; Benoni Defense › Fianchetto Variation 2.0%; Bogo-Indian Defense › Retreat Variation 1.5%; Tarrasch Defense 0.4% | Open Defense 26% |
| benoni-moderna | 1400–2199 | 447 | 50% | 2 | 4 (47%) | 5 (49%) | 7 | King's Pawn Line 36%; Taimanov Variation 5.4%; Four Pawns Attack 3.4%; Snake Variation 2.5%; Pawn Storm Variation 1.6%; Mikenas Variation 0.9% | King's Pawn Line 36%; Taimanov Variation 5.4%; Four Pawns Attack 3.4%; Snake Variation 2.5% |
| gambito-benko | 1400–1799 | 390 | 52% | 3 | 6 (41%) | 10 (47%) | 17 | Benko Gambit Accepted › Fully Accepted Variation 14%; Zaitsev System 11%; Benko Gambit Accepted › Modern Variation 5.9%; Benko Gambit Accepted › Pawn Return Variation 4.9%; Benko Gambit Declined › Main Line 2.8%; Benko Gambit Accepted › Yugoslav 2.6% | Benko Gambit Accepted › Fully Accepted Variation 14%; Zaitsev System 11%; Benko Gambit Accepted › Modern Variation 5.9%; Benko Gambit Accepted › Pawn Return Variation 4.9%; Benko Gambit Declined › Main Line 2.8%; Benko Gambit Accepted › Yugoslav 2.6% |
| holandesa | 1400–1799 | 6.167 | 49% | 3 | 7 (45%) | 9 (47%) | 28 | Queen's Knight Variation 16%; Raphael Variation 9.1%; Normal Variation 6.1%; Rubinstein Variation 4.6%; Hopton Attack 4.2%; Classical Variation 2.4% | Queen's Knight Variation 16%; Raphael Variation 9.1%; Normal Variation 6.1%; Rubinstein Variation 4.6%; Hopton Attack 4.2%; Classical Variation 2.4%; Staunton Gambit 2.2% |
| budapeste | 1000–1799 | 1.363 | 52% | 1 | 1 (48%) | 1 (48%) | 1 | Budapest Gambit Accepted 48% | — |
| london | 600–1399 | 892 | 100% | 0 | 0 (0.0%) | 0 (0.0%) | 0 |  | — |
| colle | 600–1399 | 1.061 | 81% | 1 | 2 (19%) | 2 (19%) | 3 | Anti-Colle 16%; Grünfeld Formation 2.3%; Rubinstein Opening › Semi-Slav Defense 0.0% | Anti-Colle 16%; Grünfeld Formation 2.3% |
| trompowsky | 1000–1799 | 2.078 | 66% | 1 | 3 (33%) | 3 (33%) | 5 | Classical Defense 26%; Edge Variation 5.0%; Raptor Variation 2.1%; Borg Variation 0.9%; Poisoned Pawn Variation 0.0% | Classical Defense 26%; Edge Variation 5.0%; Raptor Variation 2.1% |
| inglesa | 1400–1799 | 36.097 | 7.3% | 7 | 7 (87%) | 10 (91%) | 6 | King's English Variation 29%; Anglo-Indian Defense 14%; Anglo-Scandinavian Defense 11%; Symmetrical Variation 11%; Agincourt Defense 11%; Caro-Kann Defensive System 6.4% | Anglo-Indian Defense 14%; Anglo-Scandinavian Defense 11%; Symmetrical Variation 11%; Agincourt Defense 11%; Caro-Kann Defensive System 6.4%; Great Snake Variation 5.7% |
| reti | 1400–1799 | 1.789 | 49% | 2 | 2 (47%) | 5 (51%) | 5 | Réti Accepted 28%; Advance Variation 19%; Reversed Blumenfeld Gambit 1.5%; Réti Gambit 1.3%; Anglo-Slav Variation 1.2% | Réti Accepted 28%; Advance Variation 19% |
| bird | 1000–1799 | 16.640 | 53% | 2 | 2 (43%) | 3 (45%) | 16 | Dutch Variation 36%; From's Gambit 7.5%; Schlechter Gambit 1.7%; Williams Gambit 0.5%; Lasker Gambit 0.4%; Sturm Gambit 0.3% | From's Gambit 7.5% |
| larsen | 1000–1799 | 20.675 | 25% | 4 | 5 (73%) | 5 (73%) | 11 | Modern Variation 29%; Classical Variation 26%; Indian Variation 8.8%; English Variation 6.2%; Symmetrical Variation 3.0%; Dutch Variation 0.8% | Classical Variation 26%; Indian Variation 8.8%; English Variation 6.2%; Symmetrical Variation 3.0% |
| ataque-indio-rei | 1000–1399 | 1.209 | 77% | 1 | 4 (22%) | 4 (22%) | 8 | Keres Variation 9.5%; French Variation 4.8%; Omega-Delta Gambit 4.1%; Sicilian Variation 3.5%; Double Fianchetto 0.7%; Zukertort Opening › Reversed Grünfeld 0.4% | Keres Variation 9.5%; French Variation 4.8%; Omega-Delta Gambit 4.1%; Sicilian Variation 3.5% |

### Tabela B2 — continuações por lances (sem depender de nomes; contam só a ordem de lances)

"Top-N cobre" = parte das partidas que passam pela âncora (faixa-alvo) coberta pelas N continuações mais jogadas de 4/6/8 meios-lances (partidas que terminam antes não entram na soma; por isso os números caem com a profundidade). Serve de contraprova onde o Lichess não tem nomes (Londres, Colle, Ataque Índio do Rei etc.).

| Ficha | Âncora (lances) | Partidas | Top-10 em +4 | Top-20 em +6 | Top-30 em +8 | 3 continuações mais jogadas (+4 meios-lances) |
|---|---|---:|---:|---:|---:|---|
| italiana | e4 e5 Nf3 Nc6 Bc4 Bc5 | 18.936 | 24% | 17% | 11% | c3 Nf6 d4 exd4 7.5%; c3 d6 d4 exd4 4.8%; d3 Nf6 Ng5 O-O 1.9% |
| gambito-evans | e4 e5 Nf3 Nc6 Bc4 Bc5 b4 | 1.084 | 69% | 55% | 35% | Bxb4 c3 Bc5 d4 27%; Bxb4 c3 Ba5 d4 16%; Bxb4 c3 Be7 d4 9.5% |
| dois-cavalos | e4 e5 Nf3 Nc6 Bc4 Nf6 | 20.612 | 31% | 20% | 14% | Ng5 d5 exd5 Na5 8.6%; Ng5 d5 exd5 Nxd5 8.0%; d3 d5 exd5 Nxd5 2.9% |
| espanhola | e4 e5 Nf3 Nc6 Bb5 | 30.367 | 23% | 12% | 8.1% | a6 Ba4 Nf6 O-O 5.0%; a6 Ba4 b5 Bb3 3.6%; a6 Bxc6 dxc6 O-O 2.5% |
| escocesa | e4 e5 Nf3 Nc6 d4 | 29.362 | 44% | 22% | 9.7% | exd4 Nxd4 Nxd4 Qxd4 21%; exd4 Nxd4 Bc5 Nxc6 4.7%; exd4 Nxd4 Bc5 Be3 3.7% |
| ponziani | e4 e5 Nf3 Nc6 c3 | 3.576 | 46% | 30% | 13% | Bc5 d4 exd4 cxd4 16%; Nf6 d4 exd4 e5 10%; Nf6 d4 exd4 cxd4 7.6% |
| quatro-cavalos | e4 e5 Nf3 Nc6 Nc3 Nf6 | 6.377 | 27% | 15% | 6.3% | d4 exd4 Nxd4 Nxd4 6.9%; Bc4 Bc5 O-O O-O 2.9%; Bc4 Nxe4 Nxe4 d5 2.9% |
| petrov | e4 e5 Nf3 Nf6 | 23.049 | 24% | 15% | 7.3% | Nxe5 Nc6 Nxc6 dxc6 7.6%; Nxe5 d6 Nf3 Nxe4 4.0%; Nc3 Nc6 Bc4 Bc5 2.8% |
| philidor | e4 e5 Nf3 d6 | 21.751 | 16% | 9.3% | 4.9% | Bc4 Bg4 h3 Bxf3 2.4%; Bc4 Be6 Bxe6 fxe6 2.3%; d4 exd4 Nxd4 Nf6 2.2% |
| vienense | e4 e5 Nc3 | 17.978 | 20% | 8.9% | 5.3% | Nc6 Bc4 Nf6 d3 2.9%; Nc6 Nf3 Nf6 Bc4 2.8%; Nf6 f4 exf4 e5 2.7% |
| gambito-rei | e4 e5 f4 | 21.141 | 29% | 12% | 5.2% | Nc6 Nf3 d6 Bc4 4.2%; Nc6 Nf3 exf4 d4 3.4%; exf4 Nf3 g5 Bc4 3.1% |
| gambito-danes | e4 e5 d4 exd4 c3 | 2.673 | 43% | 21% | 8.9% | dxc3 Bc4 cxb2 Bxb2 25%; dxc3 Bc4 d6 Nf3 3.1%; dxc3 Bc4 Nc6 Nf3 3.1% |
| siciliana-najdorf | e4 c5 Nf3 d6 d4 cxd4 Nxd4 Nf6 Nc3 a6 | 3.926 | 28% | 16% | 11% | Be3 e5 Nb3 Be6 7.5%; Bg5 e6 f4 Be7 5.1%; f3 e5 Nb3 Be6 2.9% |
| siciliana-dragao | e4 c5 Nf3 d6 d4 cxd4 Nxd4 Nf6 Nc3 g6 | 806 | 41% | 26% | 16% | Be3 Bg7 f3 O-O 8.9%; f3 Bg7 Be3 O-O 6.8%; Bc4 Bg7 O-O O-O 6.5% |
| siciliana-scheveningen | e4 c5 Nf3 e6 d4 cxd4 Nxd4 Nf6 Nc3 d6 | 39 | 10% | 0.0% | 0.0% | Be3 a6 Be2 b5 5.1%; Bg5 Be7 Bb5+ Bd7 5.1% |
| siciliana-sveshnikov | e4 c5 Nf3 Nc6 d4 cxd4 Nxd4 Nf6 Nc3 e5 | 875 | 63% | 59% | 49% | Ndb5 d6 Bg5 a6 35%; Ndb5 d6 Nd5 Nxd5 11%; Nxc6 bxc6 Bc4 Bb4 3.4% |
| siciliana-alapin | e4 c5 c3 | 7.979 | 61% | 34% | 16% | Nc6 d4 cxd4 cxd4 25%; d6 d4 cxd4 cxd4 11%; e6 d4 cxd4 cxd4 7.0% |
| siciliana-rossolimo | e4 c5 Nf3 Nc6 Bb5 | 3.603 | 26% | 10% | 5.0% | a6 Bxc6 bxc6 O-O 4.8%; Nd4 Nxd4 cxd4 O-O 3.6%; d6 Bxc6+ bxc6 O-O 3.3% |
| smith-morra | e4 c5 d4 cxd4 c3 | 3.852 | 51% | 31% | 13% | dxc3 Nxc3 Nc6 Nf3 17%; dxc3 Nxc3 e6 Nf3 7.9%; dxc3 Nxc3 Nc6 Bc4 7.3% |
| francesa | e4 e6 | 109.363 | 42% | 24% | 9.2% | Nf3 d5 exd5 exd5 11%; d4 d5 exd5 exd5 9.1%; d4 d5 e5 c5 8.7% |
| caro-kann | e4 c6 | 77.810 | 64% | 35% | 14% | Nf3 d5 exd5 cxd5 18%; d4 d5 exd5 cxd5 11%; d4 d5 e5 Bf5 8.3% |
| pirc | e4 d6 d4 Nf6 Nc3 g6 | 2.755 | 32% | 13% | 8.0% | Nf3 Bg7 Bc4 O-O 5.4%; Nf3 Bg7 Bd3 O-O 5.0%; f4 Bg7 Nf3 O-O 4.4% |
| moderna | e4 g6 | 26.138 | 28% | 9.1% | 3.6% | d4 Bg7 Nf3 d6 5.4%; Nf3 Bg7 d4 d6 5.3%; Nf3 Bg7 d4 e6 3.5% |
| escandinava | e4 d5 | 60.187 | 42% | 19% | 6.3% | exd5 Qxd5 Nc3 Qd8 12%; exd5 Qxd5 Nc3 Qa5 10%; exd5 Qxd5 Nc3 Qe6+ 5.7% |
| alekhine | e4 Nf6 | 10.992 | 41% | 25% | 14% | e5 Nd5 c4 Nb6 13%; e5 Nd5 d4 d6 8.7%; Nc3 d5 exd5 Nxd5 4.9% |
| gambito-dama-aceito | d4 d5 c4 dxc4 | 12.759 | 14% | 9.4% | 4.3% | Nc3 Nf6 e4 e6 1.8%; e3 Nf6 Bxc4 e6 1.7%; e3 b5 a4 c6 1.7% |
| gambito-dama-recusado | d4 d5 c4 e6 | 16.950 | 26% | 13% | 6.2% | Nc3 Nf6 Bg5 Be7 6.3%; Nc3 Nf6 cxd5 exd5 4.6%; cxd5 exd5 Nc3 Nf6 3.3% |
| eslava | d4 d5 c4 c6 | 9.480 | 24% | 10% | 4.7% | cxd5 cxd5 Nc3 Nf6 3.7%; Nc3 Nf6 Nf3 Bf5 3.5%; Nc3 Nf6 Nf3 e6 3.0% |
| semi-eslava | d4 d5 c4 c6 Nf3 Nf6 Nc3 e6 | 252 | 38% | 21% | 5.6% | Bg5 Be7 e3 O-O 9.1%; Bg5 Nbd7 e3 Qa5 5.2%; Bg5 Be7 e3 h6 4.4% |
| grunfeld | d4 Nf6 c4 g6 Nc3 d5 | 1.593 | 56% | 48% | 35% | cxd5 Nxd5 e4 Nxc3 33%; e3 Bg7 Nf3 O-O 3.8%; Nf3 Bg7 Bg5 Ne4 3.1% |
| india-rei | d4 Nf6 c4 g6 Nc3 Bg7 | 5.304 | 44% | 17% | 9.0% | e4 d6 Nf3 O-O 10%; e4 d6 f4 O-O 5.9%; e4 d6 f3 O-O 5.8% |
| nimzo-india | d4 Nf6 c4 e6 Nc3 Bb4 | 3.303 | 15% | 7.4% | 4.7% | a3 Bxc3+ bxc3 c5 2.4%; a3 Bxc3+ bxc3 O-O 2.1%; a3 Bxc3+ bxc3 b6 1.8% |
| india-dama | d4 Nf6 c4 e6 Nf3 b6 | 156 | 37% | 22% | 9.0% | g3 Bb7 Bg2 Be7 8.3%; g3 Bb7 Bg2 Bb4+ 7.1%; g3 Bb7 Bg2 d5 3.8% |
| bogo-india | d4 Nf6 c4 e6 Nf3 Bb4+ | 203 | 34% | 19% | 4.4% | Bd2 Bxd2+ Nbxd2 O-O 7.4%; Bd2 Bxd2+ Qxd2 O-O 4.9%; Bd2 Bxd2+ Nbxd2 d5 3.9% |
| catala | d4 Nf6 c4 e6 g3 | 455 | 50% | 38% | 17% | d5 Bg2 Be7 Nf3 13%; c5 d5 exd5 cxd5 6.4%; d5 Bg2 dxc4 Nf3 6.2% |
| benoni-moderna | d4 Nf6 c4 c5 d5 e6 | 447 | 85% | 74% | 53% | Nc3 exd5 cxd5 d6 69%; Nc3 exd5 cxd5 g6 3.4%; dxe6 fxe6 Nc3 d5 3.1% |
| gambito-benko | d4 Nf6 c4 c5 d5 b5 | 390 | 44% | 34% | 20% | cxb5 a6 bxa6 Bxa6 12%; b3 g6 Bb2 Bg7 4.9%; cxb5 a6 Nc3 axb5 4.6% |
| holandesa | d4 f5 | 6.167 | 30% | 13% | 5.5% | c4 Nf6 Nc3 e6 10%; Bf4 Nf6 e3 e6 4.1%; c4 Nf6 Nc3 g6 3.0% |
| budapeste | d4 Nf6 c4 e5 | 1.363 | 50% | 33% | 19% | Nc3 exd4 Qxd4 Nc6 11%; dxe5 Ng4 Nf3 Nc6 10%; dxe5 Ng4 Nf3 Bc5 10% |
| london | d4 d5 Nf3 Nf6 Bf4 | 892 | 21% | 11% | 3.8% | Bf5 e3 e6 Bd3 5.7%; e6 e3 Bd6 Bg3 2.7%; Bf5 e3 e6 c4 1.7% |
| colle | d4 d5 Nf3 Nf6 e3 | 1.061 | 16% | 9.6% | 3.9% | Bf5 Bd3 Bxd3 Qxd3 4.3%; e6 Bd3 Bd6 O-O 1.6%; Nc6 Bd3 Bg4 Nbd2 1.5% |
| trompowsky | d4 Nf6 Bg5 | 2.078 | 20% | 11% | 6.4% | g6 Bxf6 exf6 e3 3.1%; d5 Bxf6 exf6 e3 2.7%; e6 e4 Be7 e5 2.6% |
| inglesa | c4 | 36.097 | 18% | 10% | 4.4% | d5 cxd5 Qxd5 Nc3 4.9%; e5 Nc3 Nf6 g3 2.5%; c6 Nc3 d5 cxd5 1.8% |
| reti | Nf3 d5 c4 | 1.789 | 21% | 10% | 5.4% | dxc4 e3 Nf6 Bxc4 3.4%; d4 e3 dxe3 fxe3 3.3%; dxc4 e3 Nc6 Bxc4 2.7% |
| bird | f4 | 16.640 | 17% | 8.6% | 3.6% | d5 Nf3 Nc6 e3 2.7%; d5 Nf3 Nc6 g3 2.3%; d5 Nf3 c5 e3 1.8% |
| larsen | b3 | 20.675 | 23% | 11% | 4.2% | e5 Bb2 Nc6 e3 6.7%; e5 Bb2 Nc6 g3 2.8%; d5 Bb2 Nc6 e3 2.4% |
| ataque-indio-rei | Nf3 d5 g3 | 1.209 | 37% | 18% | 7.4% | Nc6 Bg2 e5 d3 9.5%; Nc6 Bg2 e5 O-O 4.6%; Nc6 Bg2 Nf6 O-O 4.2% |

### Tabela C — popularidade por faixa de Elo (partidas na abertura, % do total da faixa)

| Ficha | <1200 (n) | 1200-1599 (n) | 1600-1999 (n) | 2000+ (n) | <1200 (%) | 1200-1599 (%) | 1600-1999 (%) | 2000+ (%) |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| italiana | 3.333 | 8.057 | 7.546 | 1.922 | 1.32% | 1.44% | 1.10% | 0.58% |
| gambito-evans | 83 | 418 | 583 | 201 | 0.03% | 0.07% | 0.08% | 0.06% |
| dois-cavalos | 5.360 | 8.688 | 6.564 | 2.174 | 2.12% | 1.56% | 0.95% | 0.65% |
| espanhola | 4.763 | 10.968 | 10.256 | 4.380 | 1.89% | 1.96% | 1.49% | 1.32% |
| escocesa | 5.483 | 12.909 | 10.970 | 2.555 | 2.17% | 2.31% | 1.59% | 0.77% |
| ponziani | 1.140 | 2.436 | 1.954 | 342 | 0.45% | 0.44% | 0.28% | 0.10% |
| quatro-cavalos | 3.232 | 3.145 | 1.804 | 689 | 1.28% | 0.56% | 0.26% | 0.21% |
| petrov | 6.384 | 9.190 | 7.475 | 2.185 | 2.53% | 1.65% | 1.09% | 0.66% |
| philidor | 6.643 | 15.108 | 11.516 | 1.684 | 2.63% | 2.71% | 1.67% | 0.51% |
| vienense | 6.076 | 11.902 | 11.415 | 3.649 | 2.41% | 2.13% | 1.66% | 1.10% |
| gambito-rei | 2.263 | 7.968 | 10.910 | 2.138 | 0.90% | 1.43% | 1.58% | 0.64% |
| gambito-danes | 523 | 2.150 | 2.289 | 605 | 0.21% | 0.39% | 0.33% | 0.18% |
| siciliana-najdorf | 38 | 331 | 1.575 | 2.020 | 0.02% | 0.06% | 0.23% | 0.61% |
| siciliana-dragao | 25 | 176 | 630 | 783 | 0.01% | 0.03% | 0.09% | 0.24% |
| siciliana-scheveningen | 0 | 9 | 30 | 76 | 0.00% | 0.00% | 0.00% | 0.02% |
| siciliana-sveshnikov | 8 | 75 | 329 | 471 | 0.00% | 0.01% | 0.05% | 0.14% |
| siciliana-alapin | 423 | 2.326 | 5.230 | 3.003 | 0.17% | 0.42% | 0.76% | 0.90% |
| siciliana-rossolimo | 229 | 1.269 | 2.105 | 1.296 | 0.09% | 0.23% | 0.31% | 0.39% |
| smith-morra | 113 | 990 | 2.749 | 1.838 | 0.04% | 0.18% | 0.40% | 0.55% |
| francesa | 11.040 | 32.374 | 45.111 | 20.838 | 4.37% | 5.80% | 6.55% | 6.27% |
| caro-kann | 10.142 | 29.063 | 38.605 | 19.056 | 4.02% | 5.21% | 5.61% | 5.74% |
| pirc | 447 | 1.207 | 1.548 | 1.056 | 0.18% | 0.22% | 0.22% | 0.32% |
| moderna | 3.298 | 10.746 | 15.392 | 7.427 | 1.31% | 1.92% | 2.24% | 2.24% |
| escandinava | 19.790 | 40.397 | 46.620 | 16.607 | 7.84% | 7.24% | 6.77% | 5.00% |
| alekhine | 2.927 | 3.965 | 7.027 | 5.273 | 1.16% | 0.71% | 1.02% | 1.59% |
| gambito-dama-aceito | 2.481 | 5.499 | 4.779 | 1.185 | 0.98% | 0.98% | 0.69% | 0.36% |
| gambito-dama-recusado | 1.211 | 4.304 | 7.426 | 4.009 | 0.48% | 0.77% | 1.08% | 1.21% |
| eslava | 660 | 2.990 | 5.830 | 3.160 | 0.26% | 0.54% | 0.85% | 0.95% |
| semi-eslava | 8 | 32 | 86 | 134 | 0.00% | 0.01% | 0.01% | 0.04% |
| grunfeld | 8 | 115 | 700 | 778 | 0.00% | 0.02% | 0.10% | 0.23% |
| india-rei | 177 | 1.008 | 2.410 | 1.886 | 0.07% | 0.18% | 0.35% | 0.57% |
| nimzo-india | 57 | 402 | 1.439 | 1.462 | 0.02% | 0.07% | 0.21% | 0.44% |
| india-dama | 2 | 20 | 136 | 331 | 0.00% | 0.00% | 0.02% | 0.10% |
| bogo-india | 6 | 42 | 161 | 304 | 0.00% | 0.01% | 0.02% | 0.09% |
| catala | 2 | 26 | 89 | 340 | 0.00% | 0.00% | 0.01% | 0.10% |
| benoni-moderna | 3 | 30 | 153 | 264 | 0.00% | 0.01% | 0.02% | 0.08% |
| gambito-benko | 6 | 39 | 351 | 602 | 0.00% | 0.01% | 0.05% | 0.18% |
| holandesa | 732 | 2.323 | 3.844 | 2.103 | 0.29% | 0.42% | 0.56% | 0.63% |
| budapeste | 25 | 315 | 1.023 | 682 | 0.01% | 0.06% | 0.15% | 0.21% |
| london | 255 | 637 | 1.099 | 711 | 0.10% | 0.11% | 0.16% | 0.21% |
| colle | 290 | 771 | 1.116 | 498 | 0.11% | 0.14% | 0.16% | 0.15% |
| trompowsky | 172 | 644 | 1.262 | 1.255 | 0.07% | 0.12% | 0.18% | 0.38% |
| inglesa | 3.629 | 12.875 | 23.222 | 15.626 | 1.44% | 2.31% | 3.37% | 4.70% |
| reti | 178 | 596 | 1.193 | 886 | 0.07% | 0.11% | 0.17% | 0.27% |
| bird | 2.176 | 5.432 | 9.032 | 4.176 | 0.86% | 0.97% | 1.31% | 1.26% |
| larsen | 2.049 | 7.031 | 11.595 | 8.846 | 0.81% | 1.26% | 1.68% | 2.66% |
| ataque-indio-rei | 388 | 821 | 1.583 | 2.077 | 0.15% | 0.15% | 0.23% | 0.63% |

### Tabela D — corte proposto (regra: ≥2% na faixa-alvo, máx. 8; mín. 3)

"Já tem" = variantes do corte que alguma variação da ficha ou linha do pacote já toca. "A produzir" = linhas novas ou a reescrever (variantes do corte menos as já cobertas, mais as "por lances" quando a abertura tem menos de 3 variantes nomeadas).

| Ficha | Nº no corte | Cobre (variantes) | + linha-base | Já tem | A produzir | "Por lances" | Variantes do corte (ECO) |
|---|---:|---:|---:|---:|---:|---:|---|
| italiana | 5 | 66% | 94% | 1 | 4 | 0 | Classical Variation (C53); Giuoco Pianissimo (C50); Four Knights Game › Italian Variation (C50); Rosentreter Gambit (C50); Evans Gambit (C51) |
| gambito-evans | 8 | 74% | 91% | 1 | 7 | 0 | McDonnell Defense (C51); Evans Gambit Declined (C51); Anderssen Variation (C51); Pierce Defense (C52); Main Line (C52); Harding Variation (C51); Compromised Defense (C52); Stone-Ware Variation (C51) |
| dois-cavalos | 8 | 73% | 89% | 1 | 7 | 0 | Modern Bishop's Opening (C55); Four Knights Game › Italian Variation (C47); Giuoco Pianissimo (C50); Polerio Defense (C58); Knight Attack (C57); Fried Liver Attack (C57); Traxler Counterattack (C57); Scotch Game › Scotch Gambit (C44) |
| espanhola | 8 | 89% | 94% | 2 | 6 | 0 | Steinitz Defense (C62); Berlin Defense (C65); Classical Variation (C64); Morphy Defense (C70); Exchange Variation (C68); Cozio Defense (C60); Bird Variation (C61); Schliemann Defense (C63) |
| escocesa | 5 | 33% | 94% | 1 | 4 | 0 | Scotch Gambit (C44); Classical Variation (C45); Schmidt Variation (C45); Göring Gambit (C44); Haxo Gambit (C44) |
| ponziani | 3 | 48% | 98% | 1 | 2 | 0 | Jaenisch Counterattack (C44); Neumann Gambit (C44); Ponziani Countergambit (C44) |
| quatro-cavalos | 4 | 43% | 97% | 2 | 2 | 0 | Spanish Variation (C48); Scotch Variation Accepted (C47); Scotch Variation (C47); Halloween Gambit (C47) |
| petrov | 5 | 75% | 93% | 0 | 5 | 0 | Three Knights Game (C42); Italian Variation (C42); Modern Attack (C43); Stafford Gambit Accepted (C42); Damiano Variation (C42) |
| philidor | 3 | 13% | 97% | 0 | 3 | 0 | Exchange Variation (C41); Nimzowitsch Variation (C41); Lopez Countergambit (C41) |
| vienense | 6 | 72% | 97% | 2 | 4 | 0 | Max Lange Defense (C25); Falkbeer Variation (C26); Anderssen Defense (C25); Stanley Variation (C26); Vienna Gambit (C29); Vienna Gambit › with Max Lange Defense (C25) |
| gambito-rei | 8 | 62% | 79% | 2 | 6 | 0 | King's Gambit Declined › Queen's Knight Defense (C30); King's Gambit Declined › Falkbeer Countergambit (C31); King's Gambit Accepted › King's Knight's Gambit (C34); King's Gambit Accepted › MacLeod Defense (C34); King's Gambit Accepted › Fischer Defense (C34); King's Gambit Accepted › Schallopp Defense (C34); King's Gambit Accepted › Cunningham Defense (C35); King's Gambit Declined › Classical Variation (C30) |
| gambito-danes | 4 | 73% | 98% | 1 | 3 | 0 | Danish Gambit Accepted (C21); Danish Gambit Accepted › Classical Defense (C21); Danish Gambit Accepted › Copenhagen Defense (C21); Danish Gambit Declined › Sörensen Defense (C21) |
| siciliana-najdorf | 7 | 59% | 92% | 1 | 6 | 0 | English Attack (B90); Lipnitsky Attack (B90); Yates Variation (B90); Opocensky Variation (B92); Scheveningen Variation (B84); Adams Attack (B90); Amsterdam Variation (B93) |
| siciliana-dragao | 3 | 22% | 99% | 1 | 2 | 0 | Yugoslav Attack (B76); Classical Variation (B70); Levenfish Variation (B71) |
| siciliana-scheveningen | 3 | 15% | 100% | 0 | 3 | 1 | Classical Variation (B83); Sozin Attack (B86) |
| siciliana-sveshnikov | 4 | 58% | 99% | 1 | 3 | 0 | Sveshnikov Variation (B33); Exchange Variation (B33); Schlechter Variation (B33); Retreat Variation (B33) |
| siciliana-alapin | 3 | 11% | 99% | 1 | 2 | 1 | Barmen Defense (B22); Smith-Morra Declined (B22) |
| siciliana-rossolimo | 3 | 19% | 100% | 1 | 2 | 2 | Fianchetto Variation (B31) |
| smith-morra | 3 | 84% | 100% | 1 | 2 | 1 | Smith-Morra Gambit Accepted (B21); Smith-Morra Gambit Declined (B21) |
| francesa | 8 | 74% | 82% | 1 | 7 | 0 | Knight Variation (C00); Advance Variation (C02); Exchange Variation (C01); Normal Variation (C00); Queen's Knight (C00); La Bourdonnais Variation (C00); King's Indian Attack (C00); Tarrasch Variation (C03) |
| caro-kann | 5 | 37% | 89% | 1 | 4 | 0 | Advance Variation (B12); Exchange Variation (B13); Hillbilly Attack (B10); Breyer Variation (B10); Panov Attack (B13) |
| pirc | 4 | 67% | 99% | 0 | 4 | 0 | Classical Variation (B08); Byrne Variation (B07); Austrian Attack (B09); Kholmov System (B07) |
| moderna | 3 | 5.4% | 97% | 0 | 3 | 0 | Three Pawns Attack (B06); Standard Line (B06); Mongredien Defense (B06) |
| escandinava | 5 | 60% | 94% | 2 | 3 | 0 | Mieses-Kotrč Variation (B01); Valencian Variation (B01); Main Line (B01); Zukertort Opening › Tennison Gambit (A06); Modern Variation (B01) |
| alekhine | 7 | 46% | 92% | 0 | 7 | 0 | Two Pawns Attack (B02); Scandinavian Variation (B02); Normal Variation (B02); Maróczy Variation (B02); Krejcik Variation (B02); Mokele Mbembe (B02); Brooklyn Variation (B02) |
| gambito-dama-aceito | 5 | 57% | 96% | 0 | 5 | 0 | Old Variation (D20); Central Variation (D20); Saduleto Variation (D20); Normal Variation (D21); Accelerated Mannheim Variation (D20) |
| gambito-dama-recusado | 6 | 46% | 93% | 2 | 4 | 0 | Normal Defense (D35); Queen's Knight Variation (D31); Semi-Slav Defense › Accelerated Move Order (D31); Modern Variation (D50); Harrwitz Attack (D35); Tarrasch Defense (D32) |
| eslava | 3 | 24% | 94% | 0 | 3 | 0 | Exchange Variation (D10); Modern Line (D11); Three Knights Variation (D15) |
| semi-eslava | 4 | 16% | 94% | 0 | 4 | 0 | Queen's Gambit Declined (D52); Queen's Gambit Declined › Cambridge Springs Defense (D52); Botvinnik Variation (D44); Anti-Moscow Gambit (D43) |
| grunfeld | 6 | 81% | 99% | 1 | 5 | 0 | Exchange Variation (D85); Three Knights Variation (D90); Stockholm Variation (D80); Brinckmann Attack (D82); Russian Variation (D96); Lutikov Variation (D80) |
| india-rei | 6 | 56% | 90% | 2 | 4 | 0 | Normal Variation (E70); Four Pawns Attack (E76); Sämisch Variation (E80); Orthodox Variation (E91); Makogonov Variation (E71); Smyslov Variation (E61) |
| nimzo-india | 8 | 78% | 94% | 2 | 6 | 0 | Classical Variation (E32); Three Knights Variation (E21); Leningrad Variation (E30); Sämisch Variation (E24); Rubinstein System (E40); Kmoch Variation (E20); Normal Variation (E46); Spielmann Variation (E22) |
| india-dama | 8 | 79% | 96% | 0 | 8 | 0 | Kasparov Variation (E12); Fianchetto Variation (E15); Capablanca Variation (E16); Classical Variation (E17); Spassky System (E14); Miles Variation (E12); Kasparov-Petrosian Variation (E12); Petrosian Variation (E12) |
| bogo-india | 6 | 61% | 98% | 1 | 5 | 0 | Exchange Variation (E11); Nimzowitsch Variation (E11); Grünfeld Variation (E11); Retreat Variation (E11); Wade-Smyslov Variation (E11); Vitolins Variation (E11) |
| catala | 3 | 42% | 98% | 1 | 2 | 0 | Open Defense (E01); Closed (E06); Benoni Defense › Fianchetto Variation (A62) |
| benoni-moderna | 4 | 47% | 97% | 0 | 4 | 0 | King's Pawn Line (A65); Taimanov Variation (A67); Four Pawns Attack (A68); Snake Variation (A60) |
| gambito-benko | 6 | 41% | 93% | 0 | 6 | 0 | Benko Gambit Accepted › Fully Accepted Variation (A58); Zaitsev System (A57); Benko Gambit Accepted › Modern Variation (A57); Benko Gambit Accepted › Pawn Return Variation (A57); Benko Gambit Declined › Main Line (A57); Benko Gambit Accepted › Yugoslav (A59) |
| holandesa | 7 | 45% | 94% | 0 | 7 | 0 | Queen's Knight Variation (A85); Raphael Variation (A80); Normal Variation (A84); Rubinstein Variation (A84); Hopton Attack (A80); Classical Variation (A84); Staunton Gambit (A82) |
| budapeste | 3 | 48% | 100% | 1 | 2 | 2 | Budapest Gambit Accepted (A51) |
| london | 3 | 0.0% | 100% | 0 | 3 | 3 | — |
| colle | 3 | 19% | 100% | 0 | 3 | 1 | Anti-Colle (D04); Grünfeld Formation (D04) |
| trompowsky | 3 | 33% | 99% | 0 | 3 | 0 | Classical Defense (A45); Edge Variation (A45); Raptor Variation (A45) |
| inglesa | 7 | 87% | 95% | 1 | 6 | 0 | King's English Variation (A20); Anglo-Indian Defense (A15); Anglo-Scandinavian Defense (A10); Symmetrical Variation (A30); Agincourt Defense (A13); Caro-Kann Defensive System (A11); Great Snake Variation (A10) |
| reti | 3 | 48% | 97% | 0 | 3 | 0 | Réti Accepted (A09); Advance Variation (A09); Reversed Blumenfeld Gambit (A09) |
| bird | 3 | 45% | 98% | 1 | 2 | 0 | Dutch Variation (A03); From's Gambit (A02); Schlechter Gambit (A02) |
| larsen | 5 | 73% | 98% | 1 | 4 | 0 | Modern Variation (A01); Classical Variation (A01); Indian Variation (A01); English Variation (A01); Symmetrical Variation (A01) |
| ataque-indio-rei | 4 | 22% | 99% | 0 | 4 | 0 | Keres Variation (A07); French Variation (A08); Omega-Delta Gambit (A07); Sicilian Variation (A07) |
| **Total** | **231** | 57% | 91% | **37** | **194** | **11** | |

### Apêndice — variantes de 1º nível com ≥1% das partidas na faixa-alvo (candidatas ao corte), com ECO, PGN e participação por faixa

Participação = partidas da variante ÷ partidas que passam pela âncora, em cada faixa de Elo do Lichess. "Já tem" = alguma variação da ficha ou linha do pacote passa por essa variante (prefixo de lances). PGN = a entrada mais curta do chess-openings para a variante.


#### italiana — Abertura Italiana (Giuoco Piano) (C50 Italian Game: Giuoco Piano)

| Variante | ECO | PGN | <1200 | 1200–1599 | 1600–1999 | 2000+ | Já tem |
|---|---|---|---:|---:|---:|---:|:-:|
| Classical Variation | C53 | 1.e4 e5 2.Nf3 Nc6 3.Bc4 Bc5 4.c3 | 18% | 24% | 33% | 35% | sim |
| Giuoco Pianissimo | C50 | 1.e4 e5 2.Nf3 Nc6 3.Bc4 Bc5 4.d3 | 27% | 25% | 19% | 20% | não |
| Four Knights Game › Italian Variation | C50 | 1.e4 e5 2.Nf3 Nc6 3.Bc4 Bc5 4.Nc3 Nf6 | 8.4% | 7.3% | 5.6% | 3.9% | não |
| Rosentreter Gambit | C50 | 1.e4 e5 2.Nf3 Nc6 3.Bc4 Bc5 4.d4 | 5.5% | 5.6% | 5.0% | 3.9% | não |
| Evans Gambit | C51 | 1.e4 e5 2.Nf3 Nc6 3.Bc4 Bc5 4.b4 | 2.0% | 4.2% | 6.5% | 9.3% | não |
| Greco's Attack | C54 | 1.e4 e5 2.Nf3 Nc6 3.Bc4 Bc5 4.c3 Nf6 5.d4 exd4 6.cxd4 Bb4+ 7.Nc3 | 1.0% | 1.9% | 1.5% | 0.7% | sim |
| Deutz Gambit | C50 | 1.e4 e5 2.Nf3 Nc6 3.Bc4 Bc5 4.O-O Nf6 5.d4 | 0.6% | 0.9% | 2.1% | 3.7% | não |

#### gambito-evans — Gambito Evans (C51 Italian Game: Evans Gambit)

| Variante | ECO | PGN | <1200 | 1200–1599 | 1600–1999 | 2000+ | Já tem |
|---|---|---|---:|---:|---:|---:|:-:|
| McDonnell Defense | C51 | 1.e4 e5 2.Nf3 Nc6 3.Bc4 Bc5 4.b4 Bxb4 5.c3 Bc5 | 25% | 31% | 23% | 13% | não |
| Evans Gambit Declined | C51 | 1.e4 e5 2.Nf3 Nc6 3.Bc4 Bc5 4.b4 Bb6 | 17% | 19% | 15% | 9.5% | não |
| Anderssen Variation | C51 | 1.e4 e5 2.Nf3 Nc6 3.Bc4 Bc5 4.b4 Bxb4 5.c3 Be7 | 6.0% | 8.9% | 16% | 16% | não |
| Pierce Defense | C52 | 1.e4 e5 2.Nf3 Nc6 3.Bc4 Bc5 4.b4 Bxb4 5.c3 Ba5 6.d4 exd4 | 6.0% | 5.3% | 10% | 16% | sim |
| Main Line | C52 | 1.e4 e5 2.Nf3 Nc6 3.Bc4 Bc5 4.b4 Bxb4 5.c3 Ba5 | 1.2% | 2.2% | 4.8% | 4.5% | não |
| Harding Variation | C51 | 1.e4 e5 2.Nf3 Nc6 3.Bc4 Bc5 4.b4 Bxb4 5.c3 Bc5 6.d4 exd4 7.cxd4 Bb4+ 8.Bd2 | 4.8% | 4.3% | 1.7% | 1.5% | não |
| Compromised Defense | C52 | 1.e4 e5 2.Nf3 Nc6 3.Bc4 Bc5 4.b4 Bxb4 5.c3 Ba5 6.d4 exd4 7.O-O dxc3 | 1.2% | 1.4% | 3.4% | 3.5% | não |
| Stone-Ware Variation | C51 | 1.e4 e5 2.Nf3 Nc6 3.Bc4 Bc5 4.b4 Bxb4 5.c3 Bd6 | 0.0% | 1.7% | 2.7% | 5.0% | não |
| Slow Variation | C52 | 1.e4 e5 2.Nf3 Nc6 3.Bc4 Bc5 4.b4 Bxb4 5.c3 Ba5 6.O-O | 0.0% | 1.7% | 2.4% | 2.5% | não |
| Bronstein Defense | C52 | 1.e4 e5 2.Nf3 Nc6 3.Bc4 Bc5 4.b4 Bxb4 5.c3 Ba5 6.d4 d6 | 0.0% | 1.0% | 2.1% | 7.5% | não |
| Mieses Defense | C52 | 1.e4 e5 2.Nf3 Nc6 3.Bc4 Bc5 4.b4 Bxb4 5.c3 Ba5 6.d4 exd4 7.O-O Nge7 | 0.0% | 1.2% | 1.5% | 4.5% | não |
| Evans Gambit Accepted | C51 | 1.e4 e5 2.Nf3 Nc6 3.Bc4 Bc5 4.b4 Bxb4 | 1.2% | 1.2% | 0.9% | 1.5% | não |
| Anderssen Defense | C52 | 1.e4 e5 2.Nf3 Nc6 3.Bc4 Bc5 4.b4 Bxb4 5.c3 Ba5 6.O-O Nf6 7.d4 exd4 | 0.0% | 1.2% | 1.0% | 1.0% | não |

#### dois-cavalos — Defesa dos Dois Cavalos (C55 Italian Game: Two Knights Defense)

| Variante | ECO | PGN | <1200 | 1200–1599 | 1600–1999 | 2000+ | Já tem |
|---|---|---|---:|---:|---:|---:|:-:|
| Modern Bishop's Opening | C55 | 1.e4 e5 2.Nf3 Nc6 3.Bc4 Nf6 4.d3 | 14% | 17% | 17% | 20% | não |
| Four Knights Game › Italian Variation | C47 | 1.e4 e5 2.Nf3 Nc6 3.Bc4 Nf6 4.Nc3 | 19% | 16% | 13% | 5.9% | não |
| Giuoco Pianissimo | C50 | 1.e4 e5 2.Nf3 Nc6 3.Bc4 Nf6 4.O-O Bc5 5.Nc3 d6 6.d3 | 11% | 15% | 19% | 23% | não |
| Polerio Defense | C58 | 1.e4 e5 2.Nf3 Nc6 3.Bc4 Nf6 4.Ng5 d5 5.exd5 Na5 | 5.1% | 8.5% | 9.8% | 11% | sim |
| Knight Attack | C57 | 1.e4 e5 2.Nf3 Nc6 3.Bc4 Nf6 4.Ng5 | 14% | 5.7% | 1.5% | 0.5% | não |
| Fried Liver Attack | C57 | 1.e4 e5 2.Nf3 Nc6 3.Bc4 Nf6 4.Ng5 d5 5.exd5 Nxd5 6.Nxf7 | 5.9% | 5.4% | 2.4% | 0.5% | não |
| Traxler Counterattack | C57 | 1.e4 e5 2.Nf3 Nc6 3.Bc4 Nf6 4.Ng5 Bc5 | 4.6% | 3.6% | 3.4% | 3.7% | não |
| Scotch Game › Scotch Gambit | C44 | 1.e4 e5 2.Nf3 Nc6 3.Bc4 Nf6 4.d4 exd4 | 2.3% | 3.1% | 3.6% | 2.4% | não |
| Fritz Variation | C57 | 1.e4 e5 2.Nf3 Nc6 3.Bc4 Nf6 4.Ng5 d5 5.exd5 Nd4 | 2.5% | 2.8% | 2.5% | 3.1% | não |
| Ponziani-Steinitz Gambit | C57 | 1.e4 e5 2.Nf3 Nc6 3.Bc4 Nf6 4.Ng5 Nxe4 | 2.6% | 2.3% | 1.4% | 1.0% | não |
| Open Variation | C56 | 1.e4 e5 2.Nf3 Nc6 3.Bc4 Nf6 4.d4 | 1.8% | 1.7% | 1.7% | 1.3% | não |
| Ulvestad Variation | C57 | 1.e4 e5 2.Nf3 Nc6 3.Bc4 Nf6 4.Ng5 d5 5.exd5 b5 | 0.6% | 1.2% | 2.5% | 3.4% | não |
| Scotch Gambit | C56 | 1.e4 e5 2.Nf3 Nc6 3.Bc4 Nf6 4.d4 exd4 5.O-O | 0.4% | 0.6% | 2.7% | 5.4% | não |

#### espanhola — Abertura Espanhola (Ruy Lopez) (C60 Ruy Lopez)

| Variante | ECO | PGN | <1200 | 1200–1599 | 1600–1999 | 2000+ | Já tem |
|---|---|---|---:|---:|---:|---:|:-:|
| Steinitz Defense | C62 | 1.e4 e5 2.Nf3 Nc6 3.Bb5 d6 | 16% | 26% | 25% | 7.3% | não |
| Berlin Defense | C65 | 1.e4 e5 2.Nf3 Nc6 3.Bb5 Nf6 | 28% | 20% | 16% | 23% | sim |
| Classical Variation | C64 | 1.e4 e5 2.Nf3 Nc6 3.Bb5 Bc5 | 12% | 13% | 18% | 11% | não |
| Morphy Defense | C70 | 1.e4 e5 2.Nf3 Nc6 3.Bb5 a6 | 7.3% | 7.6% | 14% | 24% | não |
| Exchange Variation | C68 | 1.e4 e5 2.Nf3 Nc6 3.Bb5 a6 4.Bxc6 | 13% | 8.8% | 7.6% | 8.1% | sim |
| Cozio Defense | C60 | 1.e4 e5 2.Nf3 Nc6 3.Bb5 Nge7 | 4.3% | 6.6% | 5.0% | 3.6% | não |
| Bird Variation | C61 | 1.e4 e5 2.Nf3 Nc6 3.Bb5 Nd4 | 5.8% | 5.5% | 4.6% | 2.4% | não |
| Schliemann Defense | C63 | 1.e4 e5 2.Nf3 Nc6 3.Bb5 f5 | 0.8% | 1.6% | 3.3% | 5.2% | não |
| Closed | C84 | 1.e4 e5 2.Nf3 Nc6 3.Bb5 a6 4.Ba4 Nf6 5.O-O Be7 | 0.1% | 0.2% | 1.2% | 6.5% | sim |
| Nürnberg Variation | C60 | 1.e4 e5 2.Nf3 Nc6 3.Bb5 f6 | 2.6% | 1.9% | 0.8% | 0.2% | não |

#### escocesa — Abertura Escocesa (C44 Scotch Game)

| Variante | ECO | PGN | <1200 | 1200–1599 | 1600–1999 | 2000+ | Já tem |
|---|---|---|---:|---:|---:|---:|:-:|
| Scotch Gambit | C44 | 1.e4 e5 2.Nf3 Nc6 3.d4 exd4 4.Bc4 | 6.5% | 11% | 16% | 22% | não |
| Classical Variation | C45 | 1.e4 e5 2.Nf3 Nc6 3.d4 exd4 4.Nxd4 Bc5 | 5.1% | 7.7% | 12% | 14% | sim |
| Schmidt Variation | C45 | 1.e4 e5 2.Nf3 Nc6 3.d4 exd4 4.Nxd4 Nf6 | 3.5% | 4.0% | 5.9% | 12% | não |
| Göring Gambit | C44 | 1.e4 e5 2.Nf3 Nc6 3.d4 exd4 4.c3 | 2.2% | 3.7% | 5.0% | 6.8% | não |
| Haxo Gambit | C44 | 1.e4 e5 2.Nf3 Nc6 3.d4 exd4 4.Bc4 Bc5 | 1.8% | 3.0% | 4.3% | 4.5% | não |
| Lolli Variation | C44 | 1.e4 e5 2.Nf3 Nc6 3.d4 Nxd4 | 3.0% | 1.9% | 1.3% | 0.3% | não |

#### ponziani — Abertura Ponziani (C44 Ponziani Opening)

| Variante | ECO | PGN | <1200 | 1200–1599 | 1600–1999 | 2000+ | Já tem |
|---|---|---|---:|---:|---:|---:|:-:|
| Jaenisch Counterattack | C44 | 1.e4 e5 2.Nf3 Nc6 3.c3 Nf6 | 47% | 43% | 38% | 39% | sim |
| Neumann Gambit | C44 | 1.e4 e5 2.Nf3 Nc6 3.c3 Nf6 4.Bc4 | 2.6% | 1.4% | 1.7% | 0.3% | não |
| Ponziani Countergambit | C44 | 1.e4 e5 2.Nf3 Nc6 3.c3 f5 | 0.8% | 2.3% | 3.6% | 6.4% | não |

#### quatro-cavalos — Quatro Cavalos (C47 Four Knights Game)

| Variante | ECO | PGN | <1200 | 1200–1599 | 1600–1999 | 2000+ | Já tem |
|---|---|---|---:|---:|---:|---:|:-:|
| Spanish Variation | C48 | 1.e4 e5 2.Nf3 Nc6 3.Nc3 Nf6 4.Bb5 | 18% | 20% | 19% | 26% | sim |
| Scotch Variation Accepted | C47 | 1.e4 e5 2.Nf3 Nc6 3.Nc3 Nf6 4.d4 exd4 | 11% | 16% | 23% | 23% | sim |
| Scotch Variation | C47 | 1.e4 e5 2.Nf3 Nc6 3.Nc3 Nf6 4.d4 | 7.3% | 8.3% | 6.9% | 10% | não |
| Halloween Gambit | C47 | 1.e4 e5 2.Nf3 Nc6 3.Nc3 Nf6 4.Nxe5 | 2.8% | 4.1% | 5.5% | 4.4% | não |
| Gunsberg Variation | C47 | 1.e4 e5 2.Nf3 Nc6 3.Nc3 Nf6 4.a3 | 1.2% | 2.3% | 2.5% | 7.1% | não |

#### petrov — Defesa Petrov (Russa) (C42 Petrov's Defense)

| Variante | ECO | PGN | <1200 | 1200–1599 | 1600–1999 | 2000+ | Já tem |
|---|---|---|---:|---:|---:|---:|:-:|
| Three Knights Game | C42 | 1.e4 e5 2.Nf3 Nf6 3.Nc3 | 34% | 34% | 34% | 28% | não |
| Italian Variation | C42 | 1.e4 e5 2.Nf3 Nf6 3.Bc4 | 19% | 20% | 19% | 11% | não |
| Modern Attack | C43 | 1.e4 e5 2.Nf3 Nf6 3.d4 | 6.5% | 8.1% | 10% | 16% | não |
| Stafford Gambit Accepted | C42 | 1.e4 e5 2.Nf3 Nf6 3.Nxe5 Nc6 4.Nxc6 dxc6 | 4.1% | 8.3% | 9.7% | 8.5% | não |
| Damiano Variation | C42 | 1.e4 e5 2.Nf3 Nf6 3.Nxe5 Nxe4 | 11% | 4.6% | 2.8% | 3.5% | não |
| Stafford Gambit | C42 | 1.e4 e5 2.Nf3 Nf6 3.Nxe5 Nc6 | 1.7% | 1.8% | 2.0% | 1.2% | não |
| Cozio Attack | C42 | 1.e4 e5 2.Nf3 Nf6 3.Nxe5 d6 4.Nf3 Nxe4 5.Qe2 | 0.8% | 1.7% | 1.8% | 1.7% | não |

#### philidor — Defesa Philidor (C41 Philidor Defense)

| Variante | ECO | PGN | <1200 | 1200–1599 | 1600–1999 | 2000+ | Já tem |
|---|---|---|---:|---:|---:|---:|:-:|
| Exchange Variation | C41 | 1.e4 e5 2.Nf3 d6 3.d4 exd4 | 6.5% | 12% | 18% | 22% | não |
| Nimzowitsch Variation | C41 | 1.e4 e5 2.Nf3 d6 3.d4 Nf6 | 1.7% | 1.0% | 0.8% | 1.4% | não |

#### vienense — Abertura Vienense (C25 Vienna Game)

| Variante | ECO | PGN | <1200 | 1200–1599 | 1600–1999 | 2000+ | Já tem |
|---|---|---|---:|---:|---:|---:|:-:|
| Max Lange Defense | C25 | 1.e4 e5 2.Nc3 Nc6 | 27% | 29% | 31% | 30% | não |
| Falkbeer Variation | C26 | 1.e4 e5 2.Nc3 Nf6 | 19% | 12% | 10% | 11% | não |
| Anderssen Defense | C25 | 1.e4 e5 2.Nc3 Bc5 | 8.3% | 8.9% | 8.2% | 4.1% | não |
| Stanley Variation | C26 | 1.e4 e5 2.Nc3 Nf6 3.Bc4 | 7.9% | 9.1% | 9.8% | 11% | sim |
| Vienna Gambit | C29 | 1.e4 e5 2.Nc3 Nf6 3.f4 | 6.9% | 8.4% | 8.0% | 8.7% | sim |
| Vienna Gambit › with Max Lange Defense | C25 | 1.e4 e5 2.Nc3 Nc6 3.f4 | 2.9% | 3.7% | 5.8% | 9.5% | não |
| Omaha Gambit | C25 | 1.e4 e5 2.Nc3 d6 3.f4 | 0.6% | 1.4% | 1.8% | 1.6% | não |

#### gambito-rei — Gambito do Rei (C30 King's Gambit)

| Variante | ECO | PGN | <1200 | 1200–1599 | 1600–1999 | 2000+ | Já tem |
|---|---|---|---:|---:|---:|---:|:-:|
| King's Gambit Declined › Queen's Knight Defense | C30 | 1.e4 e5 2.f4 Nc6 | 24% | 28% | 25% | 23% | não |
| King's Gambit Declined › Falkbeer Countergambit | C31 | 1.e4 e5 2.f4 d5 | 3.0% | 4.8% | 10% | 18% | sim |
| King's Gambit Accepted › King's Knight's Gambit | C34 | 1.e4 e5 2.f4 exf4 3.Nf3 | 9.6% | 7.8% | 6.4% | 2.9% | não |
| King's Gambit Accepted › MacLeod Defense | C34 | 1.e4 e5 2.f4 exf4 3.Nf3 Nc6 | 8.5% | 7.8% | 4.5% | 1.8% | não |
| King's Gambit Accepted › Fischer Defense | C34 | 1.e4 e5 2.f4 exf4 3.Nf3 d6 | 2.7% | 5.5% | 5.2% | 3.6% | sim |
| King's Gambit Accepted › Schallopp Defense | C34 | 1.e4 e5 2.f4 exf4 3.Nf3 Nf6 | 6.9% | 3.8% | 2.2% | 3.2% | não |
| King's Gambit Accepted › Cunningham Defense | C35 | 1.e4 e5 2.f4 exf4 3.Nf3 Be7 | 0.8% | 2.5% | 4.4% | 2.4% | não |
| King's Gambit Declined › Classical Variation | C30 | 1.e4 e5 2.f4 Bc5 | 3.1% | 2.7% | 3.3% | 4.3% | não |
| King's Gambit Declined › Petrov's Defense | C30 | 1.e4 e5 2.f4 Nf6 | 3.6% | 3.3% | 2.8% | 3.7% | não |
| King's Gambit Accepted › Modern Defense | C36 | 1.e4 e5 2.f4 exf4 3.Nf3 d5 | 2.7% | 2.8% | 3.1% | 3.5% | não |
| King's Gambit Accepted › Bishop's Gambit | C33 | 1.e4 e5 2.f4 exf4 3.Bc4 | 2.0% | 1.5% | 2.2% | 4.1% | não |
| King's Gambit Accepted › Becker Defense | C34 | 1.e4 e5 2.f4 exf4 3.Nf3 h6 | 0.7% | 1.6% | 1.8% | 1.8% | não |
| King's Gambit Declined › Falkbeer Countergambit Accepted | C31 | 1.e4 e5 2.f4 d5 3.exd5 | 0.5% | 1.6% | 1.9% | 0.9% | não |
| King's Gambit Accepted › Villemson Gambit | C33 | 1.e4 e5 2.f4 exf4 3.d4 | 3.4% | 1.3% | 0.8% | 0.8% | não |

#### gambito-danes — Gambito Danês (C21 Danish Gambit)

| Variante | ECO | PGN | <1200 | 1200–1599 | 1600–1999 | 2000+ | Já tem |
|---|---|---|---:|---:|---:|---:|:-:|
| Danish Gambit Accepted | C21 | 1.e4 e5 2.d4 exd4 3.c3 dxc3 | 61% | 59% | 49% | 42% | sim |
| Danish Gambit Accepted › Classical Defense | C21 | 1.e4 e5 2.d4 exd4 3.c3 dxc3 4.Bc4 cxb2 5.Bxb2 Nf6 | 6.3% | 5.3% | 3.2% | 1.7% | não |
| Danish Gambit Accepted › Copenhagen Defense | C21 | 1.e4 e5 2.d4 exd4 3.c3 dxc3 4.Bc4 cxb2 5.Bxb2 Bb4+ | 3.4% | 5.6% | 7.4% | 5.8% | não |
| Danish Gambit Declined › Sörensen Defense | C21 | 1.e4 e5 2.d4 exd4 3.c3 d5 | 2.1% | 3.0% | 8.1% | 20% | não |
| Danish Gambit Accepted › Chigorin Defense | C21 | 1.e4 e5 2.d4 exd4 3.c3 dxc3 4.Bc4 cxb2 5.Bxb2 Qe7 | 1.7% | 1.5% | 1.4% | 0.2% | não |

#### siciliana-najdorf — Siciliana, Variante Najdorf (B90 Sicilian Defense: Najdorf Variation)

| Variante | ECO | PGN | <1200 | 1200–1599 | 1600–1999 | 2000+ | Já tem |
|---|---|---|---:|---:|---:|---:|:-:|
| English Attack | B90 | 1.e4 c5 2.Nf3 d6 3.d4 cxd4 4.Nxd4 Nf6 5.Nc3 a6 6.Be3 | 16% | 11% | 17% | 23% | sim |
| Lipnitsky Attack | B90 | 1.e4 c5 2.Nf3 d6 3.d4 cxd4 4.Nxd4 Nf6 5.Nc3 a6 6.Bc4 | 11% | 15% | 10% | 9.2% | não |
| Yates Variation | B90 | 1.e4 c5 2.Nf3 d6 3.d4 cxd4 4.Nxd4 Nf6 5.Nc3 a6 6.Bd3 | 26% | 13% | 12% | 4.8% | não |
| Opocensky Variation | B92 | 1.e4 c5 2.Nf3 d6 3.d4 cxd4 4.Nxd4 Nf6 5.Nc3 a6 6.Be2 | 11% | 6.9% | 7.6% | 8.4% | não |
| Scheveningen Variation | B84 | 1.e4 c5 2.Nf3 d6 3.d4 cxd4 4.Nxd4 Nf6 5.Nc3 a6 6.Be2 e6 | 0.0% | 6.6% | 6.2% | 5.5% | não |
| Adams Attack | B90 | 1.e4 c5 2.Nf3 d6 3.d4 cxd4 4.Nxd4 Nf6 5.Nc3 a6 6.h3 | 0.0% | 1.8% | 3.0% | 5.3% | não |
| Amsterdam Variation | B93 | 1.e4 c5 2.Nf3 d6 3.d4 cxd4 4.Nxd4 Nf6 5.Nc3 a6 6.f4 | 5.3% | 1.8% | 2.2% | 2.7% | não |
| Zagreb Variation | B91 | 1.e4 c5 2.Nf3 d6 3.d4 cxd4 4.Nxd4 Nf6 5.Nc3 a6 6.g3 | 2.6% | 1.5% | 1.6% | 1.3% | não |
| Main Line | B99 | 1.e4 c5 2.Nf3 d6 3.d4 cxd4 4.Nxd4 Nf6 5.Nc3 a6 6.Bg5 e6 7.f4 Be7 8.Qf3 Qc7 9.O-O-O Nbd7 | 0.0% | 0.0% | 0.6% | 2.4% | não |
| Petronić Attack | B90 | 1.e4 c5 2.Nf3 d6 3.d4 cxd4 4.Nxd4 Nf6 5.Nc3 a6 6.Rg1 | 0.0% | 0.6% | 0.6% | 2.1% | não |

#### siciliana-dragao — Siciliana, Variante Dragão (B70 Sicilian Defense: Dragon Variation)

| Variante | ECO | PGN | <1200 | 1200–1599 | 1600–1999 | 2000+ | Já tem |
|---|---|---|---:|---:|---:|---:|:-:|
| Yugoslav Attack | B76 | 1.e4 c5 2.Nf3 d6 3.d4 cxd4 4.Nxd4 Nf6 5.Nc3 g6 6.Be3 Bg7 7.f3 O-O | 20% | 4.5% | 13% | 34% | sim |
| Classical Variation | B70 | 1.e4 c5 2.Nf3 d6 3.d4 cxd4 4.Nxd4 Nf6 5.Nc3 g6 6.Be2 | 0.0% | 6.3% | 10% | 13% | não |
| Levenfish Variation | B71 | 1.e4 c5 2.Nf3 d6 3.d4 cxd4 4.Nxd4 Nf6 5.Nc3 g6 6.f4 | 0.0% | 2.3% | 1.7% | 4.2% | não |
| Fianchetto Variation | B70 | 1.e4 c5 2.Nf3 d6 3.d4 cxd4 4.Nxd4 Nf6 5.Nc3 g6 6.g3 | 0.0% | 1.7% | 1.1% | 2.3% | não |

#### siciliana-scheveningen — Siciliana, Variante Scheveningen (B80 Sicilian Defense: Scheveningen Variation)

| Variante | ECO | PGN | <1200 | 1200–1599 | 1600–1999 | 2000+ | Já tem |
|---|---|---|---:|---:|---:|---:|:-:|
| Classical Variation | B83 | 1.e4 c5 2.Nf3 e6 3.d4 cxd4 4.Nxd4 Nf6 5.Nc3 d6 6.Be2 | 0.0% | 22% | 6.7% | 9.2% | não |
| Sozin Attack | B86 | 1.e4 c5 2.Nf3 e6 3.d4 cxd4 4.Nxd4 Nf6 5.Nc3 d6 6.Bc4 | 0.0% | 11% | 3.3% | 5.3% | não |

#### siciliana-sveshnikov — Siciliana, Variante Sveshnikov (B33 Sicilian Defense: Lasker-Pelikan Variation)

| Variante | ECO | PGN | <1200 | 1200–1599 | 1600–1999 | 2000+ | Já tem |
|---|---|---|---:|---:|---:|---:|:-:|
| Sveshnikov Variation | B33 | 1.e4 c5 2.Nf3 Nc6 3.d4 cxd4 4.Nxd4 Nf6 5.Nc3 e5 6.Ndb5 d6 7.Bg5 a6 8.Na3 b5 | 0.0% | 1.3% | 17% | 37% | sim |
| Exchange Variation | B33 | 1.e4 c5 2.Nf3 Nc6 3.d4 cxd4 4.Nxd4 Nf6 5.Nc3 e5 6.Nxc6 | 88% | 37% | 22% | 7.2% | não |
| Schlechter Variation | B33 | 1.e4 c5 2.Nf3 Nc6 3.d4 cxd4 4.Nxd4 Nf6 5.Nc3 e5 6.Nb3 | 0.0% | 12% | 10% | 8.1% | não |
| Retreat Variation | B33 | 1.e4 c5 2.Nf3 Nc6 3.d4 cxd4 4.Nxd4 Nf6 5.Nc3 e5 6.Nf3 | 0.0% | 20% | 8.8% | 3.4% | não |

#### siciliana-alapin — Siciliana Alapin (2.c3) (B22 Sicilian Defense: Alapin Variation)

| Variante | ECO | PGN | <1200 | 1200–1599 | 1600–1999 | 2000+ | Já tem |
|---|---|---|---:|---:|---:|---:|:-:|
| Barmen Defense | B22 | 1.e4 c5 2.c3 d5 3.exd5 Qxd5 | 1.4% | 3.8% | 10% | 17% | não |
| Smith-Morra Declined | B22 | 1.e4 c5 2.c3 Nf6 3.e5 Nd5 4.d4 cxd4 | 1.2% | 1.5% | 4.1% | 9.9% | sim |

#### siciliana-rossolimo — Siciliana Rossolimo (3.Bb5) (B30 Sicilian Defense: Nyezhmetdinov-Rossolimo Attack)

| Variante | ECO | PGN | <1200 | 1200–1599 | 1600–1999 | 2000+ | Já tem |
|---|---|---|---:|---:|---:|---:|:-:|
| Fianchetto Variation | B31 | 1.e4 c5 2.Nf3 Nc6 3.Bb5 g6 | 15% | 18% | 21% | 29% | sim |

#### smith-morra — Gambito Smith-Morra (B21 Sicilian Defense: Smith-Morra Gambit)

| Variante | ECO | PGN | <1200 | 1200–1599 | 1600–1999 | 2000+ | Já tem |
|---|---|---|---:|---:|---:|---:|:-:|
| Smith-Morra Gambit Accepted | B21 | 1.e4 c5 2.d4 cxd4 3.c3 dxc3 | 66% | 72% | 66% | 54% | sim |
| Smith-Morra Gambit Declined | B21 | 1.e4 c5 2.d4 cxd4 3.c3 Nf6 | 6.2% | 11% | 19% | 32% | não |

#### francesa — Defesa Francesa (C00 French Defense)

| Variante | ECO | PGN | <1200 | 1200–1599 | 1600–1999 | 2000+ | Já tem |
|---|---|---|---:|---:|---:|---:|:-:|
| Knight Variation | C00 | 1.e4 e6 2.Nf3 | 35% | 33% | 26% | 16% | não |
| Advance Variation | C02 | 1.e4 e6 2.d4 d5 3.e5 | 8.7% | 10% | 9.9% | 10% | não |
| Exchange Variation | C01 | 1.e4 e6 2.d4 d5 3.exd5 | 4.3% | 7.3% | 12% | 11% | sim |
| Normal Variation | C00 | 1.e4 e6 2.d4 | 9.3% | 9.5% | 9.2% | 6.5% | não |
| Queen's Knight | C00 | 1.e4 e6 2.Nc3 | 7.4% | 7.5% | 8.1% | 11% | não |
| La Bourdonnais Variation | C00 | 1.e4 e6 2.f4 | 2.2% | 3.9% | 5.5% | 2.2% | não |
| King's Indian Attack | C00 | 1.e4 e6 2.d3 | 3.1% | 3.2% | 3.1% | 5.0% | não |
| Tarrasch Variation | C03 | 1.e4 e6 2.d4 d5 3.Nd2 | 0.2% | 0.5% | 2.4% | 7.2% | não |
| Steinitz Attack | C00 | 1.e4 e6 2.e5 | 5.0% | 3.3% | 1.8% | 1.5% | não |
| Franco-Sicilian Defense | C00 | 1.e4 e6 2.d4 c5 | 1.2% | 2.0% | 1.8% | 1.6% | não |
| Rubinstein Variation | C10 | 1.e4 e6 2.d4 d5 3.Nc3 dxe4 | 0.4% | 0.7% | 1.7% | 3.4% | não |
| Steiner Variation | C00 | 1.e4 e6 2.c4 | 0.6% | 0.9% | 1.9% | 2.2% | não |
| Two Knights Variation | C00 | 1.e4 e6 2.Nf3 d5 3.Nc3 | 2.0% | 1.1% | 1.2% | 2.3% | não |
| Classical Variation | C11 | 1.e4 e6 2.d4 d5 3.Nc3 Nf6 | 0.4% | 0.6% | 1.4% | 2.6% | sim |
| Winawer Variation | C15 | 1.e4 e6 2.d4 d5 3.Nc3 Bb4 | 0.3% | 0.5% | 1.2% | 3.2% | sim |

#### caro-kann — Defesa Caro-Kann (B10 Caro-Kann Defense)

| Variante | ECO | PGN | <1200 | 1200–1599 | 1600–1999 | 2000+ | Já tem |
|---|---|---|---:|---:|---:|---:|:-:|
| Advance Variation | B12 | 1.e4 c6 2.d4 d5 3.e5 | 14% | 16% | 14% | 14% | sim |
| Exchange Variation | B13 | 1.e4 c6 2.d4 d5 3.exd5 | 7.2% | 8.4% | 11% | 11% | não |
| Hillbilly Attack | B10 | 1.e4 c6 2.Bc4 | 12% | 9.4% | 5.7% | 1.8% | não |
| Breyer Variation | B10 | 1.e4 c6 2.d3 | 3.0% | 2.8% | 2.9% | 3.2% | não |
| Panov Attack | B13 | 1.e4 c6 2.d4 d5 3.exd5 cxd5 4.c4 | 0.4% | 1.2% | 3.0% | 5.0% | não |
| Accelerated Panov Attack | B10 | 1.e4 c6 2.c4 | 0.9% | 1.5% | 2.3% | 3.4% | não |
| Two Knights Attack | B10 | 1.e4 c6 2.Nc3 d5 3.Nf3 | 1.1% | 1.2% | 1.9% | 4.3% | não |
| Maróczy Variation | B12 | 1.e4 c6 2.d4 d5 3.f3 | 0.8% | 1.1% | 1.7% | 2.3% | não |
| Tartakower Variation | B15 | 1.e4 c6 2.d4 d5 3.Nc3 dxe4 4.Nxe4 Nf6 5.Nxf6+ exf6 | 0.4% | 0.7% | 1.5% | 2.6% | não |

#### pirc — Defesa Pirc (B07 Pirc Defense)

| Variante | ECO | PGN | <1200 | 1200–1599 | 1600–1999 | 2000+ | Já tem |
|---|---|---|---:|---:|---:|---:|:-:|
| Classical Variation | B08 | 1.e4 d6 2.d4 Nf6 3.Nc3 g6 4.Nf3 | 40% | 37% | 29% | 21% | não |
| Byrne Variation | B07 | 1.e4 d6 2.d4 Nf6 3.Nc3 g6 4.Bg5 | 17% | 20% | 16% | 12% | não |
| Austrian Attack | B09 | 1.e4 d6 2.d4 Nf6 3.Nc3 g6 4.f4 | 4.9% | 7.8% | 13% | 18% | não |
| Kholmov System | B07 | 1.e4 d6 2.d4 Nf6 3.Nc3 g6 4.Bc4 | 4.3% | 6.4% | 6.3% | 4.7% | não |

#### moderna — Defesa Moderna (B06 Modern Defense)

| Variante | ECO | PGN | <1200 | 1200–1599 | 1600–1999 | 2000+ | Já tem |
|---|---|---|---:|---:|---:|---:|:-:|
| Three Pawns Attack | B06 | 1.e4 g6 2.d4 Bg7 3.f4 | 0.5% | 1.2% | 3.3% | 3.4% | não |
| Standard Line | B06 | 1.e4 g6 2.d4 Bg7 3.Nc3 | 0.8% | 1.0% | 1.8% | 5.5% | não |
| Mongredien Defense | B06 | 1.e4 g6 2.d4 Bg7 3.Nc3 b6 | 1.0% | 1.4% | 1.5% | 1.0% | não |

#### escandinava — Defesa Escandinava (B01 Scandinavian Defense)

| Variante | ECO | PGN | <1200 | 1200–1599 | 1600–1999 | 2000+ | Já tem |
|---|---|---|---:|---:|---:|---:|:-:|
| Mieses-Kotrč Variation | B01 | 1.e4 d5 2.exd5 Qxd5 | 22% | 22% | 21% | 17% | não |
| Valencian Variation | B01 | 1.e4 d5 2.exd5 Qxd5 3.Nc3 Qd8 | 8.4% | 14% | 15% | 12% | não |
| Main Line | B01 | 1.e4 d5 2.exd5 Qxd5 3.Nc3 Qa5 | 7.9% | 11% | 10% | 8.4% | sim |
| Zukertort Opening › Tennison Gambit | A06 | 1.e4 d5 2.Nf3 | 9.3% | 8.0% | 7.4% | 6.6% | não |
| Modern Variation | B01 | 1.e4 d5 2.exd5 Nf6 | 4.7% | 8.5% | 11% | 13% | sim |
| Gubinsky-Melts Defense | B01 | 1.e4 d5 2.exd5 Qxd5 3.Nc3 Qd6 | 0.9% | 1.5% | 1.8% | 2.5% | não |

#### alekhine — Defesa Alekhine (B02 Alekhine Defense)

| Variante | ECO | PGN | <1200 | 1200–1599 | 1600–1999 | 2000+ | Já tem |
|---|---|---|---:|---:|---:|---:|:-:|
| Two Pawns Attack | B02 | 1.e4 Nf6 2.e5 Nd5 3.c4 | 2.5% | 9.7% | 15% | 15% | não |
| Scandinavian Variation | B02 | 1.e4 Nf6 2.Nc3 d5 | 7.7% | 7.8% | 12% | 15% | não |
| Normal Variation | B02 | 1.e4 Nf6 2.e5 Nd5 | 5.0% | 6.8% | 7.6% | 6.8% | não |
| Maróczy Variation | B02 | 1.e4 Nf6 2.d3 | 8.8% | 6.6% | 5.4% | 4.9% | não |
| Krejcik Variation | B02 | 1.e4 Nf6 2.Bc4 | 7.0% | 4.9% | 2.7% | 0.8% | não |
| Mokele Mbembe | B02 | 1.e4 Nf6 2.e5 Ne4 | 4.2% | 3.8% | 2.7% | 1.0% | não |
| Brooklyn Variation | B02 | 1.e4 Nf6 2.e5 Ng8 | 2.0% | 2.7% | 2.4% | 2.8% | não |
| Modern Variation | B04 | 1.e4 Nf6 2.e5 Nd5 3.d4 d6 4.Nf3 | 0.3% | 1.3% | 2.0% | 4.3% | sim |
| Exchange Variation | B03 | 1.e4 Nf6 2.e5 Nd5 3.d4 d6 4.c4 Nb6 5.exd6 | 0.0% | 0.5% | 1.9% | 3.5% | não |
| Sämisch Attack | B02 | 1.e4 Nf6 2.e5 Nd5 3.Nc3 | 0.5% | 0.7% | 1.2% | 4.0% | não |

#### gambito-dama-aceito — Gambito da Dama Aceito (D20 Queen's Gambit Accepted)

| Variante | ECO | PGN | <1200 | 1200–1599 | 1600–1999 | 2000+ | Já tem |
|---|---|---|---:|---:|---:|---:|:-:|
| Old Variation | D20 | 1.d4 d5 2.c4 dxc4 3.e3 | 20% | 23% | 24% | 23% | não |
| Central Variation | D20 | 1.d4 d5 2.c4 dxc4 3.e4 Nf6 | 24% | 21% | 14% | 13% | não |
| Saduleto Variation | D20 | 1.d4 d5 2.c4 dxc4 3.e4 | 12% | 9.3% | 6.6% | 1.8% | não |
| Normal Variation | D21 | 1.d4 d5 2.c4 dxc4 3.Nf3 | 4.8% | 3.8% | 4.5% | 8.1% | não |
| Accelerated Mannheim Variation | D20 | 1.d4 d5 2.c4 dxc4 3.Qa4+ | 4.0% | 2.2% | 1.3% | 0.9% | não |
| Rosenthal Variation | D21 | 1.d4 d5 2.c4 dxc4 3.Nf3 e6 | 0.9% | 1.3% | 1.9% | 2.3% | não |

#### gambito-dama-recusado — Gambito da Dama Recusado (D30 Queen's Gambit Declined)

| Variante | ECO | PGN | <1200 | 1200–1599 | 1600–1999 | 2000+ | Já tem |
|---|---|---|---:|---:|---:|---:|:-:|
| Normal Defense | D35 | 1.d4 d5 2.c4 e6 3.Nc3 Nf6 | 11% | 17% | 21% | 25% | sim |
| Queen's Knight Variation | D31 | 1.d4 d5 2.c4 e6 3.Nc3 | 18% | 16% | 12% | 8.1% | não |
| Semi-Slav Defense › Accelerated Move Order | D31 | 1.d4 d5 2.c4 e6 3.Nc3 c6 | 3.7% | 4.4% | 6.9% | 6.3% | não |
| Modern Variation | D50 | 1.d4 d5 2.c4 e6 3.Nc3 Nf6 4.Bg5 | 2.7% | 3.9% | 4.2% | 3.0% | sim |
| Harrwitz Attack | D35 | 1.d4 d5 2.c4 e6 3.Nc3 Nf6 4.Bf4 | 1.7% | 2.2% | 2.7% | 1.6% | não |
| Tarrasch Defense | D32 | 1.d4 d5 2.c4 e6 3.Nc3 c5 | 2.0% | 2.3% | 2.2% | 1.9% | não |
| Tarrasch Defense | D32 | 1.d4 d5 2.c4 e6 3.Nc3 c5 4.cxd5 exd5 | 1.7% | 2.0% | 0.9% | 1.8% | não |
| Janowski Variation | D31 | 1.d4 d5 2.c4 e6 3.Nc3 a6 | 0.2% | 0.7% | 1.0% | 1.9% | não |

#### eslava — Defesa Eslava (D10 Slav Defense)

| Variante | ECO | PGN | <1200 | 1200–1599 | 1600–1999 | 2000+ | Já tem |
|---|---|---|---:|---:|---:|---:|:-:|
| Exchange Variation | D10 | 1.d4 d5 2.c4 c6 3.cxd5 | 11% | 12% | 11% | 14% | não |
| Modern Line | D11 | 1.d4 d5 2.c4 c6 3.Nf3 | 14% | 11% | 10% | 12% | não |
| Three Knights Variation | D15 | 1.d4 d5 2.c4 c6 3.Nf3 Nf6 4.Nc3 | 2.7% | 1.5% | 2.0% | 2.2% | não |
| Slav Gambit | D10 | 1.d4 d5 2.c4 c6 3.Nc3 dxc4 4.e4 | 3.0% | 1.5% | 0.9% | 0.4% | não |
| Semi-Slav Defense | D43 | 1.d4 d5 2.c4 c6 3.Nf3 Nf6 4.Nc3 e6 | 1.2% | 1.0% | 1.2% | 3.0% | não |

#### semi-eslava — Defesa Semi-Eslava (D43 Semi-Slav Defense)

| Variante | ECO | PGN | <1200 | 1200–1599 | 1600–1999 | 2000+ | Já tem |
|---|---|---|---:|---:|---:|---:|:-:|
| Queen's Gambit Declined | D52 | 1.d4 d5 2.c4 c6 3.Nf3 Nf6 4.Nc3 e6 5.Bg5 Nbd7 6.e3 | 0.0% | 3.1% | 10% | 2.2% | não |
| Queen's Gambit Declined › Cambridge Springs Defense | D52 | 1.d4 d5 2.c4 c6 3.Nf3 Nf6 4.Nc3 e6 5.Bg5 Nbd7 6.e3 Qa5 | 0.0% | 3.1% | 2.3% | 7.5% | não |
| Botvinnik Variation | D44 | 1.d4 d5 2.c4 c6 3.Nf3 Nf6 4.Nc3 e6 5.Bg5 dxc4 6.e4 | 0.0% | 0.0% | 0.0% | 6.0% | não |
| Anti-Moscow Gambit | D43 | 1.d4 d5 2.c4 c6 3.Nf3 Nf6 4.Nc3 e6 5.Bg5 h6 6.Bh4 | 0.0% | 3.1% | 2.3% | 3.0% | não |
| Moscow Variation | D43 | 1.d4 d5 2.c4 c6 3.Nf3 Nf6 4.Nc3 e6 5.Bg5 h6 6.Bxf6 Qxf6 | 0.0% | 0.0% | 1.2% | 3.0% | não |
| Semi-Slav Defense Accepted | D44 | 1.d4 d5 2.c4 c6 3.Nf3 Nf6 4.Nc3 e6 5.Bg5 dxc4 | 0.0% | 0.0% | 0.0% | 3.7% | não |

#### grunfeld — Defesa Grünfeld (D80 Grünfeld Defense)

| Variante | ECO | PGN | <1200 | 1200–1599 | 1600–1999 | 2000+ | Já tem |
|---|---|---|---:|---:|---:|---:|:-:|
| Exchange Variation | D85 | 1.d4 Nf6 2.c4 g6 3.Nc3 d5 4.cxd5 Nxd5 | 38% | 38% | 39% | 48% | sim |
| Three Knights Variation | D90 | 1.d4 Nf6 2.c4 g6 3.Nc3 d5 4.Nf3 | 13% | 20% | 19% | 19% | não |
| Stockholm Variation | D80 | 1.d4 Nf6 2.c4 g6 3.Nc3 d5 4.Bg5 | 13% | 7.0% | 9.1% | 7.1% | não |
| Brinckmann Attack | D82 | 1.d4 Nf6 2.c4 g6 3.Nc3 d5 4.Bf4 | 13% | 9.6% | 6.0% | 5.0% | não |
| Russian Variation | D96 | 1.d4 Nf6 2.c4 g6 3.Nc3 d5 4.Nf3 Bg7 5.Qb3 | 0.0% | 0.0% | 1.7% | 4.1% | não |
| Lutikov Variation | D80 | 1.d4 Nf6 2.c4 g6 3.Nc3 d5 4.f3 | 0.0% | 1.7% | 1.9% | 2.2% | não |

#### india-rei — Defesa Índia do Rei (E61 King's Indian Defense)

| Variante | ECO | PGN | <1200 | 1200–1599 | 1600–1999 | 2000+ | Já tem |
|---|---|---|---:|---:|---:|---:|:-:|
| Normal Variation | E70 | 1.d4 Nf6 2.c4 g6 3.Nc3 Bg7 4.e4 | 31% | 30% | 29% | 34% | não |
| Four Pawns Attack | E76 | 1.d4 Nf6 2.c4 g6 3.Nc3 Bg7 4.e4 d6 5.f4 | 5.1% | 5.9% | 8.9% | 7.2% | não |
| Sämisch Variation | E80 | 1.d4 Nf6 2.c4 g6 3.Nc3 Bg7 4.e4 d6 5.f3 | 2.3% | 1.9% | 5.7% | 9.6% | sim |
| Orthodox Variation | E91 | 1.d4 Nf6 2.c4 g6 3.Nc3 Bg7 4.e4 d6 5.Nf3 O-O 6.Be2 | 4.5% | 3.3% | 4.1% | 7.5% | sim |
| Makogonov Variation | E71 | 1.d4 Nf6 2.c4 g6 3.Nc3 Bg7 4.e4 d6 5.h3 | 0.6% | 3.3% | 4.0% | 2.1% | não |
| Smyslov Variation | E61 | 1.d4 Nf6 2.c4 g6 3.Nc3 Bg7 4.Nf3 d6 5.Bg5 | 1.7% | 1.6% | 2.9% | 2.1% | não |
| Accelerated Averbakh Variation | E70 | 1.d4 Nf6 2.c4 g6 3.Nc3 Bg7 4.e4 d6 5.Bg5 | 2.3% | 2.8% | 1.8% | 0.6% | não |
| Karpov System | E71 | 1.d4 Nf6 2.c4 g6 3.Nc3 Bg7 4.e4 d6 5.h3 O-O 6.Be3 | 0.6% | 0.4% | 0.6% | 2.6% | não |
| Averbakh Variation | E73 | 1.d4 Nf6 2.c4 g6 3.Nc3 Bg7 4.e4 d6 5.Be2 O-O 6.Bg5 | 0.0% | 0.4% | 0.7% | 2.3% | não |
| Semi-Averbakh System | E73 | 1.d4 Nf6 2.c4 g6 3.Nc3 Bg7 4.e4 d6 5.Be2 O-O 6.Be3 | 0.0% | 0.1% | 0.7% | 2.4% | não |
| Fianchetto Variation | E62 | 1.d4 Nf6 2.c4 g6 3.Nc3 Bg7 4.Nf3 d6 5.g3 | 1.1% | 0.4% | 1.0% | 1.5% | não |

#### nimzo-india — Defesa Nimzo-Índia (E20 Nimzo-Indian Defense)

| Variante | ECO | PGN | <1200 | 1200–1599 | 1600–1999 | 2000+ | Já tem |
|---|---|---|---:|---:|---:|---:|:-:|
| Classical Variation | E32 | 1.d4 Nf6 2.c4 e6 3.Nc3 Bb4 4.Qc2 | 8.8% | 10% | 15% | 24% | sim |
| Three Knights Variation | E21 | 1.d4 Nf6 2.c4 e6 3.Nc3 Bb4 4.Nf3 | 11% | 20% | 19% | 14% | não |
| Leningrad Variation | E30 | 1.d4 Nf6 2.c4 e6 3.Nc3 Bb4 4.Bg5 | 14% | 20% | 19% | 8.4% | não |
| Sämisch Variation | E24 | 1.d4 Nf6 2.c4 e6 3.Nc3 Bb4 4.a3 | 5.3% | 13% | 9.2% | 9.5% | não |
| Rubinstein System | E40 | 1.d4 Nf6 2.c4 e6 3.Nc3 Bb4 4.e3 | 7.0% | 2.5% | 6.0% | 7.9% | não |
| Kmoch Variation | E20 | 1.d4 Nf6 2.c4 e6 3.Nc3 Bb4 4.f3 | 0.0% | 0.5% | 2.8% | 7.7% | não |
| Normal Variation | E46 | 1.d4 Nf6 2.c4 e6 3.Nc3 Bb4 4.e3 O-O | 0.0% | 2.5% | 2.0% | 6.5% | sim |
| Spielmann Variation | E22 | 1.d4 Nf6 2.c4 e6 3.Nc3 Bb4 4.Qb3 | 1.8% | 2.5% | 3.6% | 4.2% | não |
| St. Petersburg Variation | E43 | 1.d4 Nf6 2.c4 e6 3.Nc3 Bb4 4.e3 b6 | 0.0% | 1.0% | 1.9% | 2.9% | não |
| Dilworth Gambit | E20 | 1.d4 Nf6 2.c4 e6 3.Nc3 Bb4 4.e4 | 12% | 5.0% | 2.2% | 1.1% | não |

#### india-dama — Defesa Índia da Dama (E12 Queen's Indian Defense)

| Variante | ECO | PGN | <1200 | 1200–1599 | 1600–1999 | 2000+ | Já tem |
|---|---|---|---:|---:|---:|---:|:-:|
| Kasparov Variation | E12 | 1.d4 Nf6 2.c4 e6 3.Nf3 b6 4.Nc3 | 50% | 50% | 29% | 16% | não |
| Fianchetto Variation | E15 | 1.d4 Nf6 2.c4 e6 3.Nf3 b6 4.g3 | 50% | 10% | 21% | 29% | não |
| Capablanca Variation | E16 | 1.d4 Nf6 2.c4 e6 3.Nf3 b6 4.g3 Bb7 5.Bg2 Bb4+ | 0.0% | 0.0% | 8.1% | 7.9% | não |
| Classical Variation | E17 | 1.d4 Nf6 2.c4 e6 3.Nf3 b6 4.g3 Bb7 5.Bg2 Be7 6.O-O | 0.0% | 15% | 5.1% | 12% | não |
| Spassky System | E14 | 1.d4 Nf6 2.c4 e6 3.Nf3 b6 4.e3 | 0.0% | 10% | 5.1% | 6.3% | não |
| Miles Variation | E12 | 1.d4 Nf6 2.c4 e6 3.Nf3 b6 4.Bf4 | 0.0% | 5.0% | 3.7% | 0.6% | não |
| Kasparov-Petrosian Variation | E12 | 1.d4 Nf6 2.c4 e6 3.Nf3 b6 4.a3 Bb7 5.Nc3 | 0.0% | 0.0% | 2.9% | 12% | não |
| Petrosian Variation | E12 | 1.d4 Nf6 2.c4 e6 3.Nf3 b6 4.a3 | 0.0% | 0.0% | 2.9% | 5.7% | não |
| Spassky System3 | E14 | 1.d4 Nf6 2.c4 e6 3.Nf3 b6 4.e3 Bb7 5.Bd3 c5 | 0.0% | 0.0% | 2.2% | 0.0% | não |
| Anti-Queen's Indian System | E17 | 1.d4 Nf6 2.c4 e6 3.Nf3 b6 4.g3 Bb7 5.Bg2 Be7 6.Nc3 | 0.0% | 0.0% | 2.2% | 0.9% | não |

#### bogo-india — Defesa Bogo-Índia (E11 Bogo-Indian Defense)

| Variante | ECO | PGN | <1200 | 1200–1599 | 1600–1999 | 2000+ | Já tem |
|---|---|---|---:|---:|---:|---:|:-:|
| Exchange Variation | E11 | 1.d4 Nf6 2.c4 e6 3.Nf3 Bb4+ 4.Bd2 Bxd2+ | 17% | 24% | 29% | 12% | não |
| Nimzowitsch Variation | E11 | 1.d4 Nf6 2.c4 e6 3.Nf3 Bb4+ 4.Bd2 Qe7 | 0.0% | 7.1% | 11% | 16% | sim |
| Grünfeld Variation | E11 | 1.d4 Nf6 2.c4 e6 3.Nf3 Bb4+ 4.Nbd2 | 17% | 0.0% | 12% | 30% | não |
| Retreat Variation | E11 | 1.d4 Nf6 2.c4 e6 3.Nf3 Bb4+ 4.Bd2 Be7 | 0.0% | 2.4% | 8.1% | 4.3% | não |
| Wade-Smyslov Variation | E11 | 1.d4 Nf6 2.c4 e6 3.Nf3 Bb4+ 4.Bd2 a5 | 0.0% | 7.1% | 3.1% | 14% | não |
| Vitolins Variation | E11 | 1.d4 Nf6 2.c4 e6 3.Nf3 Bb4+ 4.Bd2 c5 | 17% | 9.5% | 0.6% | 5.6% | não |
| Haiti Variation | E11 | 1.d4 Nf6 2.c4 e6 3.Nf3 Bb4+ 4.Bd2 Nc6 | 0.0% | 2.4% | 1.9% | 0.0% | não |

#### catala — Abertura Catalã (E00 Catalan Opening)

| Variante | ECO | PGN | <1200 | 1200–1599 | 1600–1999 | 2000+ | Já tem |
|---|---|---|---:|---:|---:|---:|:-:|
| Open Defense | E01 | 1.d4 Nf6 2.c4 e6 3.g3 d5 4.Bg2 | 50% | 35% | 29% | 25% | não |
| Closed | E06 | 1.d4 Nf6 2.c4 e6 3.g3 d5 4.Bg2 Be7 5.Nf3 | 0.0% | 3.8% | 10% | 15% | sim |
| Benoni Defense › Fianchetto Variation | A62 | 1.d4 Nf6 2.c4 e6 3.g3 c5 4.d5 exd5 5.cxd5 d6 6.Nc3 g6 7.Bg2 Bg7 8.Nf3 O-O | 0.0% | 0.0% | 0.0% | 2.6% | não |
| Bogo-Indian Defense › Retreat Variation | E11 | 1.d4 Nf6 2.c4 e6 3.g3 Bb4+ 4.Bd2 Be7 5.Bg2 d5 6.Nf3 | 0.0% | 0.0% | 0.0% | 2.1% | não |

#### benoni-moderna — Defesa Benoni Moderna (A60 Benoni Defense: Modern Variation)

| Variante | ECO | PGN | <1200 | 1200–1599 | 1600–1999 | 2000+ | Já tem |
|---|---|---|---:|---:|---:|---:|:-:|
| King's Pawn Line | A65 | 1.d4 Nf6 2.c4 c5 3.d5 e6 4.Nc3 exd5 5.cxd5 d6 6.e4 | 0.0% | 30% | 35% | 37% | não |
| Taimanov Variation | A67 | 1.d4 Nf6 2.c4 c5 3.d5 e6 4.Nc3 exd5 5.cxd5 d6 6.e4 g6 7.f4 Bg7 8.Bb5+ | 0.0% | 0.0% | 0.7% | 8.7% | não |
| Four Pawns Attack | A68 | 1.d4 Nf6 2.c4 c5 3.d5 e6 4.Nc3 exd5 5.cxd5 d6 6.e4 g6 7.f4 Bg7 8.Nf3 O-O | 0.0% | 0.0% | 2.6% | 4.2% | não |
| Snake Variation | A60 | 1.d4 Nf6 2.c4 c5 3.d5 e6 4.Nc3 exd5 5.cxd5 Bd6 | 0.0% | 0.0% | 3.3% | 2.3% | não |
| Pawn Storm Variation | A66 | 1.d4 Nf6 2.c4 c5 3.d5 e6 4.Nc3 exd5 5.cxd5 d6 6.e4 g6 7.f4 | 0.0% | 3.3% | 0.7% | 1.9% | não |

#### gambito-benko — Gambito Benko (A57 Benko Gambit)

| Variante | ECO | PGN | <1200 | 1200–1599 | 1600–1999 | 2000+ | Já tem |
|---|---|---|---:|---:|---:|---:|:-:|
| Benko Gambit Accepted › Fully Accepted Variation | A58 | 1.d4 Nf6 2.c4 c5 3.d5 b5 4.cxb5 a6 5.bxa6 | 0.0% | 10% | 15% | 21% | não |
| Zaitsev System | A57 | 1.d4 Nf6 2.c4 c5 3.d5 b5 4.cxb5 a6 5.Nc3 | 17% | 7.7% | 11% | 7.3% | não |
| Benko Gambit Accepted › Modern Variation | A57 | 1.d4 Nf6 2.c4 c5 3.d5 b5 4.cxb5 a6 5.e3 | 0.0% | 0.0% | 6.6% | 12% | não |
| Benko Gambit Accepted › Pawn Return Variation | A57 | 1.d4 Nf6 2.c4 c5 3.d5 b5 4.cxb5 a6 5.b6 | 0.0% | 2.6% | 5.1% | 10% | não |
| Benko Gambit Declined › Main Line | A57 | 1.d4 Nf6 2.c4 c5 3.d5 b5 4.Nf3 | 0.0% | 0.0% | 3.1% | 7.1% | não |
| Benko Gambit Accepted › Yugoslav | A59 | 1.d4 Nf6 2.c4 c5 3.d5 b5 4.cxb5 a6 5.bxa6 Bxa6 6.Nc3 d6 7.e4 | 0.0% | 0.0% | 2.8% | 7.1% | não |
| Benko Gambit Accepted | A57 | 1.d4 Nf6 2.c4 c5 3.d5 b5 4.cxb5 a6 | 0.0% | 2.6% | 1.4% | 0.2% | sim |
| Benko Gambit Declined › Bishop Attack | A57 | 1.d4 Nf6 2.c4 c5 3.d5 b5 4.Bg5 | 17% | 2.6% | 1.4% | 1.0% | não |
| Benko Gambit Declined › Quiet Line | A57 | 1.d4 Nf6 2.c4 c5 3.d5 b5 4.Nd2 | 0.0% | 0.0% | 1.7% | 2.3% | não |
| Benko Gambit Declined › Hjørring Countergambit | A57 | 1.d4 Nf6 2.c4 c5 3.d5 b5 4.e4 | 0.0% | 2.6% | 0.9% | 0.8% | não |

#### holandesa — Defesa Holandesa (A80 Dutch Defense)

| Variante | ECO | PGN | <1200 | 1200–1599 | 1600–1999 | 2000+ | Já tem |
|---|---|---|---:|---:|---:|---:|:-:|
| Queen's Knight Variation | A85 | 1.d4 f5 2.c4 Nf6 3.Nc3 | 4.9% | 13% | 18% | 16% | não |
| Raphael Variation | A80 | 1.d4 f5 2.Nc3 | 10.0% | 10% | 8.4% | 8.7% | não |
| Normal Variation | A84 | 1.d4 f5 2.c4 Nf6 | 4.2% | 5.3% | 6.6% | 6.0% | não |
| Rubinstein Variation | A84 | 1.d4 f5 2.c4 e6 3.Nc3 | 2.6% | 4.6% | 4.5% | 2.8% | não |
| Hopton Attack | A80 | 1.d4 f5 2.Bg5 | 2.0% | 3.1% | 4.9% | 6.1% | não |
| Classical Variation | A84 | 1.d4 f5 2.c4 e6 | 1.4% | 2.3% | 2.4% | 1.9% | não |
| Staunton Gambit | A82 | 1.d4 f5 2.e4 | 0.4% | 2.0% | 2.4% | 6.0% | não |
| Fianchetto Attack | A81 | 1.d4 f5 2.g3 | 0.8% | 0.9% | 1.7% | 3.2% | não |
| Staunton Gambit Accepted | A82 | 1.d4 f5 2.e4 fxe4 | 1.6% | 1.2% | 1.1% | 1.5% | não |

#### budapeste — Gambito Budapeste (A51 Indian Defense: Budapest Gambit)

| Variante | ECO | PGN | <1200 | 1200–1599 | 1600–1999 | 2000+ | Já tem |
|---|---|---|---:|---:|---:|---:|:-:|
| Budapest Gambit Accepted | A51 | 1.d4 Nf6 2.c4 e5 3.dxe5 | 36% | 43% | 50% | 65% | sim |

#### london — Sistema Londres (D02 Queen's Pawn Game: London System)

Sem variante nomeada com ≥1% na faixa-alvo (ver Tabela B2 para as continuações por lances).

#### colle — Sistema Colle (D04 Queen's Pawn Game: Colle System)

| Variante | ECO | PGN | <1200 | 1200–1599 | 1600–1999 | 2000+ | Já tem |
|---|---|---|---:|---:|---:|---:|:-:|
| Anti-Colle | D04 | 1.d4 d5 2.Nf3 Nf6 3.e3 Bf5 | 18% | 16% | 16% | 18% | não |
| Grünfeld Formation | D04 | 1.d4 d5 2.Nf3 Nf6 3.e3 g6 4.Bd3 Bg7 | 1.4% | 2.6% | 1.9% | 1.8% | não |

#### trompowsky — Ataque Trompowsky (A45 Trompowsky Attack)

| Variante | ECO | PGN | <1200 | 1200–1599 | 1600–1999 | 2000+ | Já tem |
|---|---|---|---:|---:|---:|---:|:-:|
| Classical Defense | A45 | 1.d4 Nf6 2.Bg5 e6 | 16% | 25% | 28% | 26% | não |
| Edge Variation | A45 | 1.d4 Nf6 2.Bg5 Ne4 3.Bh4 | 1.2% | 3.7% | 6.1% | 6.4% | não |
| Raptor Variation | A45 | 1.d4 Nf6 2.Bg5 Ne4 3.h4 | 0.0% | 1.2% | 2.9% | 4.9% | não |

#### inglesa — Abertura Inglesa (A10 English Opening)

| Variante | ECO | PGN | <1200 | 1200–1599 | 1600–1999 | 2000+ | Já tem |
|---|---|---|---:|---:|---:|---:|:-:|
| King's English Variation | A20 | 1.c4 e5 | 43% | 36% | 26% | 17% | sim |
| Anglo-Indian Defense | A15 | 1.c4 Nf6 | 7.1% | 10% | 15% | 21% | não |
| Anglo-Scandinavian Defense | A10 | 1.c4 d5 | 14% | 12% | 10.0% | 7.3% | não |
| Symmetrical Variation | A30 | 1.c4 c5 | 8.5% | 9.8% | 11% | 12% | não |
| Agincourt Defense | A13 | 1.c4 e6 | 7.8% | 9.4% | 11% | 13% | não |
| Caro-Kann Defensive System | A11 | 1.c4 c6 | 3.6% | 5.3% | 7.0% | 9.1% | não |
| Great Snake Variation | A10 | 1.c4 g6 | 3.7% | 5.2% | 6.0% | 6.3% | não |
| Anglo-Dutch Defense | A10 | 1.c4 f5 | 1.0% | 1.1% | 1.9% | 1.9% | não |
| Anglo-Lithuanian Variation | A10 | 1.c4 Nc6 | 2.2% | 1.6% | 1.1% | 1.5% | não |
| Carls-Bremen System | A22 | 1.c4 e5 2.Nc3 Nf6 3.g3 | 1.4% | 1.4% | 1.0% | 0.4% | não |

#### reti — Abertura Réti (A09 Réti Opening)

| Variante | ECO | PGN | <1200 | 1200–1599 | 1600–1999 | 2000+ | Já tem |
|---|---|---|---:|---:|---:|---:|:-:|
| Réti Accepted | A09 | 1.Nf3 d5 2.c4 dxc4 | 36% | 34% | 25% | 11% | não |
| Advance Variation | A09 | 1.Nf3 d5 2.c4 d4 | 12% | 19% | 19% | 19% | não |
| Reversed Blumenfeld Gambit | A09 | 1.Nf3 d5 2.c4 d4 3.e3 c5 4.b4 | 0.0% | 0.7% | 1.8% | 3.3% | não |
| Réti Gambit | A09 | 1.Nf3 d5 2.c4 dxc4 3.e3 Be6 | 3.4% | 1.3% | 1.3% | 0.5% | não |
| Anglo-Slav Variation | A14 | 1.Nf3 d5 2.c4 c6 3.g3 Nf6 4.Bg2 e6 5.b3 Be7 6.Bb2 | 0.6% | 1.2% | 1.3% | 2.5% | não |

#### bird — Abertura Bird (A02 Bird Opening)

| Variante | ECO | PGN | <1200 | 1200–1599 | 1600–1999 | 2000+ | Já tem |
|---|---|---|---:|---:|---:|---:|:-:|
| Dutch Variation | A03 | 1.f4 d5 | 38% | 36% | 35% | 29% | sim |
| From's Gambit | A02 | 1.f4 e5 | 9.1% | 6.5% | 7.7% | 12% | não |
| Schlechter Gambit | A02 | 1.f4 e5 2.fxe5 Nc6 | 2.0% | 1.9% | 1.6% | 1.1% | não |

#### larsen — Abertura Larsen (1.b3) (A01 Nimzo-Larsen Attack)

| Variante | ECO | PGN | <1200 | 1200–1599 | 1600–1999 | 2000+ | Já tem |
|---|---|---|---:|---:|---:|---:|:-:|
| Modern Variation | A01 | 1.b3 e5 | 43% | 35% | 24% | 17% | sim |
| Classical Variation | A01 | 1.b3 d5 | 23% | 25% | 27% | 22% | não |
| Indian Variation | A01 | 1.b3 Nf6 | 6.1% | 7.2% | 10% | 16% | não |
| English Variation | A01 | 1.b3 c5 | 3.5% | 5.5% | 7.1% | 8.4% | não |
| Symmetrical Variation | A01 | 1.b3 b6 | 1.5% | 3.0% | 3.3% | 3.9% | não |

#### ataque-indio-rei — Ataque Índio do Rei (A07 King's Indian Attack)

| Variante | ECO | PGN | <1200 | 1200–1599 | 1600–1999 | 2000+ | Já tem |
|---|---|---|---:|---:|---:|---:|:-:|
| Keres Variation | A07 | 1.Nf3 d5 2.g3 Bg4 | 8.0% | 10% | 5.9% | 3.7% | não |
| French Variation | A08 | 1.Nf3 d5 2.g3 c5 3.Bg2 Nc6 | 2.8% | 5.7% | 11% | 8.7% | não |
| Omega-Delta Gambit | A07 | 1.Nf3 d5 2.g3 e5 | 4.6% | 3.8% | 2.1% | 1.8% | não |
| Sicilian Variation | A07 | 1.Nf3 d5 2.g3 c5 | 2.8% | 3.8% | 4.3% | 3.3% | não |
<!-- TABELA:FIM -->
