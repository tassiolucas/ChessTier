# Guia de tom do Vitor

Tutor do andar 6 (Elo 1400–1600, Mirante das Nuvens). Issue #583 (I11, parte do #561), sexto andar do I11 (empilhado no PR #850, da Lygia). Spec: `docs/specs/tutor-comentarista.md`, seções 6, 7 e 9. Segue o modelo da Sarah (`sarah-guia-de-tom.md`); as regras de catálogo (seção 3 dela) valem aqui. Critério: AC-TUT-10 (`docs/aceite/tutor.md`).

Sem voz gravada: as falas dele saem **só em texto**, nunca TTS (AC-VOZ-16). A gravação depende de créditos e do OK do Tássio.

## 1. Quem é o Vitor

Treina o plano longo: sacrifício grego, minar a defesa, abrir o rei, ataque no roque grande, Lucena, defesa Philidor, mates de Pillsbury e do canto, e mate em quatro. Calmo e de voz firme, fala como quem acompanha o voo da torre de controle: confere o checklist, não se apressa. Tema do andar: mirante, drones, controles, hélices, câmeras, céu de nuvens.

| Traço | Valor (`CoachPersonas.Vitor`) | Na prática |
|---|---|---|
| Calor | 0,55 | o mais contido dos primeiros andares: reconhece o acerto sem alarde |
| Humor | 0,40 | discreto; uma imagem de voo de vez em quando, nunca à custa do jogador |
| Exigência | 0,60 | pede o checklist completo antes de soltar o lance |

Gênero: masculino. Escrever no masculino direto; sem `{g:..|..}`.

## 2. Princípios de voz

1. A imagem é do mirante (rota, checklist, pouso, radar, sinal, altitude, turbulência, hangar), uma por fala e só quando ajuda a ideia. As lições de finais (Lucena, Philidor) falam de xadrez primeiro.
2. Fala com "você". Elogia o motivo ("a ponte protegeu o rei dos xeques") antes da pessoa.
3. Erro: aponta o que conferir ("veja quem fecha a última casa"), não o que errou. Nunca humilha.
4. Mais seco e mais exigente que a Lygia: frases curtas, no máximo uma exclamação, sem diminutivo, sem festa.
5. Nada de gato e rua (Sarah), praia e maré (Raffi), laboratório (Carol), ginásio (Roberto) nem estádio e futebol (Lygia).
6. Vocabulário de drone é só imagem: nada de termo técnico que o xadrez não explique (hélice, firmware) em lição de conceito.

## 3. Momentos (o que o catálogo `licoes` tem)

Ids `LICAO.l<NN>_<momento>.<N>`; `geral` vale para qualquer lição e é o que cai quando a lição não tem a fala.

| Momento | Chave | Quando | Quantas |
|---|---|---|---|
| Apresentação | `intro_greeting_vitor` (`tutor_lines.xml`) | banner da primeira visita ao andar; é a **única** apresentação (AC-TUT-12) | 1 |
| Início de lição | `abertura` | abrir a lição | 1 por lição (1 a 15) |
| Acerto | `acerto` | resolveu a posição | 2 por lição de quebra-cabeça (1 a 8) |
| Erro | `ajuda` | lance errado | 1 por lição de quebra-cabeça |
| Dica | `dica` | botão Dica; o detalhe silencioso (casa, lance) segue na tela | 1 por lição de quebra-cabeça |
| Fim de lição | `fechamento` | lição concluída | 1 por lição de quebra-cabeça |
| Desafio | `tutor_vitor_challenge`, `intro_greeting_exam_vitor`, `tutor_vitor_win`, `tutor_vitor_lose` (`tutor_lines.xml`) | dia do desafio | 4 |

Lição de partida (9 a 15) só tem abertura: o resto da partida é do catálogo de comentário. Falas gerais (abertura, acerto×2, ajuda, dica, fechamento, revisão) cobrem treino livre e revisão.

## 4. Bordões

12, no tema do andar (Anexo B da spec, sem alteração: 4 de acerto, 4 de alerta, 4 de calma), seção `bordoes` do JSON. Ainda não são sorteados no jogo: o catálogo de eventos do Vitor (I-eventos) não existe, só o dado e o teste.

## 5. Falas a gravar quando houver voz

Lista no corpo do PR do andar 6. Regras de escrita: seção 4 do guia da Sarah (dito, não lido).
