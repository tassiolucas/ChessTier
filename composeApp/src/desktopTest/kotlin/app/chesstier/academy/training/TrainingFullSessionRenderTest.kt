package app.chesstier.academy.training

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import app.chesstier.chess.ChessGame
import app.chesstier.training.pack.TrainingPack
import app.chesstier.training.pack.TrainingPackReader
import app.chesstier.training.session.TrainingAnswer
import app.chesstier.training.session.TrainingFlow
import app.chesstier.training.session.TrainingSession
import app.chesstier.training.session.TrainingStage
import app.chesstier.training.session.TrainingView
import app.chesstier.ui.BoardInteraction
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** #491: every view of a full session of every shipped pack is drawn by the real screen, with hits, misses and help. */
// AC-TRE-05 (#491): cada TrainingView da sessão completa é desenhada pela tela real, sem exceção.
class TrainingFullSessionRenderTest {
    private val dir = File("src/commonMain/composeResources/files/training")
    /** Drawing is slow (about 6 s a pack): the Bird of the report and one pack of each other phase; the session test covers all 69. */
    private val SAMPLE = listOf("openings/bird.json", "middlegame/aperto-de-maroczy.json", "endgames/mate-de-torre.json")
    private val actions = TrainingActions({}, {}, {}, {}, {}, {}, {}, {}, {})

    private fun packs(): List<Pair<String, TrainingPack>> =
        dir.walkTopDown().filter { it.extension == "json" }.sortedBy { it.path }
            .map { it.path to checkNotNull(TrainingPackReader.parse(it.readText())) { it.path } }.toList()

    private fun TrainingFlow.wrongMoveHere() =
        ChessGame.fromFen(fen).legalMoves().firstOrNull { it.from to it.to != lineArrow() }
    private fun TrainingFlow.lineArrow(): Pair<String, String> =
        (view().let { v -> (session.lineMove ?: error("no line move")) }).let { it.from to it.to }
    private val TrainingFlow.session get() = sessionOf(this)
    private fun sessionOf(f: TrainingFlow): TrainingSession = sessionField.get(f) as TrainingSession
    private val sessionField = TrainingFlow::class.java.getDeclaredField("session").apply { isAccessible = true }

    private fun walkAndDraw(pack: TrainingPack, mode: Int) {
        val flow = TrainingFlow(pack, checkNotNull(TrainingSession.of(pack)))
        var view by mutableStateOf(flow.view())
        val ctx = TrainingContext(pack.title, "", true, null, eloBefore = 600, eloAfter = 610, reviewDays = 1)
        val despacho = app.chesstier.DespachoNaThreadDoRender() // AC-REL-09: sem Unconfined, o delay acorda o Compose na DefaultExecutor (deadlock)
        val scene = ImageComposeScene(390 * 2, 844 * 2, Density(2f), coroutineContext = despacho) {
            ChessTierTheme(night = false) {
                PaperBackground { TrainingScreen(view, ctx, BoardInteraction({ false }, { emptySet() }, { _, _ -> }), actions) }
            }
        }
        var t = 0L
        fun draw() { view = flow.view(); despacho.drenar(); scene.render(t).close(); t += 100_000_000L }
        // The screen calls settled() when the board stops moving; until then the flow answers NotNow to moves.
        fun settle() { while (flow.settling != null) { draw(); flow.settled() }; draw() }
        try {
            draw(); flow.start(); settle()
            var n = 0; var misses = 0
            while (flow.stage != TrainingStage.DONE) {
                check(n++ < 5_000) { "does not end" }
                val line = checkNotNull(flow.session.lineMove)
                if (mode != 0 && misses < 4 && n % 2 == 0 && flow.stage != TrainingStage.GUIDED) {
                    misses++
                    if (mode == 1 || mode == 3) { flow.wrongMoveHere()?.let { w -> assertIs<TrainingAnswer.Wrong>(flow.play(w.from, w.to, w.promotion)); settle() } }
                    if (mode == 2 || mode == 3) { flow.askForHelp(); settle() }
                }
                assertIs<TrainingAnswer.Right>(flow.play(line.from, line.to, line.promotion)); settle()
            }
            assertIs<TrainingView.Done>(view)
        } finally { scene.close() }
    }

    @Test fun birdAndOnePackPerPhaseAreDrawnToTheEnd() {
        val failures = mutableListOf<String>()
        packs().filter { (path, _) -> SAMPLE.any { it in path } }.forEach { (path, pack) ->
            (0..3).forEach { mode ->
                try { walkAndDraw(pack, mode) } catch (e: Throwable) { failures += "$path [mode $mode]: " + e.stackTraceToString().lines().take(12).joinToString("\n") }
            }
        }
        assertTrue(failures.isEmpty(), failures.joinToString("\n---\n"))
    }
}
