package app.chesstier

import app.chesstier.board.MockChessnutBoard
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.coach.director.TeachMode
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.LocalProgressRepository
import app.chesstier.engine.ChessEngine
import app.chesstier.engine.EngineAnalysis
import app.chesstier.engine.EngineSettings
import app.chesstier.lessons.LessonFormat
import app.chesstier.lessons.TutorLessons
import app.chesstier.lessons.Lesson
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import app.chesstier.journey.EloRules
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private class ElosEngine(private vararg val replies: String) : ChessEngine {
    val elos = mutableListOf<Int>()
    private var next = 0
    override suspend fun start(settings: EngineSettings) { elos += settings.elo }
    override suspend fun stop() {}
    override suspend fun bestMove(game: ChessGame): Move =
        replies.getOrNull(next++)?.let { Move.fromUci(it) } ?: game.legalMoves().first()
    override suspend fun analyse(game: ChessGame, depth: Int) = EngineAnalysis(null, emptyList())
}

/** Match against a trail resident (#235): stop start position, strength, and completion without touching the Elo. */
class LessonMatchTest {
    private val mateInOne = "6k1/5ppp/8/8/8/8/8/R5K1 w - - 0 1"
    private val mateInOneAgainstUs = "r6k/8/8/8/8/8/5PPP/6K1 w - - 0 1"

    private fun trailWith(fen: String): TutorLessons {
        val stop = Lesson(1, "Test", TutorLessons.SARAH.lessons[0].level, LessonFormat.ShortGame(fen))
        return TutorLessons("sarah", "t", "b", listOf(stop) + TutorLessons.SARAH.lessons.drop(1))
    }

    private suspend fun facade(engine: ElosEngine) = TrainingFacade(
        // Seed 2: the weakening engine (#329) draws from this Random, and the scripted reply must not be replaced by a random move.
        random = Random(2), board = MockChessnutBoard(), engine = engine,
        progress = LocalProgressRepository(InMemoryKeyValueStore()),
    ).also { it.setTeachMode(TeachMode.NEVER); it.initialize() }

    private suspend fun TrainingFacade.start(trail: TutorLessons) {
        beginTrailMatch(trail.lessons[0], trail)
        startMarkedGame(null)
    }

    @Test
    fun shortGameStartsFromTheMidgamePosition() = runTest {
        val facade = facade(ElosEngine())
        facade.start(trailWith(mateInOne))
        assertEquals(mateInOne, facade.fen.value)
    }

    /** #625: 11 → voltar → 12 abria a 12 com a posição da 11 (o jogo aberto da outra lição era mantido). */
    @Test
    fun enteringAnotherLessonMatchStartsFromItsOwnPosition() = runTest {
        val facade = facade(ElosEngine())
        val trail = TutorLessons.SARAH
        val eleven = trail.lessons.first { it.number == 11 }
        val twelve = trail.lessons.first { it.number == 12 }
        facade.beginTrailMatch(eleven, trail)
        facade.startMarkedGame(null)
        assertEquals((eleven.kind as LessonFormat.ShortGame).startFen, facade.fen.value)
        facade.leaveMatch() // voltar: o jogo da 11 continua aberto
        facade.beginTrailMatch(twelve, trail)
        facade.startMarkedGame(null)
        assertEquals((twelve.kind as LessonFormat.ShortGame).startFen, facade.fen.value)
        assertEquals(app.chesstier.lessons.ResidentRoster.forStop(trail, twelve), facade.resident.value, "o oponente é o da 12")
    }

