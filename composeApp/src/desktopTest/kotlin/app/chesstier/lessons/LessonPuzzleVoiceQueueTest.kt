package app.chesstier.lessons

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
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
     * O relógio da tela fica parado em 100 ms: a abertura ainda não terminou, e o tutor já tem de estar falando.
     * As posições curadas do andar 1 (AC-AUL-37) são só do jogador, sem lance do adversário; a prova usa a lição 1 do Raffi
     * (andar 2, "O garfo do cavalo"), cujas posições vêm do Lichess e começam com o lance do adversário.
     */
    @Test fun acVoz14_theNextPositionSpeaksBeforeTheOpponentMoveAnimationEnds() = runComposeUiTest {
        val raffi = TutorLessons.RAFFI
        val raffiStop = raffi.lessons.first { it.kind is LessonFormat.Puzzles }
        val engine = RecordingEngine()
        val facade = TrainingFacade(
            board = MockChessnutBoard(), random = Random(1),
            speech = SpeechQueue(engine),
            puzzleBankLoader = createPuzzleBankLoader(), lessonPacks = { readLessonPack(it) },
        )
        runBlocking { facade.initialize(); facade.completeFirstSteps(); facade.confirmDevMode() } // Dev Mode só abre o andar 2
        check(runBlocking { facade.startTrailPuzzle(raffiStop, raffi) })
        check(facade.puzzleRun.value?.lead != null) { "a posição precisa ter lance do adversário para provar a abertura" }
        mainClock.autoAdvance = false
        setContent { ChessTierTheme(night = false) { PaperBackground { LessonPuzzleScreen(facade, raffi, raffiStop) {} } } }
        mainClock.advanceTimeBy(100)
        val deadline = System.nanoTime() + 3_000_000_000L
        // #820: o Raffi não tem voz gravada, então fala só em texto (nunca TTS): o que prova a abertura é o balão dele na tela.
        while (facade.lessonShown.value == null && System.nanoTime() < deadline) { mainClock.advanceTimeBy(0); Thread.sleep(20) }
        assertTrue(facade.lessonShown.value != null, "com a abertura do adversário ainda rodando (100 ms de relógio), o tutor não mostrou nada")
        assertTrue(engine.said.isEmpty(), "tutor sem voz gravada não fala por TTS (#820): ${engine.said}")
        assertTrue(facade.lessonShown.value?.contains("O adversário jogou") != true, "o treino narrou o lance do adversário: ${facade.lessonShown.value}")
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

    /** Motor que, a cada fala pedida ao áudio, anota o texto e o balão que a tela da lição mostra (ou vai mostrar) naquele instante. */
    private class SyncEngine : SpeechEngine {
        lateinit var facade: TrainingFacade
        val pairs = CopyOnWriteArrayList<Pair<String, String?>>()
        override val available = true
        override fun speak(text: String, voice: VoiceSpec, onDone: () -> Unit) { pairs += text to facade.lessonShown.value; onDone() }
        override fun stop() {}
    }

    /**
     * AC-VOZ-05 (gate v6, rc-20261201b): o atalho `puzzle/<N>?solve=1&fala=longa` tocava a fala longa com o balão de OUTRA fala na tela
     * ("Muito bem…", o acerto), porque a tela da lição só mostra o texto que ela mesma pede. Regra: em toda transição, o balão é o texto
     * da fala em reprodução (legenda == áudio) e o texto da fala longa chega à tela.
     */
    @Test fun acVoz05_theLongDebugSpeechShowsItsOwnBalloonWhileItPlays() = runComposeUiTest {
        val engine = SyncEngine()
        val facade = TrainingFacade(
            board = MockChessnutBoard(), random = Random(1), writer = app.chesstier.ui.createDefaultCoachWriter(Random(1000)),
            speech = SpeechQueue(engine),
            puzzleBankLoader = createPuzzleBankLoader(), lessonPacks = { readLessonPack(it) },
        )
        engine.facade = facade
        runBlocking { facade.initialize(); facade.completeFirstSteps() }
        val pack = runBlocking { readLessonPack(Roster.all.first { it.id == trail.tutorId }.floor) }!!
        check(runBlocking { facade.startTrailPuzzle(stop, trail) })
        setContent { ChessTierTheme(night = false) { PaperBackground { LessonPuzzleScreen(facade, trail, stop) {} } } }
        val scope = CoroutineScope(Dispatchers.Default)
        scope.launch { facade.playDebugPuzzleLongSpeech() }
        val sol = pack.positions.first { it.id == facade.puzzleRun.value!!.puzzleId }.solution
        var ply = 0
        while (facade.puzzleRun.value?.solved == false) { runBlocking { facade.puzzleMove(sol[ply]) }; ply += 2 }
        // Relógio real (o de parede): se o defeito voltar, o teste reprova em vez de ficar esperando a tela que nunca vem.
        val deadline = System.nanoTime() + 30_000_000_000L
        fun onScreen() = onAllNodesWithText("Dama cedo vira alvo", substring = true).fetchSemanticsNodes().isNotEmpty()
        while (!(engine.pairs.any { it.first.startsWith("Dama cedo vira alvo") } && onScreen()) && System.nanoTime() < deadline) { waitForIdle(); Thread.sleep(50) }
        assertTrue(engine.pairs.any { it.first.startsWith("Dama cedo vira alvo") }, "a fala longa não foi pedida ao áudio: ${engine.pairs}")
        assertTrue(onScreen(), "a fala longa tocou (${engine.pairs.map { it.first.take(20) to it.second?.take(20) }}) mas o balão dela nunca apareceu na tela")
        scope.coroutineContext[kotlinx.coroutines.Job]?.cancel()
        // balão null = fala do coach da partida (boas-vindas do perfil novo), anterior ao balão da lição: fora desta regra.
        val out = engine.pairs.filter { it.second != null && it.first != it.second }
        assertTrue(out.isEmpty(), "balão diferente da fala em reprodução (fala to balão): $out")
    }
}
