# Voz da Sarah e TTS

Área do livro de aceite do ChessTier. Formato e status: [README](README.md). Estado por item: [status.json](status.json).

### AC-VOZ-01: falas da Sarah com a voz do ElevenLabs, não com TTS
- **Pedido:** "vamos trocar esse TTS pela fala da Sara" (2026-11-23)
- **Critério:** em qualquer tela onde a Sarah fala (lições, partida, Jogo livre, revisão), toda fala do catálogo toca o MP3 do pacote. Nenhuma fala da Sarah sai pelo TTS do Android.
- **Prova:** log. Toda linha `ChessTier/Voice fala owner=sarah` traz `motor=pack`. Zero linhas com `owner=sarah motor=tts`.
- **Roteiro:** maestro
- **Issue/PR:** #562 (épico), #612 (PR #615, #617), #643 (PR #646), #640
- **Status conhecido:** **regrediu.**
  - Na versão 1113 (25/11) o Tássio ainda ouviu TTS.
  - #643 foi entregue na 1115.
  - Em 26/11 e 27/11 ele ainda relata TTS no Jogo livre (ver AC-VOZ-07).

### AC-VOZ-02: a voz da Sarah é a mesma do filme
- **Pedido:** "é a mesma do filme." (2026-11-23)
- **Critério:** o pacote `sarah/1/manifest.json` foi gerado com a voz `RGymW84CSmfVugnA5tvA`.
- **Prova:** log. O manifest do pacote traz o voiceId; a amostra aprovada está no artifact `1DjZF899JkBGHpPk27fdLd`.
- **Roteiro:** unit
- **Issue/PR:** #562, #580 (PR #613, #625)
- **Status conhecido:** entregue. Amostra aprovada: "Aprovado o pacode da Sarah" (24/11).

### AC-VOZ-03: texto do balão em sincronia com a voz
- **Pedido:** "gostaria que sincronizasse o texto dela … com a voz dela quando ela for ler" (2026-11-23)
- **Critério:** o balão aparece junto com o início do áudio, e o texto acompanha o alinhamento. ~~Nenhum balão fica mais de 1,2 s sem áudio (4 s na primeira fala).~~ (substituído em 27/11, gate v1) O balão espera o clipe, com indicador de espera, até 8 s (12 s na primeira fala da sessão): o áudio atrasado não vira texto mudo, e se o clipe chegar depois do teto ainda toca. Só sem rede e sem clipe em disco o texto sai na hora, com o motivo `sem rede e sem clipe em disco` no log.
- **Prova:** vídeo e log. A linha `balão` e a linha `play` da mesma fala saem com diferença de até 1,2 s.
- **Roteiro:** maestro
- **Issue/PR:** #650 (PR #657), #612
- **Status conhecido:** parcial. Entregue no #650, mas o walk de 27/11 achou falas cortadas na revisão (AC-VOZ-05).

### AC-VOZ-04: a primeira fala da partida e os primeiros balões têm voz
- **Pedido:** "Quando começa a partida, ela não emite nenhum som. E aí, nos primeiros balões, ela também não fala nada." (2026-11-26)
- **Critério:**
  - Partida nova com o cache frio: a saudação e os 3 primeiros balões tocam áudio.
  - Repetir com o app recém-instalado.
- **Prova:** log. Nos 4 primeiros `fala owner=sarah` há `motor=pack` e há `play` (sem `miss`). Junto, um vídeo.
- **Roteiro:** maestro
- **Issue/PR:** #650 (PR #657), #663 (PR #664)
- **Status conhecido:** entregue (PR). O walk de 27/11 registrou "Jogo livre 6/6". Falta a confirmação no aparelho dele.

### AC-VOZ-05: ao avançar, a fala atual é cortada e a próxima toca; sem cortes que o usuário não pediu
- **Pedido:** "quando a pessoa avançar, deveria cortar a voz do tutor e passar para a próxima fala, e não está passando" (2026-11-26)
- **Critério:**
  1. Tocar em avançar interrompe o áudio atual em até 300 ms e inicia o da fala seguinte.
  2. Sem toque do usuário, nenhuma fala é cortada por outra. Exemplo: na revisão, cena, porquê e lição tocam em sequência.
