package app.chesstier.lessons

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.chesstier.runScreenTest
import app.chesstier.TrainingFacade
import app.chesstier.board.MockChessnutBoard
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

/**
 * AC-AUL-36 (#704): a trilha nunca fica num beco sem saída. Parada bloqueada explica que está bloqueada;
 * pack que não carregou (primeira abertura, falha de leitura) oferece "Tentar de novo" e abre ao conseguir.
 */
@OptIn(ExperimentalTestApi::class)
class LessonPuzzleUnavailableTest {
    private val trail = TutorLessons.SARAH
    private val stops = trail.lessons.filter { it.kind is LessonFormat.Puzzles }

    @Test fun lockedStopSaysLockedNotNoPuzzles() = runScreenTest {
        val facade = TrainingFacade(board = MockChessnutBoard(), random = Random(1), lessonPacks = { readLessonPack(it) }, puzzleBankLoader = createPuzzleBankLoader())
        runBlocking { facade.initialize() }
        setContent { ChessTierTheme(night = false) { PaperBackground { LessonPuzzleScreen(facade, trail, stops[1]) {} } } }
        check(await(5_000) { count("lesson-puzzle-locked") == 1 }) { "locked stop must say it is locked" }
        check(count("lesson-puzzle-unavailable") == 0) { "locked stop must not claim the bank is empty" }
    }

    @Test fun packThatFailedOnFirstOpenOffersRetryAndOpensOnTheSecondTry() = runScreenTest {
        var calls = 0
        val facade = TrainingFacade(
            board = MockChessnutBoard(), random = Random(1), puzzleBankLoader = createPuzzleBankLoader(),
            lessonPacks = { floor -> if (calls++ == 0) null else readLessonPack(floor) },
        )
        runBlocking { facade.initialize(); facade.completeFirstSteps() }
        setContent { ChessTierTheme(night = false) { PaperBackground { LessonPuzzleScreen(facade, trail, stops[0]) {} } } }
        // Pack missing and bank may still be loading: the screen must show a way out, never only a dead end.
        check(await(90_000) { count(PUZZLE_BOARD_TAG) == 1 || count("lesson-puzzle-retry") == 1 }) { "neither the board nor a retry button; ${screenState(facade)}" }
        if (count(PUZZLE_BOARD_TAG) == 0) {
            onNodeWithTag("lesson-puzzle-retry").performClick()
            check(await(90_000) { count(PUZZLE_BOARD_TAG) == 1 }) { "the board must open after the retry; ${screenState(facade)}" }
        }
    }

    /**
     * AC-AUL-36 (pista do QA do #754): abertura a frio, sem pacote da lição e com o banco de puzzles ainda carregando.
     * Enquanto carrega a tela mostra "carregando" (nunca "não há quebra-cabeças"); ao terminar, a posição abre sozinha.
     * A posição vem do banco novo da lição (floor-01-built.tsv, AC-AUL-37), que só fica legível quando a carga termina
     * ([gate]): não há mais sorteio no banco geral, então o pacote lido é que abre a tela.
     */
    @OptIn(org.jetbrains.compose.resources.ExperimentalResourceApi::class)
    @Test fun coldOpenWhileBankLoadsShowsLoadingNotEmptyThenOpens() = runScreenTest {
        val gate = kotlinx.coroutines.CompletableDeferred<Unit>()
        val loader = app.chesstier.puzzle.PuzzleBankLoader(
            read = { gate.await(); app.chesstier.resources.Res.readBytes(app.chesstier.ui.PUZZLES_PATH).decodeToString() },
            dispatcher = kotlinx.coroutines.Dispatchers.Default,
        )
        val facade = TrainingFacade(
            board = MockChessnutBoard(), random = Random(1), puzzleBankLoader = loader,
            lessonPacks = { floor -> if (gate.isCompleted) readLessonPack(floor) else null },
        )
        runBlocking { facade.initialize(); facade.completeFirstSteps() }
        setContent { ChessTierTheme(night = false) { PaperBackground { LessonPuzzleScreen(facade, trail, stops[0]) {} } } }
        check(await(5_000) { count("lesson-puzzle-loading") == 1 }) { "cold open must show the loading state while the bank loads" }
        check(count("lesson-puzzle-unavailable") == 0) { "must not claim there are no puzzles while the bank is still loading" }
        gate.complete(Unit)
        check(await(90_000) { count(PUZZLE_BOARD_TAG) == 1 }) { "the board must open by itself once the bank has loaded" }
        val opened = facade.puzzleRun.value!!.puzzleId
        check(runBlocking { readLessonPack(1) }!!.positions.any { it.id == opened && "pieceLines" in it.themes }) { "the position must come from the lesson's own theme in floor-01-built.tsv" }
        check(count("lesson-puzzle-unavailable") == 0 && count("lesson-puzzle-loading") == 0)
    }

