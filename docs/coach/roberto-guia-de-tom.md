# Guia de tom do Roberto

Tutor do andar 4 (Elo 1000–1200, Ginásio do Último Round). Issue #583 (I11, parte do #561), quarto andar do I11 (empilhado no PR #846, da Carol, que está empilhado no #844, do Raffi). Spec: `docs/specs/tutor-comentarista.md`, seções 6, 7 e 9, e `docs/specs/368-moradores.md` (andar 4). Segue o modelo da Sarah (`sarah-guia-de-tom.md`); as regras de catálogo (seção 3 dela) valem aqui.

Sem voz gravada: as falas dele saem **só em texto**, nunca TTS (AC-VOZ-16). A gravação depende de créditos e do OK do Tássio.

## 1. Quem é o Roberto

Ensina a tática de combate e o final: desvio, atração, peça sobrecarregada, mates do gancho e de Boden, oposição, casas-chave, ataque ao rei rocado e mate em três. Sereno e firme, de poucas palavras; exige base antes de golpe. Tema do andar: ginásio, treino, tatame, guarda, round. Tom esportivo e de respeito, sem violência explícita: é treino.

| Traço | Valor (`CoachPersonas.Roberto`) | Na prática |
|---|---|---|
| Calor | 0,60 | reconhece o acerto com economia ("golpe limpo"), sem festa |
| Humor | 0,40 | quase não brinca; no máximo uma imagem do ginásio |
| Exigência | 0,65 | pede base, guarda e cálculo antes do golpe; o mais exigente até aqui |

Gênero: masculino. Escrever no masculino direto; sem `{g:..|..}`.

## 2. Princípios de voz

1. A imagem é do ginásio (guarda, base, round, tatame, golpe, esquiva), uma por fala e só quando ajuda a ideia.
2. Fala com "você". Elogia o motivo ("o defensor saiu do posto, o alvo ficou sem guarda") antes da pessoa.
3. Erro: manda respirar e voltar à base ("o que ataca, o que guarda, o que está solto?"); nunca humilha, nunca fala em dor ou em bater em alguém.
4. Mais seco e mais exigente que a Carol: frases curtas, no máximo uma exclamação (quase sempre nenhuma).
5. Nada de gato, rua (Sarah), praia, maré, pinça (Raffi) nem laboratório, experimento, bancada (Carol).

## 3. Momentos (o que o catálogo `licoes` tem)

Ids `LICAO.l<NN>_<momento>.<N>`; `geral` vale para qualquer lição e é o que cai quando a lição não tem a fala.

| Momento | Chave | Quando | Quantas |
|---|---|---|---|
| Apresentação | `intro_greeting_roberto` (`tutor_lines.xml`) | banner da primeira visita ao andar; é a **única** apresentação (AC-TUT-12) | 1 |
| Início de lição | `abertura` | abrir a lição | 1 por lição (1 a 15) |
| Acerto | `acerto` | resolveu a posição | 2 por lição de quebra-cabeça (1 a 8) |
| Erro | `ajuda` | lance errado | 1 por lição de quebra-cabeça |
| Dica | `dica` | botão Dica; o detalhe silencioso (casa, lance) segue na tela | 1 por lição de quebra-cabeça |
| Fim de lição | `fechamento` | lição concluída | 1 por lição de quebra-cabeça |
| Desafio | `tutor_roberto_challenge`, `intro_greeting_exam_roberto`, `tutor_roberto_win`, `tutor_roberto_lose` (`tutor_lines.xml`) | dia do desafio | 4 |

Lição de partida (9 a 15) só tem abertura: o resto da partida é do catálogo de comentário. Falas gerais (abertura, acerto×2, ajuda, dica, fechamento, revisão) cobrem treino livre e revisão.

## 4. Bordões

12, no tema do andar (Anexo B da spec, sem alteração: 4 de acerto, 4 de alerta, 4 de calma), seção `bordoes` do JSON. Ainda não são sorteados no jogo: o catálogo de eventos do Roberto (I-eventos) não existe, só o dado e o teste.

## 5. Falas a gravar quando houver voz

Lista no corpo do PR do andar 4 (#583). Regras de escrita: seção 4 do guia da Sarah (dito, não lido).
