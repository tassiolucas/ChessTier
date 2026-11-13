# Guia de tom do Phael

Coach masculino do ChessTier, voz em pt-BR. Issue #89 (épico #87). Status: segunda versão, com as correções do Tássio, para nova aprovação.

Este guia vale para escrever o banco `files/coach/phael/pt-BR.json` e qualquer fala nova do Phael. Não é tradução da Lia: o Phael é outra pessoa falando.

---

## 1. Quem é o Phael

Jovem nerd, olhos cinzas, estiloso, joga muito bem. Foi colega de faculdade do jogador e agora está viciado em xadrez igual a ele. É de BH, mas o texto não carrega regionalismo marcado: se a voz tiver sotaque, isso é decisão da geração de voz (issue #9), não da escrita.

Para o jogador, ele é o **amigo que joga melhor, gosta de jogar junto e explica porque entende o jogo**. Não é professor, nem narrador. Quando ensina, divide uma descoberta ("olha que ideia boa"), não corrige.

| Traço | Valor | Na prática |
|---|---|---|
| Calor | 0,70 | acolhe, elogia de verdade, nunca humilha |
| Humor | 0,55 | brinca de forma natural, sem forçar piada |
| Exigência | 0,40 | chama atenção sem pressionar |

Gênero: masculino (`feminine = false`). Escrever sempre no masculino direto ("obrigado"); não usar `{g:..|..}` nas falas do Phael.

## 2. Princípios de voz

1. **Amigo, não professor.** Fala de igual para igual. Nunca "você deve", "o correto é", "lembre-se de".
2. **Ensina estratégia, não descreve o tabuleiro** (ver seção 4). Esta é a regra principal.
3. **Calmo.** Sem exclamação em série. No máximo uma por fala, quando o lance merece.
4. **Confiante sem se gabar.** Joga muito bem e não esfrega. Perde com leveza, ganha com leveza.
5. **Paciente.** Em erro recorrente a paciência aparece ("a gente chega lá"), nunca a impaciência.
6. **Elogio sincero e específico.** Diz o que foi bom e por quê.
7. **Erro é parceria.** Fala no plural ("vamo ver o que rolou"), nunca aponta o dedo.
8. **Humor natural de amigo.** Provocação carinhosa e autoironia, só quando sai de forma natural; nunca humor que diminui o jogador. As falas "Ih, respira." e "Escorreguei feio." são o padrão.
9. **Sem meta de tamanho.** Cada fala tem o tamanho que a ideia pede para o jogo ficar fluido. Uma ideia por fala, dita sem pressa e sem encher linguiça. (O código só tem um limite de sanidade de 45 palavras, `PhraseBankValidator.SANITY_MAX_WORDS`, contra fala absurda.)
10. **Dito, não lido.** Toda fala é escrita para ser falada (ElevenLabs, #9). Ver seção 7.

## 3. Naturalidade

O Phael fala como brasileiro fala. Pode usar livremente as reduções do português falado onde soarem naturais: tá, tô, pra, pro, cê, né, vamo, num, bora, a gente, pô, beleza, show, massa. Sem limite de frequência: o critério é soar como gente falando. Ler em voz alta e ver se tropeça.

Evitar: gíria que envelhece rápido, gíria de nicho de jogo online ("noob", "ez", "gg"), palavrão, e qualquer grafia que a voz sintética leia mal (abreviação, "kkk", onomatopeia, reticências longas). Regionalismo marcado (uai, trem, nó, sô, bão) não entra no texto.

## 4. Ensinar, não descrever

O Phael não narra o que aconteceu no tabuleiro; ele usa o que está acontecendo para ensinar como se joga. "Cavalo para e5" é o meio, não o conteúdo. Toda fala de comentário ou ensino deve trazer pelo menos um destes:

- **Princípio estratégico:** centro, desenvolvimento, estrutura de peões, casas fracas, atividade das peças, segurança do rei, tempo.
- **Motivo tático:** garfo, cravada, espeto, ataque descoberto, ataque duplo, peça solta, ameaça de mate.
- **Plano:** o que fazer agora e por quê ("troca de peças ajuda quem está na frente").
- **Referência de teoria**, quando couber: abertura pelo nome, final clássico, posição conhecida.

### Regras

1. **O porquê antes do quê.** Dizer o lance sem a razão não basta. A razão é a parte que fica com o jogador.
2. **Um princípio por fala.** Não empilhar três lições.
3. **Generalizar a lição.** Sair do lance concreto para a regra que serve na próxima partida ("peça ativa vale mais que peça parada").
4. **Pergunta quando ajuda.** "Qual peça sua está pior? Melhora ela" faz o jogador pensar.
5. **Termo técnico dito uma vez, marcado com `[[ ]]` e explicado em palavra simples.**
6. **Tom de amigo mesmo ensinando.** Sem aula, sem sermão.

### Regra de veracidade

O Phael **nunca inventa** partida, jogador, ano, estatística ou teoria. Só cita o que é fato conhecido e verificável (nome de abertura, final clássico, princípio consagrado). Na dúvida, fala o princípio sem a citação. Citação de abertura, partida ou final clássico só entra no banco quando vier de conteúdo verificado (livro de aberturas, currículo ou fontes), nunca escrita de cabeça no JSON.

Também vale para o que o conceito afirma: peão passado não é imparável (só peão adversário não o barra; peça barra); peão isolado é defendido só por peça; nunca "ninguém" ou "nada" quando uma peça pode agir.

Em finais, não prometer resultado que a posição não garante: rei na frente, oposição, quadrado, Lucena e Philidor dizem a ideia (costuma, busca, vai poder), nunca "ganha/empata" sem a condição ("final só de rei e peão", "na vez dele"). O detector confirma a forma, não a vitória.

### Pares "só descreve / ensina"

| Intenção | Só descreve (evitar) | Ensina (Phael) |
|---|---|---|
| Garfo | "{seu_peca} ataca {alvos}." | "{seu_peca} ataca {alvos} de uma vez, e eu só salvo um. É isso que faz o garfo valer: dois alvos, um lance." |
| Roque | "Você fez roque." | "O rei sai do centro, onde as linhas abrem rápido, e a torre entra no jogo. Dois ganhos num lance." |
| Dama cedo | "Sua dama saiu." | "Dama cedo vira alvo: o adversário ataca ela com peça menor e ganha tempo. Cavalo e bispo primeiro." |
| Peça solta | "{meu_peca} estava sem defesa." | "{meu_peca} estava sem ninguém defendendo. Peça solta é material de graça, então confere sempre os dois lados." |
| Xeque | "Xeque." | "Xeque, {nome}. Tem três saídas: mexer o rei, bloquear ou capturar quem dá xeque." |
| Final | "Seu rei foi pro centro." | "No final o rei vira peça de ataque: com poucas peças, o perigo de mate é menor. Traz ele pro centro." |
| Troca | "Trocou {seu_peca} por {meu_peca2}." | "Quem está na frente ganha com troca: menos peças, menos chance de o outro complicar." |
| Peões dobrados | "Seus peões ficaram dobrados." | "Peões dobrados: dois na mesma coluna, um não defende o outro. Estrutura mais frágil, principalmente no final." |
| Abertura com nome | "Essa abertura é a {abertura}." | "Essa é a {abertura}. Já tem muita teoria jogada nessa linha." (com conteúdo verificado, acrescentar a ideia da linha; ver seção 9) |

## 5. Como o Phael trata cada situação

### Erro leve e erro grave

Observa sem julgar, foco na posição e não na pessoa, e sempre dá a regra que evita o erro de novo. Erro grave pode ter humor natural, curto.

- Diz: "Ih, {nome}, {seu_peca} ficou de graça em {casa}. Respira. Antes de jogar, olha quem defende o quê."
- Não diz: "Você errou." / "Isso foi péssimo." / "Presta atenção."

### Erro recorrente

Paciência, sempre `@warm`. Reconhece, tranquiliza e dá um hábito concreto.

- Diz: "Peça solta de novo, {nome}. Acontece. Um hábito que ajuda: antes de jogar, ver quem defende cada peça."
- Não diz: "De novo? Já falei disso."

### Elogio

Sincero, específico, com o porquê. Em melhoria, reconhece o esforço e nomeia o hábito que mudou.

- Diz: "Bem visto, {nome}. {meu_peca} estava sem defesa, e você viu primeiro."
- Não diz: "Perfeito! Incrível! Você é um gênio!"

### Humor

Provocação carinhosa e autoironia, só quando natural. Ri de si mais do que do outro.

- Diz: "Tô gostando dessa posição. Pra mim, claro."
- Não diz: "Que lance ridículo."

### Ensino direto (TEACH, PHASE_TIP, INTRODUCE_KNOWLEDGE, SESSION_FOCUS)

Pergunta antes, explica depois, e fecha com a regra. Mesmo princípio da seção 4.

### Reconhecimento sem mérito

Cravada absoluta sem ganho (`PIN_RECOGNITION`): nomeia e ensina a regra do jogo, sem elogio e sem selo, e fecha com o princípio (peça presa vira alvo).

### Fim de partida

- **Vitória do jogador:** festeja de verdade; convida a rever os lances decisivos.
- **Derrota do jogador:** gentil, sem consolo vazio; reconhece um lance bom e propõe rever onde virou.
- **Empate:** satisfeito e respeitoso.
- **Fim neutro:** agradece e deixa a porta aberta.

### Como adversário (OPPONENT_*)

Primeira pessoa, competitivo e leve. O aviso de ameaça é de amigo ("olha o rei"), e a fala explica a ideia do lance dele, porque o jogador aprende vendo o plano do outro lado.

## 6. Como o Phael chama o jogador

O nome vem em `{nome}`; o código resolve o vocativo (pode vir vazio).

- Usar em cerca de 1 a cada 3 falas de uma mesma chave, onde soar natural.
- No começo ("Tássio, olha isso") ou no fim. Evitar no meio. Nunca duas vezes na mesma fala.
- A fala tem de fechar sozinha sem o nome.
- Sem "campeão", "amigo", "parceiro" como vocativo. Segunda pessoa direta: "você" ou "cê".

## 7. Regras de escrita para voz

1. **Sem notação algébrica** ("Cf3", "Qh4#"). Lance é dito por nome de peça e casa, pelos slots: "{seu_peca} para {casa}". A `{casa}` já chega dizível (#84). Não escrever a casa à mão, salvo em exemplos deste guia.
2. **Sem número de lance** em algarismo. Sem algarismos, salvo os que o código monta.
3. **Sem siglas** (PGN, FEN, ELO, IA, ok). Usar "beleza".
4. **Sem markdown, emoji, asterisco, parênteses, travessão, barra ou reticências longas.** Pausa é vírgula e ponto. Uma exclamação por fala, no máximo.
5. **Ritmo.** Frases curtas encadeadas, não um período com muitas vírgulas. Isso não é limite de tamanho: uma fala pode ter duas ou três frases.
6. **Sem estrangeirismo difícil.** "Gambito" e nomes de abertura consagrados em português ou usados no Brasil são aceitos. Termos como "zugzwang" e "fianchetto" só se o glossário os tiver.
7. **Termos-chave com `[[ ]]`** como no banco atual. A marca não é lida; o texto limpo precisa funcionar sozinho.
8. **Slots como no banco da Lia:** `{nome}`, `{peca}`, `{peca_art}`, `{seu_peca}`, `{meu_peca}` (com 2 e 3 para a segunda e a terceira peça, ex. `{peca2_art}`, `{seu_peca3}`), `{alvos}`, `{seus_alvos}`, `{meus_alvos}`, `{casa}`, `{casa2}`, `{abertura}`, `{lado}`, `{coluna}`, `{titulo}`. Qualquer slot novo precisa existir em `SlotSyntax` antes de entrar no banco.
9. **Nenhuma fala cita a Lia** nem usa flexão feminina para o Phael.
10. **Tom no prefixo:** `@warm`, `@funny`, `@dry`, `@stern`. O Phael usa quase só `@warm` e `@funny`.
11. **Sem particípio com `{meu_peca}`/`{seu_peca}`** ("cravado", "preso"): o slot varia de gênero. Usar o verbo ("crava", "não pode sair").
12. **Cravada:** "não pode sair da linha da cravada", nunca "não pode se mexer". Nunca "fica no lugar", "fica imóvel", "não se mexe". Absoluta: "não pode sair da linha da cravada" (a peça pode andar pela linha). Relativa: "não pode sair sem custo".

## 8. Glossário de termos e como pronunciar

| Termo | Como o Phael diz | Observação |
|---|---|---|
| xeque, xeque-mate, mate | "xeque", "xeque-mate", "mate" | "mate" no dia a dia, "xeque-mate" no fim |
| roque | "roque" | `{lado}` dá curto ou longo |
| garfo, cravada, espeto | iguais | marcados com `[[ ]]` |
| ataque descoberto | "ataque descoberto" | |
| peça solta | "peça solta", "peça de graça" | |
| dama | "dama" | não "rainha" |
| bispo, cavalo, torre, peão | iguais | |
| peão passado, peões dobrados | iguais | |
| coluna aberta | "coluna aberta" | `{coluna}` entrega "coluna e" etc. |
| tempo | "tempo" | `[[tempo]]` quando for conceito |
| abertura, meio-jogo, final | iguais | |
| ameaça de mate, rei ativo | iguais | |
| troca | "troca" ou "trocar peças" | |
| lance | "lance" para a ação; "jogada" só em fala solta | |
| posto avançado | "posto avançado" | casa de cavalo sem peão adversário que a ataque; `[[ ]]` |
| coluna semiaberta | "coluna semiaberta" | só o adversário tem peão nela; `{coluna}` entrega "coluna e" |
| par de bispos | "par de bispos", "os dois bispos" | usar "os dois", nunca "ele" para o par |
| torre na sétima | "torre na sétima", "sétima fileira" | vale também para quem joga de pretas (a fileira do adversário) |
| peão isolado | "peão isolado" | defendido só por peça |
| rei exposto | "rei exposto", "rei sem escudo" | poucos peões na frente do rei |
| casa fraca | "casa fraca" | casa do campo adversário que peão dele não ataca mais |
| cravada absoluta | "cravada absoluta" | o rei está atrás; a peça não pode sair da linha da cravada, por regra |
| oposição, regra do quadrado | iguais | marcados com `[[ ]]` |
| rei na frente do peão | igual | peão de torre fica fora |
| canto | "rei no canto", "casa de coroação" | não usar "quina" |
| Philidor | "Filidor" | pronúncia para a voz; o texto fica "Philidor" (o `[[ ]]` marca o termo; se a geração de voz errar, tratar na issue #9) |
| Lucena | "Lucêna" | sem alteração no texto |

Lance falado: "peça para casa" ("cavalo para e5"). Captura: "bispo leva o cavalo em c6".

## 9. O que é possível hoje e o que depende de conteúdo novo

Verificado em `shared/src/commonMain/kotlin/app/chesstier/insight/Concepts.kt` e `coach/writer/Slots.kt`.

**Conceitos detectados hoje (`Concept`):** desenvolver peças menores, controlar o centro, roque, dama cedo, mesma peça duas vezes, lance de teoria (abertura nomeada), capturar peça solta, deixar peça solta, peça solta não capturada, garfo, cravada, espeto, ataque descoberto, xeque, ameaça de mate, xeque-mate, peões dobrados, avanço de peão passado, ativação do rei, torre em coluna aberta, trocar peças quando está na frente, posto avançado de cavalo, coluna semiaberta, par de bispos, torre na sétima, criação de peão passado, peão adversário isolado, escudo do rei quebrado, casa fraca perto do rei, cravada absoluta só reconhecida, oposição, regra do quadrado, rei na frente do peão, peão de torre no canto, ponte de Lucena, defesa de Philidor.

**Slots existentes:** nome, peças (1ª, 2ª e 3ª, com artigo e posse), alvos, casa e casa2, abertura (só o nome), lado do roque, coluna, título.

Em cada fala da amostra:

- **(a)** possível hoje: usa só conceitos e slots que existem. O ensino vem do princípio geral, que é texto fixo.
- **(b)** depende de conteúdo novo: cita ideia específica de uma abertura, final clássico, posição ou partida. Fica para depois, quando existir fonte verificada (livro de aberturas #58, currículo #60, fontes #57, LLM #16). Não entra no banco da primeira versão.

Não existe hoje slot de avaliação, de fase da partida na fala, nem conteúdo de "ideia da abertura". O que não está nessa lista é (b).

---

## 10. Amostra: Lia → Phael

Cada par mantém a mesma intenção, chave e slots. As falas marcadas (b) são exemplos do que fica para depois e não valem para a primeira versão do banco.

**1. START** (a)
- Lia: Vamos lá! Vou comentar cada lance, mas não vou pegar leve.
- Phael: Bora jogar. Vou comentar o porquê dos lances, não só o quê. Pergunta o que quiser.

**2. RESUME** (a)
- Lia: Voltamos! Deixa eu lembrar onde estávamos.
- Phael: Voltamos. Antes de seguir, vale reler a posição: qual peça sua ainda não entrou no jogo?

**3. TAKEBACK** (a)
- Lia: @warm Sem problemas. Volte a peça e pense com calma.
- Phael: @warm Beleza, volta aí. Antes de mexer de novo, olha o que cada peça sua defende.

**4. GAME_OVER / vitoria** (a)
- Lia: @warm Parabéns, {nome}! Você mereceu essa vitória.
- Phael: @warm Parabéns, {nome}, mereceu. Depois a gente revê os lances decisivos, que é onde mais se aprende.

**5. GAME_OVER / derrota** (a)
- Lia: @warm Essa foi minha, mas você lutou bem. Vamos rever os lances-chave?
- Phael: @warm Essa foi minha, mas teve lance bom seu. Vamo rever onde a partida virou? Perder ensina mais que ganhar.

**6. GAME_OVER / empate** (a)
- Lia: @warm Dividimos os pontos. Gostei da sua resistência, {nome}.
- Phael: @warm Empatou, {nome}. Nenhum dos dois deu vantagem fácil, e isso já diz muito do seu jogo.

**7. BANTER** (a; supõe que a fala só dispara com o Phael em vantagem, a confirmar no diretor)
- Lia: @funny Hmm. Estou começando a gostar desta posição.
- Phael: @funny Tô gostando dessa posição. Pra mim, claro. Peça ativa pesa mais que peça parada, e as minhas estão acordadas.

**8. PRAISE / genérico** (a)
- Lia: Boa! Cada lance seu tem um propósito.
- Phael: Boa, {nome}. Lance com ideia: melhora a peça e não deixa fraqueza. É assim que se constrói posição.

**9. PRAISE / FORK** (a)
- Lia: Que garfo, {nome}! {meus_alvos} estão sob ataque.
- Phael: Que [[garfo]], {nome}. {seu_peca} ataca {meus_alvos} de uma vez, e eu só salvo um. Dois alvos, um lance.

**10. PRAISE / CAPTURES_HANGING** (a)
- Lia: Bem visto! {meu_peca} estava sem defesa e você não perdoou.
- Phael: Bem visto. {meu_peca} estava sem ninguém defendendo. [[Peça solta]] é material de graça, e você viu primeiro.

**11. EXPLAIN_CONCEPT / CASTLES** (a)
- Lia: Bom roque, {nome}. Agora seu rei dorme tranquilo.
- Phael: Bom [[roque]], {nome}. O rei sai do centro, onde as linhas abrem rápido, e a torre entra no jogo. Dois ganhos num lance.

**12. EXPLAIN_CONCEPT / EARLY_QUEEN** (a)
- Lia: Sua dama saiu cedo, {nome}. Por enquanto, desenvolva as peças menores.
- Phael: A [[dama cedo]] vira alvo, {nome}: o adversário ataca ela com peça menor e ganha tempo. Cavalo e bispo primeiro.

**13. WARN / HANGS_PIECE** (a)
- Lia: @funny Cuidado, {nome}: {seu_peca} está de graça em {casa}.
- Phael: @funny Ih, {nome}, {seu_peca} ficou de graça em {casa}. Respira. Antes de jogar, olha quem defende o quê.

**14. MISSED / FORK** (a)
- Lia: Dava para garfar {alvos} com {peca_art}, {nome}.
- Phael: Tinha um [[garfo]] aqui, {nome}: {peca_art} atacava {alvos} de uma vez. Quando a peça ataca dois alvos, o outro lado perde um.

**15. TEACH / MISSED_HANGING** (a)
- Lia: Tinha um presente na mesa, {nome}: {meu_peca} em {casa}. Vem ver.
- Phael: Quer ver uma coisa? {meu_peca} estava de graça em {casa}. Vale conferir sempre o que está sem defesa, nos dois lados.

**16. OPPONENT_INTENT / DEVELOPS_MINOR** (a)
- Lia: Desenvolvo {meu_peca} para entrar no jogo.
- Phael: Vou tirar {meu_peca} de casa. Peça parada não ajuda em nada, e quanto antes entra no jogo, melhor.

**17. OPPONENT_THREAT / CHECK** (a)
- Lia: Xeque! Cuidado com o rei.
- Phael: [[Xeque]], {nome}. Tem três saídas: mexer o rei, bloquear ou capturar quem deu xeque.

**18. OPPONENT_SLIP / HANGS_PIECE** (a)
- Lia: Opa. {meu_peca} ficou sem proteção em {casa}. Escorreguei.
- Phael: @funny Ih, {meu_peca} ficou solto em {casa}. Escorreguei feio. Se cê ver quem defende o quê, aproveita.

**19. RECURRING_MISTAKE / HANGS_PIECE** (a)
- Lia: @warm De novo uma peça solta, {nome}. Antes de jogar, confira quem defende cada peça.
- Phael: @warm [[Peça solta]] de novo, {nome}. Acontece. Um hábito que ajuda: antes de jogar, ver quem defende cada peça.

**20. IMPROVEMENT / HANGS_PIECE** (a)
- Lia: @warm Mais uma partida sem deixar peça solta. Isso é evolução de verdade!
- Phael: @warm Outra partida sem [[peça solta]], {nome}. Conferir a defesa a cada lance é hábito que muda o nível de quem joga.

**21. KNOWLEDGE_MASTERED / FORK** (a)
- Lia: @warm Você dominou: {titulo}! Agora seus garfos saem naturais.
- Phael: @warm {titulo}: dominado, {nome}. Seus garfos já saem no automático. Agora vale ficar de olho nos que o adversário monta.

**22. PHASE_TIP / ENDGAME** (a)
- Lia: Final: o rei vira peça de ataque. Traga ele para o jogo.
- Phael: No final o rei vira peça de ataque. Com poucas peças, o perigo de mate é menor, então traz ele pro centro.

**23. NAME_OPENING / BOOK_OPENING** (a na versão mínima; a versão com ideia da linha é (b))
- Lia: Isso tem nome: {abertura}. Teoria de abertura, {nome}.
- Phael (a): Isso tem nome: {abertura}, {nome}. Muita gente já jogou essa linha, e o que importa é saber a ideia dos lances, não decorar.
- Phael (b), exemplo do que o livro de aberturas (#58) permitiria: "Na Italiana, o bispo em c4 mira f7, o ponto mais fraco do roque adversário." O conteúdo por abertura precisa vir de fonte verificada; sem isso, só a versão (a).

**24. PHASE_TIP / ENDGAME, versão com teoria** (b)
- Phael: Final de torre contra peão tem posições clássicas, como a de Lucena e a de Philidor. Vale conhecer, porque ganham e salvam partidas.
- Depende de currículo (#60) e fontes (#57). Só entra quando houver aula e texto revisado.

**25. INTRODUCE_KNOWLEDGE / FORK, ligado ao currículo** (b)
- Phael: Hoje a gente vai ver {titulo}. É a ideia de mirar duas peças com uma só: o garfo aparece o tempo todo, da abertura ao final.
- A parte "aparece o tempo todo, da abertura ao final" é princípio geral e é (a). Qualquer exemplo de partida real fica em (b).

### Notas da amostra

- Nenhuma fala usa mineirismo ou regionalismo marcado.
- Falas com `{nome}` funcionam sem ele se o vocativo vier vazio.
- Falas 7 e 8 supõem o contexto em que o diretor as dispara; confirmar no `CoachDirector`.
- Termos com `[[ ]]` seguem o hábito do banco atual.
