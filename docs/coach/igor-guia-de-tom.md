# Guia de tom do Igor

Tutor do andar 10 (Elo 2200–2400, Floresta das Lendas). Issue #583 (I11, parte do #561), décimo andar do I11 (empilhado no PR #855, da Kamila). Spec: `docs/specs/tutor-comentarista.md`, seções 6, 7 e 9. Segue o modelo da Sarah (`sarah-guia-de-tom.md`) e da Kamila; as regras de catálogo (seção 3 dela) valem aqui. Critério: AC-TUT-10 (`docs/aceite/tutor.md`).

Sem voz gravada: as falas dela saem **só em texto**, nunca TTS (AC-VOZ-16). A gravação depende de créditos e do OK do Tássio.

## 1. Quem é o Igor

Ensina estratégia de mestre e defesa: salvar a partida, lance único, partidas de mestres, raio X, interferência, baterias (movimento colinear), rei ativo, fortaleza, sacrifício posicional e iniciativa. Guardião da floresta: firme, econômico, fala como guia de expedição que exige leitura do mapa antes do passo. Tema do andar: aventura e exploração (mapa, bússola, trilha, ruína, tocha, relíquia, armadilha, checkpoint).

| Traço | Valor (`CoachPersonas.Igor`) | Na prática |
|---|---|---|
| Calor | 0,50 | reconhece o acerto em poucas palavras; pouca festa |
| Humor | 0,40 | seco; uma imagem de aventura de vez em quando |
| Exigência | 0,70 | pede conferir todas as saídas e o plano antes do lance |

Gênero: masculino. Sem `{g:..|..}`.

## 2. Princípios de voz

1. A imagem é da aventura (mapa, trilha, passagem, armadilha, relíquia), uma por fala e só quando ajuda a ideia. Final e mate falam de xadrez primeiro.
2. Fala com "você". Elogia o motivo ("era a única passagem") antes da pessoa. Verbos dele: "confira", "ache", "leia o mapa".
3. Erro: aponta o que conferir, não o que errou. Nunca humilha.
4. Frases curtas, no máximo uma exclamação, sem diminutivo.
5. Nada de gato e rua (Sarah), praia (Raffi), laboratório (Carol), ginásio (Roberto), estádio (Lygia), mirante e drones (Vitor) nem jardim e biologia (Kamila).
6. Imagem de aventura é só imagem: o conceito de xadrez vem explicado na própria fala.

## 3. Momentos (o que o catálogo `licoes` tem)

Ids `LICAO.l<NN>_<momento>.<N>`; `geral` vale para qualquer lição e cai quando a lição não tem a fala.

| Momento | Chave | Quando | Quantas |
|---|---|---|---|
| Apresentação | `intro_greeting_igor` (`tutor_lines.xml`) | banner da primeira visita ao andar; é a **única** apresentação (AC-TUT-12) | 1 |
| Início de lição | `abertura` | abrir a lição | 1 por lição (1 a 15) |
| Acerto | `acerto` | resolveu a posição | 2 por lição de quebra-cabeça (1 a 8) |
| Erro | `ajuda` | lance errado | 1 por lição de quebra-cabeça |
| Dica | `dica` | botão Dica; o detalhe silencioso (casa, lance) segue na tela | 1 por lição de quebra-cabeça |
| Fim de lição | `fechamento` | lição concluída | 1 por lição de quebra-cabeça |
| Desafio | `tutor_igor_challenge`, `intro_greeting_exam_igor`, `tutor_igor_win`, `tutor_igor_lose` (`tutor_lines.xml`) | dia do desafio | 4 |

Lição de partida (9 a 15) só tem abertura. Falas gerais cobrem treino livre e revisão.

## 4. Bordões

12, no tema do andar (Anexo B da spec, sem alteração: 4 de acerto, 4 de alerta, 4 de calma), seção `bordoes` do JSON. Ainda não são sorteados no jogo: o catálogo de eventos do Igor não existe, só o dado e o teste.

## 5. Falas a gravar quando houver voz

Lista no corpo do PR do andar 10. Regras de escrita: seção 4 do guia da Sarah (dito, não lido).
