# Lote 6 (#949, AC-VOZ-19): gerar e publicar `PASSOS.intro_zero.1`

Uma fala só: "Aqui eu te ensino xadrez do zero, um passo de cada vez. Se você já sabe jogar, é só pular: faça um teste rápido e comece o jogo."
Voz da Sarah (`sarah-voice.json`, `eleven_v4`), pacote `sarah/2` (`SARAH_VOICE_VERSION`), tag `[warm]` (a mesma das vizinhas `MAPA.intro.1`, `PASSOS.arrume_*` e da `PASSOS.intro.1` aposentada; o plano já usa a tag do catálogo).
**Custo: 128 caracteres falados, 135 enviados (com a tag).** `--max-chars 135` barra qualquer gasto acima disso. Dry-run feito na sessão: "Novas a gerar: 1", "Nada foi gasto".

Roda no host (tem as chaves), mesmo ambiente e mesmo arquivo de variáveis do lote 5 (`docs/voz/lote5-gerar-e-publicar.md`: `ELEVENLABS_API_KEY`, `R2_*`, `R2_BUCKET_CONTENT`). Nada aqui imprime variável de ambiente.

## ⚠ O `publish_pack.py` NÃO mescla com o manifest do R2

Ele sobe os MP3 que faltam e depois **substitui** `sarah/2/manifest.json` pelo manifest **local** (se for diferente do remoto). Não lê o remoto para somar. Portanto o `WORK` tem de ser a pasta `out_pack` **completa**: `sarah/2` com as 757 falas e os 757 MP3 (+ `sarah/.api-cache`). Com uma pasta vazia ou parcial, o manifest publicado passaria a listar só a fala nova e o app perderia as outras 757 (o `load_pack` exige o MP3 de toda fala do manifest, mas não compara com o remoto).

Onde está a pasta completa:
- **Cópia local da sessão (Claude):** `/work/lote5-out_pack` (`sarah/2`: 757 falas, 757 MP3, todos conferidos; o `manifest.json` é byte a byte o `shared/src/jvmTest/resources/fixtures/sarah-manifest-2.json`, copiado depois da publicação do lote 5).
- **No host:** o `WORK` que o Gestor usou no lote 5 (`out_pack` com `sarah/2`).
- **Se não houver cópia em lugar nenhum:** não gere em pasta vazia. Baixe do R2 o `sarah/2/manifest.json` e os 757 `<hash>.mp3` (e `<hash>.json`, quando o manifest listar `alignment`) para `WORK/sarah/2/`, e confira o passo 0 abaixo antes de gerar. O `generate_pack.py` soma a fala nova ao manifest que já está na pasta.

## Comandos

```bash
ENVF=/caminho/voz.env          # chmod 600
REPO=/caminho/ChessTier        # checkout deste PR (branch feat/949-primeira-fala-passos)
WORK=/caminho/out_pack         # COMPLETA: sarah/2 com 757 falas e MP3
[ "$(stat -c %a "$ENVF")" = 600 ] || { echo "o arquivo de variáveis precisa ser 600"; exit 1; }

# imagem com Python e ffmpeg/ffprobe (a mesma do lote 5; só cria se não existir)
docker image inspect chesstier-voz >/dev/null 2>&1 || docker build -q -t chesstier-voz - <<'DOCKERFILE'
FROM python:3.12-slim
RUN apt-get update && apt-get install -y --no-install-recommends ffmpeg && rm -rf /var/lib/apt/lists/*
DOCKERFILE

voz() { docker run --rm --user "$(id -u):$(id -g)" --env-file "$ENVF" -e PYTHONDONTWRITEBYTECODE=1 \
  -v "$REPO":/repo -v "$WORK":/out_pack -w /repo/tools/voice-gen chesstier-voz python "$@"; }
IDS="--eventos --voice-version 2 --ids PASSOS.intro_zero.1 --max-chars 135 --out /out_pack"

# 0) a pasta é a completa? Esperado: "757 757 OK" (manifest do WORK igual ao do repo = o publicado no lote 5)
python3 - "$WORK/sarah/2/manifest.json" "$REPO/shared/src/jvmTest/resources/fixtures/sarah-manifest-2.json" <<'PY'
import json, sys, pathlib
local = json.load(open(sys.argv[1]))["lines"]; repo = json.load(open(sys.argv[2]))["lines"]
mp3 = sum((pathlib.Path(sys.argv[1]).parent / f"{h}.mp3").is_file() for h in local)
print(len(local), mp3, "OK" if set(repo) <= set(local) and mp3 == len(local) else "NÃO PUBLIQUE: falta fala ou MP3")
PY

# 1) plano, sem gastar: esperado "MP3 únicos: 1", "135 enviados (com tag)", "Novas a gerar: 1", "Nada foi gasto."
voz generate_pack.py sarah $IDS --dry-run

# 2) gerar (gasta 135 créditos; códigos de saída: 0 ok, 2 erro sem gasto, 3 API recusou)
voz generate_pack.py sarah $IDS --yes

# 3) ouvir o clipe antes de publicar: id -> hash em $WORK/sarah/2/manifest.json (procure "PASSOS.intro_zero.1"); o arquivo é <hash>.mp3
#    O manifest local agora tem de ter 758 falas (as 757 + a nova). Se tiver 1, PARE: não publique.
python3 -c "import json,sys; print(len(json.load(open(sys.argv[1]))['lines']))" "$WORK/sarah/2/manifest.json"

# 4) publicar (MP3 primeiro, manifest por último). Dry-run não toca a rede; esperado "Pacote sarah/2: 758 falas"
voz publish_pack.py sarah --voice-version 2 --out /out_pack --dry-run
voz publish_pack.py sarah --voice-version 2 --out /out_pack --yes
#    esperado: "Enviando 1 MP3 e 0 JSON novos (de 758 falas)" (ou 1 JSON, se o manifest listar alinhamento). Se disser mais de 1 MP3, PARE: a pasta local diverge do R2.

# 5) levar o manifest para o repositório (é o que deixa o CI verde neste PR)
cp "$WORK/sarah/2/manifest.json" "$REPO/shared/src/jvmTest/resources/fixtures/sarah-manifest-2.json"
cd "$REPO" && git add shared/src/jvmTest/resources/fixtures/sarah-manifest-2.json \
  && git commit -m "test(voz): manifest sarah/2 com PASSOS.intro_zero.1 publicado (AC-VOZ-19, #949)" && git push
```

Passo 5: pode rodar aí e dar push, ou só avisar que publicou: o commit do manifest é o único que falta no PR.

## Ordem e por que o CI fica vermelho até o passo 5

Este PR liga a fala (`speak = true`, id no catálogo, `SPOKEN_STRINGS`). Os gates de voz (`VoiceGateInvariantsTest`, `LessonVoiceRealManifestTest`) exigem clipe no manifest da fixture para toda fala do catálogo, então **ficam vermelhos até a fixture ter o clipe**, de propósito: mergear antes do MP3 publicado deixaria a fala muda de novo (a Sarah nunca cai no TTS, AC-VOZ-17). Publicar o MP3 antes do merge é seguro: o app em produção ignora clipe que o código não pede.
