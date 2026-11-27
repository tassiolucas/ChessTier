# Goldens do gate de prints

Imagens aprovadas (retrato 360x800, paisagem 800x360, ambos com fonte 1x e 1,3x) de todas as telas de `docs/qa/mapa-de-telas.json`,
em `<tela>/<estado>-<viewport>.png` (`-fim` = depois de rolar até o fim). Quem compara é `app.chesstier.gate.PrintGate*ScreenshotTest`.

- **Tolerância**: pixel difere se algum canal passa de 12/255; o print reprova se mais de 0,2% dos pixels diferem. A diferença vira
  `build/reports/prints/diff/<tela>/<estado>-<viewport>.png` (vermelho onde mudou).
- **Regravar de propósito** (mudança de layout aprovada): `./gradlew :composeApp:desktopTest --tests '*PrintGate*' -PupdateGoldens` e commitar as
  imagens trocadas; o revisor vê a troca no diff do PR e na galeria. Nunca regrave para "fazer passar".
- **`known-issues.txt`**: defeitos de layout que já existiam quando o gate nasceu (texto cortado, alvo < 48dp...). Defeito novo reprova; os conhecidos
  aparecem em cinza na galeria. Corrigiu um? Apague a linha. Regerar: `-PbaselineKnown` (só para quem aceita a lista nova).
- **Galeria**: `composeApp/build/reports/prints/index.html` (no CI, artefato `galeria-prints`), agrupada por tela e orientação.
- Filtros locais: `PRINTS_ONLY=home,academy PRINTS_VP=retrato,paisagem` (são inputs da task `desktopTest`; rodada que inclui o gate nunca vem de UP-TO-DATE/cache).
