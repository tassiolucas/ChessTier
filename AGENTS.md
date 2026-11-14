# AGENTS.md

## Economia de contexto

- Antes de ler um arquivo inteiro, procure com grep e leia apenas o que precisar.
- Para explorar o projeto, use um subagente e traga-me apenas o resumo.
- Mostre-me o diff, não o arquivo completo.
- Não repita o que já decidimos nesta sessão.
- Se mudarmos de tarefa, proponha /compact ou uma nova sessão.
- Respostas curtas por padrão.

## Critérios de aceite (QA)

- O QA marca no corpo da issue cada critério verificado (`- [ ]` → `- [x]`) e comenta quais aceitou e como provou cada um.
- Merge e Done só com **todos** os critérios ticados.
- Faltou algum (só o aparelho prova, arte ou texto pendente, ressalva): a issue fica em `status:review` com comentário do que falta, para o Tássio revisar.

## Testes e CI

- Dev roda só os testes da tarefa; a suíte completa é do CI (`testes` agrega `shared`, `compose-unit`, `apk`).
- Testes de tela (`*ScreenshotTest`, `*TourTest`, pacote `sim`) saem do PR e rodam no workflow `regression.yml` (manual/agendado). Detalhes em `CLAUDE.md`.
