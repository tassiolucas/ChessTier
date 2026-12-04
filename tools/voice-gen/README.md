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

## Publicação no Cloudflare R2 (`publish_pack.py` + `worker/`, issue #93)

O pacote vai para um bucket do R2 (grátis até 10 GB) e o app o lê por um **Worker** somente leitura
(`tools/voice-gen/worker/`), nunca pela URL `r2.dev`. Peso esperado: ~18 MB por coach.

### 1. Token do R2 (permissões mínimas)
No painel da Cloudflare: **R2 > Manage R2 API Tokens > Create API token**.
- Permissão: **Object Read & Write**; escopo: **só o bucket do ChessTier** (não "todos os buckets").
- Anote `Account ID`, `Access Key ID` e `Secret Access Key` (o segredo aparece uma vez).

### 2. Variáveis de ambiente (Windows, como a chave do ElevenLabs)
```powershell
setx R2_ACCOUNT_ID "cole-o-account-id"
setx R2_ACCESS_KEY_ID "cole-o-access-key-id"
setx R2_SECRET_ACCESS_KEY "cole-o-segredo"
setx R2_BUCKET_CONTENT "chesstier-content"   # bucket do conteúdo (era chesstier-videos; mesmas chaves)
```
Feche e abra o terminal depois. Nada disso entra no repositório; o script nunca imprime nem grava os valores.

### 3. Publicar
```powershell
python tools/voice-gen/publish_pack.py phael --dry-run   # confere o pacote local; não toca a rede
python tools/voice-gen/publish_pack.py phael --yes       # publica (--voice-version N, padrão 1)
```
Compara com o `manifest.json` já publicado, envia só os MP3 que faltam e o manifest **por último**; se algo falhar no
meio, o manifest antigo continua valendo e uma nova execução termina o serviço. Publicar duas vezes seguidas não envia
nada. Falas removidas do pacote local não são apagadas do bucket (limpe pelo painel se precisar). Sem dependências:
a assinatura SigV4 do cliente S3 do R2 está no próprio script (só biblioteca padrão).

### 4. Deploy do Worker (uma vez)
```powershell
cd tools/voice-gen/worker
npx wrangler login
# em wrangler.toml, confira bucket_name (o bucket criado no painel; o de conteúdo é chesstier-content)
npx wrangler deploy
```
O Worker responde `GET`/`HEAD` em `/<coachId>/<voiceVersion>/manifest.json` (cache de 5 min) e
`/<coachId>/<voiceVersion>/<sha256>.mp3` (cache de 1 ano, `immutable`), com `ETag`/`If-None-Match` e `Range`.
Todo o resto é 404; o bucket não é listado. Domínio próprio: veja o comentário `routes` no `wrangler.toml`.
Testes do Worker: `cd tools/voice-gen/worker; npm test` (Node 20+, sem dependências).

