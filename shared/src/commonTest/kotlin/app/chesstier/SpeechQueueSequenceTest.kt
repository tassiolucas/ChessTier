package app.chesstier

import app.chesstier.speech.AudioState
import app.chesstier.speech.SpeechEngine
import app.chesstier.speech.SpeechQueue
import app.chesstier.speech.VoiceCoverage
import app.chesstier.speech.VoiceSpec
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Lance-chave da revisão: cena → porquê → lição tocam em sequência; só um balão novo corta; a cobertura só conta o que foi ouvido. */
@OptIn(ExperimentalCoroutinesApi::class)
class SpeechQueueSequenceTest {
    /** Cada fala dura [DURATION] ms virtuais; parar corta a duração. */
    private class TimedEngine(private val scope: TestScope) : SpeechEngine {
        override val available = true
        val events = mutableListOf<String>()
        private var job: kotlinx.coroutines.Job? = null

        override fun audioState(text: String, ids: List<String>, owner: String?) = AudioState.READY

        override fun speak(text: String, voice: VoiceSpec, onDone: () -> Unit) {
            events += "play@${scope.testScheduler.currentTime}:$text"
            job = scope.backgroundScope.launch { delay(DURATION); events += "end@${scope.testScheduler.currentTime}:$text"; onDone() }
        }

        override fun stop() {
            job?.cancel()
            events += "stop@${scope.testScheduler.currentTime}"
        }
    }

    private fun TestScope.setup(): Triple<TimedEngine, SpeechQueue, MutableList<String>> {
        val engine = TimedEngine(this)
        val log = mutableListOf<String>()
        return Triple(engine, SpeechQueue(engine, backgroundScope, coverage = VoiceCoverage { log += it }), log)
    }

    @Test
    fun sceneWhyAndLessonPlayOneAfterTheOtherAtTheVirtualClock() = runTest {
        val (engine, q, log) = setup()
        val shown = mutableListOf<String>()
        q.speak("Cena", owner = "sarah") { shown += "Cena@${testScheduler.currentTime}" }
        q.speak("Porquê", owner = "sarah", follow = true) { shown += "Porquê@${testScheduler.currentTime}" }
        q.speak("Lição", owner = "sarah", follow = true) { shown += "Lição@${testScheduler.currentTime}" }
        runCurrent()
        assertEquals(listOf("play@0:Cena"), engine.events, "the follow-ups wait; nothing is cut")
        advanceTimeBy(DURATION); runCurrent()
        advanceTimeBy(DURATION); runCurrent()
        advanceTimeBy(DURATION); runCurrent()
        assertEquals(
            listOf(
                "play@0:Cena", "end@3000:Cena",
                "play@3000:Porquê", "end@6000:Porquê",
                "play@6000:Lição", "end@9000:Lição",
            ),
            engine.events,
        )
        assertEquals(listOf("Cena@0", "Porquê@3000", "Lição@6000"), shown, "each balloon appears when its turn comes")
        assertFalse(q.speaking.value)
        assertEquals(3, log.count { it.contains("com áudio") })
    }

    @Test
    fun aNewBalloonCutsTheCurrentLineAndDropsTheRestOfTheSequence() = runTest {
        val (engine, q, log) = setup()
        q.speak("Cena", owner = "sarah")
        q.speak("Porquê", owner = "sarah", follow = true)
        q.speak("Lição", owner = "sarah", follow = true)
        runCurrent()
        advanceTimeBy(1_000); runCurrent()
        q.speak("Próximo lance", owner = "sarah"); runCurrent()
        advanceTimeBy(DURATION * 2); runCurrent()
        assertEquals(listOf("play@0:Cena", "stop@1000", "play@1000:Próximo lance", "end@4000:Próximo lance"), engine.events)
        assertTrue(log.any { it.contains("cortada [Cena]") } && log.none { it.contains("com áudio [Cena]") }, "cut by the user's new balloon counts as cut, not heard: $log")
        assertTrue(log.any { it.contains("trocado antes de aparecer [Porquê]") } && log.any { it.contains("[Lição]") && it.contains("trocado") })
        assertFalse(log.any { it.contains("com áudio [Porquê]") || it.contains("com áudio [Lição]") }, "never-played lines are not counted: $log")
    }

    @Test
    fun coverageCountsAudioOnlyWhenItFinishedOrWasCut() = runTest {
        val (_, q, log) = setup()
        q.speak("Cena", owner = "sarah"); runCurrent()
        advanceTimeBy(DURATION - 1); runCurrent()
        assertTrue(log.none { it.contains("com áudio") }, "still playing: not counted yet: $log")
        advanceTimeBy(1); runCurrent()
        assertTrue(log.any { it.contains("com áudio [Cena] 1/1") }, log.toString())
    }

    @Test
    fun stopDropsTheQueueShowingTheTextWithoutAudio() = runTest {
        val (engine, q, log) = setup()
        val shown = mutableListOf<String>()
        q.speak("Cena", owner = "sarah")
        q.speak("Porquê", owner = "sarah", follow = true) { shown += "Porquê" }
        runCurrent()
        q.stop(); runCurrent()
        advanceTimeBy(DURATION * 2); runCurrent()
        assertEquals(listOf("play@0:Cena", "stop@0"), engine.events)
        assertEquals(listOf("Porquê"), shown, "the text still shows")
        assertTrue(log.any { it.contains("sem áudio [Porquê]") })
    }

    private companion object { const val DURATION = 3_000L }
}
