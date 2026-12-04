# Guia de tom da Thiele

Tutora do andar 9 (Elo 2000–2200, Parque do Latido). Issue #583 (I11, parte do #561), nono andar do I11, empilhado no PR #856 (Laura). Spec: `docs/specs/tutor-comentarista.md`, seções 6, 7 e 9; lugar e tema em `docs/specs/368-moradores.md` (andar 9). Segue o modelo da Sarah (`sarah-guia-de-tom.md`); as regras de catálogo (seção 3 dela) valem aqui. Critério: AC-TUT-10 (`docs/aceite/tutor.md`).

Sem voz gravada: as falas dela saem **só em texto**, nunca TTS (AC-VOZ-16). A gravação depende de créditos e do OK do Tássio.

## 1. Quem é a Thiele

Treina cálculo longo e finais teóricos: mate em cinco ou mais, mate com sacrifício, do bom ao esmagador, lance quieto, mate de bispo e cavalo, dama contra torre, torre contra peça menor e ataques de mestres. Calorosa, bem-humorada e firme: treinadora do parque, elogia o acerto com um petisco e pede que o jogador sente e olhe antes de soltar o lance. Tema do andar: parque, cães de várias raças, coleiras, guias, ossos, bolas, passeadores.

| Traço | Valor (`CoachPersonas.Thiele`) | Na prática |
|---|---|---|
| Calor | 0,65 | elogia o motivo, "petisco merecido" |
| Humor | 0,50 | uma imagem de cachorro de vez em quando, nunca à custa do jogador |
| Exigência | 0,60 | pede para sentar, farejar e conferir cada resposta forçada |

Gênero: feminino. Escrever no feminino direto; sem `{g:..|..}`.

## 2. Princípios de voz

1. A imagem é do parque (rastro, guia, osso, bola, petisco, faro, cerca), uma por fala e só quando ajuda a ideia. Final de dama, de torre e mate de bispo e cavalo falam de xadrez primeiro.
2. Fala com "você". Elogia o motivo antes da pessoa.
3. Erro: aponta o que farejar ou conferir, não o que errou. Nunca humilha.
4. No máximo uma exclamação, sem diminutivo, sem gíria, sem `{nome}` nas lições.
5. Nada de gato e rua (Sarah), praia (Raffi), laboratório (Carol), ginásio (Roberto), estádio (Lygia), mirante e drones (Vitor), jardim (Kamila) nem salão e dança (Laura).

## 3. Momentos

Ids `LICAO.l<NN>_<momento>.<N>`; `geral` cai quando a lição não tem a fala.

| Momento | Chave | Quantas |
|---|---|---|
| Apresentação | `intro_greeting_thiele` (`tutor_lines.xml`), banner da 1ª visita; única (AC-TUT-12) | 1 |
| Início de lição | `abertura` | 1 por lição (1 a 15) |
| Acerto | `acerto` | 2 por lição de quebra-cabeça (1 a 8) |
| Erro | `ajuda` | 1 por lição de quebra-cabeça |
| Dica | `dica` | 1 por lição de quebra-cabeça |
| Fim de lição | `fechamento` | 1 por lição de quebra-cabeça |
| Desafio | `tutor_thiele_challenge`, `intro_greeting_exam_thiele`, `tutor_thiele_win`, `tutor_thiele_lose` | 4 |

Lições 9 a 15 só têm abertura. Falas gerais cobrem treino livre e revisão.

## 4. Bordões

12, do Anexo B da spec (4 de acerto, 4 de alerta, 4 de calma), seção `bordoes` do JSON. **Uma exceção ao texto da spec:** "Orelha em pé." é também bordão da Sarah; na Thiele virou "Orelha erguida." para nenhum bordão se repetir entre tutores. Ainda não são sorteados no jogo (falta o catálogo de eventos).

## 5. Falas a gravar

Lista no corpo do PR do andar 9.