- **Prova:** log e vídeo. A métrica de cobertura conta à parte as falas cortadas e as descartadas. Zero `cortada` sem ação do usuário.
- **Roteiro:** maestro
- **Issue/PR:** #650 (PR #657)
- **Status conhecido:** **regrediu.**
  - O walk da qabox-reg em `add199cd` (27/11) mostrou que, na revisão, as três falas se cortam e só a lição é ouvida.
  - A métrica escondia o corte.

### AC-VOZ-06: pré-carregamento das falas do tutor atual, baixadas sob demanda do R2
- **Pedido:** "deixasse essas vozes … no Cloudflare para ficar leve o aplicativo … baixar uma prévia das falas ali que mais usa … do tutor que está jogando" (2026-11-23)
- **Critério:**
  - ~~O MP3 das falas não vai dentro do APK.~~ (substituído em 27/11, gate v1: o Dono reprovou a versão por fala muda no começo) O pacote inicial (famílias de `composeApp/voice-seed-families.txt`: SAUDA, MAPA, MEMORIA, PASSOS, ABERTURA, FASE, PARTIDA, BORDAO, REV; ~10,6 MB no APK) vai em `assets/voz-inicial` e nunca depende de rede; o resto do pacote segue na R2, sob demanda.
  - Partida (PARTIDA, BORDAO) e revisão (REV) entram na prioridade 1 do prefetch, antes do lote base.
  - Com rede, ao entrar no mapa da Sarah, as falas de abertura e as do lote base são baixadas antes da primeira partida.
  - Sem rede, o app segue sem travar.
- **Prova:** log. Aparece `hasPack=true` antes da primeira fala. ~~O tamanho do AAB não cresce com as vozes.~~ (substituído) O tamanho que o pacote inicial soma ao APK está no PR, medido por build.
- **Roteiro:** maestro
- **Issue/PR:** #562, #663 (PR #664), #650
- **Status conhecido:** entregue (PR).

### AC-VOZ-07: Jogo livre com a Sarah sem TTS, inclusive nas falas dinâmicas (nome da abertura)
- **Pedido:**
  - "o treino livre, ou o jogo livre, né? Está com TTS ainda com a Sarah" (2026-11-26)
  - "ficando pontas soltas igual a Partida Livre que continua com TTS" (2026-11-27)
- **Critério:**
  - Uma partida livre de 20 lances contra a Sarah, cobrindo uma abertura com nome (ex.: Italiana), lances comentados e fim de partida.
  - Nenhuma fala da Sarah usa TTS. Fala sem áudio pronto é omitida, ou trocada por uma variante gravada; nunca vai para o TTS.
