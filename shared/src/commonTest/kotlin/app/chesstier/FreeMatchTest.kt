package app.chesstier

import app.chesstier.analysis.MaterialAnalysisEngine
import app.chesstier.board.MockChessnutBoard
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.coach.director.TeachMode
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.LocalProgressRepository
import app.chesstier.engine.ChessEngine
import app.chesstier.engine.EngineAnalysis
import app.chesstier.engine.EngineKind
import app.chesstier.engine.EngineSettings
import app.chesstier.game.FreeClockCategory
import app.chesstier.game.FreeEloPreset
import app.chesstier.game.FreeMatchColor
import app.chesstier.game.FreeMatchSetup
import app.chesstier.game.PlayerColor
import app.chesstier.game.TimeControl
import app.chesstier.game.freeOpponentSpec
import app.chesstier.game.presetFreeElo
import app.chesstier.game.snapFreeElo
import app.chesstier.journey.CommonBoardSet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

private class FreeMatchEngine : ChessEngine {
    val started = mutableListOf<EngineSettings>()
    override suspend fun start(settings: EngineSettings) { started += settings }
    override suspend fun stop() {}
    override suspend fun bestMove(game: ChessGame): Move = game.legalMoves().first()
    override suspend fun analyse(game: ChessGame, depth: Int) = EngineAnalysis(null, emptyList())
}

/** Free match (#269): the player picks engine, Elo, colour, board and clock; the story is untouched. */
class FreeMatchTest {
    private val setup = FreeMatchSetup(EngineKind.STOCKFISH, 1500, FreeMatchColor.BLACK, CommonBoardSet.FIRI, TimeControl(300_000))

    private suspend fun facade(engine: ChessEngine) = TrainingFacade(
        random = Random(1), board = MockChessnutBoard(), engine = engine,
        progress = LocalProgressRepository(InMemoryKeyValueStore()),
    ).also { it.setTeachMode(TeachMode.NEVER); it.initialize() }

    @Test
    fun startsWithTheChosenEngineEloColourBoardAndClock() = runTest {
        val engine = FreeMatchEngine()
        val facade = facade(engine)
        facade.beginFreeMatch(setup)
        facade.startMarkedGame(null)
        val settings = engine.started.last()
        assertEquals(EngineKind.STOCKFISH, settings.kind)
        assertEquals(1500, settings.elo)
        assertEquals(PlayerColor.BLACK, facade.userColor.value)
        assertEquals(CommonBoardSet.FIRI, facade.boardPreference.selected)
        assertTrue((facade.remainingMs(PlayerColor.WHITE) ?: 0) > 200_000)
    }

    /** AC-JOG-13 critério 5: com tutor escolhido a partida usa o Elo do setup e não é reajustada pela faixa do tutor. */
    @Test
    fun chosenTutorKeepsTheFixedEloOfTheSetup() = runTest {
        val engine = FreeMatchEngine()
        val facade = facade(engine)
        facade.beginFreeMatch(setup.copy(elo = 900, tutorId = "carol"))
        assertEquals("carol", facade.freeTutorId)
        facade.startMarkedGame("carol")
        assertEquals(900, engine.started.last().elo)
    }

    /** AC-JOG-12 x AC-JOG-13 critério 5: motor = sem tutor; tutor escolhido = partida contra ele (busto/nome), e a próxima partida com o motor volta a ser sem tutor. */
    @Test
    fun tutorlessOnlyWhenTheEngineIsTheOpponent() = runTest {
        val facade = facade(FreeMatchEngine())
        facade.beginFreeMatch(setup.copy(tutorId = "carol"))
        facade.startMarkedGame("carol")
        assertFalse(facade.tutorlessGame)
        facade.beginFreeMatch(setup)
        facade.startMarkedGame(null)
        assertTrue(facade.tutorlessGame)
    }

    /** AC-JOG-13 critério 2: o facade só lista o tutor depois que a pessoa o viu apresentado nas Lições. */
    @Test
    fun onlyAPresentedTutorIsOffered() = runTest {
        val facade = facade(FreeMatchEngine())
        assertEquals(emptyList(), facade.presentedTutors())
        facade.markIntroVideoSeen("sarah")
        assertEquals(listOf("sarah"), facade.presentedTutors())
    }

