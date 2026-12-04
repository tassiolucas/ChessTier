# Lote 5 (#637): gerar e publicar os 98 nomes de abertura (`NOME.040` a `NOME.137`)

Roda no host, num container com Python, com as chaves num arquivo `600`. Nada aqui imprime variável de ambiente.
Custo: 2.668 caracteres falados, **3.942 com a tag** `[thoughtful] ` (teto aprovado; `--max-chars` barra acima disso).

## Variáveis (um arquivo `KEY=valor`, sem aspas, modo 600)

| Variável | Quem usa |
|---|---|
| `ELEVENLABS_API_KEY` | `generate_pack.py` (só na geração) |
| `R2_ACCOUNT_ID`, `R2_ACCESS_KEY_ID`, `R2_SECRET_ACCESS_KEY` | `publish_pack.py` |
| `R2_BUCKET_CONTENT` (= `chesstier-content`; `R2_BUCKET` não é lida) | `publish_pack.py` |

## Pastas

- `REPO`: checkout deste PR (branch `feat/637-lote5-filtro-ids`).
- `WORK`: a pasta `out_pack` **que já tem `sarah/2` com as 659 falas** (e `sarah/.api-cache`). Não use uma pasta vazia: o manifest publicado seria o curto. O `--check-pack` recusa isso ("NÃO publique").

## Comandos

```bash
ENVF=/caminho/voz.env          # chmod 600
REPO=/caminho/ChessTier        # este PR
WORK=/caminho/out_pack         # com sarah/2 (659) e sarah/.api-cache
[ "$(stat -c %a "$ENVF")" = 600 ] || { echo "o arquivo de variáveis precisa ser 600"; exit 1; }

# 0) imagem com Python e ffmpeg/ffprobe (uma vez)
docker build -q -t chesstier-voz - <<'DOCKERFILE'
FROM python:3.12-slim
RUN apt-get update && apt-get install -y --no-install-recommends ffmpeg && rm -rf /var/lib/apt/lists/*
DOCKERFILE

voz() { docker run --rm --user "$(id -u):$(id -g)" --env-file "$ENVF" -e PYTHONDONTWRITEBYTECODE=1 \
  -v "$REPO":/repo -v "$WORK":/out_pack -w /repo/tools/voice-gen chesstier-voz python "$@"; }
IDS="--eventos --voice-version 2 --ids NOME.040-NOME.137 --max-chars 3942 --out /out_pack"

# 1) plano, sem gastar: esperado "MP3 únicos: 98", "3942 enviados (com tag)", "Novas a gerar: 98"
voz generate_pack.py sarah $IDS --dry-run

# 2) gerar (gasta até 3.942 créditos; se parar por créditos/limite, rode de novo: retoma do cache)
voz generate_pack.py sarah $IDS --yes

# 3) conferir (não altera nada): manifest com as 659 + 98, duração 0,8 a 6 s, volume -19 ± 3 LUFS, pico <= -1,5 dBFS
voz nomes_aberturas.py --check-pack /out_pack/sarah/2

# 4) ouvir 3 ou 4 clipes antes de publicar (hash = nome do arquivo; o id->hash está em /out_pack/sarah/2/manifest.json)

# 5) publicar (MP3 e JSON primeiro, manifest por último); o dry-run não toca a rede
voz publish_pack.py sarah --voice-version 2 --out /out_pack --dry-run
voz publish_pack.py sarah --voice-version 2 --out /out_pack --yes

# 6) marcar `pronto=true` nas 98 (só grava se o check passar de novo) e levar o manifest para o repositório
voz nomes_aberturas.py --check-pack /out_pack/sarah/2 --mark-ready
cp "$WORK/sarah/2/manifest.json" "$REPO/shared/src/jvmTest/resources/fixtures/sarah-manifest-2.json"
```

Passo 6: pode rodar aí e dar push, ou só me avisar que gerou: eu atualizo o catálogo e o manifest num commit no mesmo PR.
`pronto=true` só vale depois da publicação; o teste `OpeningNamesAudioReadyTest` fica verde nesse commit.

Código de saída do `generate_pack.py`: 0 ok, 2 erro (nada gasto), 3 a API recusou (créditos/chave/limite); o gerado fica.
