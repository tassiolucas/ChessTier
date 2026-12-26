package app.chesstier.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.runSkikoComposeUiTest
import androidx.compose.ui.unit.Density
import app.chesstier.TrainingFacade
import app.chesstier.academy.tactics.RushRecord
import app.chesstier.board.MockChessnutBoard
import app.chesstier.chess.Move
import app.chesstier.coach.director.TeachMode
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.LocalProgressRepository
import app.chesstier.data.PlayerProfile
import app.chesstier.history.MatchHistory
import app.chesstier.history.MatchReplay
import app.chesstier.home.HomeUiState
import app.chesstier.journey.JourneyProgress
import app.chesstier.journey.Roster
import app.chesstier.lessons.LessonProgress
import app.chesstier.puzzle.LessonPosition
import app.chesstier.sim.OponenteRoteirizado
import app.chesstier.ui.academy.tactics.AppPaper
import app.chesstier.ui.academy.tactics.RUSH_START_TAG
import app.chesstier.ui.academy.tactics.PuzzleRushContent
import app.chesstier.ui.academy.tactics.RushHeld
import app.chesstier.ui.history.MatchReplayContent
import app.chesstier.ui.history.ReplayReviewState
import app.chesstier.ui.home.HomeHubActions
import app.chesstier.ui.home.HomeHubContent
import app.chesstier.ui.home.RUSH_ROW_TAG
import app.chesstier.review.ReviewAvailability
import app.chesstier.data.GameRecord
import java.io.File
import kotlinx.coroutines.runBlocking
import kotlin.random.Random
import kotlin.test.Test
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image as SkiaImage

/**
 * Prints of the screens touched by #1004, #1008 and #1010 (portrait, and landscape with font 1,3 for the dialog), written to
 * `docs/screenshots/1004-1008-1010-achados-baixos/<LABEL>-*.png`. LABEL comes from the PRINTS_LABEL variable ("antes" or "depois"); without it nothing is written.
 */
@OptIn(ExperimentalTestApi::class)
class AchadosBaixosPrintsScreenshotTest {
    private val label: String? = System.getenv("PRINTS_LABEL")
    private val out = File("../docs/screenshots/1004-1008-1010-achados-baixos").apply { mkdirs() }
    private val raffi = Roster.forFloor(2)!!

