# ChessTier — rotina de desenvolvimento

App de xadrez coach (Kotlin Multiplatform + Compose Multiplatform). Módulos: `shared` (regras, jogo, coach, análise) e `composeApp` (UI Android/iOS/desktop).

## Rotina de toda mudança de código: `/ub-mode`

Toda issue implementada (por mim, pelo Claude ou por subagentes) segue a skill **ub-mode** do Uncle Bob
(`.claude/skills/ub-mode/SKILL.md`, MIT, [unclebob/ub-mode](https://github.com/unclebob/ub-mode)):
**1. Fazer funcionar → 2. Fazer certo → 3. Prática.** Carregue a skill antes de começar a codar.
Subagentes recebem a instrução de carregá-la também.

### Como ela se encaixa no nosso fluxo

| ub-mode | No ChessTier |
|---|---|
| TDD: teste que falha antes | `shared/src/commonTest` e `jvmTest` (lógica), `composeApp/src/desktopTest` (screenshots). Vermelho primeiro, depois verde. |
| Boundary / Type System Discipline | Validar na entrada (`SessionRepository.load`, parsers UCI/PGN/JSON do coach) e deixar o domínio puro em `shared/commonMain`. |
| Model the Domain + glossário | Termos do domínio (lance, fase, tier, conceito, intenção do coach) ficam em `shared`; não duplicar conceito em duas camadas. |
| Sequence Work / Commit and Push | Commits pequenos e ordenados, cada um com por quê / o quê / como provei. **Um PR por issue**, empilhado quando depender de outra. |
| Keep a Log | O log de ações e motivos vai no corpo do PR (seção "Log"). |
| Guard the Context Window | Trabalho volumoso e simples vai para subagente Sonnet; a thread principal fica só com o resumo. |
| Worktree Cleanup | Limpar `.claude/worktrees/` e branches de agente ao fim do ciclo; trabalho não commitado espera decisão minha. |
| Push na main | **Não aplicável**: aqui nada vai direto para a `main`. Push da branch da issue + PR; eu reviso e aceito. |

### Portões de qualidade (Crapper / Dryer / Mutator)

As ferramentas do ub-mode (`crapper`, `dryer`, `mutator`) **não suportam Kotlin** (só Clojure, Java, Go, TS, Rust e Python).
Até existir o equivalente para Kotlin (issue de acompanhamento), aplique os limites **manualmente**, na revisão do próprio diff:

- função com complexidade alta e pouco coberta → dividir e/ou testar (alvo CRAP < 10);
- duplicação estrutural (similaridade ≥ 0,8) → extrair;
- código morto e ramos não cobertos → apagar ou cobrir; teste que passaria com a função retornando nada → jogar fora.

## Build e testes

```
ANDROID_HOME=<sdk> ./gradlew :shared:jvmTest :composeApp:desktopTest :composeApp:assembleDebug
```

O CI (`.github/workflows/tests.yml`) roda isso em todo PR; só avançar com ele verde.
Build, instalação e teste no aparelho são feitos por mim; o Claude trabalha no código e eu devolvo logs/resultados.

## Fluxo de issues

Board: `status:todo` → `status:doing` → `status:review` (ou `status:blocked` com comentário do motivo) → Done só quando 100% resolvido e testado.
Issues novas nascem pelo `/explore`. Use `gh api` (REST); GraphQL não funciona nas sessões do Claude Code.
