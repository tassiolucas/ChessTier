# github-runner (ChessTier CI) — EXECUTION.md

Rascunho versionado do documento do domínio. Cópia final vai para `/mnt/user/domains/github-runner/EXECUTION.md` depois da instalação.

## O que é

Runner self-hosted do GitHub Actions para `tassiolucas/ChessTier`, em container Docker no SpaceCloud, label `chesstier`.
Imagem local `chesstier-runner:2.338.2-1` (Ubuntu 24.04, runner 2.338.2, Temurin 21, GitHub CLI (`gh`), Android SDK android-35 / build-tools 36.0.0, NDK 27.2.12479018 e `make` (Stockfish enxuto, `-PengineNetsOnDemand=true`), libs de render headless, Xvfb). Roda como usuário `runner` (uid 99, gid 100 = nobody:users do Unraid), nunca root.

| Item | Valor |
|---|---|
| Template | `/boot/config/plugins/dockerMan/templates-user/my-chesstier-runner.xml` |
| Rede | `spacecloud-net` |
| Trabalho | `/mnt/cache/appdata/chesstier-runner/work` (limpo após cada job por hook) |
| Cache Gradle | `/mnt/cache/appdata/chesstier-runner/gradle` (persiste; inclui `chesstier-engines`) |
| Artefatos | `/mnt/cache/appdata/chesstier-runner/artifacts` (poda: 14 dias) |
| Config do runner | `/mnt/cache/appdata/chesstier-runner/config` (`.runner` e `.credentials`; **sensível**, só root/uid 99 lê) |
| Limites | `--cpus=16`, `--cpu-shares=512`, `--memory=24g` (sem swap), `--pids-limit=4096` |
| Restart | `unless-stopped` |

### Por que esses limites
- **16 CPUs de 72 threads (22%)**: o Gradle com `desktopTest` + `assembleDebug` escala bem até ~12-16 workers; acima disso não ganha tempo. O resto fica para Plex e demais serviços.
- **`--cpu-shares=512` (metade do peso padrão)**: se o servidor ficar disputado, Plex e os outros ganham prioridade; o CI só usa o que sobra.
- **24 GiB de ~251 GiB (~10%)**: Gradle client/daemon (`-Xmx8g`) + Kotlin daemon + forks de teste + Xvfb/Skia. `memory-swap` igual a `memory` evita swap e impede o runner de pressionar o cache de página do Plex; estourou o limite = o job morre, o resto do servidor não sofre.
- Ajuste fino: edite o XML (ExtraParams) e recrie o container.

## Rollback para GitHub-hosted (sem commit)

`tests.yml` e `android.yml` usam `runs-on: ${{ fromJSON(vars.CI_RUNNER || '"ubuntu-latest"') }}`.

- Self-hosted: variável de repositório `CI_RUNNER` = `["self-hosted","chesstier"]`.
- Voltar ao GitHub-hosted: apagar a variável (ou deixá-la vazia). Settings → Secrets and variables → Actions → Variables, ou `gh variable delete CI_RUNNER`.
- Os passos de setup (JDK, SDK, cache) só rodam em runner hospedado (`runner.environment == 'github-hosted'`), então o mesmo workflow funciona nos dois.

## Instalação (passo a passo para o Tássio)

Passos 1 a 4 foram executados no servidor em 2026-11-07 (ver linha do tempo no domínio). Passo 5 em diante depende do Tássio.

1. **Pasta do appdata** (no servidor, como root):
   ```
   mkdir -p /mnt/cache/appdata/chesstier-runner/{work,gradle,artifacts,config}
   chown -R 99:100 /mnt/cache/appdata/chesstier-runner
   ```
2. **Construir a imagem** (imagem local, não é container). Copie a pasta `infra/spacecloud/runner/` do repositório para o servidor (ou clone o repo) e:
   ```
   cd <pasta>/infra/spacecloud/runner
   docker build -t chesstier-runner:2.338.2-1 .
   ```
   O build falha sozinho se faltar JDK 21, SDK ou libs de render (verificação embutida no Dockerfile). Leva alguns minutos; a imagem tem ~2,6 GB.
3. **Template**: copie `my-chesstier-runner.xml` para `/boot/config/plugins/dockerMan/templates-user/`.
4. **Container pelo DockerMan, sem token**: Docker → Add Container → *Template* `chesstier-runner` (User templates) → confira caminhos, limites e rede `spacecloud-net` → **Apply**, deixando *Registration token* vazio. O container sobe, avisa no log qual arquivo falta e fica aguardando (confere a cada 30 s, por 5 min; depois sai e o `unless-stopped` o reinicia).
5. **Token de registro (método padrão: arquivo)**: o token nunca passa por campo de template, chat ou arquivo do repositório. No PC (Git Bash), um comando gera o token e grava direto no servidor sem exibi-lo:
   ```
   gh api -X POST repos/tassiolucas/ChessTier/actions/runners/registration-token --jq .token | ssh spacecloud 'umask 077; cat > /mnt/cache/appdata/chesstier-runner/config/.registration-token; chown 99:100 /mnt/cache/appdata/chesstier-runner/config/.registration-token'
   ```
   O entrypoint lê o arquivo, **apaga-o antes de usar**, registra o runner e grava `.runner`/`.credentials` no volume `config`. Não precisa reiniciar. O token vale 1 hora; se o arquivo for lido e o registro falhar, gere outro com o mesmo comando.
   *Alternativa*: colar o token no campo **Registration token** do template e Apply (o valor fica visível em `docker inspect` e no XML do template; prefira o arquivo).
