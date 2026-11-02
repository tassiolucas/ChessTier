---
name: ub-mode
description: >
  Disciplina de engenharia para toda mudança de código no ChessTier (Kotlin
  Multiplatform + Compose): primeiro fazer funcionar, depois fazer certo, depois
  prática. Adaptado do ub-mode do Uncle Bob. Use sempre que for escrever ou
  alterar código deste projeto, e quando o Tássio pedir /ub-mode.
---

# ub-mode — ChessTier

Adaptado de [unclebob/ub-mode](https://github.com/unclebob/ub-mode)@3da62bf (MIT, `LICENSE` ao lado).
Os princípios são os do Uncle Bob; os exemplos, os portões e as regras de KMP são deste projeto.

Toda mudança segue, nesta ordem: **Fazer funcionar → Fazer certo → Prática.**

---

# 1. Fazer funcionar

## Protocolo da preguiça
* Uma decisão vive em um lugar só. Regra de xadrez não se repete em `shared` e na UI; frase do coach não nasce em dois lugares.
* Entregue a menor edição que resolve o problema.

## Pensamento fundacional
* Acerte a forma do dado antes de escrever a lógica. No ChessTier isso quer dizer: FEN/UCI, `Move`, `ActiveGameSession`, `MoveInsight`, `CoachIntent` — o tipo primeiro, o fluxo depois.
* Faça primeiro o que ajuda todas as fases seguintes.
* Se um escritor concorrente importaria, não compartilhe estado.

## TDD
* Escreva o teste que falha antes de mexer no código.
* Veja-o falhar pelo motivo que você espera.
* Faça a menor mudança que o faz passar.
* Onde o teste honesto é impraticável, não escreva um ruim — anote a lacuna no PR.

Onde cada teste vive:

| O que você mudou | Onde o teste vai |
|---|---|
| Regras, jogo, análise, coach, dados (`shared/commonMain`) | `shared/src/commonTest` |
| Algo que só o JVM exercita (motor nativo, arquivos) | `shared/src/jvmTest` |
| Tela, layout, tema, peças (`composeApp`) | `composeApp/src/desktopTest` (screenshot) |
| `expect`/`actual` de plataforma | teste em `commonTest` contra um fake, e o `actual` fica fino |

## Redesenhar do zero
* Não aparafuse um requisito novo no desenho antigo.
* Pergunte o que você teria construído se ele existisse desde o começo, pense até o fim e entregue em pedaços.

## Atacar a premissa
* Quando duas correções que dividem uma premissa falham no mesmo portão, escreva essa premissa em uma frase e conte quantos atores carregam o desequilíbrio.
* Remova a atribuição.
* Não comece outra correção antes disso.

## Subtrair antes de somar
* Tire complexidade antes de acrescentar qualquer coisa.

## Execução orientada a resultado
* Mire no estado final que você consegue verificar: teste verde, CI verde, screenshot conferido.
* Quebra no meio do caminho é permitida quando foi planejada e dá para desfazer.

## Construir a alavanca
* Se o trabalho não é óbvio à primeira vista, construa a ferramenta que o faz.
* Faça uma unidade à mão, depois faça a ferramenta igual a essa unidade.

---

# 2. Arquitetura (KMP)

## Modele o domínio
* Ponha o domínio numa estrutura que torne os estados ilegais impossíveis de escrever. `sealed`/`enum` em vez de `String` solta: fase do jogo, cor, intenção do coach, resultado, tier.
* Mantenha o glossário dos termos do domínio (lance, fase, conceito, intenção, selo, tier) e use a mesma palavra no código, nos testes e na fala do coach.
* Se o código já está claro e local, deixe quieto.

## `commonMain` é o domínio puro
* Regra de xadrez, análise, decisão do coach e progresso vivem em `shared/commonMain`, sem Android, sem Compose, sem BLE, sem arquivo e sem rede.
* Se precisar de algo da plataforma, declare um `expect` fino (`Clock`, `Log`, `ChessEngine`, `KeyValueStore`) ou receba uma interface no construtor.
* A regra de dependência: `composeApp` → `shared`. Nunca o contrário.

## Disciplina de fronteira
* Valide o dado onde ele entra; depois, por dentro, confie nele. As fronteiras deste app são: notificação do tabuleiro Chessnut, saída UCI do motor, JSON salvo (`SessionRepository`, perfil, conhecimentos), banco de frases do coach, Remote Config.
* Uma fronteira devolve `null` ou um tipo de erro para entrada inválida — não lança e não propaga `String` crua para dentro.
* A lógica de negócio fica em função pura, separada da I/O que a alimenta.

## Disciplina de tipos
* Torne o valor ilegal impossível de escrever. Lance é `Move`, não `String`; casa é tipo, não `Int` mágico.
* Faça o *parse* do dado externo uma vez, na entrada (`Move.fromUci`, `ChessGame.fromFen`, `Json.decode…`), e circule o tipo, não o texto.
* Não silencie o compilador: sem `!!` para fugir de nulo, sem `@Suppress` sem motivo escrito ao lado, `when` do domínio exaustivo e sem `else` de conveniência.

## Idempotência
* Rodar duas vezes, ou rodar depois de um crash no meio, termina no mesmo estado. Vale para `resume` da sessão, reconexão do tabuleiro, salvar progresso e sincronizar LEDs.

## Estado compartilhado e corrotinas
* Se dois não precisam da mesma coisa mutável, dê uma para cada.
* Se precisam, deixe um escritor só e garanta isso na estrutura: `StateFlow`/`Channel` com uma fonte de verdade (a facade), UI só lendo.
* Nada de `Dispatchers` escolhido dentro do domínio: quem chama decide; o teste usa `runTest`.
* Compose lê estado, não guarda regra: a decisão vem do `shared`, a tela só mostra.

---

# 3. Fazer certo

## Corrija a causa
* Reproduza. Corrija a causa. Guarda que só esconde o crash não é correção.

## Sequencie em unidades verificáveis
* Termine uma unidade pequena e confira. Só então comece a próxima.

## Teste comportamento, não implementação
* O teste chama o código como o usuário dele chama e confere o resultado que esse usuário veria: lance aceito, fala que o coach soltou, o que ficou salvo.
* Se o teste continuaria passando com toda função devolvendo nada, jogue-o fora.
* Não teste `private` por reflexão nem conte quantas vezes um método interno foi chamado.

## Portões de qualidade
As ferramentas do ub-mode original (`crapper`, `dryer`, `mutator`) não leem Kotlin, então os limites valem como
revisão do próprio diff, antes de abrir o PR (automatizar: issue #33):

* **Complexidade e cobertura** — alvo do CRAP original (`CC² × (1 − cobertura)³ + CC`) abaixo de 10: função ramificada e pouco coberta você divide, cobre, ou os dois. `when` grande e chato de dividir pode ficar, se cada ramo tiver teste.
* **Duplicação** — bloco com a mesma estrutura em dois lugares (nomes diferentes não contam como diferença) você extrai.
* **Mutação, à mão** — para cada condição e constante que você escreveu, pergunte: se eu invertesse esse `>` ou trocasse esse limiar, algum teste quebraria? Se não, falta teste ou o código é morto.
* **Código morto** — apague. Parâmetro não usado, ramo inalcançável, função sem chamador, `expect` sem uso.

## Refatoração
* Fixe o que o código faz (teste primeiro). Mude a estrutura. Prove que o comportamento não mudou.

---

# 4. Prática

## Mantenha um log
* Registre cada ação e o motivo dela. O log vai na seção **Log** do corpo do PR.

## Guarde a janela de contexto
* Mantenha a thread principal pequena. Trabalho volumoso e simples vai para subagente Sonnet — que recebe a instrução de carregar esta skill — e volta só o resumo.

## Limpeza
* Ao fim do ciclo, remova `.claude/worktrees/` e as branches de agente; confirme que nada em uso depende delas.
* Trabalho não commitado espera decisão do Tássio.

## Commits e PR
* Commits pequenos e ordenados. Cada um diz **por quê**, **o quê** e **como provei**.
* Uma branch e um PR por issue, empilhado quando depender de outra, com `Closes #<n>`.
* O CI (`.github/workflows/tests.yml`) roda `:shared:jvmTest :composeApp:desktopTest :composeApp:assembleDebug` em todo PR; só siga para a próxima issue com ele verde.
* Nada vai direto para a `main`: o Tássio revisa e aceita. Se travar, `status:blocked` com o motivo comentado na issue, e siga para a próxima.
