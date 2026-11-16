package app.chesstier.training

import app.chesstier.TrainingFacade
import app.chesstier.board.MockChessnutBoard
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.coach.director.TeachMode
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.KeyValueStore
import app.chesstier.data.LocalProgressRepository
import app.chesstier.engine.ChessEngine
import app.chesstier.engine.EngineAnalysis
import app.chesstier.engine.EngineSettings
import app.chesstier.game.PlayerColor
import app.chesstier.journey.FloorProgress
import app.chesstier.journey.JourneyProgress
import app.chesstier.journey.Roster
import app.chesstier.navigation.BackStack
import app.chesstier.navigation.Destination
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

private class ScriptedEngine(vararg replies: String) : ChessEngine {
    private val queue = ArrayDeque(replies.toList())
    override suspend fun start(settings: EngineSettings) {}
    override suspend fun stop() {}
    override suspend fun bestMove(game: ChessGame): Move =
        queue.removeFirstOrNull()?.let { Move.fromUci(it) } ?: game.legalMoves().first()
    override suspend fun analyse(game: ChessGame, depth: Int) = EngineAnalysis(null, emptyList())
}

class LessonExecutorTest {
    private val sarah = Roster.byId("sarah")!!
    private val raffi = Roster.byId("raffi")!!

    private fun journeyOf(floor: Int, progress: FloorProgress) =
        JourneyProgress(List(Roster.FLOORS) { i ->
            when {
                i + 1 < floor -> FloorProgress.Won
                i + 1 == floor -> progress
                else -> FloorProgress.Locked
            }
        })

    private fun drill(step: LessonStep) = assertIs<LessonStep.Drill>(step)

    // ---- drill ---------------------------------------------------------------------------------

    @Test
    fun theRightMoveSolvesAndShowsTheResultingBoard() {
        val drill = PositionDrill.start(LessonPosition.of("6k1/5ppp/8/8/8/8/8/R3K3 w - - 0 1", "a1a8"))
        val solved = drill.attempt("a1", "a8")
        assertTrue(solved.solved)
        assertEquals("R5k1/5ppp/8/8/8/8/8/4K3", solved.placement)
        assertFalse(solved.canPick("e1"), "no more moves once solved")
    }

    @Test
    fun aWrongLegalMoveCountsLeavesTheBoardAndHintsOnTheSecondMiss() {
        val drill = PositionDrill.start(LessonPosition.of("6k1/5ppp/8/8/8/8/8/R3K3 w - - 0 1", "a1a8"))
        assertNull(drill.hint)
        val first = drill.attempt("a1", "a2")
        assertFalse(first.solved)
        assertEquals(1, first.wrongAttempts)
        assertEquals(drill.placement, first.placement)
        assertNull(first.hint)
        assertEquals("a1" to "a8", first.attempt("a1", "a3").hint)
        assertNull(first.attempt("a1", "a3").attempt("a1", "a8").hint, "solved clears the hint")
    }

    @Test
    fun anIllegalMoveIsIgnoredWithoutCountingAsAMiss() {
        val drill = PositionDrill.start(LessonPosition.of("6k1/5ppp/8/8/8/8/8/R3K3 w - - 0 1", "a1a8"))
        assertEquals(0, drill.attempt("a1", "b3").wrongAttempts)
        assertEquals(0, drill.attempt("h7", "h6").wrongAttempts, "not the player's piece")
    }

    @Test
    fun onlyThePlayersPiecesCanBePickedAndTargetsAreLegal() {
        val drill = PositionDrill.start(LessonPosition.of("4k3/8/8/8/8/8/8/R3K3 w - - 0 1", "a1a8"))
        assertEquals(PlayerColor.WHITE, drill.userColor)
        assertTrue(drill.canPick("a1"))
        assertFalse(drill.canPick("e8"))
        assertFalse(drill.canPick("c4"))
        assertTrue("a8" in drill.targetsFrom("a1"))
        assertTrue(drill.targetsFrom("e8").isEmpty())
    }

    @Test
    fun blackToMoveMakesThePlayerBlack() {
        val drill = PositionDrill.start(LessonPosition.of("4k3/8/8/8/8/8/p7/4K3 b - - 0 1", "a2a1q"))
        assertEquals(PlayerColor.BLACK, drill.userColor)
        assertTrue(drill.canPick("a2"))
        assertFalse(drill.canPick("e1"))
    }

