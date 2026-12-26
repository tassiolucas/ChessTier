package app.chesstier.ui.lessons

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import app.chesstier.TrainingFacade
import app.chesstier.academy.AcademyAreaId
import app.chesstier.academy.AcademyResume
import app.chesstier.academy.TouchedSelection
import app.chesstier.academy.TouchedTopics
import app.chesstier.academy.openings.HistoryInsights
import app.chesstier.academy.openings.OpeningHistory
import app.chesstier.academy.openings.PackFacts
import app.chesstier.board.MockChessnutBoard
import app.chesstier.data.GameRecord
import app.chesstier.knowledge.KnowledgeBook
import app.chesstier.knowledge.KnowledgeProgress
import app.chesstier.knowledge.KnowledgeState
import app.chesstier.mistakes.MistakeOrigin
import app.chesstier.openings.book.BookFile
import app.chesstier.openings.book.OpeningBookTree
import app.chesstier.training.pack.TrainingPackReader
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * AC-ACA-28: prints of the Treino livre with the subjects the player touched, read from real games against the shipped book and pack and
 * from the real knowledge tree. Phone 360x800, phone with font 1.3 and tablet 800x1180, day and night. Evidence in
 * build/screenshots/treino-historico (the folder of the history prints).
 */
class TreinoLivreAssuntosScreenshotTest {
    private val out = File("build/screenshots/treino-historico").apply { mkdirs() }
    private val res = "src/commonMain/composeResources/files"
    private val tree = OpeningBookTree.build(checkNotNull(BookFile.parse(File("$res/openings/book.txt").readText()))).tree
    private val pack = checkNotNull(TrainingPackReader.parse(File("$res/training/openings/italiana.json").readText()))
    private val scholar = "r1bqkb1r/pppp1ppp/2n2n2/4p2Q/2B1P3/8/PPPP1PPP/RNB1K1NR w KQkq - 4 4"

    private var n = 0
    private fun game(pgn: String, result: String, color: String = "white") = GameRecord(id = "${1_798_190_000_000L + n}-g${n++}", result = result, pgn = pgn, userColor = color, mode = "free")
    private val italiana = "1. e4 e5 2. Nf3 Nc6 3. Bc4 Bc5"
    private val games = listOf(
        game("$italiana 4. c3 Nf6 5. d3 d6 6. O-O a6 7. Bb3 Ba7", "0-1"), game("1. d4 d5 2. c4 e6 3. Nc3 Nf6", "1-0", "black"),
        game("$italiana 4. h3 d6", "1-0"), game("1. d4 d5 2. c4 e6 3. Nc3 Nf6", "1-0", "black"),
        game("$italiana 4. c3 Nf6 5. d3 d6 6. Nbd2", "0-1"), game("1. d4 d5 2. c4 e6 3. Nc3 Nf6", "1-0", "black"),
        game("1. d4 d5 2. c4 e6 3. Nc3 Nf6", "1-0", "black"), game("1. d4 d5 2. c4 e6 3. Nc3 Nf6", "1-0", "black"),
        game("$italiana 4. d3 Nf6", "1-0"), game("1. d4 d5 2. c4 e6 3. Nc3 Nf6", "1-0", "black"),
    )

    private fun seen(id: String, state: KnowledgeState, used: Int = 0, at: String) = id to KnowledgeProgress(id, state, gamesUsed = used, lastSeenAt = at)

