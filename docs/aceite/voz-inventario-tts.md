# Inventário de fala por TTS e fala sem clipe (Sarah)

> **Atualização de 07/12/2026 (AC-VOZ-17, #889):** o caminho de TTS foi removido do app. O `PackSpeechEngine` não tem mais `delegate`, e fala sem clipe (de qualquer tutor, inclusive a opinião da Sarah) fica só em texto, com `motor=texto`. As seções abaixo descrevem o estado de 27/11 e servem de histórico; a lista de frases sem clipe continua valendo para as gravações.

Gerado em 27/11/2026 a partir do código da `main` (`add199cd`) e do pacote `sarah/1` (659 clipes). O gate que impede a volta da regressão está em `VoiceGateInvariantsTest`.

## Como a fala chega ao TTS hoje

Há **uma única saída** para o TTS: `PackSpeechEngine.fallback`, que só chama o `delegate.speak` quando `isTtsFree(owner)` é falso. A Sarah (`ttsFreeCoaches = {sarah}`) **nunca** chega lá: sem clipe a fala fica só em texto (log `motor=texto`). Por isso os casos abaixo são de duas naturezas:

- **A. Sarah sem clipe** (texto no balão, sem voz): é o que o dono ouve como "a Sarah não falou".
- **B. TTS de verdade**: só acontece quando quem fala **não é a Sarah**. Em Jogo livre, `speakerId()` devolve o tutor exibido se ele é `ttsFree`; do andar 2 em diante o tutor exibido (Raffi, Carol...) não tem pacote e a fala vai para o coach do perfil (Lia/Phael), que também não tem pacote: TTS. Não consegui confirmar no aparelho qual dos dois o dono ouviu; o log novo responde (`motor=` por fala e `tts_com_pacote` no resumo).

## Casos

| # | Caso | Onde é chamado | Frequência | Natureza | Proposta |
|---|---|---|---|---|---|
| 1 | Nome da abertura: 110 das 141 famílias do livro não têm clipe `NOME.NN` (31 têm). Antes: "Isso é a X." sem id | `CommentaryDirector.openingName` (P6, uma vez por família por partida) → `CoachWriter`/`CatalogKeys.openingName` | **Alta**: toda partida com abertura de livro | A | **Corrigido neste PR**: sem `NOME`, a Sarah fala `ABERTURA.livro.N` (clipe existente) e o nome vai no texto menor. Gerar clipe só do nome é melhoria (lote 5, caso 1) |
| 2 | `LICAO.sua_vez.1` "Sua vez." sem MP3 (já no lote 4) | `speakLesson(LESSON_YOUR_TURN)`, lição de partida a cada lance do oponente | Alta nas lições de partida | A | Gerar clipe (lote 5, 8 caracteres) |
| 3 | Banco antigo `frases` da Sarah: 24 frases fixas sem id e sem clipe (lista em `shared/src/jvmTest/resources/fixtures/sarah-frases-sem-clipe.txt`) | `PhraseBank`, só se o catálogo devolver null | **Nula para a Sarah**: `OPINIAO.generic_neutral`, `CORRIGE.*`, `ERRO.solta` sempre respondem | A | Não gerar. Compor do catálogo já cobre; remover as frases mortas é limpeza futura. A lista só pode encolher (teste) |
| 4 | `OpeningLines.sarah`: 2 de 9 frases sem clipe | `openGame` quando `PARTIDA.inicio` não existe | Nula (a chave existe no pacote) | A | Nada |
| 5 | Intenções de opinião (`OPINION`, `CORRECT_*`, `HANGING`) | `TrainingFacade.speak` | Alta (comentário mais frequente) | A, resolvido | **Decisão do Tássio (30/11, #756): falar.** Com clipe (OPINIAO, CORRIGE, LEMBRA) toca o clipe; sem clipe sai pelo TTS (`motivo=opiniao-sem-clipe`, AC-VOZ-15). Lista do que falta: seção "Opiniões sem clipe" abaixo |
| 6 | Tutores dos andares 2 a 12 e coaches Lia/Phael no Jogo livre/jornada: sem pacote | `speakerId()` → TTS | Alta fora do andar 1 | B | Decisão: gerar os pacotes dos outros tutores (fora do lote 5; `catalogo-falas.md` já dimensiona) ou aceitar TTS fora da Sarah |
| 7 | Nome do jogador | `nameForSpeech()` | Nula com pacote ativo: vocativo é cortado (texto igual ao áudio) | — | Nada |
| 8 | Números e lances (casa, peça, "N partidas seguidas") | Catálogo da Sarah | Nula no que se fala: vão no `detail` (texto menor, nunca falado) | — | Nada |

## Lote 5 de voz (clipes novos)

| Item | Textos | Caracteres |
|---|---|---:|
| Caso 2 | "Sua vez." | 8 |
| Revisão (#737) | `REV.cena.custou.4` "Esse lance custou caro. A seta mostra o que era melhor." | 55 |
| Caso 1, 30 famílias mais frequentes | "Essa é a <Família>." | 837 |
| Caso 1, as 110 famílias | idem | 3002 |

**Total estimado do lote 5: 3065 caracteres** (todas as famílias + "Sua vez." + a fala da revisão #737); a versão enxuta (30 famílias) é 900. Texto curto de propósito (sem a explicação das `NOME.NN` longas, que já existem para 31 famílias). As 30 famílias mais frequentes:

| Família | Linhas no livro | Caracteres |
|---|---:|---:|
| Defesa Caro-Kann | 110 | 26 |
| Defesa Nimzo-Indiana | 104 | 30 |
| Defesa Índia da Dama | 73 | 30 |
| Defesa Semi-Eslava | 72 | 28 |
| Defesa Benoni | 66 | 23 |
| Defesa Grünfeld | 59 | 25 |
| Defesa Indiana | 53 | 24 |
| Abertura dos Quatro Cavalos | 49 | 37 |
| Defesa Nimzowitsch | 43 | 28 |
| Abertura Vienense | 41 | 27 |
| Defesa Moderna | 39 | 24 |
| Abertura do Peão do Rei | 38 | 33 |
| Abertura Van Geet | 33 | 27 |
| Defesa Pterodactyl | 33 | 28 |
| Abertura Polonesa | 27 | 27 |
| Ataque Índia do Rei | 27 | 29 |
| Defesa Neo-Grünfeld | 25 | 29 |
| Gambito Blackmar-Diemer Aceito | 22 | 40 |
| Defesa Bogo-Indiana | 21 | 29 |
| Abertura Grob | 20 | 23 |
| Abertura Húngara | 20 | 26 |
| Ataque Nimzo-Larsen | 18 | 29 |
| Abertura do Centro | 18 | 28 |
| Gambito Blackmar-Diemer | 18 | 33 |
| Gambito Letão | 17 | 23 |
| Gambito Vienense | 15 | 26 |
| Defesa Antiga Indiana | 14 | 31 |
| Defesa Rat | 11 | 20 |
| Gambito Benko Aceito | 10 | 30 |
| Abertura Kádas | 9 | 24 |

A lista completa fica em `shared/build/voice-inventory/familias-abertura-sem-nome.tsv` a cada rodada do `VoiceGateInvariantsTest`.

## Log e gate

- Cada fala: `fala owner=... ids=... motor=pack|tts|texto pacote=true|false ...` (`ChessTier/Voice`).
- Fim da sessão (partida, lição): `motores da sessão (partida): pack=N tts=N texto=N tts_com_pacote=N`. `tts_com_pacote` conta falas que foram ao TTS embora o dono tivesse pacote; para a Sarah tem de ser 0.
- Testes: toda fala do catálogo da Sarah tem id e clipe em `sarah/1`; o banco antigo sem clipe só encolhe; as famílias sem `NOME` não crescem (110).

## Momento de ensino (#631)

A frase do momento de ensino (`TeachingMoments.build`) já sai do catálogo da Sarah: `ENSINO.captura`, `ENSINO.ganho`, `ENSINO.mate` e `ENSINO.resposta`, duas variantes cada (`.1`, `.2`), todas com tag e expressão e com clipe no pacote `sarah/1`. **Nada novo para o lote 5** (nem para a fala do #737 ou do #759). O texto de código em `TeachingMoment.explanation` é só o reserva quando o catálogo não responde. `SarahVoiceCoverageTest.everyTeachingMomentKeyIsInTheCatalogWithTagAndExpression` trava a cobertura.

## Lote 5, caso 1: nome falado das aberturas (#759, fase 1, sem áudio)

- As 98 falas ("Essa é a Defesa Caro-Kann.", "Esse é o Gambito Letão.") estão na seção `nomes` do `pt-BR.json` da Sarah, ids `NOME.040` a `NOME.137`, todas com `"pronto": false`. Quem gera a seção é `tools/voice-gen/nomes_aberturas.py` (`--write`); a lista de famílias vem de `tools/voice-gen/data/familias-aberturas-sem-nome.tsv`, e o `VoiceGateInvariantsTest` falha se ela sair de sincronia com o livro.
- Custo: **2.668 caracteres** de texto falado (3.942 se a tag `[thoughtful]` de cada fala contar), de 1.334 a 3.942 créditos conforme o fator do modelo; cerca de 0,02 a 0,04 do mês do Creator.
- No app: `CatalogKeys.openingName` usa o `NOME.NN` longo se existir; senão, a fala curta **só se `pronto` for verdadeiro**; senão, a frase pronta `ABERTURA.livro.N` com o nome no texto menor (como hoje).
- Para ligar a voz depois do OK do Tássio: gerar com `generate_pack.py --eventos` (já lê a seção `nomes`), publicar o pacote, trocar `"pronto": false` por `true` no `pt-BR.json` (o teste confere que cada `pronto` tem clipe no pacote `sarah/1`).
- QA do PR #766: eram 110 falas; 12 saíram por repetir clipe que já existe (`NOME.09` Caro-Kann, `10` Nimzo-Índia, `11` Semi-Eslava, `13` Benoni, `15` Grünfeld, `16` Índia da Dama, `22` Quatro Cavalos, `27` Viena, `34` Torre, `36` Centro, `37` London) ou por ser o mesmo nome escrito de outro jeito ("King's Pawn Opening"). O nome do livro completo chega ao clipe longo pela seção `apelidos` do `pt-BR.json`. `OpeningNameReachTest` falha se alguma fala `NOME.*` ficar sem linha do livro que chegue nela.
- Um nome, uma fonte: o livro embutido e o completo diziam "Sistema de Londres"; o Dono decidiu (#789) "Sistema London" no app inteiro, e os dois dizem isso e falam o mesmo clipe (`NOME.37`).

## Opiniões sem clipe (AC-VOZ-15, #756)

Desde o #756 a opinião da Sarah sem clipe sai pelo TTS (`motivo=opiniao-sem-clipe` no log `ChessTier/Voice`). Hoje o catálogo (OPINIAO, CORRIGE, LEMBRA, SOLTA) responde a todas as opiniões, então o TTS só entra quando o catálogo devolve nulo e o banco antigo `frases` assume. Essas são as frases que então sairiam em TTS e que precisam de clipe no **próximo lote de voz** (fonte: `shared/src/jvmTest/resources/fixtures/sarah-frases-sem-clipe.txt`; o teste do gate só deixa a lista encolher). Total: 24 frases, 1407 caracteres.

- A rainha chegou antes da festa. Melhor esperar os convidados.
- A rainha é boa para a festa, mas deixe os convidados chegarem primeiro.
- Dica dada, agora é com você.
- Está tudo igual. Olhe o que a troca abriu.
- Foi a peça sem defesa. Acontece. Da próxima vez, antes de jogar, confira o que fica sozinho.
- Gato que se respeita fica no meio da sala. Você também.
- Isso é jogar com a cabeça fria. Muito bem.
- Miau. Era isso mesmo.
- Não vou insistir. Se quiser, traga mais uma peça. Se não, seguimos.
- Olhe o valor: dama e torre valem muito mais que peão e cavalo. Confira antes de capturar.
- Passarinho solto, gato esperto. Capturou.
- Pequena sugestão: que tal colocar uma peça para fora da casa inicial? O jogo flui melhor.
- Peça solta vira presente. Vale revisar sempre as duas pontas: as suas e as do adversário.
- Quase. Olhe com calma as casas que o adversário ataca.
- Rei guardado, torre ativa. Dever cumprido.
- Sem pressa, mas uma dica de amiga: mais peças em jogo deixam tudo mais fácil.
- Só um lembrete: roque deixa o rei seguro e a torre ativa. Vale a pena.
- Só um toque: outras peças esperam a vez de sair.
- Tudo bem. O hábito que ajuda: depois de pensar no lance, confira quem fica sem defesa.
- Tudo certo por enquanto. Vamos ver o que vem.
- Tudo certo, só falta ocupar o meio com mais firmeza.
- Você enxergou o que estava de bandeja. Muito bem.
- Você está cuidando do seu rei. Gosto disso.
- Você está jogando com calma e com ideia. Gosto de ver.

Para conferir no aparelho: `adb logcat -s ChessTier/Voice | grep opiniao-sem-clipe`; cada linha traz os ids (vazios quando a frase é do banco antigo) e o texto vem no balão. Frase nova que aparecer ali entra nesta lista.