    @Test
    fun aPawnReachingTheLastRankPromotesToTheChosenPieceAndSolves() {
        val drill = PositionDrill.start(LessonPosition.of("7k/4P3/8/8/8/8/8/4K3 w - - 0 1", "e7e8q"))
        assertTrue(drill.attempt("e7", "e8", 'q').solved)
    }

    @Test
    fun onlyTheAskedPromotionPieceIsAccepted() {
        val drill = PositionDrill.start(LessonPosition.of("7k/4P3/8/8/8/8/8/4K3 w - - 0 1", "e7e8n"))
        val wrong = drill.attempt("e7", "e8", 'q')
        assertFalse(wrong.solved)
        assertEquals(1, wrong.wrongAttempts)
        assertTrue(drill.attempt("e7", "e8", 'n').solved)
    }

    @Test
    fun promotionWithoutAPieceIsIgnoredAndChoicesListTheFourPieces() {
        val drill = PositionDrill.start(LessonPosition.of("7k/4P3/8/8/8/8/8/4K3 w - - 0 1", "e7e8q"))
        val ignored = drill.attempt("e7", "e8")
        assertFalse(ignored.solved)
        assertEquals(0, ignored.wrongAttempts)
        assertEquals(listOf('q', 'r', 'b', 'n'), drill.promotionChoices("e7", "e8"))
        assertEquals(emptyList(), drill.promotionChoices("e1", "e2"))
    }

    @Test
    fun castlingAndEnPassantAreOfferedAsTargets() {
        val castle = PositionDrill.start(LessonPosition.of("4k3/8/8/8/8/8/8/4K2R w K - 0 1", "e1g1"))
        assertTrue("g1" in castle.targetsFrom("e1"))
        val enPassant = PositionDrill.start(LessonPosition.of("4k3/8/8/3pP3/8/8/8/4K3 w - d6 0 1", "e5d6"))
        assertTrue("d6" in enPassant.targetsFrom("e5"))
        assertTrue(enPassant.attempt("e5", "d6").solved)
    }

    // ---- run -----------------------------------------------------------------------------------

    @Test
    fun continueOpensTheLessonInProgressAtTheSavedPosition() {
        val positions = LessonPositions(mapOf("raffi_3" to 3))
        val step = drill(LessonRun.step(raffi, FloorProgress.Training(2), positions, "raffi_3"))
        assertEquals(3, step.index)
        assertEquals(7, step.total)
        assertEquals(LessonBank.positionsFor(step.lesson)!![3].fen, step.drill.position.fen)
    }

    @Test
    fun aFreshLessonStartsAtTheFirstPosition() {
        val step = drill(LessonRun.step(sarah, FloorProgress.Unlocked, LessonPositions(), "sarah_1"))
        assertEquals(0, step.index)
    }

    @Test
    fun doneLessonsAreFinishedAndFutureOrGameLessonsAreUnavailable() {
        val floor = FloorProgress.Training(2)
        assertEquals(LessonStep.Finished, LessonRun.step(raffi, floor, LessonPositions(), "raffi_2"))
        assertEquals(LessonStep.Unavailable, LessonRun.step(raffi, floor, LessonPositions(), "raffi_4"))
        assertEquals(LessonStep.Unavailable, LessonRun.step(raffi, FloorProgress.ChallengeOpen(4), LessonPositions(), "raffi_5"))
        assertEquals(LessonStep.Unavailable, LessonRun.step(raffi, FloorProgress.Locked, LessonPositions(), "raffi_1"))
        assertEquals(LessonStep.Unavailable, LessonRun.step(raffi, floor, LessonPositions(), "nope"))
        assertEquals(LessonStep.Unavailable, LessonRun.step(Roster.byId("carol")!!, FloorProgress.Unlocked, LessonPositions(), "carol_1"))
    }

    @Test
    fun savedPositionBeyondTheBankIsUnavailableNotACrash() {
        val positions = LessonPositions(mapOf("raffi_3" to 7))
        assertEquals(LessonStep.Unavailable, LessonRun.step(raffi, FloorProgress.Training(2), positions, "raffi_3"))
    }

    /** Plays the real answers through the facade, as the screen does: solve, then complete the position. */
    private suspend fun TrainingFacade.trainLesson(opponentId: String, lessonId: String) {
        val opponent = Roster.byId(opponentId)!!
        while (true) {
            val floor = journey.value.floor(opponent.floor)!!
            val step = LessonRun.step(opponent, floor, lessonPositions.value, lessonId)
            if (step !is LessonStep.Drill) return
            val answer = step.drill.position.answers.first()
            assertTrue(step.drill.attempt(answer.from, answer.to, answer.promotion).solved)
            assertTrue(completeLessonPosition(opponentId))
        }
    }

