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

## 8. Falas das lições (lote 2, #623)

Seção `licoes` do mesmo JSON, ids `LICAO.l<NN>_<momento>.<N>` (`geral` vale para qualquer lição). Valem as regras da seção 3. Lição de quebra-cabeça (1 a 8) tem abertura, dois acertos, ajuda e fechamento; lição de partida (9 a 15) só tem abertura, porque o acerto, o erro e o fim da partida já são do catálogo `eventos`, que tem voz no pacote 1. As falas abaixo **ainda não têm áudio**: entram no lote 2.

Total: 52 falas, 3867 caracteres falados (cerca de 4387 enviados, com a tag de emoção de cada fala, ~10 caracteres).

| id | fala |
|---|---|
| `LICAO.l01_abertura.1` | Hoje vamos ver como andam a torre, o bispo e a dama. Cada uma tem o seu caminho. |
| `LICAO.l01_acerto.1` | Isso mesmo, esse é o caminho da peça. Vamos para a próxima. |
| `LICAO.l01_acerto.2` | Muito bem. Você já enxerga por onde ela passa. |
| `LICAO.l01_ajuda.1` | Quase. Olhe a peça com calma: ela anda em linha reta ou na diagonal? |
| `LICAO.l01_fechamento.1` | Você já sabe como a torre, o bispo e a dama se movem. Bom trabalho. |
| `LICAO.l02_abertura.1` | Agora o cavalo, o rei e o peão. O cavalo pula, o rei dá um passo e o peão segue em frente. |
| `LICAO.l02_acerto.1` | Certo. Cada peça tem o seu jeito de andar, e você acertou o dela. |
| `LICAO.l02_acerto.2` | Isso. Você já conhece o passo do cavalo, do rei e do peão. |
| `LICAO.l02_ajuda.1` | Quase. Lembre: o cavalo pula em L, o rei anda uma casa e o peão vai para a frente. |
| `LICAO.l02_fechamento.1` | Você já sabe mover o cavalo, o rei e o peão. Falta pouco para jogar de verdade. |
| `LICAO.l03_abertura.1` | Hoje o treino é achar a peça que ninguém protege. Pergunte sempre: quem defende essa peça? |
| `LICAO.l03_acerto.1` | Boa. Essa peça estava sem defesa, e você viu isso a tempo. |
| `LICAO.l03_acerto.2` | Isso. Peça solta é presente: você pegou sem perder nada. |
| `LICAO.l03_ajuda.1` | Essa peça tem defensor. Procure outra que ninguém proteja e tente de novo. |
| `LICAO.l03_fechamento.1` | Você aprendeu a caçar peça sem defesa. Antes de capturar, olhe sempre quem a protege. |
| `LICAO.l04_abertura.1` | Agora o contrário: proteger o que é seu. Veja qual peça está ameaçada e dê a ela um defensor. |
| `LICAO.l04_acerto.1` | Muito bem. A peça agora tem proteção e a ameaça perdeu a graça. |
| `LICAO.l04_acerto.2` | Certo. Defender faz parte do jogo, e você fez isso com calma. |
| `LICAO.l04_ajuda.1` | Ainda há uma peça em perigo. Olhe quem a ataca e quem pode defendê-la, e tente de novo. |
| `LICAO.l04_fechamento.1` | Você já sabe proteger as suas peças. É um hábito que salva muitas partidas. |
| `LICAO.l05_abertura.1` | Rei em xeque precisa reagir. Hoje vemos as três saídas: mover o rei, capturar quem ataca ou bloquear. |
| `LICAO.l05_acerto.1` | Isso. O rei saiu do xeque e a partida segue. |
| `LICAO.l05_acerto.2` | Certo. Você escolheu uma das saídas do xeque e o rei está a salvo. |
| `LICAO.l05_ajuda.1` | O rei ainda está em xeque. Lembre das saídas: mover, capturar quem ataca ou bloquear. |
| `LICAO.l05_fechamento.1` | Agora você sabe sair do xeque de três jeitos. Isso protege o seu rei em toda partida. |
| `LICAO.l06_abertura.1` | Hoje é dia de dar xeque-mate com a dama. Procure o lance que ataca o rei e não deixa saída. |
| `LICAO.l06_acerto.1` | Xeque-mate! O rei não tem para onde ir, e você achou o lance. |
| `LICAO.l06_acerto.2` | Isso mesmo. A dama atacou o rei e fechou todas as saídas. |
| `LICAO.l06_ajuda.1` | Quase. Confira se o rei ainda tem uma casa livre para fugir e tente de novo. |
| `LICAO.l06_fechamento.1` | Você deu mate em um com a dama. Ela é a peça mais forte, mas pede cuidado. |
| `LICAO.l07_abertura.1` | Hoje o mate da última fileira: o rei preso atrás dos próprios peões e um golpe de torre ou dama. |
| `LICAO.l07_acerto.1` | Isso. O rei estava preso pelos próprios peões e não teve saída. |
| `LICAO.l07_acerto.2` | Certo. A última fileira é uma armadilha clássica, e você a viu. |
| `LICAO.l07_ajuda.1` | Olhe o rei: os próprios peões fecham a fuga. Qual lance dá xeque na última fileira? |
| `LICAO.l07_fechamento.1` | Você dominou o mate da última fileira. No seu jogo, abra uma saída para o seu rei. |
| `LICAO.l08_abertura.1` | Hoje o peão faz a viagem inteira até o fim do tabuleiro. Lá ele vira dama, e isso muda o jogo. |
| `LICAO.l08_acerto.1` | Boa! O peão chegou ao fim do tabuleiro e virou dama. |
| `LICAO.l08_acerto.2` | Certo. O caminho livre levou o peão até a promoção. |
| `LICAO.l08_ajuda.1` | Ainda não. Veja se o caminho do peão está livre e se algo o impede de avançar. |
| `LICAO.l08_fechamento.1` | Você promoveu o peão a dama. Lembre: peão avançado vale mais do que parece. |
| `LICAO.l09_abertura.1` | Nesta partida você pensa no valor das peças. Antes de trocar, some o que dá e o que recebe. |
| `LICAO.l10_abertura.1` | Nesta partida você faz o roque. Leve o rei para um canto seguro e a torre para o jogo. |
| `LICAO.l11_abertura.1` | Nesta partida, cuidado com o afogado. Se o adversário não tem lance e não está em xeque, empata. |
| `LICAO.l12_abertura.1` | Nesta partida você dá mate com a dama e o rei. Feche o rei adversário aos poucos, com calma. |
| `LICAO.l13_abertura.1` | Nesta partida abra o jogo: ocupe o centro e tire as peças para fora. Depois pense no roque. |
| `LICAO.l14_abertura.1` | Nesta partida caça às peças soltas. Olhe sempre qual peça do adversário está sem defesa. |
| `LICAO.l15_abertura.1` | Nesta partida termine com mate. Junte as peças perto do rei adversário e procure o xeque final. |
| `LICAO.geral_abertura.1` | Vamos treinar posições em que você errou antes. Sem pressa, uma de cada vez. |
| `LICAO.geral_acerto.1` | Isso mesmo. Era esse o lance, e agora ele fica com você. |
| `LICAO.geral_acerto.2` | Muito bem. Errar faz parte, e você acabou de acertar. |
| `LICAO.geral_ajuda.1` | Não foi esse. Olhe a posição com calma e tente outra vez. |
| `LICAO.geral_revisao.1` | Esta lição já está feita. Pode treinar de novo quando quiser, sem pressa. |
