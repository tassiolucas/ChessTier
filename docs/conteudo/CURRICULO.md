# Currículo do ChessTier — rascunho para aprovação (#60)

Status: **APROVADO em 28/11 (Mesa de aprovação); lote 1 implementado (40 nós) no PR da #60.**
Decisões: (1) só `[ok]`/`[#68]`/`[#69]`, os `[—]` ficam para o lote 2 (exceção abaixo: `rei-e-peao`, `lucena` e `philidor`, que já têm detector no código); (2) sem detector = "praticado só por exercício"; (3) ideias por abertura vão para a #58; (4) maestria 2 na tática, 3 no resto (nós novos).
Ajustes do lote 1: `profilaxia` e `seguranca-do-rei` perderam o pré-requisito `rotina-pensamento` (é `[—]`); `posto-avancado`, `par-de-bispos`, `bispo-bom-ruim` e `quando-trocar` dependem de `peca-boa-ma`, que é só exercício e não trava (AC-AUL-30).
Decisão do Gestor (regra do Tássio, "só os que têm detector"): `rei-e-peao`, `lucena` e `philidor` já têm detector no código (`king_in_front_of_pawn`/`rook_pawn_draw`, `lucena_bridge`, `philidor_defense`), então entram no lote 1 e passam de `[—]` a `[ok]`. Pré-requisitos: `rei-e-peao` mantém `oposicao`; `lucena` e `philidor` perderam `torre-atras-do-peao` e `mate-torre-rei` (lote 2) e usam `peao-passado` (o que existe hoje na trilha).
**Pré-requisito `rotina-pensamento` (lote 2):** enquanto ele não existir na árvore, `profilaxia` fica sem pré-requisito e `seguranca-do-rei` fica só com `roque`. Quando `rotina-pensamento` entrar (lote 2), devolver o pré-requisito aos dois.
Depois de aprovado, vira `KnowledgeTree` (`shared/.../knowledge/Knowledge.kt`), com testes de integridade.

## Como ler

Cada nó tem: **id** (estável; os 13 já existentes mantêm o id), **objetivo** em uma frase, **pré-req.**,
**demonstrado em jogo** (conceito/detector de domínio; `—` = ainda sem detector, vira "praticado só por exercício"),
**praticado** (tema de quebra-cabeça; nomes dos temas do Lichess, tradução na UI) e **o tutor diz** (explicação curta).
Os nós marcados ✅ já existem na árvore atual (13). Total proposto: **60 nós** (13 existentes + 47 novos); lote 1 entregue: **40**.

Ordem em degraus: **padrão antes de cálculo** — primeiro reconhecer a forma, depois calcular variantes.
Trilhas: Abertura (A), Tática (T), Estratégia (E), Finais (F). Pré-requisitos podem cruzar trilhas.

Legenda de detector: `[ok]` conceito existe hoje · `[#68]`/`[#69]` detector previsto nessas issues · `[—]` sem detector (só exercício).

## Abertura (12)

