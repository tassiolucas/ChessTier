package app.chesstier

import app.chesstier.board.MockChessnutBoard
import app.chesstier.data.GameRecord
import app.chesstier.game.GameOutcome
import app.chesstier.qa.DebugSeed
import app.chesstier.review.KeyMoment
import app.chesstier.review.ReviewBubble
import app.chesstier.review.ReviewOutcome
import app.chesstier.review.ReviewResume
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** #831: AC-REV-13 (balão e placar da revisão) e AC-REV-14 (a revisão sobrevive à recriação por mudança de fonte). */
class ReviewResumeAndOutcomeTest {
    private val start = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"
    private fun moment(ply: Int, san: String) = KeyMoment(
        ply = ply, san = san, uci = "e2e4", byPlayer = true, fenBefore = start, bestUci = "d2d4", bestSan = "d4",
        quality = "MISTAKE", playerWinBefore = 50.0, playerWinAfter = 30.0,
    )
    private val record = GameRecord(id = "g1", result = "0-1", pgn = "1. e4 e5", keyMoments = listOf(moment(1, "e4"), moment(1, "e4")))
    private fun facade() = TrainingFacade(random = Random(1), board = MockChessnutBoard())

    @Test
    fun `AC-REV-14 a revisao reabre no mesmo momento depois de fechada pela recriacao`() = runTest {
        val repo = app.chesstier.data.InMemoryProgressRepository()
        repo.addGame(record, countsForRating = false)
        val f = TrainingFacade(random = Random(1), board = MockChessnutBoard(), progress = repo)
        f.initialize()
        assertTrue(f.openReview(record))
        f.reviewStep(1)
        val resume = f.reviewResume()
        assertEquals(ReviewResume("g1", 1), resume)
        f.closeReview() // o DisposableEffect da tela fecha a revisão quando a Activity é destruída
        assertNull(f.review.value)
        assertTrue(f.restoreReview(resume!!), "a revisão voltou")
        assertEquals(1, f.review.value?.index)
        assertEquals(2, f.review.value?.review?.moments?.size)
    }

    @Test
    fun `AC-REV-14 o estado salvo sobrevive ao texto do saved state`() {
        assertEquals(ReviewResume("debug-seed-game", 2), ReviewResume.decode(ReviewResume("debug-seed-game", 2).encode()))
        assertEquals(ReviewResume(null, 0), ReviewResume.decode(ReviewResume(null, 0).encode()))
        assertNull(ReviewResume.decode("lixo"))
        assertNull(ReviewResume.decode("-1|x"))
    }

    @Test
    fun `AC-REV-14 sem revisao aberta nao ha o que guardar e partida que sumiu nao reabre`() {
        val f = facade()
        assertNull(f.reviewResume())
        assertFalse(f.restoreReview(ReviewResume("nao-existe", 0)))
        assertNull(f.review.value)
    }

    @Test
    fun `AC-REV-13 o balao da revisao so mostra as falas da revisao`() {
        assertEquals("Vamos olhar esse lance.", ReviewBubble.text(emptyList(), "Vamos olhar esse lance."))
        assertEquals("o porquê", ReviewBubble.text(listOf("a cena", "o porquê"), "Vamos olhar esse lance."))
    }

    @Test
    fun `AC-REV-13 o placar do mate do louco perdido e 0-1 xeque-mate`() {
        assertEquals(GameOutcome("0-1", "xeque-mate"), ReviewOutcome.of(DebugSeed.SAMPLE_GAME))
        assertEquals(GameOutcome("1-0", "xeque-mate"), ReviewOutcome.of(DebugSeed.QUICK_WIN_GAME))
        assertEquals(GameOutcome("1-0", null), ReviewOutcome.of(DebugSeed.CLEAN_GAME))
        assertNull(ReviewOutcome.of(GameRecord(result = "*", pgn = "1. e4")))
    }

    @Test
    fun `AC-REV-13 a revisao aberta carrega o placar da partida revista`() {
        val f = facade()
        assertTrue(f.openReview(DebugSeed.SAMPLE_GAME))
        assertEquals(GameOutcome("0-1", "xeque-mate"), f.review.value?.outcome)
        assertEquals("debug-seed-game", f.review.value?.recordId)
    }
}
