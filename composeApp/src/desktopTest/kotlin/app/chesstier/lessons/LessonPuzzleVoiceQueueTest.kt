package app.chesstier.lessons

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runComposeUiTest
import app.chesstier.TrainingFacade
import app.chesstier.board.MockChessnutBoard
import app.chesstier.journey.Roster
import app.chesstier.speech.SpeechQueue
import app.chesstier.speech.VoiceCoverage
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.createPuzzleBankLoader
import app.chesstier.ui.lessons.LessonPuzzleScreen
import app.chesstier.ui.readLessonPack
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

/**
 * Todo balão da Sarah passa pela fila única de voz (#650): percorre a lição de quebra-cabeça 1 (abertura, lance do
 * adversário, dica, erro, acerto, próxima posição) e exige que cada balão que chegou à tela tenha um registro na cobertura
 * (com áudio, ou "sem áudio" = miss). O motor padrão não tem voz: todos os balões entram como "sem áudio".
 */
@OptIn(ExperimentalTestApi::class)
class LessonPuzzleVoiceQueueTest {
    private val trail = TutorLessons.SARAH
    private val stop = trail.lessons.first { it.kind is LessonFormat.Puzzles }

    @Test fun everyBalloonOfPuzzleLesson1GoesThroughTheQueue() = runComposeUiTest {
        val log = CopyOnWriteArrayList<String>()
        val facade = TrainingFacade(
            board = MockChessnutBoard(), random = Random(1),
            speech = SpeechQueue(coverage = VoiceCoverage { log += it }),
            puzzleBankLoader = createPuzzleBankLoader(), lessonPacks = { readLessonPack(it) },
        )
        runBlocking { facade.initialize(); facade.completeFirstSteps() }
        val shown = CopyOnWriteArrayList<String>()
        val scope = CoroutineScope(Dispatchers.Default)
        scope.launch { facade.lessonShown.collect { if (it != null) shown += it } }
        val pack = runBlocking { readLessonPack(Roster.all.first { it.id == trail.tutorId }.floor) }!!
        val total = (stop.kind as LessonFormat.Puzzles).positions
        check(runBlocking { facade.startTrailPuzzle(stop, trail) })
        setContent { ChessTierTheme(night = false) { PaperBackground { LessonPuzzleScreen(facade, trail, stop) {} } } }

        repeat(total) { i ->
            waitUntil(timeoutMillis = 10_000) { facade.puzzleRun.value?.let { it.solved.not() } == true && shown.isNotEmpty() }
            runBlocking { facade.puzzleHintOnTable() } // dica na mesa (balão de estado)
            Thread.sleep(300)
            runBlocking { facade.puzzleMove("a1a1") } // lance errado (balão de ajuda)
            Thread.sleep(300)
            val sol = pack.positions.first { it.id == facade.puzzleRun.value!!.puzzleId }.solution
            var ply = 0
            while (facade.puzzleRun.value?.solved == false) { runBlocking { facade.puzzleMove(sol[ply]) }; ply += 2 }
            Thread.sleep(500)
            if (i + 1 < total) { runBlocking { facade.endPuzzle() }; check(runBlocking { facade.startTrailPuzzle(stop, trail) }) }
        }
        waitForIdle()
        Thread.sleep(500)
        scope.coroutineContext[kotlinx.coroutines.Job]?.cancel()

        val balloons = shown.distinct()
        assertTrue(balloons.size >= 3 && balloons.any { it.startsWith("O adversário jogou") }, "a lição mostrou balões (inclusive o de estado): $balloons")
        val missing = balloons.filter { b -> log.none { it.startsWith("balão sarah") && it.contains("[" + b.take(40).trim()) } }
        assertTrue(missing.isEmpty(), "balões sem passar pela fila: $missing\nlog: $log")
    }
}