    @Test
    fun resultKeepsStoryRatingJourneyAndTrail() = runTest {
        val facade = facade(FreeMatchEngine())
        val rating = facade.profile.value.estimatedRating
        val journey = facade.journey.value
        val trail = facade.trailProgress()
        facade.beginFreeMatch(setup)
        facade.startMarkedGame(null)
        facade.resign()
        assertEquals("1-0", facade.gameOver.value?.result)
        assertEquals(rating, facade.profile.value.estimatedRating)
        assertEquals(0, facade.profile.value.gamesPlayed)
        assertEquals(journey, facade.journey.value)
        assertEquals(trail, facade.trailProgress())
        assertEquals(1, facade.recentGames.value.size)
    }

    /** AC-JOG-11 / #677: a partida livre não mexe em lições (conhecimento, estatísticas por conceito); o subtítulo promete isso. */
    @Test
    fun freeMatchLeavesLessonProgressUntouched() = runTest {
        val progress = LocalProgressRepository(InMemoryKeyValueStore())
        val facade = TrainingFacade(random = Random(1), board = MockChessnutBoard(), engine = FreeMatchEngine(), progress = progress)
            .also { it.setTeachMode(TeachMode.NEVER); it.initialize() }
        val stats = progress.getStats()
        val knowledge = progress.getKnowledge()
        val concepts = progress.conceptUses()
        facade.beginFreeMatch(setup)
        facade.startMarkedGame(null)
        facade.resign()
        assertEquals(1, facade.recentGames.value.size)
        assertEquals(stats, progress.getStats(), "stats.v1 mudou na partida livre")
        assertEquals(knowledge, progress.getKnowledge(), "knowledge.v1 mudou na partida livre")
        assertEquals(concepts, progress.conceptUses(), "concepts.v1 mudou na partida livre")
    }

    /** AC-JOG-11 / #677: a UI precisa saber que a partida é livre para tirar "ANDAR" e o aviso de primeira partida. */
    @Test
    fun knowsWhenTheMatchIsFree() = runTest {
        val facade = facade(FreeMatchEngine())
        assertTrue(!facade.inFreeMatch)
        facade.beginFreeMatch(setup)
        assertTrue(facade.inFreeMatch)
    }

    /** Engine (white) that walks into the fool's mate: f3, g4, then the player (black) mates with ...Qh4#. */
    private class FoolsMateEngine : ChessEngine {
        private val replies = ArrayDeque(listOf("f2f3", "g2g4"))
        override suspend fun start(settings: EngineSettings) {}
        override suspend fun stop() {}
        override suspend fun bestMove(game: ChessGame): Move = Move.fromUci(replies.removeFirst())!!
        override suspend fun analyse(game: ChessGame, depth: Int) = EngineAnalysis(null, emptyList())
    }

    private suspend fun <T> real(block: suspend () -> T): T = withContext(Dispatchers.Default) { block() }

    private suspend fun freshFacade(engine: ChessEngine, progress: LocalProgressRepository) =
        TrainingFacade(random = Random(1), board = MockChessnutBoard(), engine = engine, progress = progress, analyst = MaterialAnalysisEngine(1))
            .also { it.setTeachMode(TeachMode.NEVER); it.initialize() }

