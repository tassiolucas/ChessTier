# Fontes de conteúdo e política de licenças

Tudo que alimenta o tutor e as abas Aulas/Treinar vem de fontes listadas aqui. Fonte que não está aqui não entra no app.
Última conferência das licenças: 2026-11-13 (issue #57).

## Regra de ouro

- **Lances, posições e partidas são fatos**: podem ser usados.
- **Texto e diagramas de livro são obra**: não copiamos, nem traduzimos.
- **Todo texto do app é escrito por nós, em pt-BR**, em arquivos de strings. Fonte externa dá a ideia ou o dado, nunca a redação.

## Fontes

| Fonte | O que pegamos | Licença | Uso no app |
|---|---|---|---|
| [Lichess chess-openings](https://github.com/lichess-org/chess-openings) | Aberturas: ECO, nome (inglês), PGN, UCI, EPD | CC0 (confirmado na página do repositório) | Livro de aberturas (#58); nomes em pt-BR são nossos |
| [Lichess puzzles](https://huggingface.co/datasets/Lichess/chess-puzzles) | Quebra-cabeças: FEN, solução, rating, popularidade, temas, abertura (cerca de 6,16 mi de linhas) | CC0 1.0 (confirmado na página do dataset) | Banco offline de táticas (#59) |
| Capablanca, *Chess Fundamentals* (c. 1921, [Gutenberg #33870](https://www.gutenberg.org/ebooks/33870)) | Conceitos de finais e meio-jogo, posições e partidas clássicas | Domínio público (Gutenberg: "Public domain in the USA"; autor morto em 1942, vida + 70 anos já vencidos no Brasil) | Referência de conceitos e posições; texto nosso |
| Lasker (Emanuel, †1941), Steinitz (†1900), Staunton (†1874), Philidor (†1795) | Princípios e posições clássicas (ex.: defesa de Philidor no final de torre) | Domínio público | Referência |
| Nimzowitsch (†1935), *Meu Sistema* (1925) | Conceitos: bloqueio, profilaxia, posto avançado, coluna aberta, sétima fileira | Original em domínio público; **traduções podem estar protegidas** | Só os conceitos, texto nosso; nunca uma tradução |
| [Wikibooks Chess Opening Theory](https://en.wikibooks.org/wiki/Chess_Opening_Theory) | Ideias por linha de abertura | CC BY-SA (padrão dos projetos Wikimedia; o aviso não apareceu no trecho lido da página, conferir no rodapé). Exige atribuição e mesma licença no derivado | Só consulta; não copiar texto |
| Livros modernos (Heisman, Silman, Yusupov, Steps Method, de la Villa, Dvoretsky) | Método de ensino (rotina de pensamento, xeques-capturas-ameaças, verificação de lance) | Protegidos | Só a ideia pedagógica; nunca texto nem diagrama |
| Syzygy via [API de tablebase do Lichess](https://tablebase.lichess.ovh) | Resultado exato com até 7 peças | Serviço público, exige rede | Opcional nos finais (#69) |
| Edward Lasker, *Chess Strategy* (Gutenberg #5614) | Nada | Morreu em 1981: livre nos EUA, **não** no Brasil | Só consulta |

## Como incluir uma fonte nova

1. Identificar autor, tradutor (se houver), ano e morte do autor.
2. Conferir a licença na página oficial da fonte; anotar o link e a data aqui.
3. Livre nos EUA mas não no Brasil, ou tradução de data incerta: tratar como protegido.
4. Licença com copyleft (CC BY-SA, GPL): não entra no app sem decisão do Tássio.
5. Dado importado: guardar só fatos (posição, lances, temas) e registrar a origem em `CREDITS.md`.
6. Texto exibido ao usuário: sempre escrito por nós.

## Depende do Tássio

- Revisar que nenhum texto de livro protegido está no repositório.
- Aprovar a política acima.
