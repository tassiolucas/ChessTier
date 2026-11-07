# Spike de voz do Phael (ElevenLabs)

Gera 10 falas reais do Phael (`spike_lines.json`) em 7 vozes candidatas (3 criadas por descrição
no Voice Design e 4 da biblioteca pt-BR) e em 2 modelos, para você ouvir e escolher.
Precisa de Python 3 e `ffmpeg` no PATH. Não há dependências para instalar.

## 1. Configurar a chave (Windows)

A chave fica só em variável de ambiente, nunca em arquivo do repositório nem no chat:

```powershell
setx ELEVENLABS_API_KEY "cole-a-chave-aqui"
```

Feche e abra o terminal depois do `setx`.

## 2. Ver o custo (sem chave, sem gastar)

```powershell
python tools/voice-gen/spike_elevenlabs.py --dry-run
```

Mostra as candidatas, o número de chamadas e o total de caracteres
(texto x candidatas x modelos). Sem `--yes` o script só faz isso.
Opções: `--limit N` (só as N primeiras candidatas), `--only design-2` (uma candidata),
`--models id1,id2` (trocar os modelos).

## 3. Gerar de verdade

```powershell
python tools/voice-gen/spike_elevenlabs.py --yes
```

Cria as vozes no Voice Design (ocupam vagas de voz da conta; apague as que não escolher),
adiciona as da biblioteca e gera tudo em `tools/voice-gen/out_eleven/`:

- `NN_candidata_modelo/<fala>.mp3` já com o filtro suave do ffmpeg;
- `lista.md` (numerada: descrição, voice id, modelo, caracteres) e `lista.json`;
- `_todas.mp3`, tudo em sequência com 1,5 s de silêncio entre candidatas.

Rodar de novo reaproveita vozes e MP3 já gerados (não gasta de novo).
Nada disso é versionado (`.gitignore`).

## 4. Escolher

Ouça `_todas.mp3`, veja o número na `lista.md` e rode:

```powershell
python tools/voice-gen/choose_voice.py 5
```

Isso grava `tools/voice-gen/phael-voice.json` (voice id, modelo, parâmetros, data; sem segredo).
Comente a escolha também na issue #91.

## Pipeline do pacote de falas (`generate_pack.py`, issue #92)

Gera o áudio das falas de uma coach, só o que falta, com custo conhecido antes de gastar.

```powershell
python tools/voice-gen/generate_pack.py phael --dry-run              # conta falas e caracteres (sem chave, sem API)
python tools/voice-gen/generate_pack.py phael --yes --limit 10       # gera 10 de verdade (precisa de ELEVENLABS_API_KEY)
python tools/voice-gen/generate_pack.py phael --yes                  # gera o que falta
```

Opções: `--only INTENT` (ex.: `START`), `--limit N`, `--voice-version N` (padrão 1), `--out DIR`,
`--voice-id` e `--model` (sobrescrevem o `phael-voice.json`; obrigatórios no modo real se o arquivo ainda não existir).

**O que entra no pacote** (fase 1 da #95): (a) falas sem nenhum slot; (b) falas cujo único slot é `{nome}` como
vocativo, na versão renderizada sem nome. Falas com peça, casa, título, `{g:A|B}` ou com o nome no meio da frase
ficam fora (viram TTS da plataforma).

**Texto falado = texto do app sem nome cadastrado.** Port fiel do Kotlin (`voice_text.py`):
1. tira as marcas `@warm`/`@dry`/`@funny`/`@stern`;
2. vocativo: remove `\s*,\s*{nome}` (fim) e `{nome}\s*,\s*` (começo); se ainda sobrar `{nome}`, a fala sai do pacote;
3. `render`: colapsa espaços, `trim` e maiúscula no início e após `.`, `!`, `?`, `…` (`capitalizeSentences`);
4. `cleanForSpeech`: `[[termo]]`/`[[termo|alt]]` vira `termo`, remove markdown (`* _ # ~` e crase), emoji e
   símbolos decorativos (setas, dingbats etc.) e colapsa espaços.

Se `TemplateWriter`/`cleanForSpeech` mudarem, atualize `voice_text.py` e os vetores de `tests/test_voice_text.py`.

**Saída** em `out_pack/<coachId>/<voiceVersion>/` (ignorada pelo git):
- `<hash>.mp3`, com `hash = sha256("<coachId>|<voiceVersion>|<texto limpo>")`; mono, 24 kHz, 96 kbps, filtro do projeto;
- `manifest.json` (schema 1): cabeçalho `schema`, `coachId`, `voiceVersion`, `generatedAt` e `lines` por hash
  (`text`, `intent`, `key`, `kind` = `no_slot`/`vocative_free`, `durationMs`, `bytes`, `model`, `createdAt`).

**Garantias**: gera só o que não está no manifest com MP3 íntegro (mesmo tamanho); mudar uma fala regera só ela;
mudar `--voice-version` regera tudo numa pasta nova (trocar voz ou modelo também exige subir a versão). O manifest
é gravado de forma atômica a cada fala: uma interrupção não perde nem corrompe o que já existe, e rodar de novo
continua de onde parou. Falhas de rede e HTTP 5xx têm até 3 tentativas com espera; HTTP 401/402/429 (chave, créditos
ou limite) param a execução com mensagem clara (código de saída 3). Falas removidas do banco continuam no manifest
(ele só cresce); apague a pasta da versão para limpar. A chave nunca é impressa nem gravada.

## Testes

```powershell
cd tools/voice-gen
python -m unittest discover -s tests
```
