package app.chesstier.match

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import app.chesstier.chess.ChessGame
import app.chesstier.game.PlayerColor
import app.chesstier.journey.Roster
import app.chesstier.resources.Res
import app.chesstier.resources.match_challenge_adjust
import app.chesstier.resources.match_challenge_adjust_fem
import app.chesstier.resources.match_challenge_notice
import app.chesstier.resources.match_challenge_notice_fem
import app.chesstier.resources.match_challenge_win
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

    /** The three pages of the bubble: level, adjustment rule, what wins. */
    private fun pages(floor: Int): List<String> {
        val o = Roster.forFloor(floor)!!
        return runBlocking {
            listOf(
                getString(if (o.feminine) Res.string.match_challenge_notice_fem else Res.string.match_challenge_notice, o.name, o.eloMin, o.eloMax),
                getString(if (o.feminine) Res.string.match_challenge_adjust_fem else Res.string.match_challenge_adjust),
                getString(Res.string.match_challenge_win),
            )
        }
    }

    @Test
    fun acPar08SarahNoticeIsTheIssueText() {
        assertEquals(
            listOf("Desafio contra a Sarah · nível 0–400", "Ela ajusta a força conforme a partida.", "Vença para conquistar o andar."),
            pages(1),
        )
    }

    @Test
    fun acPar08NameAndPronounFollowTheTutor() {
        assertEquals(
            listOf("Desafio contra o Raffi · nível 400–800", "Ele ajusta a força conforme a partida.", "Vença para conquistar o andar."),
            pages(2),
        )
        assertTrue(pages(3)[0].startsWith("Desafio contra a Carol") && pages(3)[1].startsWith("Ela ajusta"))
        assertTrue(pages(4)[0].startsWith("Desafio contra o Roberto") && pages(4)[1].startsWith("Ele ajusta"))
    }

    private fun shoot(name: String, floor: Int, w: Int, h: Int, fontScale: Float, page: Int = 0) {
        val o = Roster.forFloor(floor)!!
        val state = MatchUiState.of(floor, o.name, PlayerColor.WHITE, true, ChessGame.STARTING_FEN, 600_000, 600_000, emptyList())
        val text = pages(floor)[page]
        val scene = ImageComposeScene(w * 2, h * 2, Density(2f, fontScale = fontScale)) {
            ChessTierTheme(night = false) {
                PaperBackground {
                    MatchContent(state, listOf(text), HistoryCursor(0), gameOver = false, onBack = {}, onMenu = {}, onNavigate = {}) {
                        Box(Modifier.board()) { ChessBoardView(ChessGame.STARTING_PLACEMENT, PlayerColor.WHITE, null, null, Modifier.fillMaxWidth()) }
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
        for ((floor, who) in listOf(1 to "sarah", 2 to "raffi")) {
            for (page in 0..2) {
                shoot("$who-retrato-p${page + 1}", floor, 360, 800, 1.0f, page)
                shoot("$who-paisagem-p${page + 1}", floor, 800, 360, 1.0f, page)
                shoot("$who-fonte-1-3-p${page + 1}", floor, 360, 800, 1.3f, page)
            }
        }
    }
}
