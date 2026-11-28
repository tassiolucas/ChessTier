# Livro de aceite do ChessTier

## O que é

O livro de aceite é a lista de tudo o que o Dono (Tássio) pediu, escrita como critérios que dá para verificar. Cada pedido vira um item com id `AC-<ÁREA>-<NN>`. É o ponto de partida do teste e da prova de cada entrega (regra 4.1 da fábrica).

Origem: rascunho de 2026-11-27, montado a partir das mensagens do Dono (13/11 a 27/11/2026), da transcrição do Code Review de 16/11 e da lista de issues e PRs. Os ids e o texto dos itens são os do rascunho. Itens marcados "(inferido)" têm vínculo ou desdobramento deduzido, não literal.

## Regras

1. **Todo pedido do Dono vira item.** Pedido novo ganha o próximo id da área, no mesmo PR ou antes.
2. **Todo teste cita o id** `AC-…` no nome ou no comentário, e é escrito a partir do critério do item.
3. Quando o Dono volta atrás, o pedido antigo continua no livro, marcado "(substituído)", para ninguém reimplementá-lo.
4. Mudou o estado de um item: atualize `status.json` no mesmo PR (status, roteiro, issue e última evidência).

## Arquivos

| Área | Arquivo | Prefixo |
|---|---|---|
| Voz da Sarah e TTS | [voz.md](voz.md) | AC-VOZ |
| Tutor e comentários | [tutor.md](tutor.md) | AC-TUT |
| Revisão de partida | [revisao.md](revisao.md) | AC-REV |
| Treino livre, flash card, treino da Academia | [treino.md](treino.md) | AC-TRE |
| Jogo livre e partida livre | [jogo-livre.md](jogo-livre.md) | AC-JOG |
| Aulas, mapa e tutores | [aulas.md](aulas.md) | AC-AUL |
| Academia | [academia.md](academia.md) | AC-ACA |
| Layout, paisagem, fonte e design system | [layout.md](layout.md) | AC-LAY |
| Animações, setas e destaques | [animacoes.md](animacoes.md) | AC-ANI |
| Tabuleiros e Colecionáveis | [tabuleiros.md](tabuleiros.md) | AC-TAB |
| Vídeo de apresentação e Tela das Interações | [video.md](video.md) | AC-VID |
| Dev Mode | [dev-mode.md](dev-mode.md) | AC-DEV |
| Partida e Chessnut | [partida.md](partida.md) | AC-PAR |
| Infra de release e QA | [release.md](release.md) | AC-REL |

`status.json` guarda o estado de cada item, por id.

## Formato do item

```
### AC-VOZ-01: título curto
- **Pedido:** a frase do Dono, com a data
- **Critério:** o que precisa ser verdade, de forma verificável
- **Prova:** print | vídeo | log (o que mostrar)
- **Roteiro:** desktop-print | maestro | unit (como se verifica)
- **Issue/PR:** #123 (PR #456)
- **Status conhecido:** texto livre com o histórico
```

- **Roteiro:** `desktop-print` é layout e texto puros; `maestro` é fluxo, voz ou animação no emulador; `unit` é regra de domínio. `—` marca item de processo, sem roteiro automatizado.
- **Prova:** `print` (retrato, paisagem e fonte 1,3), `vídeo` (`adb screenrecord`) ou `log` (a linha citada no item; para voz, tag `ChessTier/Voice`).
- Item substituído (`### AC-… (substituído): …`) só precisa de Pedido e Status conhecido.
- O teste `AcceptanceBookFormatTest` (em `shared/src/jvmTest`) valida: id único e com o prefixo do arquivo, e Pedido, Critério, Prova e Roteiro preenchidos em todo item não substituído; `status.json` com exatamente os mesmos ids.

## Status

Em `status.json`, cada id tem `status`, `roteiro`, `issue` e `ultima_evidencia`.

| Status | Significado |
|---|---|
| `verde` | critério verificado com a prova do item (aprovado pelo Dono ou confirmado no walk) |
| `vermelho` | verificado e não atende: regrediu, parcial ou não feito |
| `pendente` | há entrega, mas ainda sem verificação do critério |
| `adiado-com-OK` | o Dono concordou em adiar; a evidência cita onde ele disse |
| `desconhecido` | sem informação suficiente para classificar |

Item substituído usa o marcador extra `substituido` (ver AC-AUL-28); ele não entra na conta de aceite.

Estado inicial (2026-11-27), derivado do campo "Status conhecido" do rascunho: `regrediu`, `parcial` e `não feito` viram `vermelho`; `entregue` vira `pendente`, e `verde` só quando o texto registra aprovação do Dono ou confirmação do walk; `desconhecido`, `não confirmado`, `em andamento` e `fechada s/ PR` viram `desconhecido`. Nenhum item está como `adiado-com-OK`, pois o rascunho não registra esse OK. "Entregue (PR)" não significa que o Dono aprovou no aparelho.

## Inconsistências para o Dono decidir

- **AC-VID-05 contra AC-VID-07:** busto na Tela das Interações e corpo inteiro na apresentação 5g. Qual vale em cada tela?
- **Issues abertas que parecem superadas:**
  - #528 (Sarah só no fim) foi substituída pela #548;
  - #477 parece coberta pela #527;
  - #282 parece coberta pela #283 e pela #397;
  - #178 parece coberta pela #240;
  - #175 parece coberta pela #667.
  - Antes de fechá-las, é preciso conferir com ele.
- **Itens "fechada s/ PR"** (#238, #239, #266, #286, #287, #288, #308): falta conferir no código se de fato entraram pelas integrações #258 e #429.

