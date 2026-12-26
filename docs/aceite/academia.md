# Academia

Área do livro de aceite do ChessTier. Formato e status: [README](README.md). Estado por item: [status.json](status.json).

### AC-ACA-01: aba Academia com aberturas, meio de jogo, táticas e finais
- **Pedido:** "outra seção que pode se chamar de Academia (de Xadrez) para esse outro tipo de jogador e fazer o icone de acesso da Nav bar" (2026-11-15)
- **Critério:**
  - A aba Academia tem as 4 áreas, cada uma com conteúdo.
  - Ela pode ser usada sem passar pelo modo Aulas.
- **Prova:** print.
- **Roteiro:** desktop-print
- **Issue/PR:** #278 (épico aberto), #301 (PR #258, #326), #302–#306
- **Status conhecido:** entregue (PR) na base.

### AC-ACA-02: o porquê das aberturas, do meio de jogo, das táticas e dos finais (literatura)
- **Pedido:** "trazer também a literatura de abertura, o por que das aberturas o porque dos meio de jogos, táticas e finais" (2026-11-15)
- **Critério:** cada ficha de abertura tem uma seção "Por que existe" com o plano, e cada lance da linha tem uma explicação.
- **Prova:** print de 3 fichas.
- **Roteiro:** desktop-print
- **Issue/PR:** #302, #365 (PR #381, #501)
- **Status conhecido:** entregue (PR).

### AC-ACA-03: motor de treino com porquês, no estilo Lotus mas sem copiar, e conteúdo no R2
- **Pedido:**
  - "Veja como esse jogo Lotus Chess faz … Eu gostaria de fazer essa dinâmica, mas com explicação do porque" (2026-11-17)
  - "E outra cópia mas não faz igual por favor" (2026-11-17)
- **Critério:**
  - O treino baixa os pacotes do R2 pelo `assets.json`.
  - Um pacote embutido funciona offline.
  - Cada lance tem um porquê.
- **Prova:** log do download e da leitura do pacote, e unit.
- **Roteiro:** unit e maestro
- **Issue/PR:** #442 (épico aberto; PR #450, #451, #453, #466, #908), #443, #444, #445 (fechada), #446 (fechada), #456 (fechada)
- **Status conhecido:** parcial; ligação do download R2, cache e fallback embutido nas 3 trilhas feita (aguarda QA no emulador). Evidência: `docs/evidence/ac-aca-03/`.

