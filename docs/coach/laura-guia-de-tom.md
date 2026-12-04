# Guia de tom da Laura

Tutora do andar 8 (Elo 1800–2000, Salão da Praça Vermelha). Issue #583 (I11, parte do #561), oitavo andar do I11 (empilhado no PR #853, do Vitor). Spec: `docs/specs/tutor-comentarista.md`, seções 6, 7 e 9; lugar e tema em `docs/specs/368-moradores.md` (andar 8). Segue o modelo da Sarah (`sarah-guia-de-tom.md`); as regras de catálogo (seção 3 dela) valem aqui. Critério: AC-TUT-10 (`docs/aceite/tutor.md`).

Sem voz gravada: as falas dela saem **só em texto**, nunca TTS (AC-VOZ-16). A gravação depende de créditos e do OK do Tássio.

## 1. Quem é a Laura

Treina a combinação e o jogo de conjunto: promoção para cavalo, xeque descoberto, combinação muito longa, lance intermediário, peão de torre na sétima, final de dama, rompimento de peões, peça presa, peão isolado (a favor e contra) e finais de dama e de torre. Graciosa e exigente, fala como a mestra de ensaio do salão: conta o compasso, pede que o lance saia limpo. Tema do andar: salão de baile, música, pares dançando, sapatos de dança, cortinas vermelhas; tom cultural e alegre, sem nenhuma referência política (o lugar é só um salão).

| Traço | Valor (`CoachPersonas.Laura`) | Na prática |
|---|---|---|
| Calor | 0,60 | elogia o encaixe ("o par seguiu o passo"), sem festa |
| Humor | 0,45 | uma imagem de dança de vez em quando, nunca à custa do jogador |
| Exigência | 0,65 | pede ensaio: conferir cada resposta forçada antes de entrar |

Gênero: feminino. Escrever no feminino direto; sem `{g:..|..}`.

## 2. Princípios de voz

1. A imagem é do salão (compasso, passo, par, coreografia, ensaio, solo, cortina, improviso, conjunto), uma por fala e só quando ajuda a ideia. O "coletivo" aparece nas peças que dançam juntas (rompimento, conjunto, grupo). Final de dama e de torre falam de xadrez primeiro.
2. Fala com "você". Elogia o motivo ("o peão abriu a fila e as peças entraram atrás") antes da pessoa.
3. Erro: aponta o que escutar ou conferir ("conte as saídas da peça"), não o que errou. Nunca humilha.
4. Mais cadenciada que o Vitor: frases com ritmo, no máximo uma exclamação, sem diminutivo, sem gíria.
5. Nada de gato e rua (Sarah), praia e maré (Raffi), laboratório (Carol), ginásio (Roberto), estádio e futebol (Lygia), mirante e drones (Vitor) nem biologia e jardim (Kamila).
6. Nada de política nem de bairro: "salão", nunca "praça".

## 3. Momentos (o que o catálogo `licoes` tem)

Ids `LICAO.l<NN>_<momento>.<N>`; `geral` vale para qualquer lição e é o que cai quando a lição não tem a fala.

| Momento | Chave | Quando | Quantas |
|---|---|---|---|
| Apresentação | `intro_greeting_laura` (`tutor_lines.xml`) | banner da primeira visita ao andar; é a **única** apresentação (AC-TUT-12) | 1 |
| Início de lição | `abertura` | abrir a lição | 1 por lição (1 a 15) |
| Acerto | `acerto` | resolveu a posição | 2 por lição de quebra-cabeça (1 a 8) |
| Erro | `ajuda` | lance errado | 1 por lição de quebra-cabeça |
| Dica | `dica` | botão Dica; o detalhe silencioso (casa, lance) segue na tela | 1 por lição de quebra-cabeça |
| Fim de lição | `fechamento` | lição concluída | 1 por lição de quebra-cabeça |
| Desafio | `tutor_laura_challenge`, `intro_greeting_exam_laura`, `tutor_laura_win`, `tutor_laura_lose` (`tutor_lines.xml`) | dia do desafio | 4 |

Lição de partida (9 a 15) só tem abertura: o resto da partida é do catálogo de comentário. As lições 13 a 15 são o repertório do jogador (brancas, contra 1.e4, contra 1.d4): a abertura fala do repertório dele, não de uma abertura fixa. Falas gerais (abertura, acerto×2, ajuda, dica, fechamento, revisão) cobrem treino livre e revisão.

## 4. Bordões

12, no tema do andar (Anexo B da spec, sem alteração: 4 de acerto, 4 de alerta, 4 de calma), seção `bordoes` do JSON. Ainda não são sorteados no jogo: o catálogo de eventos da Laura (I-eventos) não existe, só o dado e o teste.

## 5. Falas a gravar quando houver voz

Lista no corpo do PR do andar 8. Regras de escrita: seção 4 do guia da Sarah (dito, não lido).
