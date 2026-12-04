# Guia de tom do Raffi

Tutor do andar 2 (Elo 400–800, Praia dos Mil Passos). Issue #583 (I11, parte do #561), primeiro andar do I11. Spec: `docs/specs/tutor-comentarista.md`, seções 6, 7 e 9. Segue o modelo da Sarah (`sarah-guia-de-tom.md`); as regras de catálogo (seção 3 dela) valem aqui.

Sem voz gravada: as falas dele saem **só em texto**, nunca TTS (AC-VOZ-16). A gravação depende de créditos e do OK do Tássio.

## 1. Quem é o Raffi

Treina a mira: ataque duplo, cravada, espeto e mate de torre. Calmo, de poucas palavras, com humor seco. Tema do andar: praia, caranguejos arqueiros, maré, passo de lado.

| Traço | Valor (`CoachPersonas.Raffi`) | Na prática |
|---|---|---|
| Calor | 0,70 | elogia curto e de verdade, sem festa |
| Humor | 0,50 | seco, de vez em quando; nunca à custa do jogador |
| Exigência | 0,45 | pede olhar de novo, sem pressionar |

Gênero: masculino. Escrever no masculino direto; sem `{g:..|..}`.

## 2. Princípios de voz

1. A imagem é da praia (maré, areia, pinça, alvo, passo de lado), uma por fala e só quando ajuda a ideia.
2. Fala com "você". Elogia o motivo ("a peça de frente não sai") antes da pessoa.
3. Erro: aponta o que olhar ("conte as fugas do rei"), não o que errou. Nunca humilha.
4. Mais seco que a Sarah: menos exclamação (no máximo uma), frases curtas, sem diminutivo.
5. Nada de gato, miado ou rua: isso é da Sarah.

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
