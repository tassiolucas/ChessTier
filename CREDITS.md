# Créditos

## Peças
Desenho original do ChessTier (`composeApp/src/commonMain/kotlin/app/chesstier/ui/PieceArt.kt`), em estilo de
ilustração de jornal: silhuetas vetoriais com traço de nanquim e contorno de papel.

## Fontes — Newsreader e Archivo
**Newsreader** (Production Type) e **Archivo** (Omnibus-Type), ambas sob a SIL Open Font License 1.1 — ver
[`licenses/Newsreader-OFL.txt`](licenses/Newsreader-OFL.txt) e [`licenses/Archivo-OFL.txt`](licenses/Archivo-OFL.txt).
Fontes variáveis do repositório google/fonts, em `composeApp/src/commonMain/composeResources/font/`.
Instâncias estáticas geradas com fontTools `instancer`: `newsreader_medium.ttf` (wght 500, opsz 18) e
`archivo_condensed_bold.ttf` (wght 700, wdth 75). Nomes internos ajustados; sem alteração de contornos.

## Livro de aberturas — Lichess chess-openings
Nomes e linhas de abertura (ECO) do repositório [lichess-org/chess-openings](https://github.com/lichess-org/chess-openings),
dedicado ao domínio público (**CC0 1.0**), commit fixado `3ba6b20d31b2e6125cb0e6a2e792f400717d9d39`.
Usamos o catálogo inteiro (colunas ECO, nome e lances em PGN; os nomes são traduzidos para pt-BR por `OpeningNames`),
em `composeApp/src/commonMain/composeResources/files/openings/openings.tsv`.
Gerado por `tools/openings/fetch.sh` (fonte e commit também no cabeçalho do TSV). CC0 não exige atribuição; registramos por transparência.

**Livro por posição (#522).** `tools/openings/build_book.py build` junta esse catálogo (licença conferida em 2026-11-20: o repositório declara CC0-1.0 na API do GitHub)
com as linhas das fichas (principal, variantes e armadilhas) no arquivo compacto `composeApp/src/commonMain/composeResources/files/openings/book.txt`
(formato em `BookFile.kt`; o cabeçalho do arquivo repete a fonte e o commit). `build_book.py publish` envia o mesmo arquivo ao R2 como `openings/book`
(simulação por padrão); o app usa a cópia embutida como reserva.

## Fichas da Academia (aberturas)
As 47 fichas de `composeApp/src/commonMain/composeResources/files/academy/openings/fichas.json` (porquê, planos das Brancas e das Pretas,
estrutura, armadilhas, nível N1–N4) são **texto original do ChessTier** em pt-BR: ideias e lances, sem trechos copiados de livros.
Os códigos ECO e as linhas-base vêm do catálogo CC0 acima (cada linha da ficha é conferida contra ele pelo teste `FichaBookTest`).
Leituras que orientaram a escolha das aberturas e dos planos (consulta, não cópia): van der Sterren, *Fundamental Chess Openings*;
Watson, *Mastering the Chess Openings*; Chernev, *Logical Chess: Move by Move*; páginas de abertura do Lichess e da Wikipedia.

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
O seletor lista 11 conjuntos. O Clássico usa as peças vetoriais do app; os outros 10 usam arte livre (a coleção de peças do
[lichess-org/lila](https://github.com/lichess-org/lila/tree/master/public/piece)), convertida de SVG para PNG por `tools/pieces/rasterize.mjs`
e cortada nos limites do desenho. Aviso por conjunto em `licenses/pieces-<conjunto>.txt`. Planta fica fora até decidir a licença (AGPL).

| Conjunto | Autor | Licença |
|---|---|---|
| Spatial | Maurizio Monge | MIT |
| Papercut | Nikolay Anzarov | CC BY 4.0 |
| Totoy | Kosal Sen | CC BY 4.0 |
| Firi | James Faure | CC BY 4.0 |
| Celtic | Maurizio Monge | MIT |
| RhosGFX | RhosGFX | CC0 1.0 |
| Fantasy | Maurizio Monge | MIT |
| Kiwen (kiwen-suwi) | neverRare | CC BY 4.0 |
| Formas (shapes) | flugsio | CC BY-SA 4.0 |
| Tinteiro (cburnett) | Colin M.L. Burnett | BSD / GPL (Wikimedia Commons) |

Tinteiro é o conjunto cburnett com as peças pretas tingidas de azul-tinta (#2B3F73). Formas (CC BY-SA 4.0) mantém a mesma licença nas imagens derivadas.
Autorizado pelo Tássio em 2026-11-15 (obras livres).
O seletor lista 11 conjuntos: Clássico, Spatial, Papercut, Totoy, Firi, Celtic, RhosGFX, Fantasy, Kiwen, Formas e Tinteiro.
**Pendente:** a arte dos 10 conjuntos além do Clássico ainda não está no repositório (o seletor mostra o Clássico como amostra), e as
licenças de cada um precisam ser conferidas e registradas aqui e em `licenses/` quando a arte entrar. Planta fica fora até decidir a licença (AGPL).

## Pacotes de posições das aulas — Lichess
Os pacotes por andar do modo aulas (`composeApp/.../files/lessons/`, gerados por `tools/puzzles/build_floors.py`)
vêm do mesmo [Lichess puzzle database](https://database.lichess.org/#puzzles), dedicado ao domínio público (CC0 1.0).
As posições "construídas" (`tools/puzzles/constructed.tsv`) são escritas por nós.

## Obras de domínio público consultadas
Como referência de conceitos e posições clássicas, sem copiar texto: José Raúl Capablanca, *Chess Fundamentals*
([Project Gutenberg #33870](https://www.gutenberg.org/ebooks/33870)); Aron Nimzowitsch, *Meu Sistema* (original, 1925);
Emanuel Lasker, Wilhelm Steinitz, Howard Staunton e Philidor. Detalhes e política em
[`docs/conteudo/FONTES.md`](docs/conteudo/FONTES.md).
