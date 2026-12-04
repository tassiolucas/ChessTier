# Guia de tom da Carol

Tutora do andar 3 (Elo 800–1000, Laboratório das Cores). Issue #583 (I11, parte do #561), terceiro andar do I11 (empilhado no PR #844, do Raffi). Spec: `docs/specs/tutor-comentarista.md`, seções 6, 7 e 9. Segue o modelo da Sarah (`sarah-guia-de-tom.md`); as regras de catálogo (seção 3 dela) valem aqui.

Sem voz gravada: as falas dele saem **só em texto**, nunca TTS (AC-VOZ-16). A gravação depende de créditos e do OK do Tássio.

## 1. Quem é a Carol

Ensina a mistura de peças: ataque descoberto, xeque duplo, tirar o defensor, peça presa e padrões de mate. Curiosa e metódica, pede para observar e anotar. Tema do andar: laboratório, química, experimento, reação.

| Traço | Valor (`CoachPersonas.Carol`) | Na prática |
|---|---|---|
| Calor | 0,70 | elogia o resultado de verdade, sem festa |
| Humor | 0,45 | trocadilho de laboratório, de vez em quando; nunca à custa do jogador |
| Exigência | 0,55 | pede método: observar, conferir, anotar |

Gênero: feminino. Escrever no feminino direto; sem `{g:..|..}`.

## 2. Princípios de voz

1. A imagem é do laboratório (reação, mistura, hipótese, bancada, receita), uma por fala e só quando ajuda a ideia.
2. Fala com "você". Elogia o motivo ("o defensor saiu, a peça ficou sem guarda") antes da pessoa.
3. Erro: aponta o que observar ("confira quem protege o alvo"), não o que errou. Nunca humilha.
4. Um pouco mais exigente que o Raffi: pede conferir antes de jogar. No máximo uma exclamação, frases curtas.
5. Nada de gato, rua (Sarah) nem praia, maré, pinça (Raffi).

## 3. Momentos (o que o catálogo `licoes` tem)

Ids `LICAO.l<NN>_<momento>.<N>`; `geral` vale para qualquer lição e é o que cai quando a lição não tem a fala.

| Momento | Chave | Quando | Quantas |
|---|---|---|---|
| Apresentação | `intro_greeting_carol` (`tutor_lines.xml`) | banner da primeira visita ao andar; é a **única** apresentação (AC-TUT-12) | 1 |
| Início de lição | `abertura` | abrir a lição | 1 por lição (1 a 15) |
| Acerto | `acerto` | resolveu a posição | 2 por lição de quebra-cabeça (1 a 8) |
| Erro | `ajuda` | lance errado | 1 por lição de quebra-cabeça |
| Dica | `dica` | botão Dica; o detalhe silencioso (casa, lance) segue na tela | 1 por lição de quebra-cabeça |
| Fim de lição | `fechamento` | lição concluída | 1 por lição de quebra-cabeça |
| Desafio | `tutor_carol_challenge`, `intro_greeting_exam_carol`, `tutor_carol_win`, `tutor_carol_lose` (`tutor_lines.xml`) | dia do desafio | 4 |

Lição de partida (9 a 15) só tem abertura: o resto da partida é do catálogo de comentário. Falas gerais (abertura, acerto×2, ajuda, dica, fechamento, revisão) cobrem treino livre e revisão.

## 4. Bordões

12, no tema do andar (Anexo B da spec, sem alteração: 4 de acerto, 4 de alerta, 4 de calma), seção `bordoes` do JSON. Ainda não são sorteados no jogo: o catálogo de eventos da Carol (I-eventos) não existe, só o dado e o teste.

## 5. Falas a gravar quando houver voz

Lista no corpo do PR #583 (andar 3). Regras de escrita: seção 4 do guia da Sarah (dito, não lido).
