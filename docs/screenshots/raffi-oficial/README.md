# Raffi, arte oficial (AC-AUL-53)

Prints das telas que mostram o Raffi com o conjunto aprovado pelo Dono em 25/12/2026, gerados por `RaffiOficialScreenshotTest` (`./gradlew :composeApp:desktopTest --tests 'app.chesstier.gate.RaffiOficialScreenshotTest'`, saída em `composeApp/build/reports/raffi-oficial`).

Nome: `<tela>-<celular>-<orientação>-<tema>[-rolado].png`

- celular: `pequeno` (320x568) e `normal` (360x800); paisagem inverte os lados.
- `-rolado`: a tela rolada até o retrato do Raffi (Início, insígnia, elenco do Jogo livre), quando ele fica abaixo da dobra.
- Telas: `inicio`, `mapa` (lista de andares, sem retrato), `trilha-prova` (lista de lições e linha "Desafio do Raffi", sem retrato), `apresentacao-corpo-inteiro` (cena sem busto HD: usa `raffi_full_body`), `interacao-dia-da-prova` (busto HD), `licao`, `partida`, `insignia`, `insignia-detalhe` (Colecionáveis), `jogo-livre-elenco`.
