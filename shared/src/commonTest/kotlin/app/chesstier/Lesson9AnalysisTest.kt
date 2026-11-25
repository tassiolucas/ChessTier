package app.chesstier

import app.chesstier.analysis.MaterialAnalysisEngine
import app.chesstier.board.MockChessnutBoard
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.LocalProgressRepository
import app.chesstier.lessons.LessonFormat
import app.chesstier.lessons.TutorLessons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * #625: a lição de partida começa de um FEN. A análise dos lances tem de partir dele, não da posição inicial:
 * antes, "Lance ilegal na posição: e6d5" e "Análise do lance N não saiu", e a Sarah ficava sem reagir.
 */
class Lesson9AnalysisTest {
    private val lesson9 = TutorLessons.SARAH.lessons.first { it.number == 9 }

    private fun facade(vararg replies: String) = TrainingFacade(
        random = Random(1), board = MockChessnutBoard(), engine = TeachEngine(*replies),
        analyst = MaterialAnalysisEngine(), progress = LocalProgressRepository(InMemoryKeyValueStore()),
    )

    private suspend fun <T> real(block: suspend () -> T): T = withContext(Dispatchers.Default) { withTimeout(20_000) { block() } }

    @Test
    fun everyMoveOfTheRealLesson9GetsAnalysedAndSarahReacts() = runTest {
        assertTrue(lesson9.kind is LessonFormat.ShortGame)
        // Cxd5 (the QA's mistake: loses the knight to Bxd5), then a quiet Dd3 after the reply, as in the QA video.
        val f = facade("e6d5", "d8d7")
        f.setTeachMode(app.chesstier.coach.director.TeachMode.NEVER)
        f.beginTrailMatch(lesson9)
        f.startMarkedGame(null)
        real { f.simulateUci("c3d5") }
        real { while (f.analyses.value.size < 2 || f.insights.value.size < 2) kotlinx.coroutines.delay(20) }
        real { f.simulateUci("d1d3") }
        real { while (f.analyses.value.size < 4 || f.insights.value.size < 4) kotlinx.coroutines.delay(20) }
        assertEquals(f.playedUci.value, f.analyses.value.map { it.uci }, "each move analysed from the lesson position")
        assertEquals(listOf(1, 2, 3, 4), f.insights.value.map { it.ply })
        assertTrue(f.coachFeed.value.isNotEmpty(), "Sarah said nothing about the moves")
    }
}
