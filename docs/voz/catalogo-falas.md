# Catálogo de falas dos tutores (voz da Sarah, épico #562, etapa 1)

Gerado por `tools/voice-gen/catalog_falas.py` a partir do commit `c7fdef18`. **Não chama o ElevenLabs nem gasta créditos**: só lê o repositório. Dados completos em `catalogo-falas.json` (uma entrada por fala: id, tutor, contexto, texto, dinâmica, frequência).

## Resumo

- **3043 falas** e **188.602 caracteres** no total (texto limpo como o app fala; dinâmicas contadas pelo molde, sem os espaços preenchidos).
- **Dinâmicas** (com casa, peça, lance, número, motivo etc.): 880 falas (29%), 57.070 caracteres (30%). Fixas: 2163. Vocativo `{nome}` sozinho conta como fixa (versão sem nome, como no `generate_pack`): 439 falas.
- **Falas hoje em voz alta (TTS)**: 1431; o resto só aparece no balão ou na tela. Hoje o banco de opinião (Sarah e os 11 tutores) é só texto (#259); só Lia e Phael falam em voz alta.
- **Sarah** (própria): 210 falas, 13.513 caracteres; com as 44 falas comuns a todos os tutores: **254 falas, 15.543 caracteres**.
- Fragmentos que entram dentro de outras falas (razões, nomes de peça, ideias de abertura): 106 trechos, 5.340 caracteres, fora da conta acima.
- Frequência estimada: alta 52, baixa 1854, média 1137.

## Por tutor

| Tutor | Falas | Caracteres | Dinâmicas | Chars dinâmicas | Fixas | Base | Chars base | Sob demanda | Chars sob demanda |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| comuns (todos os tutores) | 44 | 2030 | 21 | 903 | 23 | 0 | 0 | 23 | 1127 |
| Sarah | 210 | 13513 | 24 | 1832 | 186 | 180 | 11445 | 6 | 236 |
| Raffi | 136 | 8574 | 19 | 1394 | 117 | 112 | 6974 | 5 | 206 |
| Carol | 130 | 8997 | 18 | 1451 | 112 | 112 | 7546 | 0 | 0 |
| Roberto | 131 | 6472 | 17 | 1076 | 114 | 114 | 5396 | 0 | 0 |
| Lygia | 102 | 7233 | 19 | 1479 | 83 | 83 | 5754 | 0 | 0 |
| Vitor | 102 | 6579 | 18 | 1291 | 84 | 84 | 5288 | 0 | 0 |
| Kamila | 102 | 6957 | 18 | 1407 | 84 | 84 | 5550 | 0 | 0 |
| Laura | 105 | 6825 | 18 | 1388 | 87 | 87 | 5437 | 0 | 0 |
| Thiele | 105 | 6536 | 20 | 1400 | 85 | 85 | 5136 | 0 | 0 |
| Igor | 105 | 6493 | 19 | 1378 | 86 | 86 | 5115 | 0 | 0 |
| Raphael | 115 | 8096 | 21 | 1699 | 94 | 94 | 6397 | 0 | 0 |
| Fabiano | 115 | 6106 | 18 | 1133 | 97 | 97 | 4973 | 0 | 0 |
| Phael (coach) | 699 | 50688 | 311 | 21953 | 388 | 237 | 16291 | 151 | 12444 |
| Lia (coach) | 698 | 37579 | 319 | 17286 | 379 | 226 | 10512 | 153 | 9781 |
| NPCs (12 andares, voz do NPC) | 144 | 5924 | 0 | 0 | 144 | 0 | 0 | 144 | 5924 |
| **Total** | **3043** | **188602** | **880** | **57070** | **2163** | **1681** | **101814** | **482** | **29718** |

A linha NPCs entra no total da tabela. Detalhe por andar (moradores, 4 por andar; `challenge`/`win`/`lose` cada um; falam com a voz do NPC, não a do tutor):

| Andar (tutor) | Falas de NPC | Caracteres |
|---|---:|---:|
| Sarah | 12 | 529 |
| Raffi | 12 | 522 |
| Carol | 12 | 541 |
| Roberto | 12 | 516 |
| Lygia | 12 | 504 |
| Vitor | 12 | 493 |
| Kamila | 12 | 502 |
| Laura | 12 | 424 |
| Thiele | 12 | 481 |
| Igor | 12 | 461 |
| Raphael | 12 | 485 |
| Fabiano | 12 | 466 |
| **Total** | **144** | **5924** |

## Proposta de pacotes

Regras (aplicadas por tutor, em `assign_packs`):

1. **Dinâmicas** (peça, casa, lance, número, motivo, gênero, nome no meio da frase): não dá para pré-gerar uma por uma; ficam em texto até decidirmos como falar (veja "Decisões em aberto").
2. **Base**: falas fixas que todo jogador ouve cedo (apresentação, desafio, tutorial da Sarah, abertura de partida) mais as fixas de partida/revisão mais usadas, em ordem de uso esperado por partida, até cobrir **80%** dos usos esperados. O app pré-baixa só isso do tutor atual.
Os bancos dos tutores (exceto Lia e Phael) são pequenos (~100 falas): quase tudo vira base; o corte só separa o que quase nunca toca.
3. **Sob demanda**: o resto das fixas, baixado na primeira vez que a fala é pedida (cai para texto sem rede).

**Sarah**: base = 180 falas / 11445 caracteres; sob demanda = 6 falas / 236 caracteres; dinâmicas = 24 falas / 1832 caracteres. Somando as comuns: base 180 falas / 11445 caracteres; sob demanda 29 / 1363.

Por origem (todos os tutores):

| Origem | Falas | Caracteres |
|---|---:|---:|
| `badge` | 3 | 133 |
| `bank:BANTER` | 22 | 1223 |
| `bank:CORRECT_ACK` | 51 | 1845 |
| `bank:CORRECT_AGAIN` | 104 | 6098 |
| `bank:CORRECT_FIRST` | 162 | 10350 |
| `bank:EXPLAIN_CONCEPT` | 262 | 20651 |
| `bank:EXPLAIN_WHY` | 70 | 3781 |
| `bank:GAME_OVER` | 36 | 2276 |
| `bank:HANGING` | 111 | 8252 |
| `bank:IMPROVEMENT` | 36 | 2266 |
| `bank:INTRODUCE_KNOWLEDGE` | 84 | 5076 |
| `bank:KNOWLEDGE_MASTERED` | 84 | 5023 |
| `bank:MISSED` | 24 | 1623 |
| `bank:NAME_OPENING` | 14 | 916 |
| `bank:OPINION` | 914 | 57497 |
| `bank:OPPONENT_INTENT` | 228 | 13422 |
| `bank:OPPONENT_SLIP` | 28 | 1684 |
| `bank:OPPONENT_THREAT` | 70 | 3566 |
| `bank:PHASE_TIP` | 30 | 2095 |
| `bank:PLAIN_COMMENT` | 30 | 1430 |
| `bank:PRAISE` | 90 | 5522 |
| `bank:RECURRING_MISTAKE` | 38 | 2757 |
| `bank:RESUME` | 10 | 681 |
| `bank:REVIEW_BEST` | 8 | 440 |
| `bank:REVIEW_FOCUS` | 8 | 445 |
| `bank:REVIEW_MOMENT` | 56 | 2842 |
| `bank:REVIEW_RESULT` | 29 | 1632 |
| `bank:REVIEW_TURNING` | 16 | 870 |
| `bank:SESSION_FOCUS` | 36 | 2143 |
| `bank:START` | 12 | 780 |
| `bank:TAKEBACK` | 10 | 649 |
| `bank:TEACH` | 30 | 2222 |
| `bank:TIER_UP` | 8 | 409 |
| `bank:WARN` | 28 | 1843 |
| `challenge` | 33 | 2527 |
| `elo` | 1 | 63 |
| `first-steps` | 39 | 2265 |
| `intro` | 24 | 2782 |
| `kotlin` | 36 | 1742 |
| `lesson-hint` | 3 | 89 |
| `lesson-prompt` | 10 | 319 |
| `npc` | 144 | 5924 |
| `opening-lines` | 9 | 323 |
| `training` | 2 | 126 |

## Custo de créditos (estimativa, sem gastar nada)

O ElevenLabs cobra por caractere gerado. Como ordem de grandeza, 1 caractere ≈ 1 crédito nos modelos padrão (**confirmar no plano e no modelo do eleven_v4**; as tags de expressão também contam). Pelos números acima:

- Amostra de 10 falas da Sarah: depende da escolha das 10 (etapa 2); cada fala custa seus caracteres, em média ~64.
- Pacote base da Sarah: ~11445 caracteres (≈ 11445 créditos, com as comuns).
- Sarah inteira pré-gerável (base + sob demanda): ~12808 caracteres.
- Os 11 tutores restantes + Lia + Phael pré-gerável: ver tabela (colunas Base e Sob demanda).

## Onde o TTS é chamado hoje

Uma única porta: `TrainingFacade.say()` (`shared/.../TrainingFacade.kt`, ~linha 1485) chama `speech.speak(text, priority)` quando `aloud` é verdadeiro. Daí:

1. `SpeechQueue.speak()` (`shared/.../speech/SpeechQueue.kt`): limpa o texto (`cleanForSpeech`), respeita mudo e prioridade, e chama o motor.
2. `PackSpeechEngine.speak()` (`shared/.../speech/pack/PackSpeechEngine.kt`): se a fala está no pacote de MP3 baixado do R2 (`VoicePackRepository.lookup`), toca o MP3; senão delega ao TTS da plataforma. É o encaixe natural da voz da Sarah (etapa 4).
3. Motores de plataforma: `AndroidSpeechEngine` (`TextToSpeech`, `shared/src/androidMain/.../speech/AndroidSpeechEngine.kt`), `IosSpeechEngine` (`AVSpeechSynthesizer`, `shared/src/iosMain/.../speech/IosSpeechEngine.kt`) e `NoopSpeechEngine` (desktop e testes).
4. Montagem: `AndroidFacade.kt` e `IosFacade.kt` criam `SpeechQueue(PackSpeechEngine(<motor da plataforma>, voicePack, <player>))` (`composeApp/src/androidMain|iosMain/.../ui/`).
5. Quem decide **o que** falar: `TrainingFacade.speak(spec)` (diretor + redator) e `say(...)` com textos fixos; `CoachPersona.speaksAloud(intent)` (`coach/CoachVoice.kt`) deixa o banco de opinião só em texto (#259). Fala em voz alta hoje: Lia e Phael (pacote do Phael no R2) e as falas fixas acima marcadas `spoken_today`.
6. Fora do `say()` (só texto, sem TTS): apresentação do tutor (`IntroScreen`), tutorial Primeiros passos (`Sarah(...)` em `FirstStepsScreen`), falas de treino/lições e de NPC. Elas entram no catálogo porque o épico quer a voz da Sarah nelas também.

Para remover o TTS (etapa 6): `AndroidSpeechEngine`, `IosSpeechEngine`, `NoopSpeechEngine` como fallback, `VoiceSpec`/`CoachVoice.toVoiceSpec` (tom e velocidade só existem para o TTS) e o `delegate` do `PackSpeechEngine`.

## Decisões em aberto (para o Tássio, etapa 2)

- **Falas dinâmicas** (880 falas, 29%): ficam em texto, ou geramos em tempo real pela API (custo recorrente), ou montamos a fala por segmentos (frase + peça + casa pré-gerados)? Hoje 64 casas × 6 peças cobrem peça e casa, mas lance, número e motivo não.
- **Voz**: o `voice_id` RGymW84CSmfVugnA5tvA do épico é provável, não confirmado. Não foi usado.
- **Tutores além da Sarah**: o épico fala em pacote por tutor; a voz dos outros 11 e dos NPCs é a mesma da Sarah ou outra? Muda o custo (tabela acima).
- **Lia e Phael** têm bancos grandes (~700 falas, mais de 80% dos caracteres de tutores) e hoje são os únicos com TTS em partida. Entram na voz da Sarah?
- `tools/voice-gen/CONTEXTO.md` diz que o ElevenLabs foi descartado e o `README.md` documenta o fluxo ElevenLabs; o épico #562 reverte isso. Vale alinhar a documentação.

## Como a frequência foi estimada

Não há telemetria de falas. Cada intenção tem um número de eventos por partida de ~30 lances do jogador (`EVENTS_PER_GAME`, derivado das regras do `CoachDirector`: opinião a cada ~3 lances, elogio a cada 3, ensino a cada ~6, dica de fase a cada ~8, uma abertura e um fim por partida). A chance de uma fala é o número de eventos dividido pelo número de falas da mesma intenção do tutor (sorteio uniforme). Alta ≥ 40 usos por 100 partidas, média ≥ 10, baixa abaixo disso. Falas únicas por jogador (apresentação, tutorial, desafio) têm frequência atribuída à mão. Troque os números se houver telemetria.

## Fora do catálogo (e por quê)

- Títulos, botões, rótulos e descrições de tela em `strings.xml` (não são falas do tutor).
- Textos da Academia (`academy_*_strings.xml`, `fichas.json`): conteúdo de leitura, não fala de tutor. Se o Tássio quiser a Sarah lendo, vira outra etapa.
- `MockCoachProvider` e `LlmCoachProvider` (textos de teste ou gerados por LLM em tempo real).
- Mensagens de status do motor (`event.detail["message"]`) e `Lance X recebido`: vêm do motor, não de texto fixo do tutor.
- Vídeos de apresentação dos tutores (áudio dentro do filme).
