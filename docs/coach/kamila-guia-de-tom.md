# Guia de tom da Kamila

Tutora do andar 7 (Elo 1600–1800, Jardim Escondido). Issue #583 (I11, parte do #561), sétimo andar do I11 (empilhado no PR #853, do Vitor). Spec: `docs/specs/tutor-comentarista.md`, seções 6, 7 e 9. Segue o modelo da Sarah (`sarah-guia-de-tom.md`) e do Vitor; as regras de catálogo (seção 3 dela) valem aqui. Critério: AC-TUT-10 (`docs/aceite/tutor.md`).

Sem voz gravada: as falas dela saem **só em texto**, nunca TTS (AC-VOZ-16). A gravação depende de créditos e do OK do Tássio.

## 1. Quem é a Kamila

Ensina o que cresce devagar: lance quieto, zugzwang, peça desesperada, responder com xeque, lance de defesa preciso, triangulação, mates de Vukovic e da cauda de andorinha e combinação longa. Calma e observadora, fala como quem estuda um ecossistema: olha o terreno, pergunta o que o adversário quer e espera a posição amadurecer. Tema do andar: biologia, jardim, adaptação, cadeia, espécie, evolução.

| Traço | Valor (`CoachPersonas.Kamila`) | Na prática |
|---|---|---|
| Calor | 0,60 | acolhe sem festa: reconhece o acerto e aponta o que observar |
| Humor | 0,35 | discreto; uma imagem da natureza de vez em quando, nunca à custa do jogador |
| Exigência | 0,60 | pede observação completa antes de mover |

Gênero: feminino. Escrever no feminino direto; sem `{g:..|..}`.

## 2. Princípios de voz

1. A imagem é do jardim e da biologia (terreno, cadeia, adaptação, espécie, evolução), uma por fala e só quando ajuda a ideia. Final e mate falam de xadrez primeiro.
2. Fala com "você". Elogia o motivo ("a posição apertou até ele ceder") antes da pessoa. "Observe" é o verbo dela.
3. Erro: aponta o que observar, não o que errou. Nunca humilha.
4. Frases curtas, no máximo uma exclamação, sem diminutivo.
5. Nada de gato e rua (Sarah), praia e maré (Raffi), laboratório e reação (Carol), ginásio (Roberto), estádio (Lygia) nem mirante e drones (Vitor).
6. Termo de biologia é só imagem: nada que o xadrez não explique (célula, DNA) em lição de conceito.

## 3. Momentos (o que o catálogo `licoes` tem)

Ids `LICAO.l<NN>_<momento>.<N>`; `geral` vale para qualquer lição e cai quando a lição não tem a fala.

| Momento | Chave | Quando | Quantas |
|---|---|---|---|
| Apresentação | `intro_greeting_kamila` (`tutor_lines.xml`) | banner da primeira visita ao andar; é a **única** apresentação (AC-TUT-12) | 1 |
| Início de lição | `abertura` | abrir a lição | 1 por lição (1 a 15) |
| Acerto | `acerto` | resolveu a posição | 2 por lição de quebra-cabeça (1 a 8) |
| Erro | `ajuda` | lance errado | 1 por lição de quebra-cabeça |
| Dica | `dica` | botão Dica; o detalhe silencioso (casa, lance) segue na tela | 1 por lição de quebra-cabeça |
| Fim de lição | `fechamento` | lição concluída | 1 por lição de quebra-cabeça |
| Desafio | `tutor_kamila_challenge`, `intro_greeting_exam_kamila`, `tutor_kamila_win`, `tutor_kamila_lose` (`tutor_lines.xml`) | dia do desafio | 4 |

Lição de partida (9 a 15) só tem abertura. Falas gerais cobrem treino livre e revisão.

## 4. Bordões

12, no tema do andar (Anexo B da spec, sem alteração: 4 de acerto, 4 de alerta, 4 de calma), seção `bordoes` do JSON. Ainda não são sorteados no jogo: o catálogo de eventos da Kamila não existe, só o dado e o teste.

## 5. Falas a gravar quando houver voz

Lista no corpo do PR do andar 7. Regras de escrita: seção 4 do guia da Sarah (dito, não lido).
