# Emulador Android no CI (#36)

Workflow `.github/workflows/emulador.yml`, runner `[self-hosted, kvm]` (chesstier-runner-6): sem custo de minutos do GitHub.

## Gatilhos
- manual: `gh workflow run emulador.yml` (Actions > Emulador);
- label `emulador` no PR (roda ao rotular e a cada push enquanto a label estiver);
- noturno na `main`, 05:00 UTC.

## O que faz
APK de debug → AVD API 34 x86_64 google_apis (`-no-window`, cache em `$RUNNER_TOOL_CACHE/avd`) → `scripts/emulator/scenarios.sh`.
O script navega por `uiautomator dump` (textos do Compose) e cobre: boas-vindas → tabuleiro → Início; Aulas → Sarah (vídeo → apresentação → Aula 1 → resolver); Jogo livre (começar, lance, resposta do adversário); Academia (ficha, lance).
Passos obrigatórios (abrir app, Início, as três abas) reprovam a rodada; os demais ficam registrados como `FALHOU` no resumo sem derrubar o job.

## Artefatos
`logcat.txt`, `shots/NN-<passo>.png`, `video/seg*.mp4` (segmentos de 170 s) e `summary.md` com o tempo por passo. Ficam em `$CI_ARTIFACTS_DIR/emulador-<run>/` no runner e, se houver cota, no artefato `emulador-<run>`. O tempo total aparece também no resumo do job.

## Tempo por rodada
A medir na primeira rodada (a tabela sai em `summary.md` e no resumo do job). Estimativa: build ~5 min (cache Gradle) + boot do emulador ~2 min (1º AVD ~+5 min) + cenários ~3 min ≈ 10–15 min, todos no runner próprio (0 min de Actions hospedado).

## Limites conhecidos
- Sem Chessnut: o app roda sem tabuleiro físico; o `SimulatedChessnutBoard` (#35) não é usado aqui, os lances são toques na tela.
- Os rótulos vêm de `strings.xml`; mudou o texto, ajuste `scenarios.sh`. A posição do tabuleiro é o maior nó quadrado do dump.

## Walk do regressivo (#593)
`scripts/qa/walk.sh` percorre o mapa `docs/qa/mapa-de-telas.json` (leitura humana em `mapa-de-telas.md`) num emulador local: print por tela, vídeo por fluxo, crash/ANR e relatório HTML/MD com a referência aprovada ao lado. Os deeplinks de dev são os do `LaunchTarget`. Toda issue de UI aprovada acrescenta ou atualiza a entrada do mapa.
