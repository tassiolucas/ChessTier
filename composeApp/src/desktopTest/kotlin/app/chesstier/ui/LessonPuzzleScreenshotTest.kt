package app.chesstier.ui

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import app.chesstier.TrainingFacade
import app.chesstier.board.MockChessnutBoard
import app.chesstier.data.InMemoryProgressRepository
import app.chesstier.journey.FloorProgress
import app.chesstier.journey.JourneyProgress
import app.chesstier.journey.Roster
import app.chesstier.lessons.Lesson
import app.chesstier.lessons.LessonFormat
import app.chesstier.lessons.TutorLessons
import app.chesstier.ui.lessons.LessonPuzzleScreen
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.EncodedImageFormat

/**
 * #493 prints of the real [LessonPuzzleScreen]: the board never flips when a position is solved (Black and White
 * positions, day/night), and Lesson 2 opens on its own position 1 right after Lesson 1 is completed.
 */
class LessonPuzzleScreenshotTest {
    private val out = File("../docs/design/493-puzzle-teleport").apply { mkdirs() }
    private val trail = TutorLessons.SARAH
    private val stops = trail.lessons.filter { it.kind is LessonFormat.Puzzles }

    // As posições curadas do andar 1 (AC-AUL-37, decisão do Tássio) são só de brancas; a prova de perspectiva (pretas e brancas) usa a lição 1 do Raffi (andar 2).
    private val raffi = TutorLessons.RAFFI
    private val raffiStop = raffi.lessons.first { it.kind is LessonFormat.Puzzles }

    private fun facade(floor2: Boolean = false) = TrainingFacade(
        board = MockChessnutBoard(), random = Random(1),
        // Andar 2 liberado de verdade (andar 1 vencido), sem Dev Mode: no Dev Mode a tela trata toda lição como concluída (revisão).
        progress = InMemoryProgressRepository().also {
            if (floor2) runBlocking { it.saveJourney(JourneyProgress(listOf(FloorProgress.Won, FloorProgress.Unlocked) + List(10) { FloorProgress.Locked })) }
        },
        puzzleBankLoader = createPuzzleBankLoader(), lessonPacks = { readLessonPack(it) },
    ).also { runBlocking { it.initialize(); it.completeFirstSteps() } } // #527: Aula 1 stays locked until Primeiros passos is done

    private fun solution(facade: TrainingFacade, trail: TutorLessons = this.trail): List<String> {
        val run = facade.puzzleRun.value!!
        val pack = runBlocking { readLessonPack(Roster.all.first { it.id == trail.tutorId }.floor) }!!
        return pack.positions.first { it.id == run.puzzleId }.solution
    }

    private fun solve(facade: TrainingFacade, trail: TutorLessons = this.trail) = runBlocking {
        val sol = solution(facade, trail)
        var ply = 0
        while (facade.puzzleRun.value?.solved == false) { facade.puzzleMove(sol[ply]); ply += 2 }
    }

    private fun shoot(scene: ImageComposeScene, name: String, from: Int, frames: Int): ByteArray {
        // The opening move and the solve pause run on real time: let them finish before the print.
        for (f in from until from + frames) { scene.render(f * 60_000_000L).close(); Thread.sleep(50) }
        val image = scene.render((from + frames) * 60_000_000L)
        val bytes = (image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes
        File(out, "$name.png").writeBytes(bytes)
        image.close()
        return bytes
    }

    private fun scene(facade: TrainingFacade, stop: Lesson, night: Boolean, trail: TutorLessons = this.trail) = ImageComposeScene(720, 1280, Density(2f)) {
        ChessTierTheme(night = night) { PaperBackground { LessonPuzzleScreen(facade, trail, stop) {} } }
    }

    /** Plays Raffi's lesson 1 forward (solving each position) until the next position starts with [white] to move. */
    private fun facadeAt(white: Boolean): TrainingFacade {
        val f = facade(floor2 = true)
        val kind = raffiStop.kind as LessonFormat.Puzzles
        repeat(kind.positions) {
            check(runBlocking { f.startTrailPuzzle(raffiStop, raffi) })
            if (f.puzzleRun.value!!.userWhite == white) return f
            solve(f, raffi)
        }
        error("no Raffi lesson-1 position with white=$white")
    }

    @Test fun solvingKeepsTheBoardInThePlayersPerspective() {
        for (white in listOf(false, true)) for (night in listOf(false, true)) {
            val side = if (white) "brancas" else "pretas"
            val tag = "$side-${if (night) "noite" else "dia"}"
            val facade = facadeAt(white)
            val scene = scene(facade, raffiStop, night, raffi)
            val before = shoot(scene, "antes-$tag", 0, 40)
            val start = facade.puzzleRun.value!!
            assertEquals(white, start.userWhite)
            solve(facade, raffi)
            val end = facade.puzzleRun.value!!
            assertTrue(end.solved)
            assertEquals(white, end.userWhite, "$tag: orientation must not change when solving")
            val after = shoot(scene, "depois-$tag", 40, 90)
            assertFalse(before.contentEquals(after), "$tag: the solved board is drawn")
            scene.close()
        }
    }

    @Test fun lessonTwoOpensOnItsPositionOneAfterLessonOne() {
        val facade = facade()
        runBlocking {
            // Complete lesson 1 through the facade; its last solved run stays published, as in the reported bug.
            val kind = stops[0].kind as LessonFormat.Puzzles
            repeat(kind.positions) {
                assertTrue(facade.startTrailPuzzle(stops[0], trail))
                solve(facade)
            }
        }
        val leftover = assertNotNull(facade.puzzleRun.value)
        assertTrue(leftover.solved, "lesson 1's solved run is still published")
        for (night in listOf(false, true)) {
            val scene = scene(facade, stops[1], night)
            shoot(scene, "aula2-posicao1-${if (night) "noite" else "dia"}", 0, 40)
            val run = assertNotNull(facade.puzzleRun.value)
            assertFalse(run.solved, "lesson 2 must not open on a solved position")
            scene.close()
        }
    }
}
