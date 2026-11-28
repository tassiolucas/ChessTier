# engine-nets (#509)

The Stockfish NNUE nets and the Maia weights are not in the app package: they are R2 objects under `v1/engines/…`, listed in the `engines` section of `assets.json` (`AssetManifest.engines`, key -> `{path, size, sha256}`), and downloaded the first time a level needs them (`EngineNets`, same sha256/resume mechanism as #444/#311). Until then `OnDemandNetEngine` plays with the built-in `LightEngine`.

Keys and paths (the path is fixed by the key, so the app finds the cache offline; `AssetManifest.parse` rejects anything else):

| key | object |
|---|---|
| `maia/<1100..1900>` | `v1/engines/maia/maia-<bin>.pb.gz` (Lc0 reads gzip as is) |
| `stockfish/nn-<12 hex>` | `v1/engines/stockfish/nn-<12 hex>.nnue` (big `nn-b1a57edbea57`, small `nn-baff1ede1f90`) |

```
# 1. generate the files and the manifest entries (local; extracts the nets from the official SF 16.1 binary)
python3 -I tools/engine-nets/engine_nets.py prepare \
  --stockfish ~/.gradle/chesstier-engines/stockfish-16.1-android-armv8.tar \
  --maia-dir  ~/.gradle/chesstier-engines --out /tmp/engine-nets [--manifest assets.json]
# 2. dry run of the publication (default; no network)
python3 -I tools/engine-nets/engine_nets.py publish --out /tmp/engine-nets [--manifest assets.json]
# 3. host only (Gestor): uploads the nets, then assets.json LAST; needs R2_ACCOUNT_ID/R2_ACCESS_KEY_ID/R2_SECRET_ACCESS_KEY/R2_BUCKET
python3 -I tools/engine-nets/engine_nets.py publish --out /tmp/engine-nets --execute
```

Publish BEFORE releasing a build without the Maia assets: with no `engines` entry in R2 every Maia level plays with the light engine.

Build (`composeApp/build.gradle.kts`, `prepareEngines`): `liblc0.so` is cut at the end of the ELF (drops the 18.6 MB gzip net appended to it); Maia no longer goes to `assets/`. With the NDK present (default; `-PengineNetsOnDemand=false` opts out) the build also compiles Stockfish from the release sources with `-DNNUE_EMBEDDING_OFF` and writes the `assets/engines/lean-stockfish` marker, which tells the app to download the nets and pass them with `EvalFile`/`EvalFileSmall`.

Tests: `python3 -m unittest discover -s tools/engine-nets/tests`