    /** AC-JOG-11 / #677: com a análise assíncrona do fim, a partida livre segue livre (UI e progresso) até a tela de fim fechar. */
    private suspend fun assertFreeUntilEndScreenCloses(engine: ChessEngine, free: FreeMatchSetup, finish: suspend (TrainingFacade) -> Unit) {
        val progress = LocalProgressRepository(InMemoryKeyValueStore())
        val facade = freshFacade(engine, progress)
        val stats = progress.getStats()
        val knowledge = progress.getKnowledge()
        val concepts = progress.conceptUses()
        facade.beginFreeMatch(free)
        facade.startMarkedGame(null)
        finish(facade)
        real { withTimeout(15_000) { facade.gameOver.first { it != null } } }
        assertTrue(facade.inFreeMatch, "fim de partida: já não é livre antes de a análise terminar")
        real { withTimeout(20_000) { facade.recentGames.first { it.isNotEmpty() } } }
        real { delay(300) }
        assertTrue(facade.inFreeMatch, "fim de partida: deixou de ser livre com a tela de fim aberta")
        assertEquals(concepts, progress.conceptUses(), "concepts.v1 mudou ao fim da partida livre")
        assertEquals(stats, progress.getStats(), "stats.v1 mudou ao fim da partida livre")
        assertEquals(knowledge, progress.getKnowledge(), "knowledge.v1 mudou ao fim da partida livre")
        facade.leaveMatch()
        assertTrue(!facade.inFreeMatch, "fechada a tela de fim, o modo livre tem de acabar")
    }

    private val blackSetup = FreeMatchSetup(EngineKind.STOCKFISH, 1500, FreeMatchColor.BLACK, CommonBoardSet.FIRI, TimeControl(300_000))

    @Test
    fun freeStaysFreeWhenTheGameEndsByCheckmate() = runTest {
        assertFreeUntilEndScreenCloses(FoolsMateEngine(), blackSetup) { f ->
            real { withTimeout(15_000) { f.moves.first { it.isNotEmpty() } } }
            f.simulateUci("e7e5")
            real { withTimeout(15_000) { f.moves.first { it.size >= 3 } } }
            f.simulateUci("d8h4")
        }
    }

    @Test
    fun freeStaysFreeWhenTheGameEndsByResignation() = runTest {
        assertFreeUntilEndScreenCloses(FreeMatchEngine(), setup) { it.resign() }
    }

    @Test
    fun freeStaysFreeWhenTheGameEndsOnTime() = runTest {
        val quick = setup.copy(clock = TimeControl(300))
        assertFreeUntilEndScreenCloses(FreeMatchEngine(), quick) { f ->
            real { delay(600) }
            f.checkFlag()
        }
    }

    /**
     * AC-JOG-10 / #757: a partida livre NÃO dá Elo (decisão do Dono, 30/11). Vencer não muda o Elo
     * e a tela de fim não recebe a celebração "ELO GANHO +N" (eloChange fica nulo).
     */
    @Test
    fun winningAFreeMatchNeitherChangesEloNorShowsEloGained() = runTest {
        val progress = LocalProgressRepository(InMemoryKeyValueStore())
        val facade = freshFacade(FoolsMateEngine(), progress)
        val before = progress.getProfile().estimatedRating
        facade.beginFreeMatch(blackSetup)
        facade.startMarkedGame(null)
        real { withTimeout(15_000) { facade.moves.first { it.isNotEmpty() } } }
        facade.simulateUci("e7e5")
        real { withTimeout(15_000) { facade.moves.first { it.size >= 3 } } }
        facade.simulateUci("d8h4")
        real { withTimeout(15_000) { facade.gameOver.first { it != null } } }
        assertEquals("0-1", facade.gameOver.value?.result)
        real { withTimeout(20_000) { facade.recentGames.first { it.isNotEmpty() } } }
        real { delay(300) }
        assertEquals(before, progress.getProfile().estimatedRating, "o Elo salvo mudou na partida livre")
        assertEquals(before, facade.profile.value.estimatedRating, "o Elo do perfil mudou na partida livre")
        assertEquals(null, facade.eloChange.value, "a tela final mostra ganho de Elo na partida livre")
    }

    /** O controle: fora da livre, a partida terminada não vira livre. */
    @Test
    fun storyGameIsNeverFree() = runTest {
        val facade = facade(FreeMatchEngine())
        facade.startGame(PlayerColor.WHITE)
        facade.resign()
        assertTrue(!facade.inFreeMatch)
    }

