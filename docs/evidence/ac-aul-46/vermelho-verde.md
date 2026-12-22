# AC-AUL-46, AC-TRE-29/30, AC-ACA-20 (#974, #975, #976): prova vermelho / verde

Comando: `./gradlew :shared:jvmTest --tests 'app.chesstier.lessons.LessonsGateTest' --tests 'app.chesstier.academy.tactics.DailyPuzzleEloTest' --tests 'app.chesstier.EngagementFacadeTest' --tests 'app.chesstier.engagement.FloorStepTargetTest' --offline`

Vermelho (sem a correção: `lessonsGate` devolvia null e `DailyPuzzle.pickForElo` ignorava o Elo, ou seja, o comportamento antigo): 20 testes, 7 falharam:
- EngagementFacadeTest: AC-AUL-46 the first way into the lessons from Inicio is Sarah video, the second goes straight to the lesson
- DailyPuzzleEloTest: AC-TRE-29 Elo 0 never gets a puzzle above the beginner band
- DailyPuzzleEloTest: AC-TRE-29 the band follows the Elo, plus a margin
- DailyPuzzleEloTest: AC-TRE-29 a puzzle already solved never comes back
- DailyPuzzleEloTest: AC-TRE-29 a stronger player gets harder puzzles than a beginner
- LessonsGateTest: AC-AUL-46 a floor tutor not presented opens its banner
- LessonsGateTest: AC-AUL-46 Sarah not presented opens her opening video first

Verde (com a correção): mesmos comandos, BUILD SUCCESSFUL, 0 falhas. Passavam nos dois estados (travam o que já era verdade): AC-TRE-30 (2 passos e meta), AC-TRE-29 determinismo, `tankElo` 0, `floorStepLesson`.
