# Syzygy tablebase offline (#305, fase 2)

Decisão do Gestor: as tabelas **não** vão no APK; baixam sob demanda por pacote (KRvK, KQvK, KRvKR…) do R2, como os pacotes do tutor (`AssetStore`, PR #314).

## Fathom via JNI ou porta Kotlin?
Porta Kotlin em `shared/commonMain` (`app.chesstier.endgame.syzygy`). Motivos: o devbox não tem NDK nem compilador C (JNI não seria verificável aqui); a porta roda igual em Android, iOS e JVM (sem cinterop por plataforma); o formato WDL é pequeno de portar (cabeçalho, tabela de pares, índice de posição). O que o Fathom (MIT) tem a mais (DTZ, tabelas com peões, en passant) fica para depois.

## Feito nesta fatia
- `SyzygyProber` (`EndgameOracle`): sonda WDL local, com busca de capturas (as tabelas não guardam o valor de posições com captura disponível).
- `TablebaseFiles` (porta) e `DirectoryTablebaseFiles` (jvm): carrega `.rtbw` de uma pasta.
- Suporte: sem peões, material com ≥3 peças distintas (reis contam): KRvK, KQvK, KBvK…, KRvKR, KQvKR…
- Teste: 96 posições com veredito do Lichess, contra tabelas reais (fixtures em `jvmTest/resources/syzygy`).

## Fica para depois
Peões (KPvK, KRPvKR), peças repetidas (KRRvK), 5 peças, DTZ, publicar os pacotes no R2 e baixá-los pelo `AssetStore`, ligar o `SyzygyProber` ao `defaultEndgameOracle` (offline) e à escolha da defesa perfeita.
