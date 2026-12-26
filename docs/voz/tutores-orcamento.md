# Orçamento de voz dos 11 tutores (Raffi a Fabiano)

Só conta e decisão. **Nada foi gerado e nenhum crédito foi gasto.** Data da conta: 2026-12-04.

## Como foi calculado

- **Falas**: a tabela "Falas a gravar" de cada PR de personalidade (#844, #846, #848, #850, #853, #855, #856, #857, #858, #864, #866). Cada tutor tem 62 falas de lição (`LICAO.*`) e 12 bordões (`BORDAO.*`) = **74 falas**. Nenhuma repete texto dentro do tutor.
  - O PR #848 (Roberto) não lista os bordões na tabela; entraram os 12 do Anexo B de `docs/specs/tutor-comentarista.md` (o PR diz que são o texto da spec). Conferir quando o #848 entrar.
  - Nos PRs com tabela de bordões, ela bate com a spec, exceto `BORDAO.alerta.4` (Thiele) e `BORDAO.acerto.3` (Raphael), reescritos depois. Vale o texto do PR.
- **Texto falado e enviado**: as funções do próprio `tools/voice-gen/generate_pack.py` (`vt_clean`, `build_events_plan`, `tag_for`, `sent_text`), as mesmas do relatório `--dry-run` do modo `--eventos`. Enviado = `[tag] texto`. Conferência: Igor deu 5.379 falados e Fabiano 5.688, iguais ao que os PRs #858 e #866 declaram.
- **Por que não saiu direto do `--dry-run`**: o `--dry-run` aceita outros coaches, mas nenhum dos dois modos lê o banco novo.
  - O modo comum (`generate_pack.py raffi --dry-run`) conta só as `frases` antigas (126 falas, 6.531 caracteres para o Raffi), sem `licoes` nem `bordoes`.
  - O modo `--eventos` exige a seção `eventos` e recusa os bancos dos tutores ("não tem as seções 'eventos'/'licoes'"). Rodei as funções dele sobre as falas dos PRs.
- **Créditos**: mesma régua do lote 5 (`lote5-pendentes.md`): de **meia taxa sobre o texto falado** a **taxa cheia sobre o enviado com tag**. Mês do Creator ≈ 110.000 créditos.

## Pendência que trava a geração real (não é só de conta)

`generate_pack.py` não tem tag para o momento `dica`: `LESSON_TAGS` só tem abertura, acerto, ajuda, fechamento e revisão, então `LICAO.l01_dica.1` levanta `Sem tag de emoção para a fala de lição`. Os 11 tutores têm 9 dicas cada (lições 1 a 8 e `LICAO.geral_dica.1`), 99 falas. Os números abaixo supõem `thoughtful` (a mesma de `DICA` e `revisao`); com `calm` o total enviado cai 594 caracteres (66.635). Falta decidir a tag e acrescentá-la antes de gerar.

## Orçamento por tutor

Tags nas 74 falas de cada tutor: 25 `warm`, 18 `happy`, 13 `calm`, 10 `thoughtful`, 4 `playful`, 4 `concerned`.

| Andar | Tutor | PR | Falas | Caracteres falados | Caracteres enviados (com tag) | Créditos (meia taxa a taxa cheia) |
|---:|---|---|---:|---:|---:|---:|
| 2 | Raffi | #844 | 74 | 4.793 | 5.421 | 2.396 a 5.421 |
| 3 | Carol | #846 | 74 | 5.437 | 6.065 | 2.718 a 6.065 |
| 4 | Roberto | #848 | 74 | 5.337 | 5.965 | 2.668 a 5.965 |
| 5 | Lygia | #850 | 74 | 5.513 | 6.141 | 2.756 a 6.141 |
| 6 | Vitor | #853 | 74 | 5.619 | 6.247 | 2.810 a 6.247 |
| 7 | Kamila | #855 | 74 | 5.281 | 5.909 | 2.640 a 5.909 |
| 8 | Laura | #856 | 74 | 5.613 | 6.241 | 2.806 a 6.241 |
| 9 | Thiele | #857 | 74 | 5.839 | 6.467 | 2.920 a 6.467 |
| 10 | Igor | #858 | 74 | 5.379 | 6.007 | 2.690 a 6.007 |
| 11 | Raphael | #864 | 74 | 5.822 | 6.450 | 2.911 a 6.450 |
| 12 | Fabiano | #866 | 74 | 5.688 | 6.316 | 2.844 a 6.316 |
| | **Total** | | **814** | **60.321** | **67.229** | **30.160 a 67.229** |

O total é 0,27 a 0,61 do mês do Creator (~110.000). Com tag, a diferença é de 628 caracteres por tutor (74 falas).

Esse custo é só a geração final, uma vez, com uma tentativa por fala. Regravar uma fala ou trocar de voz/modelo (sobe a `voiceVersion`, regera tudo) gasta de novo.

## Quem já tem `voice_id`

| Tutor | `voice_id` escolhido? | Onde |
|---|---|---|
| Raffi, Carol, Roberto, Lygia, Vitor, Kamila, Laura, Thiele, Igor, Raphael, Fabiano | **Não** (os 11) | No repositório só existem `sarah-voice.json` (`RGymW84CSmfVugnA5tvA`) (o `phael-voice.json` saiu com o cancelamento do Phael, 25/12/2026). Nenhum outro `<tutor>-voice.json`. Sem arquivo próprio, `generate_pack.py` cai no `sarah-voice.json`, avisa que é de outra coach e ignora, e a geração real pede `--voice-id` e `--model`. |

Limite desta conferência: consultei o repositório e a lista de vozes do ElevenLabs (só leitura). Uma busca por nome na biblioteca devolve vozes de terceiros, então não prova o que há na conta. O uso, os créditos e as vagas de voz da conta não puderam ser lidos (a conexão não tem a permissão `user_read`). Se algum tutor já tem voz salva na conta, ela ainda não foi registrada em arquivo.

## O que precisa ser decidido

1. **Desenhar ou escolher da biblioteca, por tutor.** Hoje o Phael é uma voz desenhada pelo Tássio (nome na conta: Rafael) e a Sarah é uma voz de biblioteca (Roberta, `RGymW84CSmfVugnA5tvA`). Os 11 tutores têm tema e tom próprios (Anexo B de `docs/specs/tutor-comentarista.md`; guias de tom em `docs/coach/`, que hoje só tem Sarah, Phael, Raffi e Carol), e 11 vozes precisam soar diferentes entre si e da Sarah e do Phael.
   - **Biblioteca**: não gasta crédito para ouvir a prévia; a voz entra na conta ao usar. Tem de ser pt-BR, do gênero do tutor e estável nas tags `[warm]`, `[happy]` etc. Gêneros já definidos: Raffi, Roberto, Vitor, Igor, Raphael e Fabiano masculinos; Carol, Lygia, Kamila, Laura e Thiele femininos.
   - **Desenhar (Voice Design)**: voz única do projeto. Cada rodada devolve 3 prévias e pede um texto de 100 a 1.000 caracteres e o idioma. O mínimo é uma rodada por tutor (11 rodadas, 33 prévias); cada nova rodada gasta de novo. A voz salva ocupa uma vaga de voz da conta (o `spike_elevenlabs.py` já avisa: "ocupam vagas de voz da conta; apague as que não escolher").
   - **Custo de desenhar: não consegui confirmar.** Nem o repositório (o spike só diz que as prévias "gastam créditos à parte") nem a ferramenta do ElevenLabs informam o valor, e a conta não pôde ser lida. Não estimei um número. Para fechar: ver o consumo na conta antes e depois de uma rodada de teste, ou ler na página de preços do ElevenLabs.
2. **Vagas de voz**: conferir quantas a conta tem livres para +11 vozes.
3. **Modelo**: confirmar `eleven_v4` (o mesmo de Sarah e Phael) para os 11, porque trocar o modelo exige subir a `voiceVersion`.
4. **Tag do momento `dica`**: escolher e acrescentar em `LESSON_TAGS` (ver acima).
5. **Aprovação do gasto**: os PRs dizem que a gravação depende de créditos e do OK do Tássio. Faixa total: 30.160 a 67.229 créditos, fora o custo de desenhar.
6. **Estado dos PRs**: o #844 e o #846 estão mesclados; #848 (no lote #867) e o lote #868 (#850 a #866) estão abertos. #864 e #866 aguardam QA. As falas podem mudar até entrarem; refazer a conta antes de gravar.

## Como repetir

Com o texto das falas dos PRs, rodar `build_events_plan` e `sent_text` de `tools/voice-gen/generate_pack.py` (com `LESSON_TAGS["dica"]` definida) e somar `len(u.text)` e `len(sent_text(u))`. Quando os bancos dos tutores entrarem na `main`, o ideal é o `--eventos` aceitar a seção `licoes`/`bordoes` desses bancos; hoje não aceita.
