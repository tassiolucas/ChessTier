package app.chesstier

import app.chesstier.analysis.MaterialAnalysisEngine
import app.chesstier.board.MockChessnutBoard
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.coach.director.CoachWriter
import app.chesstier.coach.director.CommentaryEvent
import app.chesstier.coach.director.Intent
import app.chesstier.coach.director.UtteranceSpec
import app.chesstier.coach.director.WriterContext
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.SessionRepository
import app.chesstier.engine.ChessEngine
import app.chesstier.engine.EngineAnalysis
import app.chesstier.engine.EngineSettings
import app.chesstier.game.PlayerColor
import app.chesstier.insight.Concept
import app.chesstier.insight.ConceptHit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private class LessonChipEngine : ChessEngine {
    override suspend fun start(settings: EngineSettings) {}
    override suspend fun stop() {}
    override suspend fun bestMove(game: ChessGame): Move = Move.fromUci("e7e5")!!
    override suspend fun analyse(game: ChessGame, depth: Int) = EngineAnalysis(null, emptyList())
}

private class LessonChipSilentWriter : CoachWriter {
    override suspend fun write(spec: UtteranceSpec, ctx: WriterContext): String? = null
}

/** O chip "Ver lição" e a pausa do relógio, com a partida em andamento (#579). */
class LessonChipFacadeTest {
    private fun facade(writer: CoachWriter? = null) = TrainingFacade(
        random = Random(1), board = MockChessnutBoard(), engine = LessonChipEngine(),
        analyst = MaterialAnalysisEngine(), sessions = SessionRepository(InMemoryKeyValueStore()),
        writer = writer ?: app.chesstier.coach.director.BasicCoachWriter(),
    )

    private val forkPraise = UtteranceSpec(Intent.PRAISE, focus = ConceptHit(Concept.FORK), event = CommentaryEvent.T1)
    private val plainPraise = UtteranceSpec(Intent.PRAISE, focus = ConceptHit(Concept.CHECKMATE), event = CommentaryEvent.T1)

    private suspend fun realTime(ms: Long = 80) = withContext(Dispatchers.Default) { delay(ms) }
    private fun TrainingFacade.white() = remainingMs(PlayerColor.WHITE)!!

    /** AC-JOG-14 (#771): a Sarah segue comentando a jogada de garfo; o balão não traz botão de lição (a facade nem tem mais o destino). */
    @Test fun theMatchSpeechKeepsCommentingWithoutALessonButton() = runTest {
        val f = facade()
        f.startGame(PlayerColor.WHITE)
        val said = f.speak(forkPraise)
        assertNotNull(said, "AC-JOG-14: a Sarah continua comentando")
        assertEquals(said, f.coachText.value)
        f.speak(plainPraise)
        assertEquals(f.coachText.value.isNotBlank(), true)
    }

    @Test fun noSpeechWithoutALiveWriter() = runTest {
        val f = facade(LessonChipSilentWriter())
        f.startGame(PlayerColor.WHITE)
        assertNull(f.speak(forkPraise), "redator mudo: nada no balão")
        assertNull(f.speak(null))
    }

    /** AC-REV-10 (#771): abrir uma lição pela revisão e voltar mantém a revisão no mesmo momento; a saída seguinte a fecha. */
    @Test fun openingALessonFromTheReviewKeepsItOpenForTheReturn() = runTest {
        val f = facade()
        val moment = app.chesstier.review.KeyMoment(
            9, "Qg4", "d1g4", true, "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1", quality = "BLUNDER",
            playerWinBefore = 80.0, playerWinAfter = 30.0, conceptIds = listOf("hangs_piece"),
        )
        assertTrue(f.openReview(app.chesstier.data.GameRecord(id = "g", result = "0-1", keyMoments = listOf(moment))))
        f.openLessonFromReview()
        f.closeReview() // a tela de jogo sai de cena ao abrir a lição
        assertNotNull(f.review.value, "a revisão tem que estar lá na volta")
        f.closeReview() // Fechar / Voltar de verdade
        assertNull(f.review.value)
    }
}

