# Voz da Sarah — pendentes do lote 6 (sem áudio gerado)

| id sugerido | texto | onde fala | observação |
|---|---|---|---|
| PASSOS.intro_zero.1 | Aqui eu te ensino xadrez do zero, um passo de cada vez. Se você já sabe jogar, é só pular: faça um teste rápido e comece o jogo. | abertura de Primeiros passos ("Vamos do zero."), AC-TUT-12 | **fala nova a gravar** (voz B, 128 caracteres). Substitui `PASSOS.intro.1` ("Oi, eu sou a Sarah! Você não precisa saber nada de xadrez…"), aposentada em `LessonVoiceRealManifestTest.retiredIds`: a Sarah só se apresenta no banner do submapa (`MAPA.intro.1`). Texto em `strings.xml` (`fs_intro_zero_text`); a tela mostra só o texto (`SarahSays(..., speak = false)`). Com o MP3: entra em `pt-BR.json` com esse id, `speak` volta a `true` e a chave de `SarahVoiceCoverageTest.SPOKEN_STRINGS` é criada |

Até o MP3 entrar, a fala fica só em texto (a Sarah nunca cai no TTS, #643).