- **Prova:** log. Zero `owner=sarah motor=tts` e nenhum `miss`. Junto, um vídeo.
- **Roteiro:** maestro
- **Issue/PR:** #654 (PR #655), #651 (PR #658, #660, #662), #637 (aberto: falas fora do catálogo, aberturas e frases compostas)
- **Status conhecido:** **parcial, aguardando walk.**
  - #654 foi fechada.
  - O Tássio relatou o problema de novo em 27/11.
  - Lote 5 (04/12): os 98 nomes de abertura têm áudio publicado em `sarah/2` e `pronto=true`. Falta o walk no aparelho.
  - As frases compostas continuam fora do catálogo (#637 aberta).

### AC-VOZ-08: todas as falas da Sarah no mapa dela com voz pronta
- **Pedido:** "revisar todas as falas da tutora atual no jogo, quando tiver no mapa dela … modificar essas falas para as falas do Eleven Labs" (2026-11-26)
- **Critério:** o catálogo cobre 100% das falas emitidas nas 15 lições, no Desafio da Sarah, na partida e na revisão. Um teste de unidade falha se surgir uma fala sem id de áudio.
- **Prova:** log com a cobertura por fluxo (sem descartadas) e o teste `unit` de cobertura do catálogo.
- **Roteiro:** unit e maestro
- **Issue/PR:** #651 (PR #658, #660, #662), #637 (aberta)
- **Status conhecido:** parcial. Lotes 1 a 5 gerados (757 falas em `sarah/2`: 659 + 98 nomes de abertura). O `PARTIDA.encerrada` ficou de fora.

### AC-VOZ-09: voz menos estridente, "aveludada"
- **Pedido:** "a voz da Sara está muito estridente … mais aveludada, como se fosse um diálogo mesmo para um celular" (2026-11-26)
- **Critério:** o Tássio escolheu o tratamento **B** (Mesa, 2026-11-30): `highpass=f=70,equalizer=f=250:t=q:w=1.0:g=2,equalizer=f=3500:t=q:w=1.2:g=-3,deesser=i=0.7,highshelf=f=5000:g=-7,lowpass=f=7000,loudnorm=I=-19:TP=-3:LRA=11`. As 659 falas são reprocessadas do áudio bruto já gerado (sem créditos) como `sarah/2`, e o app (e o pacote inicial do APK) usa esse pacote.
- **Prova:** o manifest `sarah/2` (659 falas, hashes da versão 2), a cadeia exata travada em teste (`TreatmentBTest`), o app pedindo `sarah/2` (`SarahVoiceVersionTest`) e a escuta do Dono no aparelho. Medição de loudness antes/depois em 5 falas no PR.
- **Roteiro:** unit (cadeia e manifest) e escuta do Dono
- **Issue/PR:** #652 (PR #658 parcial; PR do tratamento B: ver #652)
- **Status conhecido:** pacote `sarah/2` gerado local; **a publicação na R2 é do Gestor** (`publish_pack.py`). O build do APK baixa o pacote inicial de `sarah/2`: enquanto não for publicado, o job `apk` do CI não fecha. Falta a escuta do Dono.

### AC-VOZ-10: frases de conceito podem citar o tipo de peça
- **Pedido:** "Pode manter não tem problema." (2026-11-24), sobre frases como "torre na sétima"
- **Critério:** as frases do catálogo que citam peça continuam no pacote, com áudio.
- **Prova:** log com `play` de uma fala de conceito.
- **Roteiro:** unit
- **Issue/PR:** #576 (PR #595)
- **Status conhecido:** entregue (PR).

### AC-VOZ-11: remover "Prazer em te conhecer" falado pelo TTS
- **Pedido:** "Vamos remover esse 'Prazer em te conhecer e blablabla no TTS'" (2026-11-15)
- **Critério:** não há saudação pelo TTS no início da partida.
- **Prova:** log sem `motor=tts` na primeira fala.
- **Roteiro:** maestro
- **Issue/PR:** #265 (PR #275, #440)
- **Status conhecido:** entregue (PR). Foi refinado no AC-TUT-04.

### AC-VOZ-12: ligar e desligar a voz funciona (inferido)
- **Pedido:** "com a voz desligada, a coach segue falando no balão. 'Estou tranquilo'" (2026-11-14, roteiro anotado)
- **Critério:** com a voz desligada nos ajustes, nenhum áudio toca e os balões continuam aparecendo.
- **Prova:** log sem `play` depois do desligamento. Junto, um vídeo.
- **Roteiro:** maestro
- **Issue/PR:** #180 (aberta), #207
- **Status conhecido:** desconhecido. #207 foi aprovado no aparelho em 14/11, mas #180 segue aberta.
- **Recriação da Activity (#724):** girar a tela e mudar a fonte não podem mudar "Voz ligada: desligar". `VoiceRecreationTest` trava isso no facade (AC-VOZ-12). Em 28/11 o QA do #716 viu o botão virar "Voz desligada: ligar" sem toque; **não reproduzido** no facade (só `setMuted` grava `voiceMuted=true`, e só o clique no botão o chama). Se voltar, anexar o logcat com a tag `ChessTier/Voice`.
- **Voltar lance em primeiro plano (#728):** as falas `PARTIDA.desfeito.*` saíam `motor=texto motivo='segundo plano'` com o app na frente. Causa raiz: na recriação da Activity (font_scale) o `onStop` da velha marcava segundo plano no facade (que sobrevive), e o `onStart` da nova chegava com `facade` ainda nulo (publicado depois, fora da main), então o `onAppForeground` se perdia. Correção: `ForegroundSync` guarda o estado da Activity e o reaplica ao publicar o facade. Teste: `ForegroundSyncTest` (AC-VOZ-12). O `logcat.txt` anexado ao #724 estava vazio na checagem; a causa vem do código, não do log.
- **Duas MainActivity no mesmo processo (#728, QA do #1005):** `am start -a VIEW -d chesstier-debug://...` com o app aberto e sem force-stop cria outra `MainActivity` (launchMode standard); o `onStop` da antiga chega depois do `onStart`/`attach` da nova e (ou o `attach` tardio da antiga, já parada) escrevia `false` no facade compartilhado: todas as falas saíam `motor=texto motivo=segundo plano`. Hipótese provada por teste vermelho no código anterior. Correção: o primeiro plano é do **processo** (`ProcessForeground`): verdadeiro enquanto houver qualquer Activity iniciada; o `attach` usa esse estado, não o de uma Activity. HOME (nenhuma Activity iniciada) continua cortando a fala; rotação/recriação (`onStop` com `isChangingConfigurations`) não corta. Testes: `ForegroundSyncTest` (AC-VOZ-12). Sem teste de aparelho: falta repetir o `am start` sem force-stop no QA.
- **Manifest e "Só no Wi-Fi" (#724, intencional):** com "Só no Wi-Fi" em dados móveis o app ainda busca `manifest.json` da voz (texto pequeno, necessário para saber quais falas existem). O que o portão do AC-REL-11 segura são os MP3 e o alinhamento (pesados): a fala fica só em texto.

### AC-VOZ-13: fila de fala sem corte entre falas
- **Pedido:** "a Sarah descreve a primeira ação e, antes de terminar, já entra o comentário seguinte; o 'o adversário jogou…' atropela a fala de ideias" (2026-11-29, #753)
- **Critério:**
  1. Nenhuma fala interrompe outra. Só o toque da pessoa (avançar, próxima posição, lance, dica, sair) corta ou pula. **Exceção (decisão do Tássio na Mesa, 30/11): o erro grave corta a fala de rotina.** Quando a pessoa comete um erro grave, o alerta entra na hora e corta a fala de rotina que estiver tocando (log `cortada [...] por: erro grave`). Todo o resto continua na fila sem corte: a fala que esperava toca depois do alerta, a narração do adversário nunca corta, e um erro grave não corta outro erro grave.
  2. Na partida, a narração do lance do adversário é curta e entra na fila depois da fala da treinadora que já toca.
  3. O comentário de ideia tem prioridade sobre a descrição do lance: uma descrição que ficou velha (já veio outra fala ou outro lance) pode ser descartada, e sai da fila como `trocado antes de aparecer`, nunca como `cortada`.
- **Prova:** log. Na tag `ChessTier/Voice`, zero linhas `cortada [...] por:` com motivo diferente de `ação da pessoa`, `erro grave` (a exceção do critério 1), `saiu da tela`, `parada`, `mudo` ou `segundo plano` (nunca `balão novo` nem `fala em sequência sem espera`), numa partida e numa sessão de treino. Junto, um vídeo.
- **Roteiro:** unit (`SpeechQueuePacingTest`), sim (`CenariosPartidaLivreVozTest`) e maestro (`ac-voz-13-sequencia`, `ac-voz-13-erro-grave`: lances injetados por `free-match?fala=`)
- **Issue/PR:** #753
- **Status conhecido:** entregue (PR do #753), falta o vídeo no aparelho. `SpeechQueue` ganhou `narration` (a descrição do lance espera a vez, nunca corta e sai da fila se ficar velha) e `alert` (erro grave: corta a fala de rotina, exceção de 30/11; teste `acVoz13_aSevereMistakeAlert*` e o simulador `CenariosVozTest.erroGraveInterrompeAFalaDeRotina`). Complementa o AC-VOZ-05.

### AC-VOZ-14: tempo mínimo de legenda
- **Pedido:** "a legenda passa rápido demais para ler" (2026-11-29, #753)
- **Critério:**
  - Cada legenda fica na tela o que for maior: o tempo de leitura (cerca de 180 ms por palavra, mínimo de 2 s) ou o fim do áudio.
  - Entre uma fala e a seguinte há uma pausa curta (cerca de 0,4 s).
  - O toque da pessoa corta a espera na hora (o AC-VOZ-05 vale: a próxima fala começa em até 300 ms).
- **Medição (QA de 30/11):** o "toque → fala" do QA misturava duas coisas. O PR controla só o **fim da espera da legenda** (linha `tempo espera` do log `ChessTier/Voice`, ou `corte` se não havia espera): o critério de 300 ms vale para **toque → fim da espera**. Montar a posição e carregar/tocar o clipe (`posicao`, `pedido`, `fala`, `play`: animação, rede, disco, emulador lento) é medido à parte, só informativo; o `check-voz-log.sh` imprime os dois números. Referência da main: a fala útil sai de 2,1 a 3,0 s depois do toque.
- **Prova:** unit com relógio virtual (início da fala seguinte ≥ max(leitura, fim do áudio) + pausa; `VoiceCutLatencyTest.acVoz14LogSeparatesTheEndOfTheCaptionWaitFromTheClipPlay`) e vídeo.
- **Roteiro:** unit (`SpeechQueuePacingTest`) e maestro
- **Issue/PR:** #753
- **Status conhecido:** entregue (PR do #753), falta o vídeo no aparelho. `ReadPacing.READING` (180 ms por palavra, mínimo 2 s, pausa 0,4 s) ligado no Android e no iOS; o desktop e os testes seguem sem espera.

### AC-VOZ-15: a Sarah fala as opiniões durante a partida
- **Pedido:** decisão do Tássio na Mesa (2026-11-30, #756): "sim, falar as opiniões". Revoga o só-texto do #259.
- **Critério:**
  1. As opiniões da Sarah ("boa jogada", "peça solta", "a minha resposta leva material", correções e lembretes) saem com voz, além do balão.
  2. Entram na fila de fala do AC-VOZ-13: nenhuma corta outra fala (só o erro grave corta a rotina) e nenhuma é cortada sem ação da pessoa.
  3. Respeitam o tempo mínimo de legenda e a pausa do AC-VOZ-14.
  4. Com clipe no pacote, toca o clipe. Opinião **sem clipe** ~~sai pelo TTS~~ (substituído em 2026-12-07 pelo AC-VOZ-17: sem clipe, só texto, sem som). As frases que faltam gravar estão em [voz-inventario-tts.md](voz-inventario-tts.md) para o próximo lote.
- **Prova:** log. Na partida, nenhuma linha `owner=sarah` de opinião com `motor=texto`; `grep motivo=opiniao-sem-clipe` lista o que falta gravar. Junto, um vídeo.
- **Roteiro:** unit (`TextOnlyOpinionTest`, `VoiceGateInvariantsTest`, `SpeechQueuePacingTest`, `SarahOpinionBalloonTest`) e maestro
- **Issue/PR:** #756 (depende do #753/#754)
- **Status conhecido:** entregue (PR do #756), falta o vídeo no aparelho. `CoachPersona.speaksAloud` vale para todas as intenções; `ttsWhenNoClip` marca as de opinião; `PackSpeechEngine` usa o TTS só com esse aval.

### AC-VOZ-16: nenhum tutor fala antes de ser apresentado nas Lições
- **Pedido:** "ao abrir o app, a voz da Sarah, como primeira tutora, já convida para jogar, antes de a pessoa conhecê-la. Os tutores são sempre adversários, liberados um depois do outro; um tutor só fala com a pessoa (saudação, convite, voz na tela inicial) depois de ter sido apresentado no modo Lições" (2026-12-01, #779)
- **Critério:**
  1. Regra por tutor, ligada ao estado "apresentado" (`TutorPresentation.presented`: a pessoa passou pelo vídeo/cartão do tutor nas Lições, ou já começou as lições dele).
  2. Instalação nova: na abertura do app nenhum tutor fala (sem voz e sem balão de saudação/"Bom te ver de volta"/"Prazer em te conhecer").
  3. Tutor não apresentado não tem voz no Início, no Mapa nem no Jogo livre, e a partida não abre com a fala-convite de abertura. O balão de comentário do jogo segue em texto.
  4. Depois da apresentação da Sarah nas Lições, a saudação da abertura volta como era. O mesmo vale para cada tutor seguinte, com a apresentação dele.
  5. Dentro das Lições (a apresentação, o cartão e as partidas da trilha) o tutor fala normalmente.
     - Quem fala é sempre o tutor do andar da lição (rosto, nome e falas), nunca a Sarah no andar de outro; tutor sem voz gravada (todos menos a Sarah) aparece só em texto, nunca por TTS (#820, `LessonTutorOfFloorTest`, `LessonVoiceOfTutorTest`).
  - Notificações: o app ainda não tem notificações; quando tiver, passam pela mesma regra.
- **Prova:** log. Instalação nova na tag `ChessTier/Voice`: nenhuma linha `fala owner=<tutor>` com `motor` de áudio antes da apresentação; depois da apresentação, `play MAPA.…` na abertura. Junto, um vídeo.
- **Roteiro:** unit (`TutorOnlySpeaksAfterPresentedTest`, `TutorPresentationTest`)
- **Issue/PR:** #779
- **Status conhecido:** entregue (PR do #779). Em lançamento roteirizado de debug (`skipWelcome`) a Sarah conta como apresentada só na memória, para os roteiros maestro de voz seguirem valendo. Texto fixo "Vamos jogar? Escolha a cor…" da tela de começar partida não é fala e ficou.

### AC-VOZ-17: nenhum tutor fala por TTS; só o áudio do ElevenLabs (pacote do R2)
- **Pedido:** "o Raffi está falando com a voz TTS do aparelho. Desligue o TTS de todos os tutores e de todas as falas: só toca áudio do ElevenLabs (pacote do R2). Fala sem clipe gravado aparece só em texto, sem som. Remova ou desative o caminho de TTS como fallback (deixe o código morto fora do app), e garanta por teste que nenhum tutor (Sarah e andares 2-12) chama o TTS" (2026-12-07)
- **Critério:**
  1. Nenhum tutor (a Sarah e os dos andares 2 a 12) nem nenhuma fala usa o TTS do aparelho: nem em partida, nem em lição, nem em Jogo livre, nem em revisão.
  2. Só toca o clipe do pacote (ElevenLabs, R2). Fala sem clipe (sem pacote, sem clipe no pacote, sem rede, clipe que não toca, opinião) aparece só em texto, sem som.
  3. O caminho de TTS não existe no app: sem `AndroidSpeechEngine`, `IosSpeechEngine`, `ttsFallback` nem motor `tts` no log. Revoga o item 4 do AC-VOZ-15 e a exceção dele ao AC-VOZ-01.
- **Prova:** log. Na tag `ChessTier/Voice`, nenhuma linha `fala … motor=tts` (o motor não existe mais): toda fala é `motor=pack` ou `motor=texto`. Junto, um vídeo no emulador com o Raffi (andar 2) falando só em texto.
- **Roteiro:** unit (`NoTtsForAnyTutorTest`, `VoiceGateInvariantsTest`, `SarahNeverTtsTest`, `PackSpeechEngineTest`) e maestro
- **Issue/PR:** #889
- **Status conhecido:** corrigido no PR do #889; falta o QA no emulador. Antes, só a Sarah era "sem TTS"; os demais tutores (e a opinião da Sarah sem clipe) caíam no `delegate.speak` do `PackSpeechEngine`. O código morto foi removido (`AndroidSpeechEngine`, `IosSpeechEngine`, `BackgroundVoicePicker`). Os tutores dos andares 2 a 12 não têm pacote no R2 ainda: ficam só em texto até gravarem.

### AC-VOZ-18: a voz acompanha o balão e para ao avançar (Primeiros passos)
- **Pedido:** "O áudio tá ficando atrasado! Precisa sincronizar e parar quando ir ao próximo!" (Tássio, iPad, TestFlight 111, 2026-12-19, print 8.jpg, "A posição inicial", passo 2; #950)
- **Critério:**
  1. A voz da Sarah começa junto com o texto do balão, sem atraso acumulado entre falas.
  2. Ao tocar Continuar/Próximo (qualquer troca de passo) ou sair da tela, a fala atual PARA na hora; a fala do passo novo não espera a anterior acabar.
  3. Vale no Android e no iOS (código comum: `FirstStepsContent` corta pela fila; `AndroidAudioPlayer`/`IosAudioPlayer.stop` param o áudio).
- **Prova:** vídeo (iPad, avançando rápido pelos passos 1 a 4) e log `ChessTier/Voice` com `corte` a cada toque.
- **Roteiro:** unit (`FirstStepsCutsSpeechOnAdvanceTest`, `SpeechQueueAdvanceCutTest`)
- **Issue/PR:** #950
- **Status conhecido:** causa: nenhum botão de Primeiros passos chamava `LessonVoice.cut`; a fala nova entrava `follow` atrás da que tocava. Corrigido no PR do #950; falta o vídeo no iPad.

### AC-VOZ-19: a primeira fala de Primeiros passos toca ("Vamos do zero.")
- **Pedido:** "Essa primeira fala está muda, sem áudio" (Tássio, iPad, TestFlight 111, 2026-12-19, print 5.jpg, abertura de Primeiros passos; #949)
- **Critério:**
  1. A fala `fs_intro_zero_text` ("Aqui eu te ensino xadrez do zero…") tem clipe no pacote da Sarah (id `PASSOS.intro_zero.1`, ElevenLabs, voz B) e toca junto com o texto do balão.
  2. Sem TTS (AC-VOZ-17): o clipe vem do pacote do R2; `IntroStage` volta a `speak = true`; o id entra em `pt-BR.json` e em `SarahVoiceCoverageTest.SPOKEN_STRINGS`.
- **Prova:** vídeo (iPad, abrir Primeiros passos) e log `ChessTier/Voice` com `motor=pack ids=PASSOS.intro_zero.1`.
- **Roteiro:** unit (`SarahVoiceCoverageTest`, `LessonVoiceRealManifestTest`) e maestro
- **Issue/PR:** #949
- **Status conhecido:** código pronto no PR do #949 (catálogo `PASSOS.intro_zero.1`, `speak = true`, `SPOKEN_STRINGS`, testes). Falta o Gestor gerar e publicar o MP3 no host (`docs/voz/lote6-gerar-e-publicar.md`, 135 caracteres) e levar o manifest para a fixture; até lá os gates de voz ficam vermelhos de propósito.

### AC-VOZ-20: a abertura chama-se "Sistema London" no app inteiro (tela, livro, ficha e fala)
- **Pedido:** decisão do Dono em 2026-12-25 (comentário no #789): "usar **Sistema London**", em todas as variantes, inclusive a acelerada. Antes, o texto menor dizia "Sistema Acelerado de Londres" e a fala e a lista diziam "Sistema de Londres".
- **Critério:**
  1. O nome que aparece (ficha da Academia, treino, faixa da abertura na partida, livro embutido e livro completo `openings.idx`) é "Sistema London"; a variante acelerada é "Sistema London Acelerado". Nenhum "Londres" sobra, exceto na "Defesa de Londres" (Grob e Escocesa), que não muda.
  2. 1.d4 d5 2.Bf4 faz a Sarah dizer `NOME.37`, com o texto "Esse é o Sistema London: um esquema sólido, com o bispo fora da cadeia de peões e jogo tranquilo."
  3. Perfis salvos com o nome antigo como chave (estatísticas por abertura, `stats.v1`) continuam valendo: a carga troca o nome e soma as contagens.
- **Prova:** teste (nomes dos livros, da ficha e da fala; nenhum "Londres" fora da "Defesa de Londres"; migração do perfil) e print da ficha da abertura e do nome na partida.
- **Roteiro:** unit (`SistemaLondonNameTest`, `OpeningNameReachTest`, `OpeningNamesFamiliesTest`) e desktop-print (`FichaPlansPrintScreenshotTest`, `OpeningStripScreenshotTest`)
- **Issue/PR:** #789
- **Status conhecido:** texto, livros e migração prontos no PR do #789. Falta o Gestor gerar e publicar o clipe da `NOME.37` com o texto novo (o hash do clipe leva o texto) e levar o manifest para a fixture; até lá o gate `SarahCatalogManifestTextTest` fica vermelho de propósito e a fala sai só em texto, sem som (AC-VOZ-17).
