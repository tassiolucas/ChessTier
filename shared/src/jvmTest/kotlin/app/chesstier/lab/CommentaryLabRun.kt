package app.chesstier.lab

import app.chesstier.Golden
import app.chesstier.GoldenGame
import app.chesstier.analysis.AnalysisEngine
import app.chesstier.analysis.OpeningBook
import app.chesstier.analysis.OpeningCatalog
import app.chesstier.analysis.OpeningIndex
import app.chesstier.coach.CoachPersonas
import kotlinx.coroutines.runBlocking
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test

/**
 * Ponto de entrada do laboratório do comentarista (#585). Sem `LAB_GAME` nem `LAB_PGN` não faz nada, por isso o CI de PR
 * (`:shared:jvmTest`) passa por aqui sem custo. Use `tools/commentary-lab/run.sh`; variáveis em `docs/coach/commentary-lab.md`.
 */
class CommentaryLabRun {
    private val coachDir = File("../composeApp/src/commonMain/composeResources/files/coach")

    @BeforeTest
    fun installTheFullBook() = OpeningBook.install(OpeningIndex(OpeningCatalog.parse(File("../composeApp/src/commonMain/composeResources/files/openings/openings.tsv").readText())))

    @AfterTest
    fun uninstallTheFullBook() = OpeningBook.uninstall()

    @Test
    fun run() = runBlocking {
        val gameId = System.getenv("LAB_GAME")
        val pgn = System.getenv("LAB_PGN")
        if (gameId == null && pgn == null) return@runBlocking
        val coaches = (System.getenv("LAB_COACHES") ?: "sarah,phael").split(',').map { it.trim() }.map { id ->
            CoachPersonas.tutors.firstOrNull { it.id == id } ?: CoachPersonas.all.firstOrNull { it.id == id } ?: error("tutor desconhecido: $id")
        }
        var stockfish: UciAnalysisEngine? = null
        val (game: GoldenGame, engine: AnalysisEngine) = if (pgn != null) {
            val path = System.getenv("LAB_STOCKFISH") ?: System.getenv("STOCKFISH_PATH") ?: error("PGN novo precisa do Stockfish: defina LAB_STOCKFISH=<binário>")
            val sf = UciAnalysisEngine(path, System.getenv("LAB_MOVETIME")?.toLong() ?: 350).also { stockfish = it }
            val white = (System.getenv("LAB_PLAYER") ?: "white").lowercase() != "black"
            GoldenGame(File(pgn).nameWithoutExtension, white, CommentaryLab.uciMoves(File(pgn).readText())) to sf
        } else {
            Golden.game(gameId!!) to Golden.recordedEngine()
        }
        try {
            val text = buildList { for (c in coaches) add(CommentaryLab.format(CommentaryLab.report(game, engine, c, coachDir))) }.joinToString("\n")
            val out = File(System.getenv("LAB_OUT") ?: "build/commentary-lab/${game.id}.txt")
            out.parentFile?.mkdirs()
            out.writeText(text)
            println("COMMENTARY-LAB\n$text\nrelatório: ${out.absolutePath}")
        } finally {
            stockfish?.stop()
        }
    }
}
