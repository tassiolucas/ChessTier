# #528 — Tutor Tássio (professor inicial do andar 1)

**Status das falas: provisórias, para revisão do UX Writer.** Reaproveitam as falas didáticas das aulas, sem "eu sou a Sarah" nem gatos, em voz neutra e calma.

## Quem fala em cada tela do andar 1

| Tela | Fala | Retrato |
|---|---|---|
| Início · card "Andar 1 · Rua dos Gatos" | Tássio (progresso "Aula N de 15") | Tutor Tássio, vazio |
| Tela das Interações de entrada do andar | Tutor Tássio | Tutor Tássio, vazio |
| Primeiros passos (aula 1) e teste "Já sei jogar" | Tutor Tássio | Tutor Tássio, vazio |
| Lista de aulas (nota) e aulas/desafios | Tutor Tássio | Tutor Tássio, vazio |
| Dia da prova (15 aulas feitas) e Interações da prova | **Sarah** | Sarah |

Regra no código: `FloorOneGuide.speaker(examDay)` (`shared/.../lessons/FloorOneGuide.kt`).
Fora do escopo: vídeo de apresentação (decisão pendente com o Tássio).

## Trocar a foto
Adicionar `composeApp/src/commonMain/composeResources/drawable/portrait_tutor_tassio.webp`. Nada de código muda: `characterPortraitArt(id)` procura `portrait_<id>` (traço vira `_`). Sem o arquivo, o retrato é o quadro tracejado vazio do DS (`CharacterPortrait`).

## Onde estão as falas para revisar (`composeApp/src/commonMain/composeResources/values/strings.xml`)
- `tutor_tassio_title`, `intro_greeting_tutor_tassio` (entrada do andar)
- `lesson_note_tutor_tassio` (lista de aulas)
- `fs_intro_speech` e todas as `fs_*_speech*` (Primeiros passos, teste)
- `lesson_sarah_stop_1..15` (subtítulos das aulas; ainda com nome de chave "sarah")
