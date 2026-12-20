# Falas novas dos desafios de Primeiros passos (AC-AUL-44, #956)

**Para o Tássio revisar antes de qualquer áudio.** Nenhum crédito do ElevenLabs foi gasto: as 36 falas abaixo estão só nas strings (`fs_challenge_line_*` em `values/strings.xml`) e aparecem em texto (sem áudio a Sarah fica em texto, nunca no TTS do aparelho). Elas **não** estão no catálogo de voz (`pt-BR.json`) de propósito: o `VoiceGateInvariantsTest` exige clipe no pacote para toda fala do catálogo.

- Total: 36 falas, 2477 caracteres falados (mais a tag de emoção de cada uma na hora de gerar).
- Os ids da tabela são os propostos para o catálogo. Os ids antigos (`PASSOS.desafio_torre.1` ... `PASSOS.desafio_peao.1`, `PASSOS.desafio_dica.1`, `PASSOS.desafio_fim.1`) seguem no catálogo com o áudio que já existe, mas nenhuma tela os usa mais.
- Tom conferido com `docs/coach/sarah-guia-de-tom.md`: 40 a 110 caracteres, no máximo dois períodos e uma exclamação, sem algarismo, sem casa, sem gíria.
- Depois da revisão: gerar só estes 36 com a voz da Sarah (a tag da tabela vira a emoção), publicar no pacote de voz e, no mesmo PR, pôr as falas no `pt-BR.json` com estes ids, trocar `fs_challenge_line_*` por nomes `*_speech` e mapeá-los no `SarahVoiceCoverageTest`.

