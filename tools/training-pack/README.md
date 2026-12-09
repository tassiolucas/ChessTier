# training-pack

Validates training packs (schema v1) and publishes them to Cloudflare R2 (`v1/training/<track>/<id>.json`), listing them under `training` in `assets.json` (`AssetManifest` format, bucket root; entry `<track>/<id>` -> `{version, path, size, sha256}`, `path` = the uploaded object key, URL = `base` + `path`). Python 3 stdlib only; reuses the SigV4 client from `tools/voice-gen/publish_pack.py`.

```
python3 tools/training-pack/training_pack.py validate pack.json
python3 tools/training-pack/training_pack.py publish pack.json                          # dry run (default): sha256, version, entry
python3 tools/training-pack/training_pack.py publish pack.json --manifest assets.json   # dry run merged into a local assets.json
python3 tools/training-pack/training_pack.py publish pack.json --execute                # uploads (host only)
```

- Tracks: `opening` -> `openings`, `middlegame` -> `middlegame`, `endgame` -> `endgames`. Version = the pack's `schema`.
- `--execute` needs `R2_ACCOUNT_ID`, `R2_ACCESS_KEY_ID`, `R2_SECRET_ACCESS_KEY`, `R2_BUCKET_CONTENT` (never printed; same as the voice publisher). It uploads the pack first and `assets.json` (bucket root) last, and sends nothing if R2 is already up to date.
- `validate` checks structure, FEN and legality of every move (`chess_rules.py`), `why`/`plan`/`tags` on every student move and pt-BR (`ptbr_check.py`: neutral voice, app register, tone, English notation, basic spelling). Details and the host publishing steps: `docs/conteudo/PACOTES-DE-TREINO.md`.
- Tests: `python3 -m unittest discover -s tools/training-pack/tests`
