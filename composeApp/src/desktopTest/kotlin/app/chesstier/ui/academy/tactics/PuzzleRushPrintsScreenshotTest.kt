package app.chesstier.ui.academy.tactics

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import app.chesstier.academy.tactics.PuzzleRush
import app.chesstier.academy.tactics.RushEnd
import app.chesstier.academy.tactics.RushRecord
import app.chesstier.chess.Move
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.puzzle.LessonPosition
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue
import org.jetbrains.skia.EncodedImageFormat

/** AC-TRE-31 a AC-TRE-33 (#978): prints da Corrida de puzzles (retrato 360x800, fonte 1,3 e paisagem 800x360) em build/screenshots/puzzle-rush. */
class PuzzleRushPrintsScreenshotTest {
    private val out = File("build/screenshots/puzzle-rush").apply { mkdirs() }
    private val fenMate = "6k1/5ppp/8/8/8/8/8/R3K3 w - - 0 1"
    private val pool = (1..6).map { LessonPosition("p$it", fenMate, listOf("a1a8"), 1000 + it, setOf("backRankMate")) }
    private var now = 1_000_000L

    private fun shoot(name: String, held: RushHeld, best: Int) {
        val record = RushRecord(InMemoryKeyValueStore().also { if (best > 0) it.putString("puzzle_rush_best", best.toString()) })
        listOf(Triple("retrato", 360, 800) to 1f, Triple("retrato-fonte13", 360, 800) to 1.3f, Triple("paisagem", 800, 360) to 1f).forEach { (vp, font) ->
            val (label, w, h) = vp
            val scene = ImageComposeScene(w * 2, h * 2, Density(2f, font)) {
                ChessTierTheme(night = false) { PaperBackground { PuzzleRushContent(pool, record, { now }, held, {}, {}) } }
            }
            scene.render(0); scene.render(250_000_000L)
            val image = scene.render(1_000_000_000L)
            val bytes = (image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes
            image.close(); scene.close()
            assertTrue(bytes.isNotEmpty())
            File(out, "$name-$label.png").writeBytes(bytes)
        }
    }

    @Test fun prints() {
        shoot("1-intro", RushHeld(), best = 45)
        val playing = RushHeld().also { it.rush = PuzzleRush(pool, { now }) }
        val right = Move.fromUci("a1a8")!!; val wrong = Move.fromUci("a1a7")!!
        playing.play(playing.rush!!, right); playing.play(playing.rush!!, right); playing.play(playing.rush!!, wrong)
        now += 78_000
        shoot("2-jogando", playing, best = 45)
        shoot("3-fim-novo-recorde", RushHeld().also { it.result = RushResult(70, 3, RushEnd.TIME, 70, newRecord = true) }, best = 70)
        shoot("4-fim-sem-recorde", RushHeld().also { it.result = RushResult(25, 2, RushEnd.LIVES, 45, newRecord = false) }, best = 45)
    }
}