    /**
     * AC-AUL-36 (#704, intermitente do #1009): o efeito da tela reinicia quando o progresso muda enquanto espera o banco
     * (aqui, Dev Mode liga e desliga). O "Carregando…" não pode ficar preso: ao fim da carga a posição abre.
     * Determinístico: o banco só termina quando o teste libera [gate]; sem relógio de parede na causa.
     */
    @OptIn(org.jetbrains.compose.resources.ExperimentalResourceApi::class)
    @Test fun loadingStateIsNotStuckWhenTheEffectRestartsDuringTheBankLoad() = runScreenTest {
        val gate = kotlinx.coroutines.CompletableDeferred<Unit>()
        val loader = app.chesstier.puzzle.PuzzleBankLoader(
            read = { gate.await(); app.chesstier.resources.Res.readBytes(app.chesstier.ui.PUZZLES_PATH).decodeToString() },
            dispatcher = kotlinx.coroutines.Dispatchers.Default,
        )
        val facade = TrainingFacade(
            board = MockChessnutBoard(), random = Random(1), puzzleBankLoader = loader,
            lessonPacks = { floor -> if (gate.isCompleted) readLessonPack(floor) else null },
        )
        runBlocking { facade.initialize(); facade.completeFirstSteps() }
        setContent { ChessTierTheme(night = false) { PaperBackground { LessonPuzzleScreen(facade, trail, stops[0]) {} } } }
        check(await(5_000) { count("lesson-puzzle-loading") == 1 }) { "cold open must show the loading state" }
        // Progress changes while the bank loads (the effect restarts and is cancelled mid-wait); the load then ends.
        facade.confirmDevMode(); mainClock.advanceTimeBy(200)
        gate.complete(Unit)
        runBlocking { loader.awaitLoaded() }
        mainClock.advanceTimeBy(200)
        facade.disableDevMode(); mainClock.advanceTimeBy(200)
        check(await(30_000) { count(PUZZLE_BOARD_TAG) == 1 || count("lesson-puzzle-retry") == 1 }) {
            "stuck after the bank finished; ${screenState(facade)}"
        }
        check(count("lesson-puzzle-loading") == 0)
    }

    /**
     * AC-AUL-36 (#1023): while the pack is being read (first ensureTrailPuzzle suspended) the screen must already say
     * "Carregando…"; before, it showed only the title: no board, no loading, no button. Deterministic: the read ends
     * only when the test releases [gate].
     */
    @Test fun screenSaysLoadingWhileThePackIsStillBeingRead() = runScreenTest {
        val gate = kotlinx.coroutines.CompletableDeferred<Unit>()
        val facade = TrainingFacade(
            board = MockChessnutBoard(), random = Random(1), puzzleBankLoader = createPuzzleBankLoader(),
            lessonPacks = { floor -> gate.await(); readLessonPack(floor) },
        )
        runBlocking { facade.initialize(); facade.completeFirstSteps() }
        setContent { ChessTierTheme(night = false) { PaperBackground { LessonPuzzleScreen(facade, trail, stops[0]) {} } } }
        val deadEnd = await(3_000) { count("lesson-puzzle-loading") == 1 }
        check(deadEnd) { "pack read in flight: the screen must say loading, never be blank; ${screenState(facade)}" }
        gate.complete(Unit)
        check(await(90_000) { count(PUZZLE_BOARD_TAG) == 1 }) { "the board must open once the pack is read; ${screenState(facade)}" }
        check(count("lesson-puzzle-loading") == 0)
    }

