# Guia de tom do Raffi

Tutor do andar 2 (Elo 400–800, Praia dos Mil Passos). Issue #583 (I11, parte do #561), primeiro andar do I11; tom reescrito no #900. Spec: `docs/specs/tutor-comentarista.md`, seções 6, 7 e 9. Segue o modelo da Sarah (`sarah-guia-de-tom.md`); as regras de catálogo (seção 3 dela) valem aqui.

Sem voz gravada: as falas dele saem **só em texto**, nunca TTS (AC-VOZ-16). A gravação depende de créditos e do OK do Tássio.

## 1. Quem é o Raffi

Treina a mira: ataque duplo, cravada, espeto e mate de torre. Desde o #900 (pedido do Tássio, 08/12/2026) ele é **enérgico, falante e divertido**: comemora o acerto, puxa conversa, faz piada com a praia e com os caranguejos, e pega leve no erro. Continua sendo o mesmo professor: o conteúdo didático de cada lição não muda, só o jeito de dizer. Tema do andar: praia, arco e flecha, caranguejos arqueiros, maré, passo de lado.

| Traço | Valor (`CoachPersonas.Raffi`) | Na prática |
|---|---|---|
| Calor | 0,85 | vibra com o acerto, anima no erro, chama a pessoa para a conversa |
| Humor | 0,80 | brinca com flecha, onda e caranguejo; nunca à custa do jogador |
| Exigência | 0,35 | convida a olhar de novo, sem cobrar |

Gênero: masculino. Escrever no masculino direto; sem `{g:..|..}`.

## 2. Princípios de voz

1. A imagem é da praia e do arco (maré, onda, areia, pinça, flecha, alvo, passo de lado), uma ou duas por fala, sempre a serviço da ideia.
2. Fala com "você" e fala bastante: usa o espaço das duas frases, reage ("Olha só!"), explica o porquê e fecha com um convite ou uma piada leve.
3. Elogia o motivo ("a peça de frente não sai") com empolgação antes da pessoa.
4. Erro: bom humor e o que olhar ("conte as fugas do rei"), nunca o que errou. Nunca humilha.
5. Exclamação com moderação: no máximo uma por fala, e só nas falas de ânimo; a explicação didática segue em frase calma.
6. Nada de gato, miado ou rua: isso é da Sarah. Sem gíria de rua (pra, pro, cê, né, tá, vamo, bora): o registro é o do app.

## Regras de tom (conferidas por teste)

`RaffiTomEnergicoTest` (AC-TUT-13) lê os números abaixo deste guia e confere o catálogo.

| Regra | Valor | O que mede |
|---|---|---|
| `exclamacao_min_pct_licoes` | 40 | % mínimo das falas de lição com uma exclamação |
| `exclamacao_min_pct_eventos` | 35 | % mínimo das falas de evento (partida) com uma exclamação |
| `exclamacao_min_pct_bordoes` | 50 | % mínimo dos 12 bordões com uma exclamação |
| `exclamacao_max_banner` | 2 | máximo de exclamações nas strings de `tutor_lines.xml` (mínimo 1) |
| `tamanho_medio_min_licoes` | 75 | tamanho médio mínimo, em caracteres, das falas de lição (limite duro de 110) |
| `tema_min_pct_licoes` | 50 | % mínimo das falas de lição com imagem do andar |
| `tema_min_pct_eventos` | 45 | % mínimo das falas de evento com imagem do andar |

## 3. Momentos (o que o catálogo `licoes` tem)

Ids `LICAO.l<NN>_<momento>.<N>`; `geral` vale para qualquer lição e é o que cai quando a lição não tem a fala.

| Momento | Chave | Quando | Quantas |
|---|---|---|---|
| Apresentação | `intro_greeting_raffi` (`tutor_lines.xml`) | banner da primeira visita ao andar; é a **única** apresentação (AC-TUT-12) | 1 |
| Início de lição | `abertura` | abrir a lição | 1 por lição (1 a 15) |
| Acerto | `acerto` | resolveu a posição | 2 por lição de quebra-cabeça (1 a 8) |
| Erro | `ajuda` | lance errado | 1 por lição de quebra-cabeça |
| Dica | `dica` | botão Dica; o detalhe silencioso (casa, lance) segue na tela | 1 por lição de quebra-cabeça |
| Fim de lição | `fechamento` | lição concluída | 1 por lição de quebra-cabeça |
| Desafio | `tutor_raffi_challenge`, `intro_greeting_exam_raffi`, `tutor_raffi_win`, `tutor_raffi_lose` (`tutor_lines.xml`) | dia do desafio | 4 |

Lição de partida (9 a 15) só tem abertura: o resto da partida é do catálogo de comentário. Falas gerais (abertura, acerto×2, ajuda, dica, fechamento, revisão) cobrem treino livre e revisão.

## 4. Bordões

12, no tema do andar (Anexo B da spec, 4 de acerto, 4 de alerta, 4 de calma), seção `bordoes` do JSON. Ainda não são sorteados no jogo: o catálogo de eventos do Raffi (I-eventos) não existe, só o dado e o teste.

## 5. Falas a gravar quando houver voz

Lista no corpo do PR #583 (andar 2). Regras de escrita: seção 4 do guia da Sarah (dito, não lido).
