package app.chesstier

import kotlin.random.Random
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.chesstier.badge.BadgeEvent
import app.chesstier.board.MockChessnutBoard
import app.chesstier.data.ActiveGameSession
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.SessionRepository
import app.chesstier.game.PlayerColor
import app.chesstier.glossary.Glossary
import app.chesstier.navigation.BackStack
import app.chesstier.navigation.Destination
import app.chesstier.ui.ChessBoardView
import app.chesstier.ui.ChessTierApp
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.ConceptBadgeOverlay
import app.chesstier.ui.GlossaryCard
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.SpeechBubble
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import java.io.File
import org.jetbrains.skia.EncodedImageFormat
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
        stack: BackStack,
        intro: Boolean = false,
        sessions: SessionRepository = SessionRepository(),
        facade: TrainingFacade = TrainingFacade(random = Random(1), board = MockChessnutBoard(), sessions = sessions),
        setup: suspend (TrainingFacade) -> Unit = {},
    ) {
        runBlocking {
            facade.initialize()
            setup(facade)
        }
        renderApp(facade, stack, File(out, "$name.png"), intro)
    }

    /** Renderiza só [content] no tema do app, com [frames] quadros de 50 ms (o selo precisa estar na tela). */
    private fun shootContent(name: String, frames: Int = 16, content: @Composable () -> Unit): ByteArray {
        val density = 2.5f
        val scene = ImageComposeScene(width = (412 * density).toInt(), height = (700 * density).toInt(), density = Density(density), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            ChessTierTheme { PaperBackground { content() } }
        }
        var image = scene.render(0)
        for (frame in 1..frames) {
            Thread.sleep(50)
            image = scene.render(frame * 50_000_000L)
        }
        val data = image.encodeToData(EncodedImageFormat.PNG) ?: error("PNG vazio")
        File(out, "$name.png").writeBytes(data.bytes)
        scene.close()
        return data.bytes
    }

    @Test
    fun badgesAndGlossaryCard() {
        fun board(event: BadgeEvent, flip: Boolean) = @Composable {
            Column(Modifier.padding(horizontal = 10.dp, vertical = 14.dp)) {
                SpeechBubble("Boa! Uma [[peça solta]] não se perdoa. Cuide do [[centro]] também.", onTermClick = {})
                Box(Modifier.padding(top = 16.dp).fillMaxWidth()) {
                    ChessBoardView(
                        placement = app.chesstier.chess.ChessGame.STARTING_PLACEMENT,
                        userColor = if (flip) PlayerColor.BLACK else PlayerColor.WHITE,
                        orientation = null,
                        highlight = null,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    ConceptBadgeOverlay(event, flip, Modifier.matchParentSize(), holdMs = 600_000)
                }
            }
        }
        val common = shootContent("6-selo-comum", content = board(BadgeEvent("captures_hanging", "e4", firstTime = false, ply = 3), flip = false))
        val first = shootContent("6-selo-primeira-vez", content = board(BadgeEvent("fork", "f6", firstTime = true, ply = 5), flip = false))
        shootContent("6-selo-tabuleiro-virado", content = board(BadgeEvent("castles", "g8", firstTime = false, ply = 9), flip = true))
        // O selo de primeira vez é visualmente diferente do comum.
        assertTrue(!common.contentEquals(first))
        shootContent("7-glossario") {
            GlossaryCard(Glossary.find("peça solta")!!, onDismiss = {}, onOpenLesson = {})
        }
    }

    @Test
    fun playTabWithoutGameShowsStartingPieces() {
        // A tela Jogar desenha o que vem em facade.placement; sem tabuleiro físico,
        // nem partida, isso precisa ser a posição inicial (nunca vazio).
        val facade = TrainingFacade(random = Random(1), board = app.chesstier.board.AndroidLikeEmptyBoard())
        runBlocking { facade.restoreLastSession() }
        assertEquals(app.chesstier.chess.ChessGame.STARTING_PLACEMENT, facade.placement.value)
    }

    @Test
    fun screens() {
        shoot("1-jogar-inicio", MatchStack, intro = true)
        shoot("2-jogar-partida", MatchStack) { f ->
            f.startGame(PlayerColor.WHITE)
            f.simulateUci("e2e4")
            f.simulateUci("g1f3")
            f.simulateUci("f1c4")
        }
        for (style in listOf("classico", "ardosia")) {
            shoot("2-jogar-$style", MatchStack) { f ->
                f.setBoardStyle(style)
                f.startGame(PlayerColor.WHITE)
                f.simulateUci("e2e4")
                f.simulateUci("g1f3")
            }
        }
        // Sem partida salva e sem tabuleiro: as peças aparecem na posição inicial.
        shoot("2-jogar-sem-partida", MatchStack)
        // Momento de ensino: 1. e4 d5 2. Dg4?? (a dama fica solta para o bispo de c8).
        shoot("2-jogar-momento-de-ensino", MatchStack, facade = TrainingFacade(random = Random(1), board = MockChessnutBoard(), engine = ScriptedReplies("d7d5", "c8g4"))) { f ->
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
        shoot("2-jogar-terminada", MatchStack, sessions = finished) { f -> f.restoreLastSession() }
        shoot("3-inicio", BackStack())
        shoot("5-aulas", BackStack().push(Destination.Lessons))
    }
}

private class ScriptedReplies(vararg replies: String) : app.chesstier.engine.ChessEngine {
    private val q = ArrayDeque(replies.toList())
    override suspend fun start(settings: app.chesstier.engine.EngineSettings) {}
    override suspend fun stop() {}
    override suspend fun bestMove(game: app.chesstier.chess.ChessGame) = app.chesstier.chess.Move.fromUci(q.removeFirst())!!
    override suspend fun analyse(game: app.chesstier.chess.ChessGame, depth: Int) = app.chesstier.engine.EngineAnalysis(null, emptyList())
}