    private suspend fun trainingFacade(opponentFloor: Int, repoRating: Int? = null): Pair<TrainingFacade, LocalProgressRepository> {
        val repo = LocalProgressRepository(InMemoryKeyValueStore())
        repo.saveJourney(journeyOf(opponentFloor, FloorProgress.Unlocked))
        val facade = TrainingFacade(random = Random(1), board = MockChessnutBoard(), progress = repo)
        facade.initialize()
        repoRating?.let { facade.setPlayerElo(it) }
        return facade to repo
    }

    @Test
    fun trainingFourLessonsWithTheBankOpensTheChallengeForBothOpponents() = runTest {
        for (opponent in listOf(sarah, raffi)) {
            val (facade, repo) = trainingFacade(opponent.floor, 512)
            for (n in 1..4) {
                facade.trainLesson(opponent.id, "${opponent.id}_$n")
                assertEquals(n, facade.journey.value.floor(opponent.floor)!!.lessonsDone())
            }
            val state = TrainingUiState.from(opponent, facade.journey.value.floor(opponent.floor)!!, facade.lessonPositions.value)!!
            assertTrue(state.challengeOpen, "footer is Desafiar for ${opponent.id}")
            assertEquals(FloorProgress.ChallengeOpen(4), repo.getJourney().floor(opponent.floor))
            assertEquals(512, repo.getProfile().estimatedRating, "training never touches Elo")
        }
    }

    @Test
    fun progressMidLessonPersistsAndResumesAtTheNextPosition() = runTest {
        val (facade, repo) = trainingFacade(sarah.floor)
        repeat(2) { assertTrue(facade.completeLessonPosition("sarah")) }
        val reloaded = TrainingFacade(random = Random(1), board = MockChessnutBoard(), progress = repo)
        reloaded.initialize()
        val step = drill(LessonRun.step(sarah, reloaded.journey.value.floor(sarah.floor)!!, reloaded.lessonPositions.value, "sarah_1"))
        assertEquals(2, step.index)
    }

    // ---- proof ---------------------------------------------------------------------------------

    private suspend fun openFacade(rating: Int, engine: ChessEngine): Pair<TrainingFacade, LocalProgressRepository> {
        val repo = LocalProgressRepository(InMemoryKeyValueStore())
        repo.saveJourney(journeyOf(1, FloorProgress.ChallengeOpen(4)))
        val facade = TrainingFacade(random = Random(1), board = MockChessnutBoard(), engine = engine, progress = repo)
        facade.setTeachMode(TeachMode.NEVER)
        facade.initialize()
        facade.setPlayerElo(rating)
        return facade to repo
    }

    /** White wins by Qh5# after 1.e4 f6 2.d4 g5. */
    private suspend fun TrainingFacade.playUserWin() {
        startGame(PlayerColor.WHITE)
        simulateUci("e2e4")
        simulateUci("d2d4")
        simulateUci("d1h5")
    }

    @Test
    fun theProofGameCompletesTheFifthLessonAndNeverChangesElo() = runTest {
        val (facade, repo) = openFacade(512, ScriptedEngine("f7f6", "g7g5"))
        facade.beginProof("sarah")
        facade.playUserWin()
        assertEquals(FloorProgress.ChallengeOpen(5), facade.journey.value.floor(1))
        assertEquals(FloorProgress.ChallengeOpen(5), repo.getJourney().floor(1))
        assertEquals(512, facade.profile.value.estimatedRating)
        assertEquals(512, repo.getProfile().estimatedRating)
        assertEquals(0, repo.getProfile().gamesPlayed)
        assertNull(facade.badgeEarned.value, "the proof is not the challenge")
        assertEquals(1, repo.recentGames().size, "the game is still recorded for review")
    }

    @Test
    fun aRegularGameStillRatesThePlayerSoTheProofGuardIsMeaningful() = runTest {
        val (facade, repo) = openFacade(512, ScriptedEngine("f7f6", "g7g5"))
        facade.playUserWin()
        assertNotEquals(512, repo.getProfile().estimatedRating)
        assertEquals(1, repo.getProfile().gamesPlayed)
        assertEquals(FloorProgress.ChallengeOpen(4), facade.journey.value.floor(1))
    }

