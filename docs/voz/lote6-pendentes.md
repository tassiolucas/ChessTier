# Voz da Sarah — pendentes do lote 6

| id | texto | onde fala | estado |
|---|---|---|---|
| PASSOS.intro_zero.1 | Aqui eu te ensino xadrez do zero, um passo de cada vez. Se você já sabe jogar, é só pular: faça um teste rápido e comece o jogo. | abertura de Primeiros passos ("Vamos do zero."), AC-TUT-12, AC-VOZ-19 (#949) | catálogo, `speak = true` e `SPOKEN_STRINGS` prontos no PR do #949 (128 caracteres, voz da Sarah). **Falta gerar e publicar o MP3** e levar o manifest para a fixture: `docs/voz/lote6-gerar-e-publicar.md` |

`PASSOS.intro.1` ("Oi, eu sou a Sarah! …") segue aposentada (`LessonVoiceRealManifestTest.retiredIds`): a Sarah só se apresenta no banner do submapa (`MAPA.intro.1`).
Sem o clipe a fala fica só em texto (a Sarah nunca cai no TTS, AC-VOZ-17).