    /**
     * AC-AUL-36 (#1023): the stop was opened (board shown) and then its run ended outside the screen (another caller of
     * endPuzzle). Never a bare title: the existing message and "Tentar de novo" show, and the button reopens the position.
     */
    @Test fun runEndedAfterTheStopWasOpenedOffersRetryAndReopens() = runScreenTest {
        val facade = TrainingFacade(board = MockChessnutBoard(), random = Random(1), puzzleBankLoader = createPuzzleBankLoader(), lessonPacks = { readLessonPack(it) })
        runBlocking { facade.initialize(); facade.completeFirstSteps() }
        setContent { ChessTierTheme(night = false) { PaperBackground { LessonPuzzleScreen(facade, trail, stops[0]) {} } } }
        check(await(90_000) { count(PUZZLE_BOARD_TAG) == 1 }) { "the board must open first; ${screenState(facade)}" }
        runBlocking { facade.endPuzzle() }
        check(await(5_000) { count("lesson-puzzle-retry") == 1 }) { "run ended: the screen must offer the retry, not a bare title; ${screenState(facade)}" }
        check(count("lesson-puzzle-unavailable") == 1 && count(PUZZLE_BOARD_TAG) == 0)
        onNodeWithTag("lesson-puzzle-retry").performClick()
        check(await(90_000) { count(PUZZLE_BOARD_TAG) == 1 }) { "the retry must reopen the position; ${screenState(facade)}" }
        check(count("lesson-puzzle-retry") == 0 && facade.puzzleRun.value != null)
    }

    /**
     * AC-AUL-36 (#1023): lição já concluída, "Refazer a lição" aberto e a posição some. "Tentar de novo" tem de reabrir a
     * posição pelo caminho do refazer (nada contado) e o aviso sai; antes, o botão só fazia retry++ e o efeito pulava tudo.
     */
    @Test fun redoPositionThatVanishedOffersRetryAndReopens() = runScreenTest {
        val progress = app.chesstier.data.InMemoryProgressRepository()
        runBlocking { progress.saveLessonProgress(trail.tutorId, LessonProgress(completed = stops[0].number)) }
        val facade = TrainingFacade(board = MockChessnutBoard(), random = Random(1), progress = progress, puzzleBankLoader = createPuzzleBankLoader(), lessonPacks = { readLessonPack(it) })
        runBlocking { facade.initialize(); facade.completeFirstSteps() }
        setContent { ChessTierTheme(night = false) { PaperBackground { LessonPuzzleScreen(facade, trail, stops[0]) {} } } }
        check(await(90_000) { onAllNodes(androidx.compose.ui.test.hasText("Refazer a lição")).fetchSemanticsNodes().isNotEmpty() }) { "review screen must offer the redo; ${screenState(facade)}" }
        onNodeWithText("Refazer a lição").performClick()
        check(await(90_000) { count(PUZZLE_BOARD_TAG) == 1 }) { "the redo must open a position; ${screenState(facade)}" }
        runBlocking { facade.endPuzzle() }
        check(await(5_000) { count("lesson-puzzle-retry") == 1 }) { "position gone: the screen must offer the retry; ${screenState(facade)}" }
        onNodeWithTag("lesson-puzzle-retry").performClick()
        check(await(30_000) { count(PUZZLE_BOARD_TAG) == 1 }) { "the retry must reopen the position in the redo; ${screenState(facade)}" }
        check(count("lesson-puzzle-retry") == 0 && count("lesson-puzzle-unavailable") == 0 && facade.puzzleRun.value != null)
    }

