package app.chesstier

import app.chesstier.badge.BadgeEvent
import app.chesstier.board.MockChessnutBoard
import app.chesstier.navigation.BackStack
import app.chesstier.navigation.Destination
import java.io.File
import javax.imageio.ImageIO
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/** #50: o print do simulador (renderApp) tem que mostrar o selo de primeira vez, não o quadro depois que ele sumiu. */
class SeloNoPrintTest {
    private val out = File("build/screenshots").apply { mkdirs() }

    private fun render(nome: String, selo: BadgeEvent?): File {
        val facade = TrainingFacade(random = Random(1), board = MockChessnutBoard())
        runBlocking { facade.initialize() }
        val arquivo = File(out, "$nome.png")
        renderApp(facade, BackStack().push(Destination.Match()), arquivo, selo = selo)
        return arquivo
    }

    @Test
    fun printComSeloDifereDoPrintSemSelo() {
        val sem = ImageIO.read(render("selo-print-sem", null))
        val com = ImageIO.read(render("selo-print-com", BadgeEvent("captures_hanging", "g5", firstTime = true, ply = 5)))
        var diferentes = 0
        for (x in 0 until sem.width) for (y in 0 until sem.height) if (sem.getRGB(x, y) != com.getRGB(x, y)) diferentes++
        assertTrue(diferentes > 3_000, "o selo não aparece no print: só $diferentes pixels diferem")
    }
}