/** #653: HOME + force-stop — o ON_PAUSE salva a sessão com o relógio parado. */
class BackgroundSaveTest {
    private fun facade(sessions: SessionRepository) = TrainingFacade(
        random = Random(1), board = MockChessnutBoard(), engine = LessonChipEngine(),
        analyst = MaterialAnalysisEngine(), sessions = sessions,
        writer = app.chesstier.coach.director.BasicCoachWriter(),
    )

    private suspend fun realTime(ms: Long = 80) = withContext(Dispatchers.Default) { delay(ms) }

    @Test fun pausingSavesTheElapsedTimeAndPausesTheClock() = runTest {
        val sessions = SessionRepository(InMemoryKeyValueStore())
        val f = facade(sessions)
        f.startGame(PlayerColor.WHITE)
        realTime()
        f.pauseForBackground()
        val saved = sessions.load()!!
        val frozen = f.remainingMs(PlayerColor.WHITE)!!
        assertEquals(frozen, saved.clockWhiteMs, "a sessão guarda o tempo corrido até o ON_PAUSE")
        realTime()
        assertEquals(frozen, f.remainingMs(PlayerColor.WHITE), "o relógio fica parado em segundo plano")
        f.resumeFromBackground()
        realTime()
        assertNotEquals(frozen, f.remainingMs(PlayerColor.WHITE), "o relógio volta no primeiro plano")
    }

    /** Guarda quais gravações foram síncronas: só essas sobrevivem a um force-stop logo após o HOME. */
    private class DurabilityStore : app.chesstier.data.KeyValueStore {
        val map = mutableMapOf<String, String>()
        val durable = mutableMapOf<String, String>()
        override fun getString(key: String) = map[key]
        override fun putString(key: String, value: String) { map[key] = value }
        override fun putStringDurable(key: String, value: String) { map[key] = value; durable[key] = value }
    }

    @Test fun risingClockElapsedTimeIsWrittenSynchronouslyOnPause() = runTest {
        val store = DurabilityStore()
        val f = facade(SessionRepository(store))
        f.beginFreeMatch(app.chesstier.game.FreeMatchSetup(
            app.chesstier.engine.EngineKind.STOCKFISH, 1100, app.chesstier.game.FreeMatchColor.WHITE,
            app.chesstier.journey.CommonBoardSet.CLASSICO, clock = null,
        )) // sem relógio: modo crescente
        f.startGame(PlayerColor.WHITE)
        f.pauseGame()
        store.durable.clear()
        f.resumeGame()
        realTime(120)
        f.pauseForBackground()
        val raw = store.durable[SessionRepository.KEY]
        assertNotNull(raw, "o ON_PAUSE grava com commit, não apply")
        val saved = SessionRepository(InMemoryKeyValueStore().also { it.putString(SessionRepository.KEY, raw) }).load()!!
        assertEquals("RISING", saved.clockMode)
        assertEquals(f.remainingMs(PlayerColor.WHITE), saved.clockWhiteMs, "inclui o tempo corrido do relógio crescente")
        assertTrue(saved.clockWhiteMs!! >= 100, "o tempo corrido desde o último lance foi salvo")
    }

    @Test fun returningDoesNotResumeAClockTheTabAlreadyPaused() = runTest {
        val f = facade(SessionRepository(InMemoryKeyValueStore()))
        f.startGame(PlayerColor.WHITE)
        f.pauseGame() // saiu da aba antes do HOME
        f.pauseForBackground()
        val frozen = f.remainingMs(PlayerColor.WHITE)
        f.resumeFromBackground()
        realTime()
        assertEquals(frozen, f.remainingMs(PlayerColor.WHITE), "quem parou foi a aba, não o segundo plano")
    }

    @Test fun backgroundWithoutAGameIsSafe() = runTest {
        val f = facade(SessionRepository(InMemoryKeyValueStore()))
        f.pauseForBackground()
        f.resumeFromBackground()
    }
}
