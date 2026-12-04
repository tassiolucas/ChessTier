# Emulador Android no CI (#36)

Workflow `.github/workflows/emulador.yml`, runner `[self-hosted, kvm]` (chesstier-runner-6): sem custo de minutos do GitHub.

## Gatilhos
- manual: `gh workflow run emulador.yml` (Actions > Emulador);
- label `emulador` no PR (roda ao rotular e a cada push enquanto a label estiver);
- ~~noturno na `main`~~ removido em 03/12 (a fábrica estava pesada); só manual e label.

## O que faz
APK de debug → AVD API 34 x86_64 google_apis (`-no-window`, cache em `$RUNNER_TOOL_CACHE/avd`) → `scripts/emulator/scenarios.sh`.
O script navega por `uiautomator dump` (textos do Compose) e cobre: boas-vindas → tabuleiro → Início; Aulas → Sarah (vídeo → apresentação → Aula 1 → resolver); Jogo livre (começar, lance, resposta do adversário); Academia (ficha, lance).
Passos obrigatórios (abrir app, Início, as três abas) reprovam a rodada; os demais ficam registrados como `FALHOU` no resumo sem derrubar o job.

## Artefatos e pasta do servidor (#507)
Os runners `kvm` (runner-4 e runner-6) montam a pasta do servidor em `/qa` (sem a montagem o passo "Publish" falha com mensagem clara). Cada rodada grava em:
- PR: `/qa/pr-<n>/<run_id>/` (só a última rodada do PR fica);
- só a `main` (noturno ou dispatch na main): `/qa/main/<AAAA-MM-DD>-<run_id>/` (ficam as 5 últimas; é de onde o promo tira os vídeos).
- dispatch/rodada em outra branch (`github.ref_name`): `/qa/branch-<nome>/<run_id>/` (só a última; `/` vira `-`), sem tocar em `/qa/main`.

Conteúdo: `index.html` (cenários, passos ✓/✗, prints, vídeos), `resumo.txt` (passo, ✓/✗, esperado, texto lido), `contact-<cenário>.png` (uma folha por cenário, ≤1600 px), `shots/<cenário>/NN-<passo>.png`, `video/<cenário>-<i>.mp4` (720x1600, 4 Mbps, partes de até 170 s), `logcat.txt`, `summary.md`.
O artefato do GitHub leva só texto e folhas de contato (sem vídeos, para não gastar cota).

**Regra para o QA (economia de tokens):** ler `resumo.txt`, abrir no máximo a folha de contato dos cenários afetados e os prints dos passos que falharam. Nunca abrir vídeos nem todos os prints. Os vídeos são para o Tássio e para promo. Citar no veredito o caminho da pasta.

Cenários novos: `menus` (Início → cada aba), `lesson1` (Aula 1 inteira), `academy-flow` (Academia → ficha → Treinar → linha Bird inteira: 3 rodadas, 5 cartas do monte e a tela final), `free-resume` (partida → voltar → retomar), `collectibles-boards`, `settings`. Não há passo opcional: a falha de qualquer passo marca o cenário como falho. Os passos `pile` e `done` voltaram ao academy-flow no #556 (o cenário joga a linha inteira; os textos esperados eram strings sem uso). Os textos esperados vêm de `strings.xml` e não foram vistos num emulador ao escrever (sem KVM no devbox), ajustar na primeira rodada.
Só a variante debug (os cenários usam o deep link `chesstier-debug://`); a variante release fica para outra issue.

## Limpeza
- `emulador-limpeza.yml`: ao fechar/mesclar um PR que tinha a label `emulador`, num runner `kvm`, roda `qa_store.py clean-pr <n>` (apaga `/qa/pr-<n>`).
- `qa_store.py publish` mantém só as 5 últimas em `/qa/main`.

## Promo
Depois do envio ao play-internal, o job `promo` copia os vídeos da última rodada da main para `/qa/../Vídeos promo/<versionName>/` (`/Vídeos promo` ao lado de `/qa`). Se essa pasta não estiver montada no runner, grava em `/qa/promo/<versionName>/` (nunca apagada pelas limpezas). `QA_ROOT` e `QA_PROMO_DIR` mudam os caminhos (testes).

## Tempo por rodada
A medir na primeira rodada (a tabela sai em `summary.md` e no resumo do job). Estimativa: build ~5 min (cache Gradle) + boot do emulador ~2 min (1º AVD ~+5 min) + cenários ~3 min ≈ 10–15 min, todos no runner próprio (0 min de Actions hospedado).

## Limites conhecidos
- Sem Chessnut: o app roda sem tabuleiro físico; o `SimulatedChessnutBoard` (#35) não é usado aqui, os lances são toques na tela.
- Os rótulos vêm de `strings.xml`; mudou o texto, ajuste `scenarios.sh`. A posição do tabuleiro é o maior nó quadrado do dump.

## Walk do regressivo (#593)
> O gate da versão não roda mais o walk inteiro: é o `scripts/qa/gate-android.sh` (docs/qa/gate-android.md). O walk e os roteiros Maestro seguem para investigação manual.

`scripts/qa/walk.sh` percorre o mapa `docs/qa/mapa-de-telas.json` (leitura humana em `mapa-de-telas.md`) num emulador local: print por tela, vídeo por fluxo, crash/ANR e relatório HTML/MD com a referência aprovada ao lado. Os deeplinks de dev são os do `LaunchTarget`. Toda issue de UI aprovada acrescenta ou atualiza a entrada do mapa.