    /**
     * AC-AUL-36 (#1023): the normal step "Próxima posição" ends one run and opens the next; in between the screen must
     * not flash the unavailable notice or the retry button, frame by frame, and the next position opens.
     */
    @Test fun normalStepBetweenPositionsNeverShowsTheUnavailableNotice() = runScreenTest {
        // The step is held between "run ended" and "next run opened" (the lock check suspends) so that window spans many frames.
        val inner = app.chesstier.data.InMemoryProgressRepository()
        var hold: kotlinx.coroutines.CompletableDeferred<Unit>? = null
        val progress = object : app.chesstier.data.ProgressRepository by inner {
            override suspend fun getLessonProgress(tutorId: String) = hold?.await().let { inner.getLessonProgress(tutorId) }
        }
        val facade = TrainingFacade(board = MockChessnutBoard(), random = Random(1), progress = progress, puzzleBankLoader = createPuzzleBankLoader(), lessonPacks = { readLessonPack(it) })
        runBlocking { facade.initialize(); facade.completeFirstSteps() }
        setContent { ChessTierTheme(night = false) { PaperBackground { LessonPuzzleScreen(facade, trail, stops[0], autoSolve = true) {} } } }
        check(await(90_000) { onAllNodes(androidx.compose.ui.test.hasText("Próxima posição")).fetchSemanticsNodes().isNotEmpty() }) { "first position must solve itself; ${screenState(facade)}" }
        val first = facade.puzzleRun.value!!.puzzleId
        val gate = kotlinx.coroutines.CompletableDeferred<Unit>().also { hold = it }
        onNodeWithText("Próxima posição").performClick()
        check(await(5_000) { facade.puzzleRun.value == null }) { "the step must have ended the run; ${screenState(facade)}" }
        repeat(40) { // ~0.6 s of frames with no run and the next one not yet open
            check(count("lesson-puzzle-unavailable") == 0 && count("lesson-puzzle-retry") == 0) { "notice flashed between positions; ${screenState(facade)}" }
            mainClock.advanceTimeBy(16); Thread.sleep(5)
        }
        hold = null; gate.complete(Unit)
        check(await(30_000) { count(PUZZLE_BOARD_TAG) == 1 && facade.puzzleRun.value?.puzzleId.let { it != null && it != first } }) { "the next position must open; ${screenState(facade)}" }
        check(count("lesson-puzzle-unavailable") == 0 && count("lesson-puzzle-retry") == 0)
    }

    /** What the screen shows, for the failure message: loading / locked / unavailable / retry / board, and the facade's current position. */
    private fun androidx.compose.ui.test.ComposeUiTest.screenState(facade: TrainingFacade) =
        "screen[loading=${count("lesson-puzzle-loading")} locked=${count("lesson-puzzle-locked")} unavailable=${count("lesson-puzzle-unavailable")} " +
            "retry=${count("lesson-puzzle-retry")} board=${count(PUZZLE_BOARD_TAG)}] facade[position=${facade.puzzleRun.value?.puzzleId} bankLoading=${facade.puzzleBankLoading}]"

    /** Wall-clock deadline: the desktop `waitUntil` never times out when the condition cannot hold, so the test would hang instead of failing. */
    private fun androidx.compose.ui.test.ComposeUiTest.await(ms: Long, cond: () -> Boolean): Boolean {
        val end = System.currentTimeMillis() + ms
        while (System.currentTimeMillis() < end) {
            mainClock.advanceTimeBy(50)
            if (cond()) return true
            Thread.sleep(50)
        }
        return cond()
    }

    private fun androidx.compose.ui.test.ComposeUiTest.count(tag: String) =
        onAllNodes(androidx.compose.ui.test.hasTestTag(tag)).fetchSemanticsNodes().size
}