    @Test
    fun maiaOnlyPlaysItsBins() {
        assertEquals(EngineKind.HUMAN_MAIA, freeOpponentSpec(EngineKind.HUMAN_MAIA, 400).kind)
        assertEquals(1100, freeOpponentSpec(EngineKind.HUMAN_MAIA, 400).maiaBin)
        assertEquals(1900, freeOpponentSpec(EngineKind.HUMAN_MAIA, 2800).maiaBin)
        assertEquals(1500, freeOpponentSpec(EngineKind.HUMAN_MAIA, 1540).maiaBin)
    }

    @Test
    fun stockfishPlaysEveryEloEvenInsideTheMaiaRange() {
        val mid = freeOpponentSpec(EngineKind.STOCKFISH, 1500)
        assertEquals(EngineKind.STOCKFISH, mid.kind)
        assertEquals(1500, mid.elo)
        assertEquals(1320, freeOpponentSpec(EngineKind.STOCKFISH, 1200).elo)
        assertEquals(EngineKind.STOCKFISH, freeOpponentSpec(EngineKind.STOCKFISH, 600).kind)
        assertEquals(3190, freeOpponentSpec(EngineKind.STOCKFISH, 3500).elo)
    }
}

class FreeMatchPickerTest {
    @Test
    fun sliderSnapsToStepsOf50InsideTheEngineRange() {
        assertEquals(1500, snapFreeElo(EngineKind.STOCKFISH, 1512f))
        assertEquals(1550, snapFreeElo(EngineKind.STOCKFISH, 1526f))
        assertEquals(1100, snapFreeElo(EngineKind.HUMAN_MAIA, 600f))
        assertEquals(1900, snapFreeElo(EngineKind.HUMAN_MAIA, 2500f))
        assertEquals(0, snapFreeElo(EngineKind.STOCKFISH, -30f))
        assertEquals(3150, snapFreeElo(EngineKind.STOCKFISH, 3170f))
    }

    @Test
    fun sliderTopOfStockfishIsReachable() {
        assertEquals(3190, snapFreeElo(EngineKind.STOCKFISH, 3200f))
        assertEquals(3190, snapFreeElo(EngineKind.STOCKFISH, 3190f))
    }

    @Test
    fun switchingToMaiaPullsTheEloIntoItsRange() {
        assertEquals(1100, snapFreeElo(EngineKind.HUMAN_MAIA, 600f))
    }

    @Test
    fun setupDestinationSurvivesSavedState() {
        assertEquals(app.chesstier.navigation.Destination.FreeSetup, app.chesstier.navigation.Destination.fromKey("free-setup"))
    }
}

/** Editable Elo and clock categories of the free match picker (#308, board 5f). */
class FreeMatchEloAndClockTest {
    @Test
    fun shortcutsPickBeginnerTrainingAndChallengeElo() {
        assertEquals(600, presetFreeElo(EngineKind.STOCKFISH, FreeEloPreset.BEGINNER))
        assertEquals(1200, presetFreeElo(EngineKind.STOCKFISH, FreeEloPreset.TRAINING))
        assertEquals(1800, presetFreeElo(EngineKind.STOCKFISH, FreeEloPreset.CHALLENGE))
        assertEquals(1100, presetFreeElo(EngineKind.HUMAN_MAIA, FreeEloPreset.BEGINNER))
    }

    @Test
    fun eachCategoryOffersItsRhythmsWithBaseAndIncrement() {
        fun rhythms(c: FreeClockCategory) = c.rhythms.map { it.initialMs to it.incrementMs }
        assertEquals(listOf(60_000L to 0L, 120_000L to 1_000L), rhythms(FreeClockCategory.BULLET))
        assertEquals(listOf(180_000L to 0L, 180_000L to 2_000L, 300_000L to 0L), rhythms(FreeClockCategory.BLITZ))
        assertEquals(listOf(600_000L to 0L, 900_000L to 10_000L), rhythms(FreeClockCategory.RAPID))
        assertEquals(listOf(1_800_000L to 0L, 5_400_000L to 30_000L), rhythms(FreeClockCategory.CLASSIC))
    }

    @Test
    fun theDefaultSetupHasNoClock() {
        assertNull(FreeMatchSetup(EngineKind.STOCKFISH, 1500, FreeMatchColor.WHITE, CommonBoardSet.FIRI).clock)
    }
}