    private fun topics(count: Int): TouchedSelection {
        val book = KnowledgeBook(
            progress = mapOf(
                seen("garfo", KnowledgeState.PRESENTED, at = "2026-12-24T10:00:00Z"),
                seen("cravada-espeto", KnowledgeState.PRACTICING, 1, "2026-12-23T10:00:00Z"),
                seen("coluna-aberta", KnowledgeState.PRACTICING, 1, "2026-12-22T10:00:00Z"),
                seen("oposicao", KnowledgeState.PRESENTED, at = "2026-12-21T10:00:00Z"),
                seen("lucena", KnowledgeState.PRESENTED, at = "2026-12-20T10:00:00Z"),
                seen("descoberto", KnowledgeState.PRACTICING, 1, "2026-12-19T10:00:00Z"),
                seen("posto-avancado", KnowledgeState.PRESENTED, at = "2026-12-18T10:00:00Z"),
                seen("philidor", KnowledgeState.PRESENTED, at = "2026-12-17T10:00:00Z"),
            ),
        )
        val read = OpeningHistory.read(games, tree)
        val resume = AcademyResume("endgames", "square", "Regra do quadrado", "Finais")
        val all = TouchedTopics.fromPlayedOpenings(HistoryInsights.build("x", read, mapOf(pack.id to pack)).played, mapOf(pack.id to PackFacts.of(pack)), starsOf = { _, _ -> 0 }).topics +
            TouchedTopics.fromResume(resume, { _, _ -> false }, nowMs = 1_798_192_800_000L).topics + TouchedTopics.fromKnowledge(book).topics
        // The first topics of the list are the ones that show; [count] keeps only that many subjects.
        return TouchedTopics.select(all.sortedByDescending { it.touchedAtMs }.take(count))
    }

    private companion object {
        const val BUBBLE_FULL_NS = 1_800_000_000L // the longest line of the bubble types in 0.9 s
        const val COLD_START_NS = 6_000_000_000L
    }
    private var coldStart = true

    private class Shape(val name: String, val w: Int, val h: Int, val font: Float)
    private val shapes = listOf(Shape("celular", 360, 800, 1f), Shape("celular-fonte13", 360, 800, 1.3f), Shape("tablet", 800, 1180, 1f), Shape("celular-lista-inteira", 360, 1700, 1f))

    private fun shoot(name: String, facade: TrainingFacade, topics: TouchedSelection?) {
        for (shape in shapes) for (night in listOf(false, true)) {
            val scene = ImageComposeScene(shape.w * 2, shape.h * 2, Density(2f, shape.font)) {
                ChessTierTheme(night = night) { PaperBackground { MistakeReviewScreen(facade, onBack = {}, onPlay = {}, topics = topics) } }
            }
            // The tutor's bubble types its text with the clock (40 characters a second): the print waits for all of it, so it never shows half a sentence.
            val start = System.nanoTime()
            val wait = if (coldStart) COLD_START_NS else BUBBLE_FULL_NS // the very first scene also loads the portrait and the fonts
            coldStart = false
            while (System.nanoTime() - start < wait) { Thread.sleep(50); scene.render(System.nanoTime() - start).close() }
            val image = scene.render(System.nanoTime() - start)
            val bytes = (image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes
            image.close(); scene.close()
            assertTrue(bytes.isNotEmpty())
            File(out, "treino-livre-$name-${shape.name}-${if (night) "noite" else "dia"}.png").writeBytes(bytes)
        }
    }

    private fun facade(withMistake: Boolean) = runBlocking {
        TrainingFacade(board = MockChessnutBoard(), random = Random(1)).also {
            it.initialize()
            if (withMistake) it.reportMistake(MistakeOrigin.PUZZLE, scholar, "h5f7", "", "Peça solta")
        }
    }

    @Test fun `AC-ACA-28 prints of the subjects in the four areas, more than six, no mistakes and a new profile`() {
        val few = topics(6)
        assertEquals(setOf(AcademyAreaId.OPENINGS, AcademyAreaId.TACTICS, AcademyAreaId.MIDDLEGAME, AcademyAreaId.ENDGAMES), few.all.map { it.area }.toSet())
        assertEquals(6, few.shown.size)
        val many = topics(9)
        assertTrue(many.rest.isNotEmpty(), "more than six leaves a rest")
        shoot("varios-assuntos", facade(withMistake = true), few)
        shoot("mais-de-seis", facade(withMistake = true), many)
        shoot("sem-erros-com-assuntos", facade(withMistake = false), few)
        shoot("perfil-novo", facade(withMistake = false), TouchedTopics.select(emptyList()))
    }
}
