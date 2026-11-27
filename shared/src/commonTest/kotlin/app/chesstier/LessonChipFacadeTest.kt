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

    @Test fun thereIsNoChipBeforeAnyReasonSpeech() = runTest {
        assertNull(facade().coachChip.value)
    }

    @Test fun pausingAndResumingForALessonIsSafeWithoutAGame() = runTest {
        val f = facade()
        f.resumeFromLesson()
        f.pauseForLesson()
        f.resumeFromLesson()
        assertNull(f.coachChip.value)
    }

    @Test fun theClockStopsWhenTheChipIsTappedAndRunsAgainOnReturn() = runTest {
        val f = facade()
        f.startGame(PlayerColor.WHITE)
        val t0 = f.white()
        realTime()
        assertNotEquals(t0, f.white(), "o relógio da partida deveria andar")

        f.pauseForLesson()
        val frozen = f.white()
        realTime()
        assertEquals(frozen, f.white(), "o relógio devia parar no chip")

        f.resumeFromLesson()
        realTime()
        assertNotEquals(frozen, f.white(), "o relógio devia voltar ao retornar da lição")
    }

    @Test fun returningFromALessonDoesNotResumeAClockSomeoneElsePaused() = runTest {
        val f = facade()
        f.startGame(PlayerColor.WHITE)
        f.pauseGame() // a pessoa saiu da aba; o chip não foi tocado
        val frozen = f.white()
        f.resumeFromLesson()
        realTime()
        assertEquals(frozen, f.white(), "só o chip desfaz a pausa do chip")
        f.pauseForLesson()
        f.resumeFromLesson()
        f.resumeFromLesson() // a segunda volta não faz nada
        realTime()
        assertNotEquals(frozen, f.white())
    }

    @Test fun theChipAppearsWithTheSpeechAndGoesAwayWithTheNextOne() = runTest {
        val f = facade()
        f.startGame(PlayerColor.WHITE)
        assertNull(f.coachChip.value, "a partida começa sem chip")

        val said = f.speak(forkPraise)
        assertEquals(said, f.coachText.value)
        assertEquals("Ver lição: Garfo", f.coachChip.value?.label)

        f.speak(plainPraise) // fala nova, sem destino
        assertNull(f.coachChip.value, "o chip da fala anterior não fica no balão da seguinte")

        f.speak(forkPraise)
        assertEquals("Ver lição: Garfo", f.coachChip.value?.label)
        f.takeBack() // uma fala que não passa pelo diretor (aviso) também troca o balão
        assertNull(f.coachChip.value)
    }

    @Test fun noChipWithoutALiveSpeech() = runTest {
        val f = facade(LessonChipSilentWriter())
        f.startGame(PlayerColor.WHITE)
        assertNull(f.speak(forkPraise))
        assertNull(f.coachChip.value, "redator mudo: nada no balão, nenhum chip")
        assertNull(f.speak(null))
        assertNull(f.coachChip.value)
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
