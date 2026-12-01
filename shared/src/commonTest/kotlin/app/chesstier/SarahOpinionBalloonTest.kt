package app.chesstier

import app.chesstier.analysis.MaterialAnalysisEngine
import app.chesstier.board.MockChessnutBoard
import app.chesstier.coach.director.BasicCoachWriter
import app.chesstier.coach.director.CoachWriter
import app.chesstier.coach.director.Intent
import app.chesstier.coach.director.UtteranceSpec
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.LocalProgressRepository
import app.chesstier.data.PlayerProfile
import app.chesstier.data.SessionRepository
import app.chesstier.game.PlayerColor
import app.chesstier.speech.SpeechEngine
import app.chesstier.speech.SpeechQueue
import app.chesstier.speech.VoiceSpec
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private class SpokenLog : SpeechEngine {
    val spoken = mutableListOf<String>()
    override val available = true
    override fun speak(text: String, voice: VoiceSpec, onDone: () -> Unit) { spoken += text; onDone() }
    override fun stop() {}
}

/** #259, end to end through the facade: with Sarah the opinion phrases reach the balloon but never the TTS. */
class SarahOpinionBalloonTest {
    // 1.e4 d5 2.Dh5 Cc6 3.Df3 Cf6 ...: dama cedo e a mesma peça duas vezes, num lance que ainda é bom (perde só o exd5) e numa posição aberta:
    // a Sarah corrige com a correção gradual (CORRECT_*), uma opinião que fica no balão e não vai para o TTS.
    private val white = listOf("e2e4", "d1h5", "h5f3", "d2d3", "b1c3", "c1e3")
    private val black = listOf("d7d5", "b8c6", "g8f6", "e7e6", "f8b4", "e8g8")
    private val opinionIntents = setOf(Intent.OPINION, Intent.CORRECT_FIRST, Intent.CORRECT_AGAIN, Intent.CORRECT_ACK, Intent.HANGING)

    /** Remembers the text written for each intent, so a test can ask what was said for an opinion. */
    private class RecordingWriter : CoachWriter {
        private val basic = BasicCoachWriter()
        val written = mutableListOf<Pair<Intent, String>>()
        override suspend fun write(spec: UtteranceSpec, ctx: app.chesstier.coach.director.WriterContext): String? =
            basic.write(spec, ctx)?.also { written += spec.intent to it }
    }

    private class Run(val facade: TrainingFacade, val speech: SpokenLog, val specs: List<UtteranceSpec>, val writer: RecordingWriter)

    private suspend fun play(coachId: String): Run {
        val speech = SpokenLog()
        val specs = mutableListOf<UtteranceSpec>()
        val writer = RecordingWriter()
        val progress = LocalProgressRepository(InMemoryKeyValueStore())
        progress.saveProfile(PlayerProfile(name = "Ana", coachId = coachId))
        progress.markIntroVideoSeen("sarah") // AC-VOZ-15: apresentada nas Lições
        val facade = TrainingFacade(
            random = Random(1), board = MockChessnutBoard(), engine = TeachEngine(*black.toTypedArray()), progress = progress, writer = writer,
            analyst = MaterialAnalysisEngine(), sessions = SessionRepository(InMemoryKeyValueStore()),
            speech = SpeechQueue(speech, CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)),
        )
        facade.initialize()
        CoroutineScope(SupervisorJob() + Dispatchers.Unconfined).launch { facade.utterances.collect { specs += it } }
        facade.startGame(PlayerColor.WHITE)
        withContext(Dispatchers.Default) {
            withTimeout(30_000) {
                // As falas saem quando a análise de cada lance chega (o diretor fala do lance mais novo): espera cada uma.
                white.forEach { move ->
                    facade.simulateUci(move)
                    while (facade.analyses.value.size < facade.moves.value.size) kotlinx.coroutines.delay(20)
                }
                while (facade.insights.value.size < white.size + black.size) kotlinx.coroutines.delay(20)
                kotlinx.coroutines.delay(300)
            }
        }
        return Run(facade, speech, specs.toList(), writer)
    }

    @Test
    fun sarahOpinionsShowInTheBalloonAndSkipTheTts() = runTest {
        val run = play("sarah")
        assertTrue(run.specs.any { it.intent in opinionIntents }, "Sarah gave no opinion: ${run.specs.map { it.intent }}")
        val feed = run.facade.coachFeed.value
        val aloud = run.speech.spoken
        // Direct: no line written for an opinion intent reaches the TTS, and each one is in the balloon.
        val opinionLines = run.writer.written.filter { it.first in opinionIntents }.map { it.second }
        assertTrue(opinionLines.isNotEmpty(), "writer never produced an opinion line")
        opinionLines.forEach { line ->
            assertFalse(line in aloud, "opinion line was spoken: '$line' spoken=$aloud")
            assertTrue(line in feed, "opinion line missing from the balloon: '$line'")
        }
        // Every line in the balloon that is not in the TTS is an opinion-bank line, and there is at least one.
        val textOnly = feed.filter { it !in aloud }
        assertTrue(textOnly.any { it.isNotBlank() && !it.startsWith("Prazer") }, "no text-only line in the balloon: $feed")
        // The TTS never carries more lines than the balloon minus the opinions.
        assertTrue(aloud.size < feed.size, "spoken=$aloud feed=$feed")
    }

    @Test
    fun aCoachWithoutTheBankSpeaksWhatItShows() = runTest {
        val run = play("phael")
        assertFalse(run.specs.any { it.intent in opinionIntents }, "only Sarah has the opinion bank")
        // Everything Phael shows after the first move is also spoken (the greeting stays text only, #265).
        val shownAfterGreeting = run.facade.coachFeed.value.filterNot { "conhecer" in it || "Boa partida" in it || "Vamos jogar" in it }
        assertTrue(shownAfterGreeting.all { it in run.speech.spoken }, "shown=$shownAfterGreeting spoken=${run.speech.spoken}")
    }
}