| id | Objetivo | Pré-req. | Demonstrado | Praticado | O tutor diz |
|---|---|---|---|---|---|
| desenvolvimento ✅ | Tirar cavalos e bispos de casa cedo | — | `develops_minor`, `controls_center` [ok] | `opening` | "Cada peça em jogo é uma a mais na luta." |
| centro | Ocupar/controlar e4-d4-e5-d5 com peões | desenvolvimento | `controls_center` [ok] | `opening` | "Quem manda no centro move mais rápido pelo tabuleiro." |
| roque ✅ | Colocar o rei em segurança e ativar a torre | desenvolvimento | `castles` [ok] | `opening` | "O rei no canto, a torre no jogo." |
| tempo ✅ | Não gastar lances à toa | desenvolvimento | opostos `same_piece_twice`, `early_queen` [ok] | `opening` | "Mexer a mesma peça de novo é dar lance de graça." |
| dama-cedo | Não sair com a dama antes de desenvolver | tempo | oposto `early_queen` [ok] | `opening` | "A dama sai cedo e vira alvo; leva golpes e perde tempo." |
| nao-abrir-demais | Não abrir linhas com o rei ainda no centro | roque | — [—] | `opening`, `exposedKing` | "Linha aberta com rei no meio é convite para ataque." |
| ruptura-central | Quebrar o centro com c4/f4/d4 na hora certa | centro, roque | — [—] | `opening` | "Rompa quando suas peças já estão prontas." |
| gambito | Entender o que se dá e o que se ganha num gambito | centro | — [#58] | `opening` | "Você dá um peão por tempo e atividade." |
| armadilhas-abertura | Reconhecer as 5 armadilhas mais comuns | desenvolvimento | — [#58] | `opening`, `trappedPiece` | "Antes de pegar o peão grátis, pergunte por que é grátis." |
| ideias-e4 | Planos básicos após 1.e4 (Italiana, Espanhola) | centro, roque | — [#58] | `opening` | "Italiana: bispo em c4, roque, d3/c3 e d4." |
| ideias-d4 | Planos básicos após 1.d4 (Londres, Gambito da Dama) | centro, roque | — [#58] | `opening` | "Dama: pressão no centro e cavalos bem postos." |
| defesas-contra-e4 | Resposta simples a 1.e4 (…e5, Siciliana) | ideias-e4 | — [#58] | `opening` | "Escolha uma resposta e aprenda os planos, não as linhas." |

## Tática (18)

| id | Objetivo | Pré-req. | Demonstrado | Praticado | O tutor diz |
|---|---|---|---|---|---|
| pecas-soltas ✅ | Ver peça sem defesa (sua e dele) | — | `captures_hanging`; opostos `hangs_piece`, `missed_hanging` [ok] | `hangingPiece` | "Antes de mover, olhe: alguma peça sua está solta?" |
| contar-atacantes | Contar atacantes e defensores de uma casa | pecas-soltas | — [#68] | `hangingPiece`, `capturingDefender` | "Mais atacantes que defensores: a troca é sua." |
| valor-das-pecas | Trocar peças sabendo o valor (1-3-3-5-9) | pecas-soltas | — [—] | `advantage` | "Cavalo por torre é perder duas peças e meia de valor." |
| xeque-e-mate ✅ | Dar xeque e ver ameaça de mate | — | `check`, `mate_threat`, `checkmate` [ok] | `mateIn1` | "Xeque pede resposta; mate acaba o jogo." |
| mate-corredor | Mate na última fileira | xeque-e-mate | — [#68] | `backRankMate` | "Rei sem casa de fuga: a torre decide." |
| mate-em-1 | Achar mate em 1 | xeque-e-mate | `checkmate` [ok] | `mateIn1` | "Teste todos os xeques; um deles é mate." |
| mate-em-2 | Achar mate em 2 | mate-em-1 | — [—] | `mateIn2` | "Force a resposta com xeque; ele só tem um lance." |
| mate-sufocado | Mate de cavalo com o rei cercado por peças | mate-em-2 | — [—] | `smotheredMate` | "O rei cercado pelas próprias peças não tem para onde ir." |
| garfo ✅ | Atacar duas peças de uma vez | pecas-soltas | `fork` [ok] | `fork` | "Uma peça, dois alvos." |
| cravada-espeto ✅ | Prender peça contra outra maior / atravessar | garfo | `pin`, `skewer` [ok] | `pin`, `skewer` | "A peça cravada não pode sair sem custo." |
| descoberto ✅ | Mover uma peça e liberar o ataque de outra | cravada-espeto | `discovered_attack` [ok] | `discoveredAttack` | "Dois ataques num lance só." |
| xeque-duplo | Dar dois xeques de uma vez | descoberto | — [#68] | `doubleCheck` | "Contra xeque duplo só o rei se mexe." |
| desvio | Tirar a defensora de onde ela trabalha | garfo, contar-atacantes | — [#69] | `deflection` | "Afaste quem guarda o ponto fraco." |
| atracao | Puxar uma peça para uma casa onde sofre | desvio | — [#69] | `attraction` | "Dê algo que ele não resiste a pegar." |
| sobrecarga | Explorar peça que defende demais | contar-atacantes | — [#69] | `capturingDefender` | "Uma defensora, duas tarefas." |
| interferencia | Cortar a linha entre duas peças dele | desvio | — [—] | `interference` | "Ponha uma peça no meio e a ligação se rompe." |
| peca-presa | Capturar peça sem casas seguras | pecas-soltas | — [—] | `trappedPiece` | "Se ela não tem saída, ela já é sua." |
| calcular-lances | Calcular 3 lances forçados (xeques, capturas, ameaças) | mate-em-2, xeque-duplo | — [—] | `short`, `sacrifice` | "Liste os lances forçados e siga cada um até o fim." |

## Estratégia (18)

| id | Objetivo | Pré-req. | Demonstrado | Praticado | O tutor diz |
|---|---|---|---|---|---|
| rotina-pensamento | Antes de mover: xeques, capturas, ameaças dele | pecas-soltas | — [—] | `short` | "Três perguntas antes de cada lance." |
| profilaxia | Perguntar "o que ele quer?" e impedir | — (rotina-pensamento no lote 2) | — [#69] | `defensiveMove` | "Às vezes o melhor lance é impedir o dele." |
| coluna-aberta ✅ | Torre em coluna aberta | roque | `rook_open_file` [ok] | `endgame`, `middlegame` | "Torre ama coluna sem peões." |
| coluna-semiaberta | Torre na coluna semiaberta contra peça fraca | coluna-aberta | — [#68] | `middlegame` | "Aponte a torre para o peão dele." |
| setima-fileira | Torre na sétima fileira | coluna-aberta | — [#68] | `middlegame`, `endgame` | "Torre na sétima come peões e prende o rei." |
| peca-boa-ma | Distinguir peça ativa de peça passiva | desenvolvimento | — [#69] | `middlegame` | "Melhore sua pior peça." |
| posto-avancado | Cavalo apoiado em casa que peão não ataca | peca-boa-ma, estrutura | — [#69] | `middlegame` | "Cavalo em e5 apoiado por peão é um espinho." |
| casa-fraca | Achar e ocupar casa que peão não defende mais | estrutura | — [#69] | `middlegame` | "Peão que avançou deixa casa para trás." |
| par-de-bispos | Usar o par de bispos em posição aberta | peca-boa-ma | — [#68] | `middlegame` | "Dois bispos juntos cobrem as duas cores." |
| bispo-bom-ruim | Bispo bom (peões na outra cor) × bispo ruim | peca-boa-ma, estrutura | — [#69] | `middlegame` | "Seus peões na cor do bispo o trancam." |
| estrutura ✅ | Cuidar da estrutura de peões | desenvolvimento | oposto `doubled_pawn_created` [ok] | `middlegame` | "Peão dobrado é peão que não se protege." |
| peao-isolado | Jogar contra/a favor de peão isolado | estrutura | — [#68] | `middlegame` | "Isolado precisa de defesa de peça; ataque-o." |
| peao-dobrado | Quando peões dobrados são aceitáveis | estrutura | `doubled_pawn_created` [ok] | `middlegame` | "Dobrados só valem se abrirem coluna." |
| peao-passado-meio | Criar e apoiar peão passado no meio-jogo | estrutura | `passed_pawn_push` [ok] | `advancedPawn` | "Peão passado é plano pronto." |
| trocas ✅ | Trocar peças quando está na frente | pecas-soltas | `trades_when_ahead` [ok] | `advantage` | "Na frente, trocar simplifica." |
| quando-trocar | Quando trocar e quando evitar trocas | trocas, peca-boa-ma | — [#69] | `middlegame` | "Troque a peça dele que ataca, mantenha a sua boa." |
| seguranca-do-rei | Ler ataque ao rei e se defender | roque (+ rotina-pensamento no lote 2) | — [#68] | `exposedKing`, `kingsideAttack` | "Conte quem ataca o seu rei e quem o defende." |
| plano-simples | Montar plano de 3 lances a partir da estrutura | peca-boa-ma, casa-fraca | — [—] | `middlegame` | "Onde estão os peões? O plano está lá." |

## Finais (12)

| id | Objetivo | Pré-req. | Demonstrado | Praticado | O tutor diz |
|---|---|---|---|---|---|
| mate-dama-rei | Mate com D+R | xeque-e-mate | — [—] | `queenEndgame`, `mateIn2` | "Aperte com a dama, não dê afogamento." |
| mate-torre-rei | Mate com T+R | mate-dama-rei | — [—] | `rookEndgame` | "Empurre o rei para a borda por fileiras." |
| rei-ativo ✅ | Levar o rei ao centro no final | — | `king_activation` [ok] | `endgame` | "No final, o rei vira peça de ataque." |
| peao-passado ✅ | Avançar o peão passado | rei-ativo | `passed_pawn_push` [ok] | `pawnEndgame`, `advancedPawn` | "Quem é passado, corre." |
| regra-do-quadrado | Ver se o rei alcança o peão | peao-passado | — [#68] | `pawnEndgame` | "Desenhe o quadrado: o rei entra nele ou não." |
| oposicao | Oposição direta em finais de peão | rei-ativo | — [#68] | `pawnEndgame` | "Quem tem a oposição manda no rei adversário." |
| rei-e-peao | Vencer/empatar R+P × R | oposicao | `king_in_front_of_pawn`, `rook_pawn_draw` [ok] | `pawnEndgame` | "Rei à frente do peão e na oposição, vence." |
| afogamento | Reconhecer e evitar/forçar afogamento | rei-e-peao | — [—] | `stalemate` | "Sem lance legal e sem xeque é empate." |
| torre-atras-do-peao | Torre atrás do peão passado | peao-passado | — [—] | `rookEndgame` | "Torre atrás, sempre." |
| lucena | Vencer a posição de Lucena (ponte) | peao-passado (lote 1; originais: torre-atras-do-peao, mate-torre-rei) | `lucena_bridge` [ok] | `rookEndgame` | "Faça a ponte: a torre protege o rei do xeque." |
| philidor | Empatar a posição de Philidor | peao-passado (lote 1; original: torre-atras-do-peao) | `philidor_defense` [ok] | `rookEndgame` | "Torre na 6ª fileira; quando o peão avançar, xeques por trás." |
| bispo-cavalo | Valor relativo de B × C nos finais | rei-ativo | — [—] | `endgame` | "Bispo em campo aberto; cavalo em posição fechada." |

## Totais e pontos para decidir

13 existentes + 47 novos = **60**. Trilhas: A 12 · T 18 · E 18 · F 12.

Perguntas para o Tássio (responder na issue):

1. **Escopo do primeiro lote:** converter os 60 de uma vez, ou só os com detector `[ok]`/`[#68]` e deixar os `[—]` em lote 2?
2. **Nós sem detector** ficam visíveis como "praticados só por exercício" (proposta) ou escondidos até o detector existir?
3. **Abertura "ideias por abertura"** (`ideias-e4`, `ideias-d4`, `defesas-contra-e4`, `gambito`, `armadilhas-abertura`) depende do repertório da #58: mantê-los aqui ou mover para a #58?
4. **Limite de maestria** dos nós novos: manter `gamesToMaster: 3` (como #49) para todos, ou 2 para os táticos?

## Plano após aprovação

1. Converter para o JSON (`conceptIds`, `puzzleThemes` novo campo, `introLessonId`, `masteryRule`); subir `KnowledgeTree.VERSION`.
2. Testes (`:shared:jvmTest --tests '*Knowledge*'`): grafo sem ciclo; todo pré-requisito existe; `id` único; todo `conceptId` existe em `Concept`; todo `lessonId` existe (aulas = #67, ids reservados); 4 trilhas não vazias.
3. Tela de progresso com as 4 trilhas (screenshot test, regressivo).

Fora de escopo: conteúdo das aulas (#67) e detectores novos (#68, #69).
