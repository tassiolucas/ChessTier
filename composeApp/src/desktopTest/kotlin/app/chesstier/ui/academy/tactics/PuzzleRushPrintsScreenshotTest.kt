package app.chesstier.ui.academy.tactics

import androidx.compose.runtime.Composable
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import app.chesstier.academy.tactics.PuzzleRush
import app.chesstier.academy.tactics.RushEnd
import app.chesstier.academy.tactics.RushRecord
import app.chesstier.academy.tactics.TacticsGroup
import app.chesstier.chess.Move
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.PlayerProfile
import app.chesstier.home.HomeUiState
import app.chesstier.journey.JourneyProgress
import app.chesstier.lessons.LessonProgress
import app.chesstier.puzzle.LessonPosition
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.home.HomeHubActions
import app.chesstier.ui.home.HomeHubContent
import java.io.File
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import org.jetbrains.skia.EncodedImageFormat

/** AC-TRE-31 a AC-TRE-33 e AC-LAY-18 (#978): prints da Corrida de puzzles em build/screenshots/puzzle-rush, um por tela, estado e variante (retrato, paisagem, fonte 1,3, noite). */
@OptIn(ExperimentalCoroutinesApi::class)
class PuzzleRushPrintsScreenshotTest {
    private val out = File("build/screenshots/puzzle-rush").apply { mkdirs() }
    private val fenMate = "6k1/5ppp/8/8/8/8/8/R3K3 w - - 0 1"
    private val pool = (1..6).map { LessonPosition("p$it", fenMate, listOf("a1a8"), 1000 + it, setOf("backRankMate")) }
    private var now = 1_000_000L
    private val right = Move.fromUci("a1a8")!!
    private val wrong = Move.fromUci("a1a7")!!

    private class Variant(val label: String, val w: Int, val h: Int, val font: Float, val night: Boolean)

    private val variants = listOf(
        Variant("retrato", 360, 800, 1f, false), Variant("paisagem", 640, 360, 1f, false),
        Variant("fonte13", 360, 800, 1.3f, false), Variant("noite", 360, 800, 1f, true),
    )

    private fun shoot(name: String, only: List<String> = variants.map { it.label }, tall: Int? = null, shotAfterMs: Long = 1_000L, whileShot: () -> Unit = {}, content: @Composable () -> Unit) {
        variants.filter { it.label in only }.forEach { v ->
            // The scene runs on a virtual clock: delays (the 900 ms "Errou" card) end only when the test advances it, never by wall time.
            val clock = TestCoroutineScheduler()
            val scene = ImageComposeScene(v.w * 2, (if (v.h > v.w) tall ?: v.h else v.h) * 2, Density(2f, v.font), coroutineContext = StandardTestDispatcher(clock)) { ChessTierTheme(night = v.night) { PaperBackground { content() } } }
            scene.render(0); clock.runCurrent(); scene.render(250_000_000L)
            clock.advanceTimeBy(shotAfterMs); clock.runCurrent()
            val image = scene.render(250_000_000L + shotAfterMs * 1_000_000L)
            whileShot()
            val bytes = (image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes
            image.close(); scene.close()
            assertTrue(bytes.isNotEmpty())
            File(out, "$name-${v.label}.png").writeBytes(bytes)
        }
    }

    private fun rush(held: RushHeld, best: Int, loaded: List<LessonPosition>? = pool): @Composable () -> Unit {
        val record = RushRecord(InMemoryKeyValueStore().also { if (best > 0) it.putString("puzzle_rush_best", best.toString()) })
        return { PuzzleRushContent(loaded, record, { now }, held, {}, {}) }
    }

    @Test fun prints() {
        shoot("intro-inicial", content = rush(RushHeld(), best = 0))
        shoot("intro-com-recorde", content = rush(RushHeld(), best = 45))
        shoot("intro-carregando", listOf("retrato"), content = rush(RushHeld(), best = 0, loaded = null))
        val missed = RushHeld().also { it.rush = PuzzleRush(pool, { now }) }
        missed.play(missed.rush!!, right); missed.play(missed.rush!!, right); missed.play(missed.rush!!, wrong)
        now += 78_000
        // AC-LAY-18: the "Errou" card lasts 900 ms of the scene clock, so the shot is taken 500 ms of virtual time in and the card must still be up.
        shoot("jogando-errou", shotAfterMs = 500L, whileShot = { assertNotNull(missed.feedback, "Errou card gone before the shot") }, content = rush(missed, best = 45))
        val hit = RushHeld().also { it.rush = PuzzleRush(pool, { now }) }
        hit.play(hit.rush!!, right)
        shoot("jogando-acertou", listOf("retrato"), content = rush(hit, best = 45))
        shoot("fim-novo-recorde", content = rush(RushHeld().also { it.result = RushResult(70, 3, RushEnd.TIME, 70, newRecord = true) }, best = 70))
        shoot("fim-sem-recorde", content = rush(RushHeld().also { it.result = RushResult(25, 2, RushEnd.LIVES, 45, newRecord = false) }, best = 45))
        shoot("taticas-hub", tall = 1500, content = { TacticsHubContent(1180, TacticsGroup.MOTIVES, "Primeira volta", mapOf("fork" to 3), {}, {}, {}, {}, onRush = {}) })
        val home = HomeUiState.from(PlayerProfile(name = "Tássio", estimatedRating = 300), JourneyProgress(), null, LessonProgress(completed = 4), lessonsEntered = true)
        shoot("inicio", content = { HomeHubContent(home, HomeHubActions({}, {}, {}, {}), rushEntry = true) })
    }
}