| id | momento | peça | tag / expressão | fala |
|---|---|---|---|---|
| `PASSOS.desafio_abre_torre.1` | abertura | torre | playful / challenging | Agora a torre é sua. Ela corre reto, sem curva: ache o caminho das estrelas. |
| `PASSOS.desafio_dica_torre.1` | dica | torre | calm / thinking | Olhe a casa marcada: a torre chega nela em linha reta, pela coluna ou pela fileira. |
| `PASSOS.desafio_fim_torre.1` | acerto | torre | happy / celebrating | Isso! A torre varreu o tabuleiro em linha reta e pegou tudo. |
| `PASSOS.desafio_fim_torre.2` | acerto | torre | happy / celebrating | Todas as estrelas com a torre. Reto e firme, do jeito dela. |
| `PASSOS.desafio_erro_torre.1` | erro (casa que a peça não alcança) | torre | calm / worried | A torre não faz curva. Ela só anda reto, na coluna ou na fileira. |
| `PASSOS.desafio_erro_torre.2` | erro (casa que a peça não alcança) | torre | calm / worried | Daí a torre não chega. As casas acesas estão todas em linha reta. |
| `PASSOS.desafio_abre_bispo.1` | abertura | bispo | playful / challenging | O bispo entra em campo. Ele vive de diagonais, então pense em zigue-zague para alcançar tudo. |
| `PASSOS.desafio_dica_bispo.1` | dica | bispo | calm / thinking | A casa marcada está numa diagonal do bispo. Siga a linha torta até onde der. |
| `PASSOS.desafio_fim_bispo.1` | acerto | bispo | happy / celebrating | Muito bem! O bispo cortou as diagonais e nunca saiu da própria cor. |
| `PASSOS.desafio_fim_bispo.2` | acerto | bispo | happy / celebrating | Estrelas na diagonal, todas suas. Você já pensa como um bispo. |
| `PASSOS.desafio_erro_bispo.1` | erro (casa que a peça não alcança) | bispo | calm / worried | O bispo não anda reto, só na diagonal. As casas acesas mostram o caminho. |
| `PASSOS.desafio_erro_bispo.2` | erro (casa que a peça não alcança) | bispo | calm / worried | Daí o bispo não passa: falta uma diagonal ligando as duas casas. |
| `PASSOS.desafio_abre_dama.1` | abertura | dama | playful / challenging | Hora da dama. Com ela todos os caminhos estão abertos, só falta escolher o mais curto. |
| `PASSOS.desafio_dica_dama.1` | dica | dama | calm / thinking | A dama alcança a casa marcada reta ou na diagonal. Qual jeito gasta menos lances? |
| `PASSOS.desafio_fim_dama.1` | acerto | dama | happy / celebrating | A dama passeou pelo tabuleiro inteiro. Poder de sobra, e você usou bem! |
| `PASSOS.desafio_fim_dama.2` | acerto | dama | happy / celebrating | Boa. Reta ou torta, a dama foi aonde você mandou. |
| `PASSOS.desafio_erro_dama.1` | erro (casa que a peça não alcança) | dama | calm / worried | Nem a dama chega aí! Ela anda reto ou na diagonal, nunca em L. |
| `PASSOS.desafio_erro_dama.2` | erro (casa que a peça não alcança) | dama | calm / worried | Esse caminho não é de linha nem de diagonal. Tente uma casa acesa. |
| `PASSOS.desafio_abre_cavalo.1` | abertura | cavalo | playful / challenging | Vez do cavalo. Nada de linha reta aqui: pense em saltos em L, um de cada vez. |
| `PASSOS.desafio_dica_cavalo.1` | dica | cavalo | calm / thinking | Conte em L até a casa marcada: duas casas para um lado e uma para o outro. |
| `PASSOS.desafio_fim_cavalo.1` | acerto | cavalo | happy / celebrating | Esses saltos em L deram trabalho, e você acertou todos. Bonito, esse cavalo! |
| `PASSOS.desafio_fim_cavalo.2` | acerto | cavalo | happy / celebrating | O cavalo pulou até o fim e nada o atrapalhou no caminho. |
| `PASSOS.desafio_erro_cavalo.1` | erro (casa que a peça não alcança) | cavalo | calm / worried | O cavalo só salta em L: duas casas numa direção e uma para o lado. |
| `PASSOS.desafio_erro_cavalo.2` | erro (casa que a peça não alcança) | cavalo | calm / worried | Esse salto não forma um L. Conte de novo: duas casas, depois uma de lado. |
| `PASSOS.desafio_abre_rei.1` | abertura | rei | playful / challenging | É a vez do rei. Ele só dá um passo, então ande com calma e sem pressa de chegar. |
| `PASSOS.desafio_dica_rei.1` | dica | rei | calm / thinking | Olhe a casa marcada e vá se aproximando, uma casa por vez. O rei não tem pressa. |
| `PASSOS.desafio_fim_rei.1` | acerto | rei | happy / celebrating | O rei chegou lá, passo a passo. Devagar, mas sem deixar estrela nenhuma. |
| `PASSOS.desafio_fim_rei.2` | acerto | rei | happy / celebrating | Missão cumprida, majestade. Um passo de cada vez resolve. |
| `PASSOS.desafio_erro_rei.1` | erro (casa que a peça não alcança) | rei | calm / worried | O rei só dá um passo por vez. Essa casa está longe demais para ele. |
| `PASSOS.desafio_erro_rei.2` | erro (casa que a peça não alcança) | rei | calm / worried | Calma, o rei não corre. Uma casa vizinha de cada vez. |
| `PASSOS.desafio_abre_peao.1` | abertura | peao | playful / challenging | Para o peão só existe um sentido: para a frente. Vamos ver até onde ele sobe. |
| `PASSOS.desafio_dica_peao.1` | dica | peao | calm / thinking | O peão só sobe: a casa marcada está bem na frente dele. Duas casas só no primeiro passo. |
| `PASSOS.desafio_fim_peao.1` | acerto | peao | happy / celebrating | O peão subiu até o fim da coluna. Pequeno, mas firme! |
| `PASSOS.desafio_fim_peao.2` | acerto | peao | happy / celebrating | Sempre para a frente: foi assim que o peão pegou todas. |
| `PASSOS.desafio_erro_peao.1` | erro (casa que a peça não alcança) | peao | calm / worried | O peão não anda de lado nem para trás. Só para a frente. |
| `PASSOS.desafio_erro_peao.2` | erro (casa que a peça não alcança) | peao | calm / worried | Esse caminho não existe para o peão: ele sobe, e nada mais. |
