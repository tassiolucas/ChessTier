package app.chesstier.match

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import app.chesstier.chess.ChessGame
import app.chesstier.game.PlayerColor
import app.chesstier.journey.Roster
import app.chesstier.resources.Res
import app.chesstier.resources.match_challenge_notice
import app.chesstier.resources.match_challenge_notice_fem
import app.chesstier.ui.ChessBoardView
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.match.MatchContent
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.getString
import org.jetbrains.skia.EncodedImageFormat

/**
 * #176, AC-PAR-08: the notice before the first move of the challenge, with the floor's level, the adjustment rule
 * and what wins, in the tutor's own name and pronoun. Shown in the existing coach bubble over the existing board.
 */
@OptIn(org.jetbrains.compose.resources.ExperimentalResourceApi::class)
class ChallengeNoticeScreenshotTest {
    private val out = File("../docs/design/176-aviso-desafio").apply { mkdirs() }

    private fun notice(floor: Int): String {
        val o = Roster.forFloor(floor)!!
        val res = if (o.feminine) Res.string.match_challenge_notice_fem else Res.string.match_challenge_notice
        return runBlocking { getString(res, o.name, o.eloMin, o.eloMax) }
    }

    @Test
    fun acPar08SarahNoticeIsTheIssueText() {
        assertEquals(
            "Desafio contra a Sarah · nível 0–400 · ela ajusta a força conforme a partida. Vença para conquistar o andar.",
            notice(1),
        )
    }

    @Test
    fun acPar08NameAndPronounFollowTheTutor() {
        assertEquals(
            "Desafio contra o Raffi · nível 400–800 · ele ajusta a força conforme a partida. Vença para conquistar o andar.",
            notice(2),
        )
        assertTrue(notice(3).startsWith("Desafio contra a Carol") && notice(3).contains("ela ajusta"))
        assertTrue(notice(4).startsWith("Desafio contra o Roberto") && notice(4).contains("ele ajusta"))
    }

    private fun shoot(name: String, floor: Int, w: Int, h: Int, fontScale: Float) {
        val o = Roster.forFloor(floor)!!
        val state = MatchUiState.of(floor, o.name, PlayerColor.WHITE, true, ChessGame.STARTING_FEN, 600_000, 600_000, emptyList())
        val text = notice(floor)
        val scene = ImageComposeScene(w * 2, h * 2, Density(2f, fontScale = fontScale)) {
            ChessTierTheme(night = false) {
                PaperBackground {
                    MatchContent(state, listOf(text), HistoryCursor(0), gameOver = false, onBack = {}, onMenu = {}, onNavigate = {}) {
                        ChessBoardView(ChessGame.STARTING_PLACEMENT, PlayerColor.WHITE, null, null, Modifier.fillMaxWidth())
                    }
                }
            }
        }
        try {
            var image = scene.render(0)
            for (frame in 1..40) {
                Thread.sleep(50)
                image.close()
                image = scene.render(frame * 50_000_000L)
            }
            val bytes = (image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes
            image.close()
            File(out, "$name.png").writeBytes(bytes)
            assertTrue(bytes.isNotEmpty())
        } finally {
            scene.close()
        }
    }

    @Test
    fun acPar08PrintsPortraitLandscapeAndLargeFont() {
        shoot("sarah-retrato", 1, 360, 800, 1.0f)
        shoot("sarah-paisagem", 1, 800, 360, 1.0f)
        shoot("sarah-fonte-1-3", 1, 360, 800, 1.3f)
        shoot("raffi-retrato", 2, 360, 800, 1.0f)
        shoot("raffi-paisagem", 2, 800, 360, 1.0f)
        shoot("raffi-fonte-1-3", 2, 360, 800, 1.3f)
    }
}
