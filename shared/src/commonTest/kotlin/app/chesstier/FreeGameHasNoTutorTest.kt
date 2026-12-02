package app.chesstier

import app.chesstier.analysis.MaterialAnalysisEngine
import app.chesstier.board.MockChessnutBoard
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.coach.director.TeachMode
import app.chesstier.data.GameRecord
import app.chesstier.engine.ChessEngine
import app.chesstier.engine.EngineAnalysis
import app.chesstier.engine.EngineKind
import app.chesstier.engine.EngineSettings
import app.chesstier.game.FreeMatchColor
import app.chesstier.game.FreeMatchSetup
import app.chesstier.game.PlayerColor
import app.chesstier.journey.CommonBoardSet
import app.chesstier.review.KeyMoment
import app.chesstier.speech.SpeechEngine
import app.chesstier.speech.SpeechQueue
import app.chesstier.speech.VoiceSpec
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** O motor joga e1 mate do tolo: e7e5, d8h4. */
private class ScriptedBlack : ChessEngine {
    private val q = ArrayDeque(listOf("e7e5", "d8h4"))
    override suspend fun start(settings: EngineSettings) {}
    override suspend fun stop() {}
    override suspend fun bestMove(game: ChessGame): Move = Move.fromUci(q.removeFirst())!!
    override suspend fun analyse(game: ChessGame, depth: Int) = EngineAnalysis(null, emptyList())
}

private class Recording : SpeechEngine {
    val spoken = mutableListOf<String>()
    override val available = true
    override fun speak(text: String, voice: VoiceSpec, onDone: () -> Unit) { spoken += text; onDone() }
    override fun stop() {}
}

/**
 * AC-JOG-12 (#790, fase 1): o Jogo livre não tem tutor. Nem com a Sarah já apresentada (o pior caso) sai voz ou balão,
 * na partida ou na revisão; a partida fica marcada como livre. O controle prova que o teste enxerga a fala quando a partida não é livre.
 */
class FreeGameHasNoTutorTest {
    private val setup = FreeMatchSetup(EngineKind.STOCKFISH, 1500, FreeMatchColor.WHITE, CommonBoardSet.FIRI)

    private class Rig(val facade: TrainingFacade, val voice: Recording)

    private suspend fun rig(): Rig {
        val voice = Recording()
        val queue = SpeechQueue(voice, CoroutineScope(Dispatchers.Default))
        val facade = TrainingFacade(
            random = Random(1), board = MockChessnutBoard(), engine = ScriptedBlack(), analyst = MaterialAnalysisEngine(), speech = queue,
        ).also { it.assumePresented("sarah") }
        facade.setTeachMode(TeachMode.NEVER)
        return Rig(facade, voice)
    }

    private suspend fun Rig.playFoolsMate(free: Boolean) {
        if (free) { facade.beginFreeMatch(setup); facade.startMarkedGame(null) } else facade.startGame(PlayerColor.WHITE)
        facade.simulateUci("f2f3")
        withTimeout(15_000) { facade.moves.let { f -> while (f.value.size < 2) kotlinx.coroutines.delay(5) } }
        facade.simulateUci("g2g4")
        withTimeout(20_000) { while (facade.recentGames.value.isEmpty()) kotlinx.coroutines.delay(10) }
        kotlinx.coroutines.delay(500)
    }

    @Test
    fun freeGameHasNoTutorVoiceNorBalloonEvenWithSarahPresented() = runTest { // AC-JOG-12
        withContext(Dispatchers.Default) {
            val r = rig()
            val feedBefore = r.facade.coachFeed.value
            r.playFoolsMate(free = true)
            assertEquals(emptyList(), r.voice.spoken, "voz de tutor no Jogo livre")
            assertEquals(feedBefore, r.facade.coachFeed.value, "balão de tutor no Jogo livre")
            assertTrue(r.facade.recentGames.value.first().free, "a partida livre fica marcada no histórico")
            assertTrue(r.facade.lastReviewTutorless.value)
        }
    }

    @Test
    fun controlRegularGameStillSpeaksAndComments() = runTest { // AC-JOG-12 (controle: a regra é só do Jogo livre)
        withContext(Dispatchers.Default) {
            val r = rig()
            val feedBefore = r.facade.coachFeed.value
            r.playFoolsMate(free = false)
            assertTrue(r.facade.coachFeed.value.size > feedBefore.size, "fora do Jogo livre o tutor comenta")
            assertFalse(r.facade.recentGames.value.first().free)
            assertFalse(r.facade.lastReviewTutorless.value)
        }
    }

    @Test
    fun reviewOfAFreeGameWorksButHasNoTutor() = runTest { // AC-JOG-12
        withContext(Dispatchers.Default) {
            val r = rig()
            r.playFoolsMate(free = true)
            val record = r.facade.recentGames.value.first()
            val feedBefore = r.facade.coachFeed.value
            assertTrue(r.facade.openReview(record), "a revisão da partida livre abre")
            val state = assertNotNull(r.facade.review.value)
            assertTrue(state.tutorless)
            assertTrue(state.arrows.isNotEmpty(), "as setas e o detalhe seguem")
            r.facade.reviewStep(+1)
            kotlinx.coroutines.delay(300)
            assertEquals(emptyList(), r.facade.reviewScript.value)
            assertEquals(feedBefore, r.facade.coachFeed.value, "balão na revisão da livre")
            assertEquals(emptyList(), r.voice.spoken)
        }
    }

    @Test
    fun oldRecordsWithoutTheFlagAreNotFree() { // AC-JOG-12 critério 4
        assertFalse(GameRecord().free)
        val decoded = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }.decodeFromString(GameRecord.serializer(), """{"id":"x","result":"1-0"}""")
        assertFalse(decoded.free)
    }
}
