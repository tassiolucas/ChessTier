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
import kotlin.test.assertTrue

/**
 * Fala de EVENTO entra em sequência, sem cortar; só ação da pessoa corta (#674). Relógio virtual: cada fala dura [DURATION] ms.
 * Os casos são os do smoke da main e7caba26: abertura da lição 11, ameaça + "sua vez", xeque-mate, erro grave e desistência.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SpeechQueueEventsTest {
    private class TimedEngine(private val scope: TestScope) : SpeechEngine {
        override val available = true
        val played = mutableListOf<String>()
        val heardToEnd = mutableListOf<String>()
        private var job: kotlinx.coroutines.Job? = null

        override fun audioState(text: String, ids: List<String>, owner: String?) = AudioState.READY

        override fun speak(text: String, voice: VoiceSpec, onDone: () -> Unit) {
            played += "$text@${scope.testScheduler.currentTime}"
            job = scope.backgroundScope.launch { delay(DURATION); heardToEnd += text; onDone() }
        }

        override fun stop() { job?.cancel() }
    }

    private class Rig(val engine: TimedEngine, val queue: SpeechQueue, val log: MutableList<String>)

    private fun TestScope.rig(): Rig {
        val engine = TimedEngine(this)
        val log = mutableListOf<String>()
        return Rig(engine, SpeechQueue(engine, backgroundScope, coverage = VoiceCoverage { log += it }, log = { log += it }), log)
    }


    @Test
    fun lesson11OpeningAndFirstEntryBothPlayInOrder() = runTest {
        val r = rig()
        r.queue.speak("Hoje é a lição 11.", listOf("LICAO.11.abertura"), "sarah", follow = true)
        r.queue.speak("Primeira pergunta.", listOf("LICAO.11.p1"), "sarah", follow = true)
        runCurrent()
        assertEquals(listOf("Hoje é a lição 11.@0"), r.engine.played, "a segunda espera, não corta")
        advanceTimeBy(DURATION); runCurrent()
        assertEquals(listOf("Hoje é a lição 11.@0", "Primeira pergunta.@3000"), r.engine.played)
        advanceTimeBy(DURATION); runCurrent()
        assertEquals(listOf("Hoje é a lição 11.", "Primeira pergunta."), r.engine.heardToEnd)
        assertEquals(2, r.log.count { it.contains("com áudio") })
        assertEquals(0, r.log.count { it.contains("cortada") })
    }

    @Test
    fun threatThenYourTurnAfterAMovePlayInSequence() = runTest {
        val r = rig()
        r.queue.speak("Cuidado, ameaça na casa e5.", listOf("AMEACA.1"), "sarah", follow = true)
        r.queue.speak("Sua vez.", listOf("LICAO.suavez"), "sarah", follow = true)
        settle()
        assertEquals(listOf("Cuidado, ameaça na casa e5.@0", "Sua vez.@3000"), r.engine.played)
        assertEquals(listOf("Cuidado, ameaça na casa e5.", "Sua vez."), r.engine.heardToEnd)
    }

    @Test
    fun checkmateAnnouncementStartsAfterTheLineThatWasPlaying() = runTest {
        val r = rig()
        r.queue.speak("Bom lance.", listOf("ELOGIO.1"), "sarah", follow = true)
        runCurrent()
        advanceTimeBy(1_000)
        r.queue.speak("Xeque-mate! Você venceu.", listOf("FIM.mate.1"), "sarah", follow = true, keep = true)
        settle()
        assertEquals(listOf("Bom lance.@0", "Xeque-mate! Você venceu.@3000"), r.engine.played)
        assertEquals(2, r.engine.heardToEnd.size)
    }

    @Test
    fun graveErrorAndResignationBothPlayWithoutCuttingEachOther() = runTest {
        val r = rig()
        r.queue.speak("Você perdeu a dama.", listOf("ERRO.captura.3"), "sarah", follow = true, keep = true)
        r.queue.speak("Dessa vez foi minha.", listOf("FIM.derrota.1"), "sarah", follow = true, keep = true)
        settle()
        assertEquals(listOf("ERRO.captura.3" to true, "FIM.derrota.1" to true), listOf("ERRO.captura.3", "FIM.derrota.1").map { id ->
            id to r.log.any { it.contains("com áudio [$id]") }
        })
        assertEquals(listOf("Você perdeu a dama.", "Dessa vez foi minha."), r.engine.heardToEnd)
    }

    @Test
    fun anEventOnAnIdleQueueAppearsAtOnceAndOneBehindAPlayingLineWaitsItsTurn() = runTest {
        val r = rig()
        val shown = mutableListOf<String>()
        r.queue.speak("Primeira.", listOf("A"), "sarah", follow = true) { shown += "A@${testScheduler.currentTime}" }
        assertEquals(listOf("A@0"), shown, "fila parada: o balão aparece na hora, sem esperar a corrotina")
        r.queue.speak("Segunda.", listOf("B"), "sarah", follow = true) { shown += "B@${testScheduler.currentTime}" }
        runCurrent()
        assertEquals(listOf("A@0"), shown, "a segunda espera a vez")
        advanceTimeBy(DURATION); runCurrent()
        assertEquals(listOf("A@0", "B@3000"), shown)
    }

    @Test
    fun aUserActionCutsTheCurrentLineAndDropsThePending() = runTest {
        val r = rig()
        r.queue.speak("Cena.", listOf("A"), "sarah", follow = true)
        r.queue.speak("Porquê.", listOf("B"), "sarah", follow = true)
        r.queue.speak("Lição.", listOf("C"), "sarah", follow = true)
        runCurrent()
        advanceTimeBy(1_000)
        r.queue.discard() // a pessoa avançou
        r.queue.speak("Próxima posição.", listOf("D"), "sarah", follow = true) // evento que vem depois da ação
        settle()
        assertEquals(listOf("Cena.@0", "Próxima posição.@1000"), r.engine.played, "o evento depois da ação toca já, sem esperar o que foi descartado")
        assertEquals(listOf("Próxima posição."), r.engine.heardToEnd)
        r.queue.endSession("t")
        settle()
        val summary = r.log.last { it.contains("cobertura da sessão") }
        assertTrue("1/2 balões com áudio" in summary, summary)
        assertTrue("1 cortadas: A" in summary, summary)
        assertTrue("2 descartadas da fila" in summary, summary)
    }

    @Test
    fun coverageCountsCutSeparatelyFromWithAudio() = runTest {
        val r = rig()
        r.queue.speak("Primeira.", listOf("A"), "sarah")
        runCurrent()
        advanceTimeBy(1_000)
        r.queue.speak("Segunda.", listOf("B"), "sarah") // balão novo (ação): corta a primeira
        settle()
        assertTrue(r.log.any { it.contains("cortada [A]") }, r.log.toString())
        assertTrue(r.log.none { it.contains("com áudio [A]") }, "cortada não conta como com áudio")
        assertTrue(r.log.any { it.contains("com áudio [B]") })
    }

    @Test
    fun aFullQueueDropsTheOldestLowPriorityAndKeepsEndOfGameMateAndError() = runTest {
        val r = rig()
        r.queue.speak("Tocando.", listOf("T"), "sarah", follow = true)
        runCurrent()
        r.queue.speak("Erro grave.", listOf("ERRO"), "sarah", follow = true, keep = true) // 1, mantida
        r.queue.speak("Dica 1.", listOf("D1"), "sarah", follow = true) // 2, a mais antiga de baixa
        r.queue.speak("Dica 2.", listOf("D2"), "sarah", follow = true) // 3
        r.queue.speak("Xeque-mate.", listOf("MATE"), "sarah", follow = true, keep = true) // 4: passa de 3, D1 sai
        r.queue.speak("Fim da partida.", listOf("FIM"), "sarah", follow = true, keep = true) // 5: D2 sai
        settle()
        assertEquals(listOf("Tocando.", "Erro grave.", "Xeque-mate.", "Fim da partida."), r.engine.heardToEnd)
        assertTrue(r.log.any { it.contains("trocado antes de aparecer [D1]") })
        assertTrue(r.log.any { it.contains("trocado antes de aparecer [D2]") })
    }

    @Test
    fun theQueueNeverGrowsPastTheLimitWhenAllAreLowPriority() = runTest {
        val r = rig()
        r.queue.speak("Tocando.", listOf("T"), "sarah", follow = true)
        runCurrent()
        (1..8).forEach { r.queue.speak("Fala $it.", listOf("F$it"), "sarah", follow = true) }
        settle()
        // A que tocava mais as 3 mais novas.
        assertEquals(listOf("Tocando.", "Fala 6.", "Fala 7.", "Fala 8."), r.engine.heardToEnd)
    }
    @Test
    fun opponentMovedPlaysWholeThenYourTurnFollowsAndNextPositionStillCuts() = runTest {
        val r = rig()
        // O balão trocar de "O adversário jogou…" para "sua vez" é evento do app: as duas entram em sequência (A1).
        r.queue.speak("O adversário jogou…", listOf("PUZZLE.adversario.1"), "sarah", follow = true)
        r.queue.speak("Sua vez.", listOf("PUZZLE.sua_vez.1"), "sarah", follow = true)
        runCurrent()
        advanceTimeBy(DURATION - 1); runCurrent()
        assertEquals(emptyList(), r.engine.heardToEnd, "a primeira ainda toca")
        advanceTimeBy(1); runCurrent()
        assertEquals(listOf("O adversário jogou…"), r.engine.heardToEnd, "a primeira toca inteira")
        assertEquals(listOf("O adversário jogou…@0", "Sua vez.@3000"), r.engine.played)
        advanceTimeBy(1_000)
        r.queue.discard() // Próxima posição: ação da pessoa corta
        r.queue.speak("Outra posição.", listOf("PUZZLE.adversario.1"), "sarah", follow = true)
        runCurrent()
        assertEquals(listOf("O adversário jogou…@0", "Sua vez.@3000", "Outra posição.@4000"), r.engine.played)
        assertEquals(listOf("O adversário jogou…"), r.engine.heardToEnd, "sua vez foi cortada pela ação")
    }
}

private const val DURATION = 3_000L

/** advanceUntilIdle ignora o trabalho do backgroundScope (a fila e o motor): avança o relógio virtual à mão. */
private suspend fun TestScope.settle() { advanceTimeBy(60_000); runCurrent() }
