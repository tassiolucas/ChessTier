package app.chesstier.lessons

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runComposeUiTest
import app.chesstier.TrainingFacade
import app.chesstier.board.MockChessnutBoard
import app.chesstier.journey.Roster
import app.chesstier.speech.AudioState
import app.chesstier.speech.NoopSpeechEngine
import app.chesstier.speech.SpeechEngine
import app.chesstier.speech.SpeechQueue
import app.chesstier.speech.VoiceSpec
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

    /** Motor de pacote lento: todo áudio está "a caminho" e chega depois de [delayMs]; sem alcance de rede, nunca ([arrives] false). */
    private class SlowPackEngine(private val delayMs: Long, private val arrives: Boolean) : SpeechEngine {
        override val available = true
        override fun speak(text: String, voice: VoiceSpec, onDone: () -> Unit) = onDone()
        override fun stop() {}
        override fun audioState(text: String, ids: List<String>, owner: String?) = AudioState.PENDING
        override suspend fun awaitAudio(text: String, ids: List<String>, owner: String?): Boolean {
            kotlinx.coroutines.delay(delayMs)
            return arrives
        }
    }

    @Test fun everyBalloonOfPuzzleLesson1GoesThroughTheQueue() = lessonRun(NoopSpeechEngine)

    /** #658: com o pacote ainda baixando (áudio a caminho), abertura e acerto também passam pela fila e entram na cobertura. */
    @Test fun everyBalloonGoesThroughTheQueueWhileTheAudioIsOnItsWay() = lessonRun(SlowPackEngine(delayMs = 400, arrives = true))

    @Test fun everyBalloonGoesThroughTheQueueWhenTheAudioNeverComes() = lessonRun(SlowPackEngine(delayMs = 100, arrives = false))

    /** Motor que anota o instante (relógio real) de cada fala pedida ao áudio. */
    private class RecordingEngine : SpeechEngine {
        override val available = true
        val said = CopyOnWriteArrayList<String>()
        override fun speak(text: String, voice: VoiceSpec, onDone: () -> Unit) { said += text; onDone() }
        override fun stop() {}
    }

    /**
     * AC-VOZ-14.2 / AC-VOZ-05 (#754, QA 30/11): a posição nova com lance do adversário começa a falar na hora (até 300 ms),
     * sem esperar a animação do lance do adversário (450 ms + deslize + 350 ms), e sem narrar o lance (AC-TRE-17).
     * O relógio da tela fica parado em 100 ms: a abertura ainda não terminou, e a Sarah já tem de estar falando.
     */
    @Test fun acVoz14_theNextPositionSpeaksBeforeTheOpponentMoveAnimationEnds() = runComposeUiTest {
        val engine = RecordingEngine()
        val facade = TrainingFacade(
            board = MockChessnutBoard(), random = Random(1),
            speech = SpeechQueue(engine),
            puzzleBankLoader = createPuzzleBankLoader(), lessonPacks = { readLessonPack(it) },
        )
        runBlocking { facade.initialize(); facade.completeFirstSteps() }
        check(runBlocking { facade.startTrailPuzzle(stop, trail) })
        check(facade.puzzleRun.value?.lead != null) { "a posição precisa ter lance do adversário para provar a abertura" }
        mainClock.autoAdvance = false
        setContent { ChessTierTheme(night = false) { PaperBackground { LessonPuzzleScreen(facade, trail, stop) {} } } }
        mainClock.advanceTimeBy(100)
        val deadline = System.nanoTime() + 3_000_000_000L
        while (engine.said.isEmpty() && System.nanoTime() < deadline) { mainClock.advanceTimeBy(0); Thread.sleep(20) }
        assertTrue(engine.said.isNotEmpty(), "com a abertura do adversário ainda rodando (100 ms de relógio), a Sarah não falou nada")
        assertTrue(engine.said.none { it.contains("O adversário jogou") }, "o treino narrou o lance do adversário: ${engine.said}")
    }

    private fun lessonRun(engine: SpeechEngine) = runComposeUiTest {
        val log = CopyOnWriteArrayList<String>()
        val facade = TrainingFacade(
            board = MockChessnutBoard(), random = Random(1),
            speech = SpeechQueue(engine, coverage = VoiceCoverage { log += it }),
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
        assertTrue(balloons.size >= 2, "a lição mostrou balões (inclusive o de estado): $balloons")
        // AC-TRE-17 (#753): no treino o balão nunca narra o lance do adversário, nem em texto nem em voz.
        assertTrue(balloons.none { it.startsWith("O adversário jogou") }, "o treino narrou o lance do adversário: $balloons")
        assertTrue(log.none { it.contains("O adversário jogou") }, "o rastreio ChessTier/Voice tem a narração do adversário no treino: $log")
        val missing = balloons.filter { b -> log.none { it.startsWith("balão sarah") && it.contains("[" + b.take(40).trim()) } }
        assertTrue(missing.isEmpty(), "balões sem passar pela fila: $missing\nlog: $log")
    }
}
