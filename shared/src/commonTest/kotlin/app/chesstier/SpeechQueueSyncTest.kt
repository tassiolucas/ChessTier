package app.chesstier

import app.chesstier.speech.AudioState
import app.chesstier.speech.SpeechEngine
import app.chesstier.speech.SpeechQueue
import app.chesstier.speech.VoiceCoverage
import app.chesstier.speech.VoiceSpec
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * #650: fila única de fala por tela, com relógio virtual: o balão novo corta o áudio, nenhum áudio velho toca depois,
 * e o balão só aparece com o áudio pronto (espera curta; sem áudio, texto sem voz).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SpeechQueueSyncTest {
    /** Motor de pacote falso: cada fala tem um estado e, se a caminho, chega depois de [arrivesAt] ms virtuais. */
    private class PackEngine(private val scope: TestScope) : SpeechEngine {
        override val available = true
        val events = mutableListOf<String>()
        val states = mutableMapOf<String, AudioState>()
        val arrivesAt = mutableMapOf<String, Long>()
        private var done: (() -> Unit)? = null

        override fun audioState(text: String, ids: List<String>, owner: String?) = states[text] ?: AudioState.NONE

        override suspend fun awaitAudio(text: String, ids: List<String>, owner: String?): Boolean {
            val at = arrivesAt[text] ?: return false
            kotlinx.coroutines.delay((at - scope.testScheduler.currentTime).coerceAtLeast(0))
            return true
        }

        override fun speak(text: String, voice: VoiceSpec, onDone: () -> Unit) {
            events += "play@${scope.testScheduler.currentTime}:$text"
            done = onDone
        }

        override fun stop() {
            events += "stop@${scope.testScheduler.currentTime}"
            done = null
        }

        fun finish() = done?.also { done = null }?.invoke()
    }

    private fun TestScope.setup(waitMs: Long = 1_200, log: MutableList<String> = mutableListOf()): Triple<PackEngine, SpeechQueue, MutableList<String>> {
        val engine = PackEngine(this)
        return Triple(engine, SpeechQueue(engine, backgroundScope, waitMs, VoiceCoverage { log += it }), log)
    }

    @Test
    fun readyAudioShowsTheBalloonAndStartsTheVoiceTogether() = runTest {
        val (engine, q, _) = setup()
        engine.states["Oi"] = AudioState.READY
        val shown = mutableListOf<String>()
        q.speak("Oi") { shown += "Oi@${testScheduler.currentTime}" }
        assertEquals(listOf("Oi@0"), shown, "no wait when the audio is ready")
        runCurrent()
        assertEquals(listOf("play@0:Oi"), engine.events)
    }

    @Test
    fun balloonWaitsForItsAudioAndAppearsWithIt() = runTest {
        val (engine, q, _) = setup()
        engine.states["Bem-vindo"] = AudioState.PENDING
        engine.arrivesAt["Bem-vindo"] = 400
        val shown = mutableListOf<Long>()
        q.speak("Bem-vindo") { shown += testScheduler.currentTime }
        runCurrent()
        assertTrue(shown.isEmpty(), "the balloon does not appear before its audio")
        advanceTimeBy(399); runCurrent()
        assertTrue(shown.isEmpty())
        advanceTimeBy(1); runCurrent()
        assertEquals(listOf(400L), shown)
        assertEquals(listOf("play@400:Bem-vindo"), engine.events, "the voice starts at the same virtual instant as the balloon")
    }

    @Test
    fun audioThatNeverComesLeavesTheTextWithoutVoiceAndCountsAsMiss() = runTest {
        val (engine, q, log) = setup(waitMs = 1_200)
        engine.states["Sem áudio"] = AudioState.PENDING
        engine.arrivesAt["Sem áudio"] = 600_000
        val shown = mutableListOf<Long>()
        q.speak("Sem áudio", owner = "sarah") { shown += testScheduler.currentTime }
        advanceTimeBy(1_199); runCurrent()
        assertTrue(shown.isEmpty())
        advanceTimeBy(1); runCurrent()
        assertEquals(listOf(1_200L), shown)
        advanceTimeBy(SpeechQueue.LATE_WAIT_MS); runCurrent()
        assertTrue(engine.events.none { it.startsWith("play") })
        assertFalse(q.speaking.value)
        q.endSession("teste")
        runCurrent()
        assertTrue(log.any { it.contains("sarah 0/1") }, log.toString())
    }

    @Test
    fun audioThatArrivesAfterTheShortWaitStillPlaysWhileTheBalloonIsOnScreen() = runTest {
        val (engine, q, log) = setup(waitMs = 1_200)
        engine.states["Tarde"] = AudioState.PENDING
        engine.arrivesAt["Tarde"] = 4_000
        val shown = mutableListOf<Long>()
        q.speak("Tarde", listOf("MEMORIA.novo.1"), "sarah") { shown += testScheduler.currentTime }
        advanceTimeBy(1_200); runCurrent()
        assertEquals(listOf(1_200L), shown, "the text appears after the short wait, without voice")
        assertTrue(engine.events.isEmpty())
        advanceTimeBy(2_800); runCurrent()
        assertEquals(listOf("play@4000:Tarde"), engine.events, "late audio is not discarded: it plays from its arrival")
        assertEquals(listOf(1_200L), shown, "the balloon is not shown twice")
        q.endSession("teste"); runCurrent()
        assertTrue(log.any { it.contains("sarah 1/1") }, "counted once, with audio: $log")
    }

    @Test
    fun lateAudioOfABalloonThatWasReplacedNeverPlays() = runTest {
        val (engine, q, log) = setup(waitMs = 1_200)
        engine.states["Velha"] = AudioState.PENDING
        engine.arrivesAt["Velha"] = 5_000
        engine.states["Nova"] = AudioState.NONE
        q.speak("Velha", owner = "sarah"); runCurrent()
        advanceTimeBy(2_000); runCurrent()
        q.speak("Nova", owner = "sarah"); runCurrent()
        advanceTimeBy(10_000); runCurrent()
        assertTrue(engine.events.none { it.contains("Velha") }, engine.events.toString())
        q.endSession("teste"); runCurrent()
        assertTrue(log.any { it.contains("sarah 0/2") }, log.toString())
    }

    @Test
    fun aNewBalloonCutsTheAudioWaitingAndPlayingAndNoOldAudioPlaysLater() = runTest {
        val (engine, q, _) = setup()
        engine.states["A"] = AudioState.READY
        engine.states["B"] = AudioState.PENDING
        engine.arrivesAt["B"] = 500
        engine.states["C"] = AudioState.READY
        val shown = mutableListOf<String>()
        q.speak("A") { shown += "A" }
        runCurrent()
        advanceTimeBy(100)
        q.speak("B") { shown += "B" } // A is still playing: it is cut now, while B's audio is on its way
        runCurrent()
        assertEquals(listOf("play@0:A", "stop@100"), engine.events)
        advanceTimeBy(100) // before B arrives, the player moves on to C
        q.speak("C") { shown += "C" }
        runCurrent()
        advanceTimeBy(10_000); runCurrent()
        assertEquals(listOf("A", "C"), shown, "B never appeared: it was replaced before its audio came")
        assertEquals(listOf("play@0:A", "stop@100", "play@200:C"), engine.events)
    }

    @Test
    fun speechesPlayInTheOrderTheBalloonsAppear() = runTest {
        val (engine, q, _) = setup()
        val order = mutableListOf<String>()
        for (t in listOf("1", "2", "3")) {
            engine.states[t] = AudioState.PENDING
            engine.arrivesAt[t] = testScheduler.currentTime + 300
            q.speak(t) { order += t }
            runCurrent()
            advanceTimeBy(300); runCurrent()
            engine.finish()
            runCurrent()
        }
        assertEquals(listOf("1", "2", "3"), order)
        assertEquals(listOf("play@300:1", "play@600:2", "play@900:3"), engine.events)
    }

    @Test
    fun muteShowsTheBalloonAtOnceWithoutWaitingOrVoice() = runTest {
        val (engine, q, _) = setup()
        engine.states["X"] = AudioState.PENDING
        engine.arrivesAt["X"] = 800
        q.setMuted(true)
        val shown = mutableListOf<Long>()
        q.speak("X") { shown += testScheduler.currentTime }
        assertEquals(listOf(0L), shown)
        advanceTimeBy(2_000); runCurrent()
        assertTrue(engine.events.none { it.startsWith("play") })
    }

    @Test
    fun stopShowsTheBalloonThatWasWaitingAsTextInsteadOfLosingIt() = runTest {
        val (engine, q, log) = setup()
        engine.states["Y"] = AudioState.PENDING
        engine.arrivesAt["Y"] = 500
        val shown = mutableListOf<Long>()
        q.speak("Y", owner = "sarah") { shown += testScheduler.currentTime }
        runCurrent()
        q.stop()
        advanceTimeBy(2_000); runCurrent()
        assertEquals(listOf(0L), shown, "never an invisible balloon")
        assertTrue(engine.events.none { it.startsWith("play") })
        assertTrue(log.any { it.contains("sarah sem áudio") }, log.toString())
    }

    @Test
    fun awaitIdleAlsoWaitsForTheBalloonStillWaitingForAudio() = runTest {
        val (engine, q, _) = setup()
        engine.states["Z"] = AudioState.PENDING
        engine.arrivesAt["Z"] = 300
        q.speak("Z")
        runCurrent()
        val idle = CompletableDeferred<Unit>()
        backgroundScope.launchIdle(q, idle)
        runCurrent()
        assertFalse(idle.isCompleted)
        advanceTimeBy(300); runCurrent()
        assertFalse(idle.isCompleted, "still playing")
        engine.finish(); runCurrent()
        assertTrue(idle.isCompleted)
    }

    /** #681 (B1): sem id AC-… em docs/aceite; critério da issue: a fala de evento seguinte não corta a atrasada, entra em sequência. */
    @Test
    fun eventSpeechAfterALateOnDemandClipWaitsItsTurnInsteadOfCuttingIt() = runTest {
        val (engine, q, _) = setup()
        engine.states["A"] = AudioState.PENDING
        engine.arrivesAt["A"] = 2_000 // passa do prazo de 1,2 s: o balão de A já está na tela, sem voz
        engine.states["B"] = AudioState.READY
        engine.arrivesAt["B"] = 0
        val shownB = mutableListOf<Long>()
        q.speak("A", owner = "sarah")
        runCurrent()
        advanceTimeBy(2_000); runCurrent() // o clipe atrasado chega e começa a tocar
        assertEquals(listOf("play@2000:A"), engine.events)
        advanceTimeBy(130); runCurrent()
        q.speak("B", owner = "sarah", follow = true) { shownB += testScheduler.currentTime } // a fala de evento chega 130 ms depois
        runCurrent()
        assertEquals(listOf("play@2000:A"), engine.events, "A is not cut: ${engine.events}")
        assertTrue(shownB.isEmpty(), "B's balloon waits for A's voice")
        engine.finish(); runCurrent() // A termina
        assertEquals(listOf("play@2000:A", "play@2130:B"), engine.events)
        assertEquals(listOf(2_130L), shownB)
    }

    @Test
    fun coverageCountsBalloonsWithAudioPerSession() = runTest {
        val (engine, q, log) = setup()
        engine.states["a"] = AudioState.READY
        engine.states["b"] = AudioState.READY
        engine.states["c"] = AudioState.NONE
        for (t in listOf("a", "b", "c")) { q.speak(t, owner = "sarah"); runCurrent() }
        q.endSession("partida"); runCurrent()
        val summary = log.single { it.startsWith("cobertura da sessão (partida)") }
        // a e b foram cortadas pelo balão seguinte (#674): contam no total como "cortadas", não como "com áudio".
        assertTrue(summary.contains("sarah 0/3 balões com áudio (0%)"), summary)
        assertTrue(summary.contains("sem áudio: c"), summary)
        assertTrue(summary.contains("2 cortadas: a | b"), summary)
        q.speak("a", owner = "sarah"); runCurrent()
        q.endSession("lição"); runCurrent()
        assertTrue(log.last().contains("sarah 1/1"), "the count restarts with the session: ${log.last()}")
    }

    private fun kotlinx.coroutines.CoroutineScope.launchIdle(q: SpeechQueue, done: CompletableDeferred<Unit>) {
        this.launch { q.awaitIdle(); done.complete(Unit) }
    }

    @Test
    fun firstSpeechOfASessionWaitsUpToFourSecondsForTheColdPack() = runTest {
        val (engine, q, _) = setup()
        engine.states["Assunto novo"] = AudioState.PENDING
        engine.arrivesAt["Assunto novo"] = 3_500
        q.beginSession()
        val shown = mutableListOf<Long>()
        q.speak("Assunto novo") { shown += testScheduler.currentTime }
        runCurrent()
        assertTrue(q.waiting.value, "the screen shows thinking/ellipsis while the pack downloads")
        advanceTimeBy(3_499); runCurrent()
        assertTrue(shown.isEmpty(), "no timeout at the short 1.2 s wait")
        advanceTimeBy(1); runCurrent()
        assertEquals(listOf(3_500L), shown)
        assertEquals(listOf("play@3500:Assunto novo"), engine.events, "balloon and voice start together")
        assertFalse(q.waiting.value)
    }

    /** AC-VOZ-03: o teto da primeira fala subiu de 4 s para [SpeechQueue.FIRST_WAIT_MS] (gate de 27/11: o pacote ainda baixava e a fala virava texto mudo). */
    @Test
    fun firstSpeechGivesUpAtTheFirstCeilingAndLaterSpeechesKeepTheShortWait() = runTest {
        val (engine, q, _) = setup()
        val first = SpeechQueue.FIRST_WAIT_MS
        engine.states["A"] = AudioState.PENDING
        engine.arrivesAt["A"] = 600_000
        engine.states["B"] = AudioState.PENDING
        engine.arrivesAt["B"] = 600_000
        q.beginSession()
        val shownA = mutableListOf<Long>()
        q.speak("A") { shownA += testScheduler.currentTime }
        advanceTimeBy(first); runCurrent()
        assertEquals(listOf(first), shownA)
        val shownB = mutableListOf<Long>()
        q.speak("B") { shownB += testScheduler.currentTime }
        advanceTimeBy(1_200); runCurrent()
        assertEquals(listOf(first + 1_200), shownB, "only the first speech of the session waits the long first ceiling")
    }
}
