package app.chesstier.academy.endgames

import app.chesstier.academy.AcademyAreaId
import app.chesstier.academy.AcademyLevel
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.endgame.EndgameOracle
import app.chesstier.endgame.EndgameOutcome
import app.chesstier.endgame.EndgameVerdict
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

private fun key(fen: String) = fen.trim().split(Regex("\\s+")).take(4).joinToString(" ")

/** Oracle that answers from a map of FEN -> outcome for the side to move; unknown positions give null. */
private class MapOracle(private val answers: Map<String, EndgameOutcome>) : EndgameOracle {
    override suspend fun probe(fen: String): EndgameVerdict? = answers[key(fen)]?.let { EndgameVerdict(it) }
}

class EndgameCatalogTest {
    @Test fun everyPositionHasTheTheoreticalResultOfTheTablebase() {
        assertEquals(endgameVerdictFixture.keys, EndgameCatalog.lessons.map { it.id }.toSet())
        for (lesson in EndgameCatalog.lessons) {
            val (fen, category) = endgameVerdictFixture.getValue(lesson.id)
            assertEquals(key(fen), key(lesson.fen), "${lesson.id}: FEN differs from the one validated")
            assertEquals(category, lesson.goal.name.lowercase(), "${lesson.id}: goal differs from the tablebase")
        }
    }

    @Test fun coversEveryGroupWithUniqueIds() {
        assertEquals(EndgameGroup.entries.toSet(), EndgameCatalog.lessons.map { it.group }.toSet())
        assertEquals(EndgameCatalog.lessons.size, EndgameCatalog.lessons.map { it.id }.toSet().size)
        assertTrue(EndgameCatalog.lessons.any { it.level == AcademyLevel.N1 })
        assertTrue(EndgameCatalog.lessons.any { it.goal == EndgameGoal.DRAW })
    }

    private fun after(fen: String, uci: String): ChessGame {
        val game = ChessGame.fromFen(fen)
        check(game.applyMove(Move(uci.substring(0, 2), uci.substring(2, 4)))) { "illegal $uci in $fen" }
        return game
    }

    private val krk = "8/8/8/4k3/8/8/8/R3K3 w - - 0 1"
    private val philidor = "4k3/8/r7/4P3/4K3/8/8/7R b - - 0 1"

    @Test fun aMoveThatWorsensTheResultIsFlagged() = runTest {
        val oracle = MapOracle(mapOf(key(krk) to EndgameOutcome.WIN, key(after(krk, "a1a3").fen()) to EndgameOutcome.DRAW))
        val judgement = EndgameJudge(oracle).judge(ChessGame.fromFen(krk), Move("a1", "a3"))
        assertEquals(EndgameJudgement.Worsened(EndgameOutcome.WIN, EndgameOutcome.DRAW), judgement)
    }

    @Test fun anOptimalMoveIsNotFlagged() = runTest {
        val oracle = MapOracle(mapOf(key(krk) to EndgameOutcome.WIN, key(after(krk, "a1a2").fen()) to EndgameOutcome.LOSS))
        val judgement = EndgameJudge(oracle).judge(ChessGame.fromFen(krk), Move("a1", "a2"))
        assertEquals(EndgameJudgement.Kept(EndgameOutcome.WIN), judgement)
    }

    @Test fun holdingADrawWhileDefendingIsKept() = runTest {
        val oracle = MapOracle(mapOf(key(philidor) to EndgameOutcome.DRAW, key(after(philidor, "a6a1").fen()) to EndgameOutcome.DRAW))
        assertEquals(EndgameJudgement.Kept(EndgameOutcome.DRAW), EndgameJudge(oracle).judge(ChessGame.fromFen(philidor), Move("a6", "a1")))
    }

    @Test fun turningADrawIntoALossIsFlagged() = runTest {
        val oracle = MapOracle(mapOf(key(philidor) to EndgameOutcome.DRAW, key(after(philidor, "e8e7").fen()) to EndgameOutcome.WIN))
        assertEquals(EndgameJudgement.Worsened(EndgameOutcome.DRAW, EndgameOutcome.LOSS), EndgameJudge(oracle).judge(ChessGame.fromFen(philidor), Move("e8", "e7")))
    }

    @Test fun withoutAnAnswerTheJudgementIsUnknown() = runTest {
        assertIs<EndgameJudgement.Unknown>(EndgameJudge(MapOracle(emptyMap())).judge(ChessGame.fromFen(krk), Move("a1", "a2")))
    }

    @Test fun progressCountsCompletedLessonsAndIgnoresUnknownIds() {
        val store = InMemoryKeyValueStore()
        val area = EndgamesArea(store)
        assertEquals(AcademyAreaId.ENDGAMES, area.id)
        assertEquals(0, area.progress().done)
        area.markDone("krk"); area.markDone("krk"); area.markDone("nonexistent")
        assertEquals(setOf("krk"), EndgamesArea(store).done())
        assertEquals(EndgameCatalog.lessons.size, area.progress().total)
        assertEquals(1, area.progress().done)
    }
}
