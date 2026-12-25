package app.chesstier.lessons

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import app.chesstier.TrainingFacade
import app.chesstier.board.MockChessnutBoard
import app.chesstier.chess.ChessGame
import app.chesstier.game.PlayerColor
import app.chesstier.intro.IntroTimeline
import app.chesstier.journey.Roster
import app.chesstier.match.HistoryCursor
import app.chesstier.match.MatchUiState
import app.chesstier.ui.ChessBoardView
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.CoachCharacters
import app.chesstier.ui.LocalCoach
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.createPuzzleBankLoader
import app.chesstier.ui.intro.IntroFrame
import app.chesstier.ui.lessons.LessonPuzzleScreen
import app.chesstier.ui.match.MatchContent
import app.chesstier.ui.momentCoach
import app.chesstier.ui.readLessonPack
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.Surface
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * #890, AC-AUL-41: prints desktop lado a lado, Sarah (esquerda) x Raffi (direita), na partida, na lição e no desafio (Tela das Interações).
 * Saem em docs/design/890-tutores-lado-a-lado (propriedade `tutores.prints`); em build/screenshots por padrão.
 */
@OptIn(org.jetbrains.compose.resources.ExperimentalResourceApi::class)
class TutoresLadoALadoScreenshotTest {
    private val out = File(System.getProperty("tutores.prints", "build/screenshots")).apply { mkdirs() }
    private val fen = "r1bqkbnr/pppp1ppp/2n5/1B2p3/4P3/5N2/PPPP1PPP/RNBQK2R w KQkq - 3 3"
    private val moves = listOf("e4", "e5", "Nf3", "Nc6", "Bb5")

    private fun shoot(night: Boolean, content: @Composable () -> Unit): Image {
        val scene = ImageComposeScene(720, 1280, Density(2f)) { ChessTierTheme(night = night) { PaperBackground { content() } } }
        try {
            var image = scene.render(0)
            for (f in 1..40) { Thread.sleep(50); image.close(); image = scene.render(f * 50_000_000L) }
            return Image.makeFromEncoded((image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes).also { image.close() }
        } finally { scene.close() }
    }

    private fun sideBySide(name: String, sarah: Image, raffi: Image) {
        val gap = 24
        val surface = Surface.makeRasterN32Premul(sarah.width + raffi.width + gap, maxOf(sarah.height, raffi.height))
        surface.canvas.clear(0xFF888888.toInt())
        surface.canvas.drawImage(sarah, 0f, 0f)
        surface.canvas.drawImage(raffi, (sarah.width + gap).toFloat(), 0f)
        val bytes = surface.makeImageSnapshot().encodeToData(EncodedImageFormat.PNG)!!.bytes
        File(out, "$name.png").writeBytes(bytes)
        assertTrue(bytes.size > 10_000)
    }

    private fun both(name: String, night: Boolean = false, content: @Composable (String) -> Unit) =
        sideBySide("$name-${if (night) "noite" else "dia"}", shoot(night) { content("sarah") }, shoot(night) { content("raffi") })

    @Test fun partida() = both("partida") { id ->
        val state = MatchUiState.of(Roster.byId(id)!!.floor, Roster.byId(id)!!.name, PlayerColor.WHITE, true, fen, whiteMs = 582_000, blackMs = 541_000, moves = moves)
        MatchContent(state, listOf("Boa! Esse lance foi bem pensado."), HistoryCursor(moves.size), gameOver = false, onBack = {}, onMenu = {}, onNavigate = {}) {
            ChessBoardView(ChessGame.fromFen(fen).placement, PlayerColor.WHITE, null, null, Modifier.fillMaxWidth())
        }
    }

    @Test fun licao() = both("licao") { id ->
        val trail = if (id == "sarah") TutorLessons.SARAH else TutorLessons.RAFFI
        val facade = TrainingFacade(board = MockChessnutBoard(), random = Random(1), lessonPacks = { readLessonPack(it) }, puzzleBankLoader = createPuzzleBankLoader())
        runBlocking { facade.initialize(); facade.completeFirstSteps(); facade.confirmDevMode() }
        check(runBlocking { facade.startTrailPuzzle(trail.lessons.first(), trail) })
        CompositionLocalProvider(LocalCoach provides momentCoach(CoachCharacters.Sarah, Roster.byId(id)!!)) { LessonPuzzleScreen(facade, trail, trail.lessons.first()) {} }
    }

    @Test fun desafio() = both("desafio") { id -> IntroFrame(Roster.byId(id)!!, IntroTimeline().stateAt(4000), false, {}) }
}
