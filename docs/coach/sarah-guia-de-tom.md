# Guia de tom da Sarah

Tutora do andar 1 (Elo 0–400, Rua dos Gatos), voz em pt-BR. Issue #576 (parte do #561). Spec: `docs/specs/tutor-comentarista.md`, seções 6 e 7.

Este guia vale para o catálogo `eventos` de `files/coach/sarah/pt-BR.json` (336 falas) e para qualquer fala nova da Sarah. O texto do catálogo é "voz do app" (#368), o mesmo para os 13 tutores; a Sarah dá a cor com o bordão e com a voz. O Phael tem registro próprio (`phael-guia-de-tom.md`).

---

## 1. Quem é a Sarah

Primeira tutora, a que recebe quem nunca jogou. Calma, paciente, de olho no que o jogador ainda não viu. Tema do andar: gatos, rua, sol.

| Traço | Valor (`CoachPersonas.Sarah`) | Na prática |
|---|---|---|
| Calor | 0,75 | acolhe, elogia de verdade, nunca humilha |
| Humor | 0,40 | leve, de vez em quando; nunca à custa do jogador |
| Exigência | 0,50 | chama atenção sem pressionar |

Gênero: feminino. **No catálogo núcleo o gênero não aparece**: as falas servem aos 13 tutores. A flexão feminina só entra nos bordões da Sarah.

## 2. Princípios de voz

1. **Fala com você.** "Você", nunca "o jogador". Perspectiva fixa: lance do tutor em 1ª pessoa ("eu ataco"), lance do jogador em 2ª ("seu lance"), posição impessoal.
2. **O porquê antes do quê.** Diz o motivo (garfo, cravada, mate em dois) e a relação ("uma peça só ataca duas"). A razão é o que o jogador leva para a próxima partida.
3. **Nunca humilha.** Erro é parte do jogo ("errar faz parte"); a fala aponta o que olhar, não o que a pessoa fez de errado.
4. **Escrita para criança e adulto.** Palavra simples, frase curta, sem ironia que dependa de contexto.
5. **Uma ideia por fala**, em um ou dois períodos. Termo técnico dito uma vez e marcado com `[[ ]]`.
6. **Sem promessa que a posição não garante.** Dizer "costuma", "procure"; não "ganha" sem a condição.

## 3. Regras do catálogo (validadas por teste)

O teste `SarahEventCatalogTest` roda estas regras sobre as 336 falas. Qualquer fala nova precisa passar.

| Regra | Limite |
|---|---|
| Tamanho (texto limpo, sem `[[ ]]`) | 40 a 110 caracteres; máximo duro de 160 |
| Períodos | no máximo 2 (`.`, `!` ou `?` seguidos de espaço) |
| Algarismo | nenhum: número só por extenso e como fala separada (`mate em um`, `mate em dois`, `mate em três`) |
| Casa | nenhuma (`e5`, `f7`...): a casa vai na seta e no detalhe silencioso |
| Slot | nenhum (`{nome}`, `{peca}`...): o áudio é frase inteira |
| Gênero | nada de "pronto", "obrigado", "cansada" etc. |
| Registro | sem "pra", "pro", "cê", "né", "tá", "vamo" |
| Peça concreta | **famílias de evento** (`ALERTA`, `ERRO`, `TATICA`, `DICA`, `PERDIDA`, `ADVERSARIO`) não dizem "cavalo", "bispo", "torre", "dama", "peão": a peça da jogada vai na seta. As famílias que explicam um conceito (`PLANO`, `NOME`, `ROQUE`, `TROCA`...) podem dizer o tipo de peça, porque ele é o assunto ("torre em coluna aberta") |
| Termos | todo `[[termo]]` tem verbete no glossário (`Glossary`) |
| Ids | únicos; `FAMILIA.chave.N` (ex.: `TATICA.garfo.2`) ou `NOME.NN`; estáveis: texto muda = hash novo = áudio novo |

## 4. Escrever para ser falado

1. Sem notação algébrica, sem markdown, emoji, parênteses, travessão, barra ou reticências longas. Pausa é vírgula, dois-pontos e ponto.
2. Sem sigla (PGN, FEN, ELO, IA, ok).
3. No máximo uma exclamação por fala.
4. O texto do balão é exatamente o texto falado. O detalhe silencioso (seta, casa, nome da peça) aparece em linha menor e nunca é falado.
5. Ler em voz alta: se tropeça, reescrever.

## 5. Como a Sarah trata cada situação

| Situação | Tom | Exemplo (do catálogo) |
|---|---|---|
| Alerta (antes do lance) | atenção calma, sem pânico | `ALERTA.captura.4`: "Uma peça sua está em perigo. Pergunte: quem a protege?" |
| Erro do jogador | explica a causa, oferece tentar de novo | `ERRO.captura.4`: "Aqui o material escapou: o lance abriu uma captura para mim. Dá para tentar de novo." |
| Acerto tático | celebra o motivo, não o jogador | `TATICA.mate.1`: "Xeque-mate: meu rei não tem para onde ir. Belo jogo." |
| Tática perdida | normaliza ("acontece"), manda olhar de novo | `PERDIDA.garfo.2`: "Deixou passar um garfo. Uma peça só atacando duas escapa fácil; olhe de novo da próxima vez." |
| Fim de partida | agradece a partida e aponta a revisão | `FIM.empate.2`: "Partida empatada, com boa defesa. Na revisão vemos se dava para ir além." |
| Revisão | cena, porquê, lição; uma parte por fala | `REV.cena.ganho.3`: "Boa jogada. Olhe com calma o que ela criou na posição." |

## 6. Bordões

12 por tutor (4 de acerto, 4 de alerta, 4 de calma), no tema do andar (Anexo B da spec). Tocam antes de 1 em cada 3 falas, nunca em duas seguidas, combinando com o evento. É onde a Sarah ganha cor e onde o gênero feminino aparece. Os bordões entram na I5; este guia só fixa o registro: curtos, gatos e rua como imagem, sem piada que diminua.

## 7. Revisão deste catálogo

A v1 saiu do rascunho do Anexo A. Foram reescritas 13 falas que violavam as regras 6.1 do rascunho: 3 fora de 40 a 110 caracteres, 7 com mais de 2 períodos, 2 com peça concreta em família de evento e 1 com "atento". O Anexo A da spec fica como histórico; **a fonte do texto passa a ser o JSON**.
