package app.chesstier

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import app.chesstier.board.MockChessnutBoard
import app.chesstier.data.ActiveGameSession
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.SessionRepository
import app.chesstier.game.PlayerColor
import app.chesstier.ui.AppTab
import app.chesstier.ui.ChessTierApp
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Gera capturas das telas em build/screenshots (rodar: ./gradlew :composeApp:desktopTest).
 * Não compara pixels: serve para revisar o visual sem emulador.
 */
class ScreenshotTest {
    private val out = File("build/screenshots").apply { mkdirs() }

    private fun shoot(
        name: String,
        tab: AppTab,
        intro: Boolean = false,
        sessions: SessionRepository = SessionRepository(),
        setup: suspend (TrainingFacade) -> Unit = {},
    ) {
        val facade = TrainingFacade(board = MockChessnutBoard(), sessions = sessions)
        runBlocking {
            facade.initialize()
            setup(facade)
        }
        val density = 2.5f
        val scene = ImageComposeScene(width = (412 * density).toInt(), height = (892 * density).toInt(), density = Density(density)) {
            ChessTierApp(facade, initialTab = tab, introEnabled = intro)
        }
        var image = scene.render(0)
        // Fontes e vetores carregam de forma assíncrona: renderiza alguns quadros.
        for (frame in 1..40) {
            Thread.sleep(50)
            image = scene.render(frame * 50_000_000L)
        }
        val data = image.encodeToData(EncodedImageFormat.PNG) ?: error("PNG vazio")
        File(out, "$name.png").writeBytes(data.bytes)
        scene.close()
    }

    @Test
    fun playTabWithoutGameShowsStartingPieces() {
        // A tela Jogar desenha o que vem em facade.placement; sem tabuleiro físico,
        // nem partida, isso precisa ser a posição inicial (nunca vazio).
        val facade = TrainingFacade(board = app.chesstier.board.AndroidLikeEmptyBoard())
        runBlocking { facade.restoreLastSession() }
        assertEquals(app.chesstier.chess.ChessGame.STARTING_PLACEMENT, facade.placement.value)
    }

    @Test
    fun screens() {
        shoot("1-jogar-inicio", AppTab.Play, intro = true)
        shoot("2-jogar-partida", AppTab.Play) { f ->
            f.startGame(PlayerColor.WHITE)
            f.simulateUci("e2e4")
            f.simulateUci("g1f3")
            f.simulateUci("f1c4")
        }
        for (style in listOf("classico", "ardosia")) {
            shoot("2-jogar-$style", AppTab.Play) { f ->
                f.setBoardStyle(style)
                f.startGame(PlayerColor.WHITE)
                f.simulateUci("e2e4")
                f.simulateUci("g1f3")
            }
        }
        // Sem partida salva e sem tabuleiro: as peças aparecem na posição inicial.
        shoot("2-jogar-sem-partida", AppTab.Play)
        // Partida terminada reaberta: posição final, resultado e a escolha da próxima à vista (#1).
        val finished = SessionRepository(InMemoryKeyValueStore()).apply {
            save(
                ActiveGameSession(
                    movesUci = listOf("f2f3", "e7e5", "g2g4", "d8h4"),
                    finished = true,
                    result = "0-1",
                    resultReason = "xeque-mate",
                ),
            )
        }
        shoot("2-jogar-terminada", AppTab.Play, sessions = finished) { f -> f.restoreLastSession() }
        shoot("3-inicio", AppTab.Home)
        shoot("4-treinar", AppTab.Train)
        shoot("5-aulas", AppTab.Lessons)
    }
}