    private fun ComposeUiTest.shot(name: String) {
        if (label == null) return
        waitForIdle()
        // A dialog is a second root: the main screen is drawn first and the dialog over it, as the person sees them.
        val roots = onAllNodes(isRoot()).fetchSemanticsNodes().indices.map { onAllNodes(isRoot())[it] }
        val first = SkiaImage.makeFromBitmap(roots.first().captureToImage().asSkiaBitmap())
        val surface = org.jetbrains.skia.Surface.makeRasterN32Premul(first.width, first.height)
        surface.canvas.drawImage(first, 0f, 0f)
        for (root in roots.drop(1)) {
            val node = root.fetchSemanticsNode()
            val layer = SkiaImage.makeFromBitmap(root.captureToImage().asSkiaBitmap())
            surface.canvas.drawImage(layer, node.positionOnScreen.x, node.positionOnScreen.y)
        }
        File(out, "$label-$name.png").writeBytes((surface.makeImageSnapshot().encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes)
    }

    private val fen = "6k1/5ppp/8/8/8/8/8/R3K3 w - - 0 1"
    private val pool = (1..8).map { LessonPosition("p$it", fen, listOf("a1a8"), 1000 + it, setOf("backRankMate")) }

    @Test fun `print - the end of the run with one puzzle`() = runSkikoComposeUiTest(size = Size(720f, 1600f), density = Density(2f, 1f)) {
        var now = 10_000L
        val held = RushHeld()
        mainClock.autoAdvance = false
        setContent { CompositionLocalProvider(LocalReduceMotion provides true) { ChessTierTheme(night = false) { AppPaper { PuzzleRushContent(pool, RushRecord(InMemoryKeyValueStore()), { now }, held, {}, {}) } } } }
        mainClock.advanceTimeBy(250)
        onNodeWithTag(RUSH_START_TAG).performClick(); mainClock.advanceTimeBy(250)
        runOnIdle { held.play(held.rush!!, Move.fromUci("a1a8")!!) }
        now += 180_000; runOnIdle { held.tick++ }; mainClock.advanceTimeBy(400); repeat(3) { mainClock.advanceTimeByFrame() }
        shot("corrida-fim-1-puzzle")
    }

    @Test fun `print - the Inicio row of the run with a saved record`() = runSkikoComposeUiTest(size = Size(720f, 1600f), density = Density(2f, 1f)) {
        val state = HomeUiState.from(PlayerProfile(name = "Ana", estimatedRating = 300), JourneyProgress(), null, LessonProgress(), lessonsEntered = true)
        setContent { ChessTierTheme(night = false) { AppPaper { HomeHubContent(state, HomeHubActions({}, {}, {}, {}), rushEntry = true, rushBest = 25) } } }
        onNodeWithTag(RUSH_ROW_TAG).performScrollTo()
        shot("inicio-linha-corrida")
    }

    @Test fun `print - the replay header and the move bar`() = runSkikoComposeUiTest(size = Size(720f, 1600f), density = Density(2f, 1f)) {
        val record = GameRecord(id = "g1", playedAt = "2026-12-24T15:00:00Z", result = "1-0", userColor = "white", engineElo = 700, free = true, mode = "free",
            pgn = "1. e4 e5 2. Bc4 Nc6 3. Qh5 Nf6 4. Qxf7#")
        setContent {
            ChessTierTheme(night = false) {
                PaperBackground { MatchReplayContent(checkNotNull(MatchHistory.entryOf(record)), MatchReplay.of(record), ReplayReviewState(ReviewAvailability.MOMENTS, 2, true), {}, {}, 2) }
            }
        }
        shot("historico-contagem-de-lances")
    }

    private fun facade(): TrainingFacade {
        val f = TrainingFacade(random = Random(1), board = MockChessnutBoard(), engine = OponenteRoteirizado(emptyList()), progress = LocalProgressRepository(InMemoryKeyValueStore()))
        runBlocking { f.initialize(); f.setTeachMode(TeachMode.NEVER) }
        f.beginChallenge(2)
        return f
    }

    private fun ComposeUiTest.playScreen(f: TrainingFacade, showIntro: Boolean) {
        var intro by mutableStateOf(showIntro)
        setContent {
            ChessTierTheme(night = false) {
                CompositionLocalProvider(LocalCoach provides momentCoach(CoachCharacters.Sarah, raffi)) {
                    PaperBackground { Box { PlayScreen(f, {}, intro, { intro = false }, {}, opponentId = raffi.id) } }
                }
            }
        }
        waitUntil(timeoutMillis = 30_000L) { f.gameActive.value && f.moves.value.isEmpty() }
    }

    @Test fun `print - Primeira partida in landscape with font 1,3`() = runSkikoComposeUiTest(size = Size(1600f, 720f), density = Density(2f, 1.3f)) {
        playScreen(facade(), showIntro = true)
        Thread.sleep(1_500)
        shot("primeira-partida-paisagem-fonte-1-3")
    }

    @Test fun `print - the lines of the tutor of the floor`() = runSkikoComposeUiTest(size = Size(720f, 1600f), density = Density(2f, 1f)) {
        playScreen(facade(), showIntro = false)
        onNodeWithContentDescription("Opções da partida").performClick()
        onNodeWithText("Coach").performClick()
        shot("menu-falas-do-tutor")
        onNodeWithText(if (label == "antes") "Falas do treinador" else "Falas do Raffi").performClick()
        shot("falas-do-tutor-titulo")
    }
}
