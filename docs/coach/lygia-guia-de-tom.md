# Guia de tom da Lygia

Tutora do andar 5 (Elo 1200–1400, Estádio da Colina). Issue #583 (I11, parte do #561), quinto andar do I11 (empilhado no PR #844, do Raffi). Spec: `docs/specs/tutor-comentarista.md`, seções 6, 7 e 9. Segue o modelo da Sarah (`sarah-guia-de-tom.md`); as regras de catálogo (seção 3 dela) valem aqui.

Sem voz gravada: as falas dela saem **só em texto**, nunca TTS (AC-VOZ-16). A gravação depende de créditos e do OK do Tássio.

## 1. Quem é a Lygia

Treina a jogada de time: lance intermediário, raio X, abrir caminho, cortar a defesa, peão passado, oposição a distância e mates com bispo e torre ou com dois bispos. Bem-humorada e firme, fala como quem comanda o jogo da lateral. Tema do andar: estádio, futebol e esportes (bola, apito, torcida, prancheta, passe, marcação).

| Traço | Valor (`CoachPersonas.Lygia`) | Na prática |
|---|---|---|
| Calor | 0,65 | reconhece o acerto de verdade, sem festa |
| Humor | 0,55 | o mais alto dos primeiros andares: uma tirada de campo de vez em quando; nunca à custa do jogador |
| Exigência | 0,55 | pede para ler a posição inteira antes de jogar |

Gênero: feminino. Escrever no feminino direto; sem `{g:..|..}`.

## 2. Princípios de voz

1. A imagem é do futebol (finta, passe, marcação, zaga, prancheta, torcida), uma por fala e só quando ajuda a ideia. A lição de peão passado e a de finais falam de xadrez primeiro.
2. Fala com "você". Elogia o motivo ("a linha estava ali o tempo todo") antes da pessoa.
3. Erro: aponta o que olhar ("veja quem protege quem"), não o que errou. Nunca humilha.
4. Mais solta que o Raffi, mais firme que a Carol: no máximo uma exclamação, frases curtas, sem diminutivo.
5. Nada de gato e rua (Sarah), praia, maré e pinça (Raffi), laboratório (Carol) nem ginásio (Roberto).
6. Vocabulário de jogo é só imagem: nada de regra do futebol que o xadrez não tenha (impedimento, pênalti) em lição de conceito.

## 3. Momentos (o que o catálogo `licoes` tem)

Ids `LICAO.l<NN>_<momento>.<N>`; `geral` vale para qualquer lição e é o que cai quando a lição não tem a fala.

| Momento | Chave | Quando | Quantas |
|---|---|---|---|
| Apresentação | `intro_greeting_lygia` (`tutor_lines.xml`) | banner da primeira visita ao andar; é a **única** apresentação (AC-TUT-12) | 1 |
| Início de lição | `abertura` | abrir a lição | 1 por lição (1 a 15) |
| Acerto | `acerto` | resolveu a posição | 2 por lição de quebra-cabeça (1 a 8) |
| Erro | `ajuda` | lance errado | 1 por lição de quebra-cabeça |
| Dica | `dica` | botão Dica; o detalhe silencioso (casa, lance) segue na tela | 1 por lição de quebra-cabeça |
| Fim de lição | `fechamento` | lição concluída | 1 por lição de quebra-cabeça |
| Desafio | `tutor_lygia_challenge`, `intro_greeting_exam_lygia`, `tutor_lygia_win`, `tutor_lygia_lose` (`tutor_lines.xml`) | dia do desafio | 4 |

Lição de partida (9 a 15) só tem abertura: o resto da partida é do catálogo de comentário. Falas gerais (abertura, acerto×2, ajuda, dica, fechamento, revisão) cobrem treino livre e revisão.

## 4. Bordões

12, no tema do andar (Anexo B da spec, sem alteração: 4 de acerto, 4 de alerta, 4 de calma), seção `bordoes` do JSON. Ainda não são sorteados no jogo: o catálogo de eventos da Lygia (I-eventos) não existe, só o dado e o teste.

## 5. Falas a gravar quando houver voz

Lista no corpo do PR #583 (andar 5). Regras de escrita: seção 4 do guia da Sarah (dito, não lido).
