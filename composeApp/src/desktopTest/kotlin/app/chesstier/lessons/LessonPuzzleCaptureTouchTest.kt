package app.chesstier.lessons

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runComposeUiTest
import app.chesstier.TrainingFacade
import app.chesstier.board.MockChessnutBoard
import app.chesstier.data.InMemoryProgressRepository
import app.chesstier.journey.Roster
import app.chesstier.puzzle.LessonPack
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.createPuzzleBankLoader
import app.chesstier.ui.lessons.LessonPuzzleScreen
import app.chesstier.ui.lessons.PUZZLE_BOARD_TAG
import app.chesstier.ui.readLessonPack
import kotlinx.coroutines.runBlocking
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * AC-AUL-37 (#800): as posições do tema "Pegue a peça sem defesa" (lição 3, `loosePiece` do floor-01-built.tsv) e as do
 * "O peão vira dama" (lição 8, com a captura que promove) pelo toque, na tela real: toda posição avança com a solução,
 * em captura ou não, arrastando ou tocando.
 */
@OptIn(ExperimentalTestApi::class)
class LessonPuzzleCaptureTouchTest {
    private val trail = TutorLessons.SARAH
    private fun stopOf(number: Int) = trail.lessons.first { it.number == number }

    private val floor = Roster.all.first { it.id == trail.tutorId }.floor
    private val pack by lazy { runBlocking { readLessonPack(floor) }!! }

    /** An app whose lesson floor holds only [ids] and whose player has done the lessons before [lesson]: the lesson opens exactly on that position. */
    private fun facade(lesson: Int, ids: Set<String>) = TrainingFacade(
        board = MockChessnutBoard(), random = Random(1),
        progress = InMemoryProgressRepository().also { runBlocking { it.saveLessonProgress(trail.tutorId, LessonProgress(completed = lesson - 1, firstSteps = true)) } },
        puzzleBankLoader = createPuzzleBankLoader(),
        lessonPacks = { f -> pack.takeIf { f == floor }?.let { LessonPack(it.floor, it.ratingBand, it.positions.filter { p -> p.id in ids }) } },
    ).also { runBlocking { it.initialize() } }

    private fun ComposeUiTest.has(tag: String) = onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()

    /**
     * Espera o nó com [tag] existir: sob carga a UI chega depois do gesto, e a leitura imediata flaka. Prazo em relógio real:
     * o `waitUntil` do desktop não estoura quando a condição não vale, e o teste ficaria pendurado em vez de reprovar.
     */
    private fun ComposeUiTest.awaitTag(tag: String) {
        val end = System.currentTimeMillis() + 10_000
        while (!has(tag) && System.currentTimeMillis() < end) { mainClock.advanceTimeBy(50); waitForIdle(); Thread.sleep(20) }
        check(has(tag)) { "a tela não mostrou '$tag'; marcas presentes: " + listOf("lesson-puzzle-locked", "lesson-puzzle-unavailable", "lesson-puzzle-loading", "lesson-puzzle-retry").filter { has(it) } }
    }

    private fun ComposeUiTest.center(square: String, flip: Boolean): Offset {
        awaitTag(PUZZLE_BOARD_TAG)
        val cell = onNodeWithTag(PUZZLE_BOARD_TAG).fetchSemanticsNode().size.width / 8f
        val col = if (flip) 7 - (square[0] - 'a') else square[0] - 'a'
        val row = if (flip) square[1] - '1' else 8 - (square[1] - '0')
        return Offset((col + 0.5f) * cell, (row + 0.5f) * cell)
    }

    /** Position [id] as the only one of the lesson [lesson], played by one finger gesture on the real screen; null = it advanced. */
    private fun solvedByTouch(lesson: Int, id: String, drag: Boolean): String? {
        val stop = stopOf(lesson)
        val facade = facade(lesson, setOf(id))
        check(runBlocking { facade.startTrailPuzzle(stop, trail) }) { "$id did not open" }
        val run = facade.puzzleRun.value!!
        val uci = pack.positions.first { it.id == id }.solution.first()
        var failure: String? = null
        runComposeUiTest {
            setContent { ChessTierTheme(night = false) { PaperBackground { LessonPuzzleScreen(facade, trail, stop) {} } } }
            mainClock.advanceTimeBy(2_000) // the opponent's move slides in first
            waitForIdle()
            val a = center(uci.substring(0, 2), !run.userWhite)
            val b = center(uci.substring(2, 4), !run.userWhite)
            awaitTag(PUZZLE_BOARD_TAG)
            val board = onNodeWithTag(PUZZLE_BOARD_TAG)
            if (drag) {
                board.performTouchInput { down(a) }; mainClock.advanceTimeBy(16)
                board.performTouchInput { moveTo((a + b) / 2f) }; mainClock.advanceTimeBy(16)
                board.performTouchInput { moveTo(b) }; mainClock.advanceTimeBy(16)
                board.performTouchInput { up() }
            } else {
                board.performTouchInput { click(a) }; mainClock.advanceTimeBy(100)
                board.performTouchInput { click(b) }
            }
            mainClock.advanceTimeBy(100)
            waitForIdle()
            // A pawn on the last rank asks for the piece: the answer's own piece is picked on the picker.
            uci.getOrNull(4)?.let { awaitTag("promotion-$it"); onNodeWithTag("promotion-$it").performClick() }
            mainClock.advanceTimeBy(500)
            waitForIdle()
            if (facade.puzzleRun.value?.solved != true) failure = "$id $uci white=${run.userWhite} fen=${run.fen} (${if (drag) "arrasto" else "toque"})"
        }
        return failure
    }

    /** Tema de captura (lição 3), do pacote curado: torre, bispo, cavalo e dama pegando a peça sem defesa (inclui o peão que pega na diagonal). Seis das dez: cada posição custa ~1 min de tela real. */
    private val captureIds = listOf("loose-R-2", "loose-B-2", "loose-B-3", "loose-N-1", "loose-Q-1", "loose-Q-2")

    /** Lição 8: promoção simples e a captura que promove (hxg8), que pedem a escolha da peça no seletor. */
    private val promotionIds = listOf("promo-c-promote", "promo-z4EL7", "promo-xTkI3")

    private fun all(drag: Boolean) =
        captureIds.mapNotNull { solvedByTouch(3, it, drag) } + promotionIds.mapNotNull { solvedByTouch(8, it, drag) }

    @Test fun capturesAdvanceByDrag() { val f = all(drag = true); assertTrue(f.isEmpty(), "não avançou: ${f.joinToString("\n")}") }
    @Test fun capturesAdvanceByTap() { val f = all(drag = false); assertTrue(f.isEmpty(), "não avançou: ${f.joinToString("\n")}") }
}
