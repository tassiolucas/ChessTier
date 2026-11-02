---
name: explore
description: Levanta um problema relatado pelo Tássio sobre o ChessTier, investiga o código e abre uma issue bem estruturada no GitHub (label status:todo) com plano de resolução e critérios de aceite testáveis. Use quando ele disser /explore ou descrever um problema/ideia para entrar no board.
---

# /explore — do problema à issue pronta para resolver

Repositório: `tassiolucas/chesstier` (privado). Use `gh api repos/tassiolucas/chesstier/...` (REST). GraphQL não funciona nas sessões do Claude Code.

## Quando usar
O Tássio descreve um ou mais problemas (bug, sensação ruim de animação, fala do coach, etc.) e quer que virem issues planejadas. Cada problema vira **uma issue**. Se a mensagem trouxer vários problemas, separe-os em issues distintas.

## Passos
1. **Entender**: releia o relato. Se faltar algo que muda a solução (ex.: em que tela, o que esperava), pergunte antes de criar — no máximo 1 a 3 perguntas objetivas. Se ele não estiver presente, crie a issue com `status:blocked` e liste as dúvidas.
2. **Investigar o código** (sem alterar nada): localizar os arquivos/classes envolvidos (`shared/`, `composeApp/`, `desktop-prototype/`), como o comportamento funciona hoje e a causa provável. Consultar `claude/referencia-dr-wolf.md` no projeto quando o assunto for sensação/animação/fala do coach.
   **Se o problema envolver dados** (partidas PGN, logs de avaliação do motor, base de aberturas, frases do coach em JSON/CSV, telemetria do tabuleiro), faça também um perfil rápido deles com a skill `data:explore-data` (quando disponível; senão, perfile com um script curto): tamanho, campos, nulos, duplicatas, valores suspeitos e distribuição. Resuma só o que sustenta a análise na seção "Análise" da issue (ex.: "12% das partidas sem avaliação"). Se o problema for só de código ou interface, **pule este passo**.
3. **Checar duplicadas**: `gh api "repos/tassiolucas/chesstier/issues?state=open&labels=origem:explore" --jq '.[] | "#\(.number) \(.title)"'`. Se já existir, comente na existente em vez de criar outra.
4. **Redigir a issue** no modelo abaixo.
5. **Criar** com labels `origem:explore` e `status:todo` (ou `status:blocked` se houver dúvida aberta que impeça o plano):
   `gh api repos/tassiolucas/chesstier/issues -f title="..." -f body="$(cat corpo.md)" -f "labels[]=origem:explore" -f "labels[]=status:todo"`
   Acrescente `bug` ou `enhancement` conforme o caso.
6. **Responder** ao Tássio com a lista de issues criadas (número, título, link) e as dúvidas, se houver. Nada além disso.

## Modelo da issue
```
## Problema
(O que acontece / o que falta, nas palavras do Tássio, com contexto: tela, plataforma, passos.)

## Comportamento esperado
(Como deveria ser. Referência do Dr. Wolf quando houver.)

## Análise
(Onde no código isso vive, causa provável, arquivos e funções envolvidos.)

## Plano de resolução
1. Passo concreto
2. Passo concreto
(Riscos e alternativas consideradas.)

## Critérios de aceite
- [ ] Verificável e objetivo
- [ ] ...

## Como testar
- Automático: testes que devem existir/passar (comando Gradle).
- No aparelho (feito pelo Tássio): passo a passo curto e o que observar.

## Fora de escopo
(O que NÃO entra nesta issue.)
```

## Ciclo de vida (regras do board)
Colunas: **To do → Doing → Blocked → Review → Done**. As labels `status:*` são a fonte da verdade para o Claude:

| Label | Significado |
|---|---|
| `status:todo` | Pronta para ser puxada |
| `status:doing` | Claude está resolvendo (só uma por vez) |
| `status:blocked` | Houve dúvida ou a solução não ficou 100% conclusiva; explicar o motivo em comentário e aguardar o Tássio |
| `status:review` | Resolvida **e testada** pelo que o Claude consegue verificar; aguarda o teste do Tássio no aparelho |
| fechada (Done) | Só o Tássio aprova. Se ele não gostar, volta para `status:todo` com comentário do que faltou |

Regras:
- Ao puxar uma issue, trocar `status:todo` por `status:doing` (sempre remover a label anterior).
- Uma issue **nunca** vai para `status:review` sem que todos os critérios de aceite estejam atendidos e os testes automáticos passando. Qualquer incerteza → `status:blocked` com a pergunta explícita.
- O Tássio roda builds e testes no aparelho dele; o Claude não deve controlar o computador/celular para isso. Em `status:review`, deixar em comentário o que mudou (PR/commit) e o roteiro de teste.
- Troca de label: `gh api -X DELETE repos/tassiolucas/chesstier/issues/N/labels/status:todo` e `gh api repos/tassiolucas/chesstier/issues/N/labels -f "labels[]=status:doing"`.
