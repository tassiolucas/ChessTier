# Créditos

## Peças
Desenho original do ChessTier (`composeApp/src/commonMain/kotlin/app/chesstier/ui/PieceArt.kt`), em estilo de
ilustração de jornal: silhuetas vetoriais com traço de nanquim e contorno de papel.

## Fontes — Newsreader e Archivo
**Newsreader** (Production Type) e **Archivo** (Omnibus-Type), ambas sob a SIL Open Font License 1.1 — ver
[`licenses/Newsreader-OFL.txt`](licenses/Newsreader-OFL.txt) e [`licenses/Archivo-OFL.txt`](licenses/Archivo-OFL.txt).
Fontes variáveis do repositório google/fonts, em `composeApp/src/commonMain/composeResources/font/`.

## Livro de aberturas — Lichess chess-openings
Nomes e linhas de abertura (ECO) do repositório [lichess-org/chess-openings](https://github.com/lichess-org/chess-openings),
dedicado ao domínio público (**CC0 1.0**), commit fixado `3ba6b20d31b2e6125cb0e6a2e792f400717d9d39`.
Usamos o catálogo inteiro (colunas ECO, nome e lances em PGN; os nomes são traduzidos para pt-BR por `OpeningNames`),
em `composeApp/src/commonMain/composeResources/files/openings/openings.tsv`.
Gerado por `tools/openings/fetch.sh` (fonte e commit também no cabeçalho do TSV). CC0 não exige atribuição; registramos por transparência.

## Coach
A coach **Caíssa** (retrato em emblema com o cavalo) e o restante do visual — paleta de papel, tabuleiro pontilhado,
ícones — são originais do ChessTier, desenhados em código.

## ub-mode
A skill `.claude/skills/ub-mode/` é derivada do [ub-mode](https://github.com/unclebob/ub-mode) de Robert C. Martin (Uncle Bob),
licença MIT (cópia em `.claude/skills/ub-mode/LICENSE`). Os princípios são dele; o texto foi **adaptado** ao ChessTier —
exemplos de Kotlin Multiplatform e Compose, regras de `commonMain`/`expect`-`actual`, onde cada teste vive, e os portões de
qualidade aplicados à mão no lugar das ferramentas `crapper`/`dryer`/`mutator`, que não leem Kotlin.

## Quebra-cabeças — Lichess
Os quebra-cabeças do banco offline vêm do [Lichess puzzle database](https://database.lichess.org/#puzzles)
(espelho: [Lichess/chess-puzzles](https://huggingface.co/datasets/Lichess/chess-puzzles)), dedicado ao domínio público
(CC0 1.0). Obrigado ao Lichess e à comunidade que os cria e classifica.

## Conjuntos de tabuleiro comuns (#236)
O seletor lista 11 conjuntos: Clássico, Spatial, Papercut, Totoy, Firi, Celtic, RhosGFX, Fantasy, Kiwen, Formas e Tinteiro.
**Pendente:** a arte dos 10 conjuntos além do Clássico ainda não está no repositório (o seletor mostra o Clássico como amostra), e as
licenças de cada um precisam ser conferidas e registradas aqui e em `licenses/` quando a arte entrar. Planta fica fora até decidir a licença (AGPL).

## Pacotes de posições das aulas — Lichess
Os pacotes por andar do modo aulas (`composeApp/.../files/lessons/`, gerados por `tools/puzzles/build_floors.py`)
vêm do mesmo [Lichess puzzle database](https://database.lichess.org/#puzzles), dedicado ao domínio público (CC0 1.0).
As posições "construídas" (`tools/puzzles/constructed.tsv`) são escritas por nós.
