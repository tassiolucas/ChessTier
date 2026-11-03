package app.chesstier

import app.chesstier.board.MockChessnutBoard
import app.chesstier.data.ActiveGameSession
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.SessionRepository
import app.chesstier.game.PlayerColor
import app.chesstier.ui.AppTab
import kotlinx.coroutines.runBlocking
import java.io.File
import kotlin.test.Test
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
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
        facade: TrainingFacade = TrainingFacade(board = MockChessnutBoard(), sessions = sessions),
        setup: suspend (TrainingFacade) -> Unit = {},
    ) {
        runBlocking {
            facade.initialize()
            setup(facade)
        }
        renderApp(facade, tab, File(out, "$name.png"), intro)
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
        // Momento de ensino: 1. e4 d5 2. Dg4?? (a dama fica solta para o bispo de c8).
        shoot("2-jogar-momento-de-ensino", AppTab.Play, facade = TrainingFacade(board = MockChessnutBoard(), engine = ScriptedReplies("d7d5", "c8g4"))) { f ->
            f.startGame(PlayerColor.WHITE)
            f.simulateUci("e2e4")
            kotlinx.coroutines.GlobalScope.launch { f.simulateUci("d1g4") }
            kotlinx.coroutines.withTimeout(15_000) { f.teaching.first { it != null } }
        }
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

private class ScriptedReplies(vararg replies: String) : app.chesstier.engine.ChessEngine {
    private val q = ArrayDeque(replies.toList())
    override suspend fun start(settings: app.chesstier.engine.EngineSettings) {}
    override suspend fun stop() {}
    override suspend fun bestMove(game: app.chesstier.chess.ChessGame) = app.chesstier.chess.Move.fromUci(q.removeFirst())!!
    override suspend fun analyse(game: app.chesstier.chess.ChessGame, depth: Int) = app.chesstier.engine.EngineAnalysis(null, emptyList())
}
