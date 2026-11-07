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

## Testes

```powershell
cd tools/voice-gen
python -m unittest discover -s tests
```