### AC-ACA-04: a Academia não tem personagem; os flashcards são uma conversa com o jogo, em balões
- **Pedido:** "vamos tirar a personagem Sarah dessa parte da academia … os flashcards ficam como uma conversa mesmo com o próprio jogo … Só as explicações mesmo com os balões" (2026-11-18)
- **Critério:** nenhuma tela da Academia mostra o retrato ou o nome de um tutor, e as explicações aparecem em balões neutros.
- **Prova:** prints de todas as telas da Academia.
- **Roteiro:** desktop-print
- **Issue/PR:** #447 e #456 (abertas)
- **Status conhecido:** parcial / desconhecido. Exceção por pedido do Dono (30/11, #771, AC-TRE-18): a lição de puzzles por tema mostra a Sarah no layout do desafio com o tutor.

### AC-ACA-05: pop-up de boas-vindas da Academia com "Não exibir mais"
- **Pedido:** "Isso poderia ser um pop inicial explicando como funciona a Academia … ter um Ok e Não exibir mais" (2026-11-19)
- **Critério:**
  - Na primeira entrada aparece o pop-up.
  - Com "Não exibir mais" marcado, ele não aparece de novo.
- **Prova:** vídeo.
- **Roteiro:** maestro
- **Issue/PR:** #481 (PR #503)
- **Status conhecido:** entregue (PR).

### AC-ACA-06: a ficha de abertura reproduz a linha do zero até o último lance, devagar
- **Pedido:** "Ao invés de mostrar o ultimo lance da posição poderia iniciar do 0 e ir, devagar e exemplar, ate o ultimo lance" (2026-11-19)
- **Critério:** ao abrir a ficha, os lances são animados um a um a partir da posição inicial.
- **Prova:** vídeo.
- **Roteiro:** maestro
- **Issue/PR:** #483 (PR #501)
- **Status conhecido:** entregue (PR).

### AC-ACA-07: no fim da reprodução, o botão diz "Ver de novo", não "Continuar"
- **Pedido:** "Esse botao continuar quando a abertura ja aconteceu … Deveria ta escrito Novamente ou algo do tipo." (2026-11-19)
- **Critério:** no fim da reprodução, o rótulo é "Ver de novo".
- **Prova:** print.
- **Roteiro:** desktop-print
- **Issue/PR:** #518 (PR #526)
- **Status conhecido:** entregue (PR).

### AC-ACA-08: "Por que existe" mostra no tabuleiro a posição explicada
- **Pedido:** "O porque existe deveria mostrar a posição do bispo indo pra o exemplo explicado." (2026-11-19)
- **Critério:** tocar no trecho explicativo leva o tabuleiro à posição citada, com a seta da peça.
- **Prova:** vídeo.
- **Roteiro:** maestro
- **Issue/PR:** #365 ou #359 (inferido)
- **Status conhecido:** desconhecido.

### AC-ACA-09: todas as variantes relevantes da abertura e um guia de variantes, alimentado pelo R2
- **Pedido:**
  - "Achei que poderíamos mostrar todas as variantes … Abrir issue para investigar isso e ir a fundo. Quero virar um super tutorial!!!" (2026-11-19)
  - "vamos fazer também um guia de explicação das variantes … via Cloud Flare" (2026-11-18)
- **Critério:** cada abertura principal lista as suas variantes com explicação, e o conteúdo vem de um pacote no R2.
- **Prova:** print e log do pacote.
- **Roteiro:** desktop-print e unit
- **Issue/PR:** #485 (aberta; PR #498 de pesquisa), #467 (aberta)
- **Status conhecido:** não feito.

### AC-ACA-10: "Jogar a partir daqui" começa do zero, e o bot reconhece a variante e responde dentro dela
- **Pedido:** "queria que dentro do que for feito no tabuleiro o bot saiba qual variante está sendo executada e reproduza apartir dai" (2026-11-19)
- **Critério:** se o jogador joga os lances da Najdorf, o bot responde com os lances da Najdorf até o fim da linha conhecida.
- **Prova:** unit (motor de aberturas) e vídeo.
- **Roteiro:** unit
- **Issue/PR:** #522 (PR #541, #543)
- **Status conhecido:** entregue (PR).

### AC-ACA-11: cards de abertura com a classificação ECO A–E explicada, chevron, expansão suave e carrossel por família
- **Pedido:**
  - "Poderia ter uma explicação melhor para o que é o eco … Poderia tirar esses ecos aqui e colocar só A, B, C, D e E … chevron … animação deles expandindo mais suave" (2026-11-16, Code Review)
  - "Por que existe esse A B C nos cards de conteúdo?" e "Mas por que tem esse nome ECO?" (2026-11-16 e 2026-11-17)
- **Critério:**
  - O card explica o que é a letra ECO.
  - Há um chevron, a expansão é animada sem piscar, e há um carrossel por família.
- **Prova:** print e vídeo.
- **Roteiro:** desktop-print e maestro
- **Issue/PR:** #345 (PR #352), #364 (PR #371)
- **Status conhecido:** entregue (PR).

### AC-ACA-12: os níveis N1–N4 viram faixas de Elo dos tutores
- **Pedido:** "Esses caras de N … não ficou claro o que eles são" (2026-11-16); "faltou o sistema de Elo Rating do personagem" (2026-11-17)
- **Critério:** não aparece "N1–N4". Cada conteúdo mostra a faixa de Elo do tutor.
- **Prova:** print.
- **Roteiro:** desktop-print
- **Issue/PR:** #412 (PR #416, #417)
- **Status conhecido:** entregue (PR).

### AC-ACA-13: o tabuleiro escolhido vale na Academia
- **Pedido:** "quando eu seleciono um outro tabuleiro, deveria vir esse tabuleiro na academia" (2026-11-16, Code Review)
- **Critério:** com o tabuleiro Tinteiro escolhido, as fichas e o treino usam o Tinteiro.
- **Prova:** print.
- **Roteiro:** desktop-print
- **Issue/PR:** #354 (PR #379, #382, #505)
- **Status conhecido:** entregue (PR).

### AC-ACA-14: tática dentro de cada motivo não trava o app
- **Pedido:** "Tática dentro de cada tática está crashando o app." (2026-11-21)
- **Critério:** abrir cada motivo tático e uma tática dele sem ANR, carregando em menos de 3 s no emulador.
- **Prova:** log (logcat sem ANR) e vídeo.
- **Roteiro:** maestro
- **Issue/PR:** #547 (PR #553, #588, #614), #610
- **Status conhecido:** entregue (1106).

### AC-ACA-15: destaque da notação nos textos, e tocar destaca a casa ou o lance no tabuleiro
- **Pedido:** "Sera que nao tem como colocar Highlights nos textos da nomenclatura de xadrez" (2026-11-16) e "clicar aqui no highlight poderia aparecer aonde tá indicando f7 … e aí brilhar" (2026-11-16, Code Review)
- **Critério:** os lances e as casas nos textos aparecem destacados. Tocar faz a casa brilhar ou mostra a seta no tabuleiro, com cores diferentes para casa e lance.
- **Prova:** vídeo.
- **Roteiro:** maestro
- **Issue/PR:** #343 (PR #348, #351, #427), #359 (PR #376, #381, #501)
- **Status conhecido:** entregue (PR).

### AC-ACA-16: módulo "Como ler e escrever xadrez" (notação)
- **Pedido:** "vamos também fazer um curso/modulo de entendimento dessa forma de escrita/leitura" (2026-11-16)
- **Critério:** o módulo existe na Academia, com exercícios. O atalho a partir do lance destacado foi dispensado ("Ok", 17/11).
- **Prova:** print.
- **Roteiro:** desktop-print
- **Issue/PR:** #344 (PR #351, #427)
- **Status conhecido:** entregue (PR).

### AC-ACA-17: na ficha, a barra de lances é navegável e as variantes são clicáveis
- **Pedido:** "quando clicasse viajasse para elas e mostrasse elas como variante" (2026-11-16, Code Review)
- **Critério:** tocar numa variante leva o tabuleiro a ela, e tocar num lance da barra volta a posição àquele lance.
- **Prova:** vídeo.
- **Roteiro:** maestro
- **Issue/PR:** #365 (PR #381, #501)
- **Status conhecido:** entregue (PR).

### AC-ACA-18: comemoração ao concluir o treino da linha, com som de trombetas
- **Pedido:** "Vamos animar e fazer um barulho satisfatório de conclusão … Pode ser as trombetas de comemoração característica." (2026-11-19)
- **Critério:** ao concluir, há uma animação e o som escolhido toca.
- **Prova:** vídeo com áudio.
- **Roteiro:** maestro
- **Issue/PR:** #487 (PR #517, #537, #564)
- **Status conhecido:** entregue (PR).

### AC-ACA-19: planos de Brancas e Pretas das fichas explicam o porquê
- **Pedido:** "Essa parte aqui do Academia que aparece as intenções … de cada cor de peça, eu tô achando bem confuso. … Talvez valha a pena escrever um texto mais didático aqui, ensinando para a pessoa por que essas movimentações dessa abertura estão sendo feitas dessa maneira. E assim para com todas as aberturas do Academia … Vamos deixar o Academia mais mastigado, apesar de ser mais resumido." (2026-12-03)
- **Critério:**
  - Em cada ficha de abertura, os planos de Brancas e Pretas explicam o PORQUÊ de cada ideia em linguagem de iniciante: qual casa ou peça o lance mira, o que ele prepara e o que acontece se o adversário ignorar.
  - Nenhum plano é só uma lista de lances.
  - Cada lance citado vem com o objetivo dele na mesma frase.
  - Termos técnicos (fianqueto, roque, coluna aberta…) são explicados ou ligados ao módulo de notação ou conceitos.
  - Os lances citados são legais, do lado certo e típicos da linha da ficha.
  - O texto novo não corta nem estoura a caixa (retrato, paisagem e fonte 1,3).
  - (#809) ESTRUTURA diz que peões nascem e o que a estrutura pede; ARMADILHAS dizem porque funcionam e o que acontece com quem cai; ficha sem armadilha diz porque e o que vigiar; termos (diagonal grande, ala da dama, fianqueto, coluna aberta…) vêm explicados entre parênteses.
  - (#809) A introdução "Como funciona" em paisagem com fonte 1,3 deixa pelo menos 6 linhas visíveis na área de rolagem. (Substituído em 2026-12-23 pelo AC-ACA-25: a folha passa a ter 3 linhas e o texto longo vai para a Ajuda.)
- **Prova:** print (ficha em retrato, paisagem e fonte 1,3) e unit.
- **Roteiro:** unit (FichaPlansDidacticTest) e desktop-print
- **Issue/PR:** #801, #809
- **Status conhecido:** entregue (PRs do #801 e do #809), falta a aprovação do Tássio sobre o texto.

### AC-ACA-20: o Puzzle do dia da Academia também é do nível do Elo
- **Pedido:** "os cards do Treino de hoje começaram sugerindo as aulas da Sarah, mas não executou o vídeo da Sarah, não apresentou ela direito, só passou para aquele shield de apresentação dela. E o puzzle já começou muito difícil para o Elo 0: tem que ser puzzle equilibrado para o Elo da pessoa, para não aparecerem coisas muito sinistras para quem está começando. E manter o fluxo de entrada do jogo quando vai começar pela home." (Tássio, 2026-12-22, build 114, prints em qa-ios-20261222) Pedido literal (22/12): "o Puzzle do dia do Treino de hoje (e o da Academia) deixa de ser um só para todos".
- **Critério:** o botão "Puzzle do dia" da Academia usa a mesma escolha do AC-TRE-29 (Elo do tanque, sem repetir o resolvido) e é o mesmo puzzle do passo do Treino de hoje no mesmo dia, enquanto não for resolvido.
- **Prova:** unit (`DailyPuzzleEloTest`) e desktop (`TacticsPoolTest`).
- **Roteiro:** unit
- **Issue/PR:** #975 (PR #970)
- **Status conhecido:** corrigido no PR.

### AC-ACA-21: o porquê do lance vem DEPOIS do lance certo, em uma linha, com "ver mais"
- **Pedido:** "Academia 'jogar antes de ler': o porquê (why) aparece em UMA linha (até ~90 caracteres, corte com reticências e 'ver mais') DEPOIS do lance certo; plano/estrutura/variantes/armadilhas ficam recolhidos num 'ver mais'." (Tássio, 2026-12-23, engajamento fase 2, #979)
- **Critério:**
  - No treino da Academia, o porquê de um lance só aparece depois que a pessoa joga o lance certo (no Guiado só a seta aparece antes).
  - O porquê é uma linha de até 90 caracteres; texto maior é cortado na última palavra inteira, com reticências, e o resto fica no "ver mais".
  - Plano, resposta típica e conceitos ficam recolhidos no "ver mais" (toque abre e fecha); o "ver mais" só aparece quando há algo a mostrar.
  - Os campos `why`, `plan` e `tags` continuam obrigatórios nos pacotes (a validação não muda).
- **Prova:** unit (`WhyLineTest`, `TrainingFlowWhyAfterMoveTest`), teste de tela e print (retrato, paisagem e fonte 1,3).
- **Roteiro:** unit e desktop-print
- **Issue/PR:** #979
- **Status conhecido:** implementado no PR do #979 (aguarda QA e CI). Os pacotes atuais têm quase todos até 6 lances da pessoa, então o corte em capítulos só aparece em 3 das 48 aberturas (semi-eslava, gambito Evans, Nimzo-Índia Rubinstein); linhas mais longas são conteúdo a escrever, fora do #979.

### AC-ACA-22: pergunta de 3 opções antes de revelar o plano, valendo XP e combo
- **Pedido:** "antes de revelar o plano, pergunta rápida de 3 opções ('qual o plano das brancas aqui?') valendo XP e combo (opções geradas dos campos plan/tags do pacote, sem inventar conteúdo: as erradas vêm de planos de outras linhas)" (Tássio, 2026-12-23, #979)
- **Critério:**
  - Depois do lance certo, antes do plano aparecer, a tela pergunta "Qual o plano das brancas/pretas aqui?" com 3 opções: a certa é o `plan` do lance; as 2 erradas são `plan` de outros lances do pacote (de outras linhas ou de outros lances), nunca texto inventado.
  - Sem 2 planos diferentes para servir de errados, a pergunta não aparece.
  - Acertar soma ao combo e paga XP (5, sem celebração própria); errar quebra o combo, não paga XP e mostra a resposta certa. Nos dois casos o plano é revelado depois.
  - A ordem das opções é fixa para o mesmo lance (sobrevive a girar a tela).
  - No máximo uma pergunta por capítulo.
- **Prova:** unit (`PlanQuizTest`, `TrainingFlowPlanQuizTest`, `XpSourceTest`) e teste de tela.
- **Roteiro:** unit e desktop-print
- **Issue/PR:** #979
- **Status conhecido:** pedido novo.

### AC-ACA-23: capítulos curtos de 4 a 6 lances, com estrelas
- **Pedido:** "capítulos curtos de 4 a 6 lances com estrelas" (Tássio, 2026-12-23, #979)
- **Critério:**
  - A linha da abertura é dividida em capítulos de 4 a 6 lances da pessoa (linha curta demais fica em um capítulo só; 7 lances viram 4+3).
  - Cada capítulo é treinado sozinho (começa da posição certa) e termina com 1 a 3 estrelas pela regra do AC-AUL-45 (sem ajuda e sem erro = 3).
  - A melhor nota do capítulo fica guardada e nunca baixa; só melhorar rende XP (5 por estrela a mais).
  - A abertura lista os capítulos com as estrelas de cada um.
- **Prova:** unit (`ChaptersTest`, `ChapterBookTest`, `TrainingFlowChapterTest`) e print.
- **Roteiro:** unit e desktop-print
- **Issue/PR:** #979
- **Status conhecido:** pedido novo.

### AC-ACA-24: domínio bronze, prata e ouro por abertura
- **Pedido:** "domínio bronze/prata/ouro por abertura" (Tássio, 2026-12-23, #979)
- **Critério:** bronze = todos os capítulos concluídos (1 estrela ou mais); prata = todos com 2 estrelas ou mais; ouro = todos com 3 estrelas. Capítulo ainda não feito impede qualquer medalha. A medalha aparece na lista de capítulos da abertura.
- **Prova:** unit (`ChapterMasteryTest`) e print.
- **Roteiro:** unit e desktop-print
- **Issue/PR:** #979
- **Status conhecido:** pedido novo.

### AC-ACA-25: folha "Como funciona" do treino em 3 linhas, o resto na ajuda
- **Pedido:** "folha 'Como funciona' em 3 linhas com o resto na ajuda" (Tássio, 2026-12-23, #979)
- **Critério:** a folha "Como funciona" do treino da Academia tem 3 linhas (jogue, responda, revise) e um atalho "Mais na Ajuda"; o texto longo mora na tela de Ajuda.
- **Prova:** teste de tela (`HelpDocsTest` confere a seção) e print.
- **Roteiro:** desktop-print
- **Issue/PR:** #979
- **Status conhecido:** pedido novo.

### AC-ACA-26: estrelas, medalha e XP nos treinos da Academia sem capítulos
- **Pedido:** "melhorar a usabilidade, a parte da academia de xadrez, deixar ela dopaminérgica de uma maneira que o treino de Aberturas, Meio de Jogo, Táticas e Finais fique viciante" (Tássio, 2026-12-24); decisão de 2026-12-25: aglutinar na principal o que só existia na branch `feat/historico-engajamento-f2`.
- **Critério:** um treino sem capítulos (Finais, Meio-jogo e abertura de linha curta, que cabe em um capítulo) guarda as melhores estrelas (regra das lições: 3 = sem erro e sem pedir o lance, 2 = sem pedir, 1 = concluído) e uma medalha que só sobe: bronze = concluído uma vez; prata = uma rodada limpa; ouro = rodadas limpas em dois dias diferentes. A tela de fim mostra a medalha, as estrelas e o que falta para a próxima, com a mesma placa "Domínio" e os mesmos quadradinhos dos capítulos; a lista de Finais e a de aberturas mostram o mesmo selo na linha do treino feito. O treino paga 20 XP mais 5 por estrela acima da melhor (refazer sem melhorar paga só o treino). Aberturas com capítulos seguem o AC-ACA-23 e o AC-ACA-24, sem medalha nem XP em dobro. O Dev Mode não grava nem paga. O progresso salvo fica na chave nova `academy-mastery.v1`; nenhum dado existente muda de formato.
- **Prova:** unit `MasteryTest` e `AcademyTrainingRewardFacadeTest`; tela `TrainingRewardTest`; prints em `docs/screenshots/maestria/`.
- **Roteiro:** unit e desktop-print
- **Issue/PR:** #979
- **Status conhecido:** pedido novo.

### AC-ACA-27: treino de aberturas montado pelo histórico de partidas
- **Pedido:** "observar o histórico de jogo da pessoa nas aberturas que ela faz e a tendência de jogo dela, e ir apresentando exatamente o que ela joga para evoluir" (Tássio, 2026-12-25, #467)
- **Critério:** o app lê as últimas partidas salvas no aparelho (sem lições, sem partida inacabada), reconhece a abertura de cada uma pelo livro que já tem (chegando ao fim de uma linha do pacote, ou, quando a partida segue outra ordem de lances ou para antes do fim, pelo nome que o catálogo do livro dá: "Sistema London Acelerado" e "Ruy Lopez, Defesa Morphy" contam como Sistema London e Abertura Espanhola, de brancas, e abrem a linha principal; os pacotes cujo título não diz o que o catálogo diz têm o nome inteiro do catálogo listado em um lugar só, e nome geral nunca conta para pacote específico: a Siciliana genérica não é Dragão nem Alapin, a Nimzo-Índia não é a Rubinstein). Para todo pacote embarcado, uma partida cortada logo depois da posição que define a abertura conta para ele, separa por cor e pesa mais as recentes. Com histórico suficiente (3 partidas e a abertura jogada 2 vezes, do lado do pacote), a Academia mostra um card "Pelo seu histórico" com a linha a treinar: a que ela mais joga e em que mais perde ou sai do livro. O texto é curto e só traz o que o histórico prova: linha 1, "Em N das suas últimas M partidas." (contagem da abertura inteira); linha 2, um só motivo da linha sugerida, "Você saiu do livro na jogada J." (a última vez) ou, sem saída do livro, "1 derrota nesta linha." / "N derrotas nesta linha."; sem motivo, não há segunda linha. O nome da abertura fica só no título. Tocar em "Treinar" abre a sessão guiada daquela linha (variante ou armadilha incluídas), não a primeira do pacote. Partida que o livro não reconhece não ganha nome. Com pouco ou nenhum histórico, a Academia e o treino ficam como eram. A leitura do histórico é guardada no aparelho e só é refeita quando entra partida nova ou quando o app é atualizado com outro livro, outros pacotes ou outra regra de leitura (a versão vem do build, sem número à mão; a leitura e os dados dos pacotes de outra versão valem como "nada" e são refeitos em segundo plano); o card está no primeiro quadro da tela ou não aparece, nunca entra depois de a tela estar à vista (se a leitura não estava guardada, ela é feita em segundo plano e o card aparece na abertura seguinte). Se o "Continuar de onde parou" já mostra a mesma abertura, só ele aparece e o card sugere a próxima candidata, se houver. Na sessão da variante, o bloco "Por que essa linha" mostra o texto próprio da variante e some quando ela não tem texto; o título traz as jogadas da própria variante.
- **Prova:** unit (`OpeningHistoryTest`, `TrainingLineChoiceTest`), teste de tela do texto (`SuggestionCardTextTest`), da hora em que o card aparece (`HistoryCardTimingTest`), do trabalho feito por abertura da Academia (`HistoryInsightsTest`) e prints em `docs/screenshots/treino-historico/` (sem histórico, com histórico, sessão da variante, fonte 1,3).
- **Roteiro:** unit e desktop-print
- **Issue/PR:** #467
- **Status conhecido:** pedido novo. Variante treinada pelo histórico não grava capítulos, estrelas nem revisão da ficha (isso é da linha principal); a maestria é do #1009.

### AC-ACA-28: Treino livre mostra os assuntos que a pessoa já tocou e ainda não domina
- **Pedido:** "Eu achei que no modo treinamento ele iria aparecer os cards e assuntos relativos aos conteúdos que você tangenciou mas não tem conhecimento completo." (Tássio, 2026-12-26, #467)
- **Critério:** a tela "Treino livre" ganha a seção "Assuntos que você já tocou", abaixo dos erros por tema (que ficam como estão): um item por assunto, de todas as áreas (aberturas, táticas, meio-jogo e finais). Entram só os que o app já grava como tocados e não dominados: conhecimentos apresentados ou em prática, aberturas que ela joga (regras do AC-ACA-27) ou com capítulos começados sem o ouro, e a última lição de Meio-jogo ou Finais aberta e não concluída. Cada item traz o nome que a Academia dá ao assunto, um motivo curto tirado do dado ("Em 4 das suas últimas 10 partidas.", "Usou bem em 1 de 3 partidas para dominar.", "Começou e não terminou.") e abre direto a lição ou o treino daquele assunto; sem destino real, o assunto não aparece. O mesmo assunto de duas fontes é um item só, e o que já está em "Seus erros por tema" não se repete. Assunto dominado some. Ordem: tocado mais recentemente primeiro, com as áreas se alternando. Mostra até 6 e uma linha "Ver mais N assuntos" abre o resto. Sem nada tocado a seção não aparece e a tela é a de antes; ela usa a leitura guardada e entra já no primeiro quadro, e o que ainda não estava guardado (leitura do histórico, dados de uma abertura) aparece na abertura seguinte; com assuntos e sem erros, o texto de "nenhum erro" manda treinar os assuntos acima. Voltar do assunto retorna ao Treino livre, em um toque também numa lição de Meio de jogo ou de Finais (que, aberta por aqui, não para antes na lista da área). Uma abertura curta com medalha de ouro (AC-ACA-26) também sai da lista. Sem estilo, fonte, ícone ou tabuleiro novo: só as linhas que a tela já usa.
- **Prova:** unit (`TouchedTopicsTest`), teste de tela (`TouchedTopicsSectionTest`) e prints em `docs/screenshots/treino-historico/` (`treino-livre-*`: vários assuntos, mais de seis, sem erros com assuntos, perfil novo; celular, fonte 1,3, tablet e lista inteira; dia e noite).
- **Roteiro:** unit e desktop-print
- **Issue/PR:** #467
- **Status conhecido:** pedido novo. Tática só entra pelos conhecimentos da árvore (o app não grava "dominado" por tema do catálogo); 21 dos 42 nós da árvore não têm lição ou treino para abrir e ficam de fora até terem destino.