    @Test
    fun theProofFlagIsConsumedByOneGameAndClearedByAChallenge() = runTest {
        val (facade, repo) = openFacade(512, ScriptedEngine("f7f6", "g7g5", "f7f6", "g7g5"))
        facade.beginProof("sarah")
        facade.playUserWin()
        facade.beginProof("sarah")
        facade.beginChallenge(null)
        facade.playUserWin()
        assertEquals(FloorProgress.ChallengeOpen(5), facade.journey.value.floor(1), "second game was not a proof")
        assertEquals(1, repo.getProfile().gamesPlayed)
    }

    @Test
    fun leavingTheMatchWithoutPlayingDropsTheProofMark() = runTest {
        val (facade, repo) = openFacade(512, ScriptedEngine("f7f6", "g7g5"))
        facade.beginProof("sarah")
        facade.leaveMatch()
        facade.playUserWin()
        assertEquals(FloorProgress.ChallengeOpen(4), facade.journey.value.floor(1), "the abandoned proof must not complete")
        assertEquals(1, repo.getProfile().gamesPlayed, "the game was free, so it rated normally")
    }

    @Test
    fun leavingTheMatchDuringTheGameOverAnalysisStillCompletesTheProofWithoutRating() = runTest {
        val (facade, repo) = openFacade(512, SlowAnalysisEngine("f7f6", "g7g5"))
        facade.beginProof("sarah")
        val playing = launch { facade.playUserWin() }
        runCurrent()
        assertTrue(facade.gameOver.value != null, "game over reached, analysis still pending")
        facade.leaveMatch()
        playing.join()
        assertEquals(FloorProgress.ChallengeOpen(5), facade.journey.value.floor(1))
        assertEquals(512, repo.getProfile().estimatedRating)
        assertEquals(0, repo.getProfile().gamesPlayed)
    }

    @Test
    fun trainingProgressIsSavedTogetherAndJourneyFirst() = runTest {
        val store = FailingOnKeyStore(InMemoryKeyValueStore())
        val repo = LocalProgressRepository(store)
        repo.saveJourney(journeyOf(1, FloorProgress.Unlocked))
        val facade = TrainingFacade(random = Random(1), board = MockChessnutBoard(), progress = repo)
        facade.initialize()
        assertTrue(facade.completeLessonPosition("sarah"))
        assertEquals(facade.lessonPositions.value, repo.getLessonPositions())
        assertEquals(facade.journey.value, repo.getJourney())

        store.failOn = "lessons"
        val before = facade.journey.value
        assertFailsWith<IllegalStateException> { facade.completeLessonPosition("sarah") }
        assertEquals(before, facade.journey.value, "memory state only moves after the save succeeded")
    }

    // ---- navigation ----------------------------------------------------------------------------

    @Test
    fun lessonDestinationRoundTripsThroughSavedKeysAndRejectsMalformedOnes() {
        val stack = BackStack().push(Destination.Training("sarah")).push(Destination.Lesson("sarah", "sarah_2"))
        assertEquals(stack, BackStack.fromKeys(stack.toKeys()))
        assertNull(Destination.fromKey("lesson:sarah"))
        assertNull(Destination.fromKey("lesson:sarah:"))
        assertNull(Destination.fromKey("lesson::sarah_1"))
        assertNull(Destination.fromKey("lesson:a:b:c"))
    }
}

/** Fails writes to keys containing [failOn], to prove the order of a multi-key save. */
private class FailingOnKeyStore(private val inner: KeyValueStore) : KeyValueStore {
    var failOn: String? = null
    override fun getString(key: String) = inner.getString(key)
    override fun putString(key: String, value: String) {
        if (failOn?.let { key.contains(it) } == true) error("disk full")
        inner.putString(key, value)
    }
}

/** Replies like the scripted engine but never finishes analysing: game_over keeps waiting for the analysis. */
private class SlowAnalysisEngine(vararg replies: String) : ChessEngine {
    private val queue = ArrayDeque(replies.toList())
    override suspend fun start(settings: EngineSettings) {}
    override suspend fun stop() {}
    override suspend fun bestMove(game: ChessGame): Move =
        queue.removeFirstOrNull()?.let { Move.fromUci(it) } ?: game.legalMoves().first()
    override suspend fun analyse(game: ChessGame, depth: Int): EngineAnalysis = kotlinx.coroutines.awaitCancellation()
}
