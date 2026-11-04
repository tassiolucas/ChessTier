# ChessTier — rotina de desenvolvimento

App de xadrez coach (Kotlin Multiplatform + Compose Multiplatform). Módulos: `shared` (regras, jogo, coach, análise, dados) e `composeApp` (UI Android/iOS/desktop).

## Regras gerais de sessão

Siga também o `AGENTS.md` na raiz (economia de contexto, respostas curtas, diff em vez de arquivo).

## Toda mudança de código segue o `/ub-mode`

**Antes de codar, carregue a skill `ub-mode`** (`.claude/skills/ub-mode/SKILL.md`): disciplina de engenharia do
Uncle Bob adaptada a este projeto — **fazer funcionar → arquitetura KMP → fazer certo → prática**.
Ela é a referência para TDD, fronteiras, tipos, estado compartilhado, portões de qualidade, commits e PR.
Vale para mim, para o Claude e para subagentes (que recebem a instrução de carregá-la também).

Resumo do que ela cobre, para você saber quando abri-la:

- domínio puro em `shared/commonMain` (sem Compose, BLE, arquivo ou rede), `expect`/`actual` fino, `composeApp` → `shared` e nunca o contrário;
- validar na fronteira (tabuleiro Chessnut, UCI, JSON salvo, banco de frases, Remote Config) e confiar por dentro;
- teste que falha primeiro, em `commonTest` / `jvmTest` / `desktopTest` (screenshot);
- portões de complexidade, duplicação, mutação e código morto aplicados à mão (automatizar: issue #33);
- commits pequenos com por quê / o quê / como provei, e o log de ações na seção "Log" do PR.

## Build e testes

```
ANDROID_HOME=<sdk> ./gradlew :shared:jvmTest :composeApp:desktopTest :composeApp:assembleDebug
```

O CI (`.github/workflows/tests.yml`) roda isso em todo PR; só avançar com ele verde.
Build, instalação e teste no aparelho são feitos por mim; o Claude trabalha no código e eu devolvo logs/resultados.

## Fluxo de issues

Board: `status:todo` → `status:doing` → `status:review` (ou `status:blocked` com comentário do motivo) → Done só quando 100% resolvido e testado.
Uma branch e um PR por issue, empilhado quando depender de outra. Issues novas nascem pelo `/explore`.
Use `gh api` (REST); GraphQL não funciona nas sessões do Claude Code.
