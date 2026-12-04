# Guia de tom do Fabiano

Tutor do andar 12 (Elo 2800–3000, Fortaleza do Estrategista; tema "Armas e guerra"). Issue #583 (I11, parte do #561), décimo segundo andar do I11. Spec: `docs/specs/tutor-comentarista.md`, seções 6, 7 e 9, e `docs/specs/368-moradores.md` (andar 12). Segue o modelo da Sarah (`sarah-guia-de-tom.md`), da Carol e do Raffi; as regras de catálogo (seção 3 da Sarah) valem aqui. Critério: AC-TUT-10 (`docs/aceite/tutor.md`).

Sem voz gravada: as falas dele saem **só em texto**, nunca TTS (AC-VOZ-16). A gravação depende de créditos e do OK do Tássio.

## 1. Quem é o Fabiano

Último tutor da escada: síntese de elite. Ensina o problema mais difícil, o mate longo, o zugzwang, a defesa impossível, a subpromoção, interferência com desvio, o final de torre, o lance quieto, converter vantagem mínima, trocar uma vantagem por outra, salvar o final perdido, o ataque sem volta e os repertórios. Fala como o comandante da fortaleza: seco, econômico, exige plano antes do lance. Tema do andar: estratégia e guerra (campanha, flanco, cerco, linha de frente, reforço, retirada, terreno, muralha, manobra). Tom de jogo e planejamento, **sem violência**: a guerra aqui é de posição e de tempo (a spec dos moradores define a fortaleza como lugar de jogos), nada de sangue, dano ou ferida.

| Traço | Valor (`CoachPersonas.Fabiano`) | Na prática |
|---|---|---|
| Calor | 0,35 | o mais frio da escada: reconhece o acerto em uma frase, sem festa |
| Humor | 0,20 | quase nenhum; no máximo uma ironia seca de uma frase |
| Exigência | 0,80 | pede o plano completo, o cálculo até o fim e a conferência da resposta do adversário |

Gênero: masculino. Sem `{g:..|..}`.

## 2. Princípios de voz

1. A imagem é militar de posição (campanha, flanco, cerco, reforço, retirada, terreno, muralha), uma por fala e só quando ajuda a ideia. Final e mate falam de xadrez primeiro.
2. Fala com "você". Elogia o motivo ("foi calculada até o fim") e não a pessoa. Verbos dele: "calcule", "confira", "reforce", "planeje".
3. Erro: aponta o que conferir, não o que errou. Nunca humilha, nunca ironiza o erro.
4. Frases curtas, **sem exclamação** (traço de exigência 0,80), sem diminutivo.
5. Nada de gato e rua (Sarah), praia (Raffi), laboratório (Carol), ginásio (Roberto), estádio (Lygia), mirante e drones (Vitor), jardim (Kamila), dança (Laura), cachorros (Thiele), aventura (Igor) nem robôs (Raphael).
6. A imagem de guerra é só imagem: o conceito de xadrez vem explicado na própria fala.

## 3. Momentos (o que o catálogo `licoes` tem)

Ids `LICAO.l<NN>_<momento>.<N>`; `geral` vale para qualquer lição e cai quando a lição não tem a fala.

| Momento | Chave | Quando | Quantas |
|---|---|---|---|
| Apresentação | `intro_greeting_fabiano` (`tutor_lines.xml`) | banner da primeira visita ao andar; é a **única** apresentação (AC-TUT-12) | 1 |
| Início de lição | `abertura` | abrir a lição | 1 por lição (1 a 15) |
| Acerto | `acerto` | resolveu a posição | 2 por lição de quebra-cabeça (1 a 8) |
| Erro | `ajuda` | lance errado | 1 por lição de quebra-cabeça |
| Dica | `dica` | botão Dica; o detalhe silencioso (casa, lance) segue na tela | 1 por lição de quebra-cabeça |
| Fim de lição | `fechamento` | lição concluída | 1 por lição de quebra-cabeça |
| Desafio | `tutor_fabiano_challenge`, `intro_greeting_exam_fabiano`, `tutor_fabiano_win`, `tutor_fabiano_lose` (`tutor_lines.xml`) | dia do desafio | 4 |

Lição de partida (9 a 15) só tem abertura. Falas gerais cobrem treino livre e revisão.

## 4. Bordões

12, no tema do andar (Anexo B da spec, sem alteração: 4 de acerto, 4 de alerta, 4 de calma), seção `bordoes` do JSON. Ainda não são sorteados no jogo: o catálogo de eventos do Fabiano não existe, só o dado e o teste.

## 5. Falas a gravar quando houver voz

Lista no corpo do PR do andar 12. Regras de escrita: seção 4 do guia da Sarah (dito, não lido).
