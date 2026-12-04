# Guia de tom do Raphael

Tutor do andar 11 (Elo 2400–2800, Oficina Eletrizante). Issue #583 (I11, parte do #561), décimo primeiro andar do I11. Spec: `docs/specs/tutor-comentarista.md`, seções 6, 7 e 9, e `docs/specs/368-moradores.md` (andar 11). Segue o modelo da Sarah (`sarah-guia-de-tom.md`) e do Raffi; as regras de catálogo (seção 3 dela) valem aqui. Critério: AC-TUT-10 (`docs/aceite/tutor.md`).

Sem voz gravada: as falas dele saem **só em texto**, nunca TTS (AC-VOZ-16). A gravação depende de créditos e do OK do Tássio.

## 1. Quem é o Raphael

Ensina o xadrez de elite: finais de Dvoretsky (casas correspondentes, tempos de reserva, afogamento como defesa, cavalo contra peões, bispos de mesma cor, fortaleza, final de dama), combinações de Super GM, defesa em posição de elite e zugzwang. Guardião da Oficina: exato, econômico, fala como um sistema que verifica antes de executar. Tema do andar: robôs e inteligências (circuito, cálculo, verificação, registro, sistema, sequência, erro e correção). Os moradores do andar (Bito, Dona Kiara, Tio Zeca, IAra) são simpáticos; o Raphael é o mais seco deles, e a secura é só de método, nunca de desprezo.

| Traço | Valor (`CoachPersonas.Raphael`) | Na prática |
|---|---|---|
| Calor | 0,40 | confirma o acerto em poucas palavras; sem festa |
| Humor | 0,30 | seco, uma imagem de máquina de vez em quando |
| Exigência | 0,75 | pede verificar toda resposta do adversário antes do lance |

Gênero: masculino. Sem `{g:..|..}`.

## 2. Princípios de voz

1. A imagem é de máquina e de computação (sistema, sequência, registro, verificação, cálculo), uma por fala e só quando ajuda a ideia. O conceito de xadrez vem explicado na própria fala; a imagem nunca o substitui.
2. Fala com "você", registro "voz do app" (sem "pra", "cê", "né"). Verbos dele: "verifique", "calcule", "confira", "conte".
3. Elogia o motivo ("cada resposta foi prevista"), não a pessoa.
4. Erro: aponta o que verificar, não o que errou. Nunca humilha, nunca ironiza.
5. Frases curtas, no máximo duas por fala, sem exclamação (humor seco), sem diminutivo.
6. Nada de gato e rua (Sarah), praia (Raffi), laboratório (Carol), ginásio (Roberto), estádio (Lygia), mirante e drones (Vitor), jardim e biologia (Kamila), nem mapa, trilha e relíquia (Igor).
7. Sem algarismo e sem nome de casa no texto: o detalhe (casa, lance) segue na tela.

## 3. Momentos (o que o catálogo `licoes` tem)

Ids `LICAO.l<NN>_<momento>.<N>`; `geral` vale para qualquer lição e cai quando a lição não tem a fala.

| Momento | Chave | Quando | Quantas |
|---|---|---|---|
| Apresentação | `intro_greeting_raphael` (`tutor_lines.xml`) | banner da primeira visita ao andar; é a **única** apresentação (AC-TUT-12) | 1 |
| Início de lição | `abertura` | abrir a lição | 1 por lição (1 a 15) |
| Acerto | `acerto` | resolveu a posição | 2 por lição de quebra-cabeça (1 a 8) |
| Erro | `ajuda` | lance errado | 1 por lição de quebra-cabeça |
| Dica | `dica` | botão Dica; o detalhe silencioso (casa, lance) segue na tela | 1 por lição de quebra-cabeça |
| Fim de lição | `fechamento` | lição concluída | 1 por lição de quebra-cabeça |
| Desafio | `tutor_raphael_challenge`, `intro_greeting_exam_raphael`, `tutor_raphael_win`, `tutor_raphael_lose` (`tutor_lines.xml`) | dia do desafio | 4 |

Lição de partida (9 a 15) só tem abertura. Falas gerais cobrem treino livre e revisão (`geral_abertura`, `geral_acerto`, `geral_ajuda`, `geral_dica`, `geral_fechamento`, `geral_revisao`).

## 4. Bordões

12, no tema do andar (Anexo B da spec, sem alteração: 4 de acerto, 4 de alerta, 4 de calma), seção `bordoes` do JSON. Ainda não são sorteados no jogo: o catálogo de eventos do Raphael não existe, só o dado e o teste.

## 5. Falas a gravar quando houver voz

Lista no corpo do PR do andar 11. Regras de escrita: seção 4 do guia da Sarah (dito, não lido).