### 5. URL para o app
O deploy imprime `https://chesstier-voice.<seu-subdomínio>.workers.dev`. Essa é a `baseUrl` do
`VoicePackConfig(baseUrl)` (#101), **sem barra final**. Teste: abra `<baseUrl>/phael/1/manifest.json` no navegador
e baixe um `<hash>.mp3` listado nele.

### 6. Alerta de uso
No painel: **Notifications > Add > Usage-based notifications** (R2), produto **R2 Storage**, limite de **~9 GB**
(90% do free tier), e-mail do Tássio. Confira também o gráfico em R2 > Metrics.

## Testes

```powershell
cd tools/voice-gen
python -m unittest discover -s tests
cd worker; npm test
```

## Pacote da Sarah (modo `--eventos`, issue #580)

Lê a seção `eventos` do banco da coach, os bordões do Anexo B da spec (`docs/specs/tutor-comentarista.md`) e a saudação
aprovada, e usa o endpoint `/v1/text-to-speech/<voz>/with-timestamps`. Cada fala sai como `<hash>.mp3` (mono, 24 kHz, 96 kbps,
com o filtro do CONTEXTO.md) e `<hash>.json` (alinhamento por caractere e por palavra) lado a lado, mais o `manifest.json`
com `packs.base` (frequência alta ou média) e `packs.sob-demanda` (baixa). O hash é o mesmo de sempre
(`coachId|voiceVersion|texto limpo`); a tag de emoção (`[warm]`, `[calm]`...) vai só para a API e não entra no hash.

    python generate_pack.py sarah --eventos --dry-run --out /caminho    # custo; sem rede e sem chave
    python generate_pack.py sarah --eventos --yes --out /caminho        # gera e retoma de onde parou

As respostas pagas ficam em `<out>/sarah/.api-cache` (chave = voz + modelo + texto enviado): nunca se paga duas vezes pela mesma
fala, mesmo se o ffmpeg falhar. Erro 401/402/429 interrompe a execução e mantém o que já saiu; rodar de novo continua.
Os caracteres contam o texto enviado, **com a tag**.

### Publicar o pacote da Sarah (`publish_pack.py`)

O `publish_pack.py` publica também o JSON de alinhamento de cada fala (`<hash>.json`, ao lado do MP3, `application/json`).
Vale para as falas cujo manifest tem o campo `alignment`; pacotes antigos (sem o campo) seguem só com MP3.

- **Ordem**: MP3s, depois os JSON, e o `manifest.json` por último (falha no meio mantém o manifest antigo).
- **Só o que falta**: compara com o manifest remoto. Fala que o remoto já lista com `alignment` não reenvia nada; fala listada
  sem `alignment` (publicada antes do JSON existir) reenvia só o JSON. Publicar duas vezes seguidas não envia nada.
- **Validação local antes de qualquer envio**: se o manifest aponta `alignment` e o `<hash>.json` não existe (ou o nome não é
  `<hash>.json`), aborta sem tocar a rede.
- **`--dry-run`**: sem rede nem credenciais, imprime o resumo (inclui o total de JSON) e lista os arquivos locais
  (`<coach>/<versão>/<hash>.mp3` e `.json`). Quais deles já estão no R2 só se sabe com a rede, numa execução com `--yes`.

```powershell
python tools/voice-gen/publish_pack.py sarah --dry-run --out /caminho
```

## Falas fixas da Sarah (`falas`, #651)

O catálogo `coach/sarah/pt-BR.json` tem a seção `falas` (id `FAMILIA.chave.N`, `texto`, `tag`, `expressao`) com toda fala da Sarah fora de `eventos`/`licoes`/`bordoes`:
mapa e primeiros passos (`MAPA`, `PASSOS`), partida (`PARTIDA`), tentar de novo (`TENTE`), momento de ensino (`ENSINO`), revisão (`REVISAO`), memória (`MEMORIA`), comentário simples (`COMENTA`) e o banco antigo reescrito (`OPINIAO`, `CORRIGE`, `LEMBRA`, `SOLTA`). Sem casa, lance, peça nem espaço: o que era dinâmico vai no texto menor (`coachDetail`).
O gerador (`--eventos`) lê a seção e usa a `tag` do próprio catálogo. O teste `SarahVoiceCoverageTest` falha se uma fala da fachada ou uma string falada não tiver id.

## Reprocessar o áudio bruto com outro filtro, sem créditos (#652)

O cache da API (`out_pack/<coachId>/.api-cache`) guarda a resposta bruta de cada fala. O filtro de acabamento (`MP3_FILTER`,
tratamento B) e a `voiceVersion` são independentes dele, então trocar o som não custa créditos:

    python generate_pack.py sarah --eventos --yes --offline --voice-version 2 --out <saida> --cache-dir <.api-cache>

`--offline` nunca chama a ElevenLabs nem precisa de chave: se alguma fala não estiver no cache, para antes de gerar e diz quais.
O `ffmpeg` pode ser o binário estático do pip `imageio-ffmpeg` (o `ffprobe` do PATH só mede a duração).

## Tutores (11, #583): `licoes` + `bordoes`

O `--eventos` também aceita o banco de um tutor (sem `eventos`): lê `licoes` (62) e `bordoes` (12, com a `tag` do banco), 74 falas,
sem spec nem saudação. Mesmo plano, cache e `--ids`/`--max-chars` do modo da Sarah. A tag do momento `dica` é `thoughtful`.

    python generate_pack.py raffi --eventos --dry-run    # "Orçamento do tutor raffi: 74 falas, N falados, M enviados (com tag)"

Enquanto a voz não foi escolhida, `<tutor>-voice.json` pode ter `"voice_id": "pendente"`: o `--dry-run` conta tudo e avisa; a geração real
(`--yes`) recusa antes de qualquer chamada. Orçamento: `docs/voz/tutores-orcamento.md`.