    /** #625: o "Assunto novo" é o tema da lição, não o próximo conhecimento da árvore; a abertura aparece no balão. */
    @Test
    fun theLessonGameOpensWithItsOwnTopicAndTheOpeningLine() = runTest {
        val facade = facade(ElosEngine())
        val trail = TutorLessons.SARAH
        val stop = trail.lessons.first { it.number == 11 }
        facade.beginTrailMatch(stop, trail)
        facade.speakLessonOpening("Abertura da lição.")
        assertEquals("Abertura da lição.", facade.coachFeed.value.first(), "a abertura é o que o balão mostra")
        facade.startMarkedGame(null)
        val said = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            kotlinx.coroutines.withTimeout(20_000) {
                while (facade.coachFeed.value.none { it.startsWith("Assunto novo") }) kotlinx.coroutines.delay(20)
                facade.coachFeed.value.first { it.startsWith("Assunto novo") }
            }
        }
        assertEquals("Assunto novo para hoje: ${stop.name}.", said)
    }

    @Test
    fun theMarkedMatchNamesItsResidentUntilAnotherMatchIsMarked() = runTest {
        val facade = facade(ElosEngine())
        val trail = TutorLessons.SARAH
        facade.beginTrailMatch(trail.lessons.first { it.number == 9 }, trail)
        assertEquals("sarah_a", facade.resident.value?.id)
        facade.beginProof("sarah")
        assertEquals(null, facade.resident.value)
    }

    @Test
    fun winningCompletesTheStopAndPaysALessonWin() = runTest {
        val facade = facade(ElosEngine())
        val before = facade.profile.value.estimatedRating
        facade.start(trailWith(mateInOne))
        facade.simulateUci("a1a8")
        assertEquals("1-0", facade.gameOver.value?.result)
        assertEquals(1, facade.trailProgress().completed)
        assertEquals(before + EloRules.LESSON_WIN_GAIN, facade.profile.value.estimatedRating)
    }

    @Test
    fun losingLeavesTheStopOpenAndKeepsTheRating() = runTest {
        val facade = facade(ElosEngine("a8a1"))
        val before = facade.profile.value.estimatedRating
        facade.start(trailWith(mateInOneAgainstUs))
        facade.simulateUci("g1h1")
        assertEquals("0-1", facade.gameOver.value?.result)
        assertEquals(0, facade.trailProgress().completed)
        assertEquals(before, facade.profile.value.estimatedRating)
    }

    private suspend fun TrainingFacade.startRealStop(number: Int) {
        val trail = TutorLessons.SARAH
        beginTrailMatch(trail.lessons.first { it.number == number }, trail)
        startMarkedGame(null)
    }

    @Test
    fun botPlaysAtTheResidentsStrengthOfTheRealStop() = runTest {
        val engine = ElosEngine()
        facade(engine).startRealStop(10)
        assertEquals(100, engine.elos.lastOrNull())
    }

    @Test
    fun residentStaysForTheClosingLineThenAnUnmarkedGameDropsIt() = runTest {
        val facade = facade(ElosEngine())
        facade.startRealStop(9)
        assertEquals("sarah_a", facade.resident.value?.id)
        facade.resign()
        assertEquals("sarah_a", facade.resident.value?.id)
        facade.startGame(app.chesstier.game.PlayerColor.WHITE)
        assertEquals(null, facade.resident.value)
    }

    @Test
    fun anUnmarkedGameAfterAWonResidentGameHasNoResident() = runTest {
        val facade = facade(ElosEngine())
        // Real stop 9 (resident sarah_a) with a mate-in-one start, so the win is reachable in one move.
        val real = TutorLessons.SARAH
        val stop = real.lessons.first { it.number == 9 }
        val mating = stop.copy(kind = LessonFormat.ShortGame(mateInOne))
        val trail = TutorLessons(real.tutorId, real.theme, real.tutorName, real.lessons.map { if (it.number == 9) mating else it })
        facade.beginTrailMatch(mating, trail)
        facade.startMarkedGame(null)
        assertEquals("sarah_a", facade.resident.value?.id)
        facade.simulateUci("a1a8")
        assertEquals("1-0", facade.gameOver.value?.result)
        facade.startGame(app.chesstier.game.PlayerColor.WHITE)
        assertEquals(null, facade.resident.value, "stale resident in an unmarked game")
    }

    @Test
    fun aLostResidentGameIsKeptForTheReview() = runTest {
        val facade = facade(ElosEngine("a8a1"))
        val trail = trailWith(mateInOneAgainstUs)
        facade.start(trail)
        facade.simulateUci("g1h1")
        assertEquals(1, facade.recentGames.value.size)
        assertEquals("0-1", facade.recentGames.value.single().result)
    }

    @Test
    fun aDefeatTakesLittleAndNeverDropsUnderTheFloorsBottom() = runTest {
        val facade = facade(ElosEngine("a8a1"))
        facade.start(trailWith(mateInOne))
        facade.simulateUci("a1a8")
        val afterWin = facade.profile.value.estimatedRating
        facade.start(trailWith(mateInOneAgainstUs))
        facade.simulateUci("g1h1")
        assertEquals(afterWin - EloRules.LESSON_LOSS, facade.profile.value.estimatedRating)
    }

    @Test
    fun devModeOpensAnyStopAndNeverSavesEloOrProgress() = runTest {
        val facade = facade(ElosEngine())
        facade.confirmDevMode()
        val before = facade.profile.value.estimatedRating
        facade.start(trailWith(mateInOne))
        facade.simulateUci("a1a8")
        assertEquals(before, facade.profile.value.estimatedRating)
        assertEquals(0, facade.trailProgress().completed)
    }

    /** AC-DEV-03: a partida de lição aberta com `fen=` começa nessa posição, sem mexer na lição real. */
    @Test
    fun aLessonMatchCanStartFromAGivenFenForQa() = runTest {
        val fen = "6k1/8/8/8/8/8/3q4/R3K2R w - - 0 1"
        val facade = facade(ElosEngine())
        val real = TutorLessons.SARAH
        val stop = real.lessons.first { it.number == 11 }
        val trail = real.withStartFen(11, fen)
        facade.beginTrailMatch(trail.lessons.first { it.number == 11 }, trail)
        facade.startMarkedGame(null)
        assertEquals(fen, facade.fen.value)
        assertEquals(stop.name, trail.lessons.first { it.number == 11 }.name)
        assertEquals(real.lessons.size, trail.lessons.size)
        assertTrue(real.lessons.first { it.number == 11 } === stop, "a trilha real não muda")
    }
}
