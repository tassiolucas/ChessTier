package app.chesstier

import app.chesstier.board.MockChessnutBoard
import app.chesstier.coach.director.TeachMode
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.LocalProgressRepository
import app.chesstier.journey.OpponentBoards
import app.chesstier.journey.Roster
import app.chesstier.navigation.BackStack
import app.chesstier.navigation.Destination
import kotlinx.coroutines.runBlocking
import java.io.File
import javax.imageio.ImageIO
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * AC-TAB-09 (#888): na partida contra o tutor, a tela de fim de jogo (e a navegação dos lances e a revisão a partir dela)
 * mantém o tabuleiro do tutor. O print `tutor-board-end-<id>.png` vai para `build/screenshots`; o teste confere os pixels:
 * as casas do tabuleiro do tutor aparecem, e as do tabuleiro escolhido pelo jogador não.
 */
class TutorBoardEndScreenshotTest {
    private val out = File("build/screenshots").apply { mkdirs() }

    private fun endedChallenge(tutorId: String): TrainingFacade = runBlocking {
        val facade = TrainingFacade(
            random = Random(1), board = MockChessnutBoard(),
            progress = LocalProgressRepository(InMemoryKeyValueStore()),
            boardStore = InMemoryKeyValueStore(),
        )
        facade.setTeachMode(TeachMode.NEVER)
        facade.initialize()
        val tutor = Roster.byId(tutorId)!!
        facade.beginChallenge(tutor.floor)
        facade.startMarkedGame(tutorId)
        facade.resign()
        facade
    }

    private fun squaresOf(file: File, rgbs: Collection<Int>): Int {
        val image = ImageIO.read(file)
        var hits = 0
        for (y in 0 until image.height step 2) for (x in 0 until image.width step 2) if ((image.getRGB(x, y) and 0xFFFFFF) in rgbs) hits++
        return hits
    }

    private fun colorsOf(board: app.chesstier.journey.OpponentBoard): Set<Int> =
        listOf(board.skin.day, board.skin.night).flatMap { listOf(it.light, it.dark) }.map { (it and 0xFFFFFFL).toInt() }.toSet()

    @Test
    fun endScreenKeepsTheTutorsBoard() {
        val tutor = Roster.byId("raffi")!!
        val facade = endedChallenge(tutor.id)
        val file = File(out, "tutor-board-end-${tutor.id}.png")
        renderApp(facade, BackStack().push(Destination.Match(tutor.id)), file)
        val tutorSquares = squaresOf(file, colorsOf(OpponentBoards.forOpponent(tutor)))
        val playerSquares = squaresOf(file, colorsOf(app.chesstier.journey.CommonBoards.of(facade.boardPreference.selected)) - colorsOf(OpponentBoards.forOpponent(tutor)))
        assertTrue(tutorSquares > 2_000, "o tabuleiro do ${tutor.id} tem de aparecer no fim de jogo (casas: $tutorSquares)")
        assertTrue(playerSquares < 200, "o tabuleiro do jogador não pode aparecer no fim de jogo (casas: $playerSquares)")
    }
}