6. Veja o log do container: deve aparecer `registration token read from ... (file deleted)`, `registering 'chesstier-runner'` e `Listening for Jobs`. Em Settings → Actions → Runners ele aparece **Idle** com o label `chesstier`.
7. Crie a variável de repositório `CI_RUNNER` = `["self-hosted","chesstier"]`.
8. Rode **Actions → Runner smoke → Run workflow** e confirme verde.
9. **Limpeza de artefatos**: plugin User Scripts → novo script, agenda diária, conteúdo = `cleanup-artifacts.sh` (primeiro rode com `--dry-run`).
10. Depois do primeiro registro, o runner grava `.runner` e `.credentials` no volume `config`. Daí em diante o token **não é mais necessário**; o container recriado reaproveita o registro guardado. Sem registro guardado, sem arquivo e sem token/PAT, o container loga `no stored registration ... Create the file <caminho>`, confere o arquivo a cada 30 s por 5 minutos e sai (sem loop apertado).

## Operação

- **Reiniciar**: `restart` normal mantém o registro (o entrypoint pula o `config.sh` se já registrado).
- **Atualizar a imagem / versão do runner**: altere `RUNNER_VERSION` e `RUNNER_SHA256` no Dockerfile (hash está nas release notes de `actions/runner`), reconstrua com a nova tag, atualize `<Repository>` no template e faça *Edit → Apply*. Como o container é recriado, o registro antigo some: gere um token novo (passo 5) ou use o PAT.
- **Recriar** (mudar limite, tag, volume): Edit → Apply recria o container e reaproveita o registro do volume `config`; não precisa de token novo. Só rode o comando do passo 5 de novo se apagar `/mnt/cache/appdata/chesstier-runner/config` ou o runner tiver sido removido no GitHub. Os volumes de cache e artefatos são preservados.
- **PAT opcional** (`GITHUB_PAT`, fine-grained, repo Administration: write): o container busca tokens novos sozinho, recria sem intervenção e remove o registro ao parar. Sem PAT, o registro **não** é removido ao parar (o token de 1 h já expirou); um runner órfão aparece Offline e pode ser apagado na UI.
- **Modo de limpeza**: não é efêmero (o token de 1 h impediria o auto-restart sem PAT). O hook `job-completed.sh` apaga o workspace de cada job; o cache Gradle fica.
- **Artefatos**: `tests.yml` copia relatórios, prints e simulador para `/artifacts/tests-<run>-<attempt>-<sha8>/`; `android.yml` guarda o APK em `/artifacts/apk-<run>-<sha8>/`. O GitHub só recebe artefato quando o teste falha.

## Verificação local (no repositório)

```
python infra/spacecloud/runner/verify.py
```
Valida o XML (bem formado, sem segredo, caminhos em `/mnt/cache/appdata`, limites), `bash -n`, `--dry-run` dos scripts, YAML dos workflows, `yamllint` e `actionlint` quando instalados (`pip install pyyaml yamllint actionlint-py`).

## Problemas conhecidos

- **Container aparece como "3rd Party"**: foi criado fora do template. Corrija com Docker → Edit → Apply (nunca `docker run`).
- **Update check do DockerMan mostra "not available"**: a imagem é local, sem registry. Esperado; atualizar é reconstruir a imagem.
- **Runner Offline após recriar**: o volume `config` foi apagado ou o runner foi removido no GitHub. Rode de novo o comando do passo 5.
- **Container sai com `no stored registration`**: crie o arquivo do passo 5 (ou preencha o campo do template e Apply).
- **Permission denied nos volumes**: `chown -R 99:100 /mnt/cache/appdata/chesstier-runner`.
- **Job morto por memória (exit 137)**: bateu nos 24 GiB; reduza paralelismo do Gradle ou suba o limite no template.
- **Primeiro run lento**: o cache Gradle começa vazio; o segundo run do mesmo commit deve ser bem mais rápido.
- **Emulador Android**: fora de escopo (#36); `/dev/kvm` existe, mas o device não está no template.
- **Segredos do workflow** (`GOOGLE_SERVICES_JSON`): continuam como secret do repositório; o runner os recebe por job.
