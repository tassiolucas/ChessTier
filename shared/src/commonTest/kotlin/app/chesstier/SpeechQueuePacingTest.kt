package app.chesstier

import app.chesstier.speech.AudioState
import app.chesstier.speech.ReadPacing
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

/**
 * #753. AC-VOZ-13 (fila sem corte entre falas; ideia com prioridade sobre a descrição do lance) e
 * AC-VOZ-14 (legenda fica max(leitura, áudio) + pausa curta). Relógio virtual; o log é o da tag `ChessTier/Voice`:
 * a prova de "nenhuma fala cortada" é não haver linha `cortada [...] por:` sem toque da pessoa.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SpeechQueuePacingTest {
    private class TimedEngine(private val scope: TestScope, private val durationOf: (String) -> Long) : SpeechEngine {
        override val available = true
        val played = mutableListOf<String>()
        private var job: kotlinx.coroutines.Job? = null

        override fun audioState(text: String, ids: List<String>, owner: String?) = AudioState.READY

        val ttsFlags = mutableListOf<Boolean>()

        override fun speak(text: String, voice: VoiceSpec, ids: List<String>, owner: String?, ttsFallback: Boolean, onDone: () -> Unit) {
            ttsFlags += ttsFallback
            speak(text, voice, onDone)
        }

        override fun speak(text: String, voice: VoiceSpec, onDone: () -> Unit) {
            played += "$text@${scope.testScheduler.currentTime}"
            job = scope.backgroundScope.launch { delay(durationOf(text)); onDone() }
        }

        override fun stop() { job?.cancel() }
    }

    private class Rig(val engine: TimedEngine, val queue: SpeechQueue, val log: MutableList<String>) {
        /** Linhas `cortada` do rastreio: cada uma traz `por: <motivo>`. */
        val cuts get() = log.filter { it.contains("cortada") }
    }

    private fun TestScope.rig(pacing: ReadPacing = ReadPacing.OFF, durationOf: (String) -> Long = { 3_000 }): Rig {
        val engine = TimedEngine(this, durationOf)
        val log = mutableListOf<String>()
        return Rig(engine, SpeechQueue(engine, backgroundScope, coverage = VoiceCoverage { log += it }, log = { log += it }, pacing = pacing), log)
    }

    // ---- AC-VOZ-13 ----

    @Test
    fun acVoz13_opponentNarrationWaitsForTheCoachSpeechInsteadOfCuttingIt() = runTest {
        val r = rig()
        r.queue.speak("Ideia da abertura.", owner = "sarah")
        runCurrent()
        advanceTimeBy(1_000)
        r.queue.speak("O adversário jogou e5.", owner = "sarah", narration = true)
        runCurrent()
        assertEquals(listOf("Ideia da abertura.@0"), r.engine.played, "a narração espera a vez")
        advanceTimeBy(2_000); runCurrent()
        assertEquals(listOf("Ideia da abertura.@0", "O adversário jogou e5.@3000"), r.engine.played)
        advanceTimeBy(3_000); runCurrent()
        assertTrue(r.cuts.isEmpty(), "nenhuma fala cortada sem toque da pessoa: ${r.cuts}")
        assertEquals(2, r.log.count { it.contains("com áudio") })
    }

    /** AC-VOZ-15: a opinião falada entra na fila como qualquer fala (sem cortar, com o tempo de legenda) e leva o aval do TTS ao motor. */
    @Test
    fun acVoz15_anOpinionWaitsItsTurnAndCarriesTheTtsFlagToTheEngine() = runTest {
        val r = rig(ReadPacing.READING)
        r.queue.speak("Ideia da abertura.", owner = "sarah")
        runCurrent()
        advanceTimeBy(1_000)
        r.queue.speak("Peça solta.", owner = "sarah", follow = true, ttsFallback = true)
        runCurrent()
        assertEquals(1, r.engine.played.size, "a opinião não corta a fala em curso")
        advanceTimeBy(10_000); runCurrent()
        assertEquals(2, r.engine.played.size)
        assertEquals(listOf(false, true), r.engine.ttsFlags)
        assertTrue(r.cuts.isEmpty(), "${r.cuts}")
        val gap = r.engine.played[1].substringAfter('@').toLong() - 3_000
        assertTrue(gap >= 2_000 - 3_000 + 400, "a pausa e o tempo de legenda valem para a opinião ($gap)")
    }

    @Test
    fun acVoz13_aStaleMoveDescriptionIsDroppedWhenAnIdeaArrivesAndTheIdeaPlaysNext() = runTest {
        val r = rig()
        r.queue.speak("Primeira ideia.", owner = "sarah")
        r.queue.speak("O adversário jogou e5.", owner = "sarah", narration = true)
        r.queue.speak("Segunda ideia.", owner = "sarah", follow = true)
        runCurrent()
        advanceTimeBy(3_000); runCurrent()
        advanceTimeBy(3_000); runCurrent()
        assertEquals(listOf("Primeira ideia.@0", "Segunda ideia.@3000"), r.engine.played, "a ideia passa na frente e a descrição velha não toca")
        assertTrue(r.cuts.isEmpty(), "descartar da fila não é cortar: ${r.cuts}")
        assertTrue(r.log.any { it.contains("trocado antes de aparecer [O adversário jogou e5.]") }, "a descrição velha vai para o log como descartada: ${r.log}")
    }

    @Test
    fun acVoz13_aNewerNarrationReplacesAnOlderQueuedOne() = runTest {
        val r = rig()
        r.queue.speak("Ideia.", owner = "sarah")
        r.queue.speak("O adversário jogou e5.", owner = "sarah", narration = true)
        r.queue.speak("O adversário jogou d5.", owner = "sarah", narration = true)
        runCurrent()
        advanceTimeBy(6_000); runCurrent()
        assertEquals(listOf("Ideia.@0", "O adversário jogou d5.@3000"), r.engine.played)
        assertTrue(r.cuts.isEmpty(), "${r.cuts}")
    }

    @Test
    fun acVoz13_onlyThePlayersTapCutsTheCurrentSpeech() = runTest {
        val r = rig()
        r.queue.speak("Ideia.", owner = "sarah")
        runCurrent()
        advanceTimeBy(1_000)
        r.queue.discard() // toque do jogador
        r.queue.speak("Próxima posição.", owner = "sarah")
        runCurrent()
        assertEquals(listOf("Ideia.@0", "Próxima posição.@1000"), r.engine.played)
        assertEquals(1, r.cuts.size)
        assertTrue(r.cuts.single().contains("por: ${SpeechQueue.CAUSE_USER}"), r.cuts.single())
    }

    // ---- AC-VOZ-13, exceção (decisão do Tássio, 30/11): o erro grave corta a fala de rotina ----

    @Test
    fun acVoz13_aSevereMistakeAlertCutsTheRoutineSpeechAtOnce() = runTest {
        val r = rig()
        r.queue.speak("Ideia de rotina.", owner = "sarah")
        runCurrent()
        advanceTimeBy(1_000)
        r.queue.speak("Você deixou a dama de graça.", owner = "sarah", keep = true, alert = true)
        runCurrent()
        assertEquals(listOf("Ideia de rotina.@0", "Você deixou a dama de graça.@1000"), r.engine.played, "o alerta entra na hora")
        assertEquals(1, r.cuts.size, "só a fala de rotina foi cortada: ${r.cuts}")
        assertTrue(r.cuts.single().contains("por: ${SpeechQueue.CAUSE_ALERT}"), r.cuts.single())
        assertTrue(r.cuts.single().contains("erro grave"), r.cuts.single())
    }

    @Test
    fun acVoz13_theAlertCutsOnlyTheCurrentSpeechAndTheRestOfTheQueueStillPlaysInOrder() = runTest {
        val r = rig()
        r.queue.speak("Ideia de rotina.", owner = "sarah")
        r.queue.speak("Segunda ideia.", owner = "sarah", follow = true)
        runCurrent()
        advanceTimeBy(1_000)
        r.queue.speak("Erro grave.", owner = "sarah", keep = true, alert = true)
        runCurrent()
        advanceTimeBy(3_000); runCurrent()
        advanceTimeBy(3_000); runCurrent()
        assertEquals(listOf("Ideia de rotina.@0", "Erro grave.@1000", "Segunda ideia.@4000"), r.engine.played, "o que esperava segue na fila, sem corte")
        assertEquals(1, r.cuts.size, "um corte só, o da fala de rotina: ${r.cuts}")
    }

    @Test
    fun acVoz13_aSevereMistakeAlertNeverCutsAnotherAlert() = runTest {
        val r = rig()
        r.queue.speak("Erro grave um.", owner = "sarah", keep = true, alert = true)
        runCurrent()
        advanceTimeBy(1_000)
        r.queue.speak("Erro grave dois.", owner = "sarah", keep = true, alert = true)
        runCurrent()
        assertEquals(listOf("Erro grave um.@0"), r.engine.played, "o segundo alerta espera a vez")
        advanceTimeBy(2_000); runCurrent()
        assertEquals(listOf("Erro grave um.@0", "Erro grave dois.@3000"), r.engine.played)
        assertTrue(r.cuts.isEmpty(), "${r.cuts}")
    }

    @Test
    fun acVoz13_aSevereMistakeAlertOnAnIdleQueueJustPlays() = runTest {
        val r = rig()
        r.queue.speak("Erro grave.", owner = "sarah", keep = true, alert = true)
        runCurrent()
        assertEquals(listOf("Erro grave.@0"), r.engine.played)
        advanceTimeBy(3_000); runCurrent()
        assertTrue(r.cuts.isEmpty(), "${r.cuts}")
    }

    @Test
    fun acVoz13_theAlertDoesNotTurnTheOpponentNarrationIntoACutter() = runTest {
        val r = rig()
        r.queue.speak("Erro grave.", owner = "sarah", keep = true, alert = true)
        runCurrent()
        advanceTimeBy(1_000)
        r.queue.speak("O adversário jogou e5.", owner = "sarah", narration = true)
        runCurrent()
        assertEquals(listOf("Erro grave.@0"), r.engine.played, "a narração continua sem cortar, nem o alerta")
        assertTrue(r.cuts.isEmpty(), "${r.cuts}")
    }

    // ---- AC-VOZ-14 ----

    @Test
    fun acVoz14_aShortClipKeepsItsSubtitleForTheMinimumTimeThenAShortPause() = runTest {
        val r = rig(ReadPacing.READING) { 1_000 }
        r.queue.speak("Vai lá.", owner = "sarah") // 2 palavras: o mínimo de 2 s vale
        r.queue.speak("Sua vez.", owner = "sarah", follow = true)
        runCurrent()
        advanceTimeBy(2_300); runCurrent()
        assertEquals(listOf("Vai lá.@0"), r.engine.played, "áudio acabou em 1 s, mas a legenda fica 2 s + pausa")
        advanceTimeBy(100); runCurrent()
        assertEquals(listOf("Vai lá.@0", "Sua vez.@2400"), r.engine.played)
    }

    @Test
    fun acVoz14_aLongTextIsHeldFor180MsPerWord() = runTest {
        val twenty = (1..20).joinToString(" ") { "palavra$it" }
        val r = rig(ReadPacing.READING) { 1_000 }
        r.queue.speak(twenty, owner = "sarah")
        r.queue.speak("Seguinte.", owner = "sarah", follow = true)
        runCurrent()
        advanceTimeBy(3_900); runCurrent()
        assertEquals(1, r.engine.played.size)
        advanceTimeBy(100); runCurrent()
        assertEquals("Seguinte.@4000", r.engine.played.last(), "20 palavras × 180 ms = 3,6 s + 0,4 s de pausa")
    }

    @Test
    fun acVoz14_aLongClipHoldsUntilTheAudioEnds() = runTest {
        val r = rig(ReadPacing.READING) { 5_000 }
        r.queue.speak("Vai lá.", owner = "sarah")
        r.queue.speak("Sua vez.", owner = "sarah", follow = true)
        runCurrent()
        advanceTimeBy(5_300); runCurrent()
        assertEquals(1, r.engine.played.size)
        advanceTimeBy(100); runCurrent()
        assertEquals("Sua vez.@5400", r.engine.played.last())
        assertTrue(r.cuts.isEmpty(), "${r.cuts}")
    }

    @Test
    fun acVoz14_aTextOnlySubtitleAlsoStaysForTheMinimumTime() = runTest {
        val r = rig(ReadPacing.READING)
        r.queue.showText("Dica.", owner = "sarah")
        runCurrent() // a fila processa o balão de texto antes da fala seguinte chegar
        r.queue.speak("Sua vez.", owner = "sarah", follow = true)
        runCurrent()
        advanceTimeBy(2_300); runCurrent()
        assertTrue(r.engine.played.isEmpty())
        advanceTimeBy(100); runCurrent()
        assertEquals(listOf("Sua vez.@2400"), r.engine.played)
    }

    @Test
    fun acVoz14_theTapOfThePlayerEndsTheHoldAtOnce() = runTest {
        val r = rig(ReadPacing.READING) { 1_000 }
        r.queue.speak("Vai lá.", owner = "sarah")
        runCurrent()
        advanceTimeBy(1_500) // áudio acabou, legenda ainda no prazo mínimo
        r.queue.discard()
        r.queue.speak("Próxima posição.", owner = "sarah")
        runCurrent()
        assertEquals("Próxima posição.@1500", r.engine.played.last(), "o toque pula a espera, sem atraso")
        assertFalse(r.log.any { it.contains("fala em sequência") })
    }
}
