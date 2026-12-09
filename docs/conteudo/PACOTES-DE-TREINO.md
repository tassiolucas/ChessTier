# Pacotes de treino: como escrever, validar e publicar

Issue #446 (épico #442). Cada pacote é um JSON de esquema 1 em `composeApp/src/commonMain/composeResources/files/training/<trilha>/<id>.json` (trilhas `openings`, `middlegame`, `endgames`). O app embarca esses arquivos e baixa as versões novas do R2 (`v1/training/<trilha>/<id>.json`, listadas em `assets.json` com sha256 e versão).

As fichas de abertura da Academia já foram migradas para esse formato, com o porquê em cada lance do aluno (PRs #452, #457, #460, #465; meio-jogo e finais em #454, #468, #469).

## Formato

`schema`, `id`, `title`, `phase` (`opening`, `middlegame`, `endgame`), `eloMin`, `eloMax`, `side` (`white`/`black`), `eco` (só abertura, `A00`..`E99`), `intro` (`why`, `plan`) e `lines`. Cada linha tem `id`, `name`, `startFen` opcional e `moves`. Cada lance tem `san` (notação inglesa: `Nf3`, `O-O`) e, nos lances do aluno, `why`, `plan` e `tags`; `reply` é opcional.

## O que a ferramenta confere

`python3 tools/training-pack/training_pack.py validate <pacote.json>` (só Python 3, sem dependência):

1. **Estrutura:** campos obrigatórios, `id` em minúsculas com hífen, faixa de Elo, `eco`, ids de linha únicos.
2. **Legalidade:** o `startFen` é uma posição válida; todo `san` é um lance legal, jogado em ordem a partir dela (xeque, cravada, roque, en passant e promoção incluídos).
3. **Porquê:** todo lance do aluno tem `why` (frase de 20 caracteres ou mais, terminada em `.`, `!` ou `?`), `plan` e ao menos uma etiqueta em `tags`.
4. **pt-BR** (`tools/training-pack/ptbr_check.py`), em título, introdução, nomes, `why`, `plan`, `reply` e etiquetas:
   - voz neutra da Academia: sem personagem nem primeira pessoa (`eu`, `me`, `nós`, `vou`, `vamos`, `Sarah`...);
   - registro do app: sem `pra`, `pro`, `cê`, `né`, `tá`, `vamo` (as regras do `TutorLinesTest` e dos guias de tom em `docs/coach/`);
   - tom do guia: nunca humilha (`idiota`, `burro`, `ridículo`...);
   - notação inglesa de peça no texto (`Nf3`, `Qxd5`) e marcadores (`TODO`, `lorem`, `xxx`);
   - ortografia básica, sem dicionário: acento faltando em palavras comuns (`voce`, `nao`, `posicao`), espaço duplicado ou antes da pontuação, falta de espaço depois dela, palavra repetida, frase começando em minúscula.

O teste `ShippedPacksTest` roda isso em todos os pacotes embarcados, em paralelo ao gate Kotlin `TrainingPackCheck` no CI. A checagem de ortografia só pega o que é certamente errado; a revisão do Tássio por amostra continua valendo para o conteúdo (a verdade do porquê é conferida pelo `PackClaimCheck`).

## Publicar (roda no host)

A devbox só gera e valida o pacote. O upload usa o mesmo cliente e as mesmas variáveis do `publish_pack.py` da voz, lidas do secret store do host (nunca vão para o repositório nem para o terminal): `R2_ACCOUNT_ID`, `R2_ACCESS_KEY_ID`, `R2_SECRET_ACCESS_KEY`, `R2_BUCKET_CONTENT`.

```bash
# devbox: valida e mostra sha256, versão e a entrada do assets.json (não toca a rede)
python3 tools/training-pack/training_pack.py validate composeApp/src/commonMain/composeResources/files/training/openings/<id>.json
python3 tools/training-pack/training_pack.py publish   composeApp/src/commonMain/composeResources/files/training/openings/<id>.json

# host (variáveis R2_* no ambiente): envia o pacote e, por último, o assets.json
python3 tools/training-pack/training_pack.py publish <pacote.json> --execute
```

O `--execute` não envia nada se o R2 já está igual, e falha sem alterar nada se o `assets.json` remoto não existe ou não é legível.
