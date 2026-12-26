package app.chesstier.academy.history

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import app.chesstier.academy.AcademyCatalog
import app.chesstier.academy.AcademyStore
import app.chesstier.academy.openings.OpeningHistory
import app.chesstier.academy.openings.OpeningSuggestion
import app.chesstier.academy.registeredAcademyAreas
import app.chesstier.academy.training.TrainingActions
import app.chesstier.academy.training.TrainingScreen
import app.chesstier.academy.training.TrainingSubject
import app.chesstier.academy.training.trainingContext
import app.chesstier.data.GameRecord
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.openings.book.BookFile
import app.chesstier.openings.book.OpeningBookTree
import app.chesstier.training.pack.TrainingPackReader
import app.chesstier.training.session.TrainingFlow
import app.chesstier.training.session.TrainingSession
import app.chesstier.academy.training.AppBoard
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.academy.AcademyHomeScreen
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * AC-ACA-27: prints of the Academy home without and with a history, and of the guided session of the suggested variant, read from
 * real games against the shipped book and the shipped pack. Portrait 360x800 and font 1.3, day and night. Evidence in
 * build/screenshots/treino-historico.
 */
@OptIn(ExperimentalComposeUiApi::class)
class TrainingFromHistoryScreenshotTest {
    private val out = File("build/screenshots/treino-historico").apply { mkdirs() }
    private val res = "src/commonMain/composeResources/files"
    private val tree = OpeningBookTree.build(checkNotNull(BookFile.parse(File("$res/openings/book.txt").readText()))).tree
    private val pack = checkNotNull(TrainingPackReader.parse(File("$res/training/openings/italiana.json").readText()))

    private var n = 0
    private fun game(pgn: String, result: String, color: String = "white") =
        GameRecord(id = "g${n++}", result = result, pgn = pgn, userColor = color, mode = "free")

    private val italiana = "1. e4 e5 2. Nf3 Nc6 3. Bc4 Bc5"
    private val pianissimo = "$italiana 4. c3 Nf6 5. d3"

    /** Newest first: 4 Italians as white (two of the Pianissimo, lost), the rest other games the book or the packs do not turn into trouble. */
    private val games = listOf(
        game("$pianissimo d6 6. O-O a6 7. Bb3 Ba7", "0-1"), game("1. d4 d5 2. c4 e6 3. Nc3 Nf6", "1-0", "black"),
        game("$italiana 4. h3 d6", "1-0"), game("1. d4 d5 2. c4 e6 3. Nc3 Nf6", "1-0", "black"),
        game("$pianissimo d6 6. Nbd2", "0-1"), game("1. d4 d5 2. c4 e6 3. Nc3 Nf6", "1-0", "black"),
        game("1. d4 d5 2. c4 e6 3. Nc3 Nf6", "1-0", "black"), game("1. d4 d5 2. c4 e6 3. Nc3 Nf6", "1-0", "black"),
        game("$italiana 4. d3 Nf6", "1-0"), game("1. d4 d5 2. c4 e6 3. Nc3 Nf6", "1-0", "black"),
    )

    private fun suggestion(): OpeningSuggestion? {
        val read = OpeningHistory.read(games, tree)
        return OpeningHistory.suggest(read, mapOf(pack.id to pack))
    }

    private fun homeState(): app.chesstier.academy.AcademyHomeState {
        val kv = InMemoryKeyValueStore()
        return AcademyCatalog(registeredAcademyAreas(kv)).home(1200, AcademyStore(kv))
    }

    private fun shoot(name: String, night: Boolean, font: Float, h: Int = 800, content: @androidx.compose.runtime.Composable () -> Unit) {
        val scene = ImageComposeScene(360 * 2, h * 2, Density(2f, font)) { ChessTierTheme(night = night) { AppBoard(night) { PaperBackground { content() } } } }
        scene.render(0); scene.render(250_000_000L)
        for (ms in 500L..2_000L step 250L) scene.render(ms * 1_000_000L)
        val image = scene.render(2_500_000_000L)
        val bytes = (image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes
        image.close(); scene.close()
        assertTrue(bytes.isNotEmpty())
        File(out, "$name-retrato${if (font > 1f) "-fonte13" else ""}-${if (night) "noite" else "dia"}.png").writeBytes(bytes)
    }

    @Test fun `AC-ACA-27 the real games point to the Pianissimo and the prints show it`() {
        val s = assertNotNull(suggestion())
        println("SUGGESTION $s")
        assertEquals("pianissimo", s.lineId)
        assertEquals(4, s.playedInOpening)
        assertEquals(10, s.window)
        val state = homeState()
        val flow = TrainingFlow(pack, checkNotNull(TrainingSession.of(pack, s.lineId)))
        val subject = TrainingSubject(pack.id, "${pack.title}: ${checkNotNull(s.lineName)}", app.chesstier.training.session.TrainingHeading.line(pack.lines.first { it.id == s.lineId }), null)
        val actions = TrainingActions({}, {}, {}, {}, {}, {}, {}, {}, {})
        for (night in listOf(false, true)) for (font in listOf(1f, 1.3f)) {
            shoot("sem-historico", night, font) { AcademyHomeScreen(state, onOpenArea = {}, onContinue = {}, suggestion = null) }
            shoot("com-historico", night, font) { AcademyHomeScreen(state, onOpenArea = {}, onContinue = {}, suggestion = s) }
        }
        // The introduction of the variant has no "why" block (the pack's text is the main line's), only its concepts.
        val intro = TrainingFlow(pack, checkNotNull(TrainingSession.of(pack, s.lineId)))
        assertNull(assertIs<app.chesstier.training.session.TrainingView.Intro>(intro.view()).why)
        for (night in listOf(false, true)) for (font in listOf(1f, 1.3f)) {
            shoot("sessao-variante-intro", night, font, h = 900) { TrainingScreen(intro.view(), trainingContext(subject, intro, null, null), null, actions) }
        }
        flow.start()
        while (flow.settling != null) flow.settled()
        for (night in listOf(false, true)) for (font in listOf(1f, 1.3f)) {
            shoot("sessao-variante", night, font, h = 900) { TrainingScreen(flow.view(), trainingContext(subject, flow, null, null), null, actions) }
        }
    }

    @Test fun `AC-ACA-27 without history the Academy stays as it is`() {
        assertNull(OpeningHistory.suggest(OpeningHistory.read(games.take(2), tree), mapOf(pack.id to pack)))
    }
}
