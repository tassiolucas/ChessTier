package app.chesstier.academy.endgames

import app.chesstier.academy.AcademyLevel.N1
import app.chesstier.academy.AcademyLevel.N2
import app.chesstier.academy.AcademyLevel.N3
import app.chesstier.academy.endgames.EndgameGoal.DRAW
import app.chesstier.academy.endgames.EndgameGoal.WIN
import app.chesstier.academy.endgames.EndgameGroup.BASIC_MATES
import app.chesstier.academy.endgames.EndgameGroup.MINOR_PIECES
import app.chesstier.academy.endgames.EndgameGroup.PAWNS
import app.chesstier.academy.endgames.EndgameGroup.QUEEN
import app.chesstier.academy.endgames.EndgameGroup.ROOK

/**
 * Our own catalog of endings (positions and ideas written by us). Texts live in strings.xml as
 * `academy_endgames_<id>_title|idea|why`. Each goal is checked against a tablebase in EndgameCatalogTest.
 */
object EndgameCatalog {
    val lessons: List<EndgameLesson> = listOf(
        EndgameLesson("kqk", BASIC_MATES, N1, "8/8/8/4k3/8/8/8/3QK3 w - - 0 1", WIN),
        EndgameLesson("krk", BASIC_MATES, N1, "8/8/8/4k3/8/8/8/R3K3 w - - 0 1", WIN),
        EndgameLesson("k2rk", BASIC_MATES, N1, "8/8/8/3k4/8/8/R7/R3K3 w - - 0 1", WIN),
        EndgameLesson("square", PAWNS, N1, "8/8/6k1/8/1P6/8/8/7K w - - 0 1", WIN),
        EndgameLesson("opposition", PAWNS, N1, "4k3/8/4K3/4P3/8/8/8/8 w - - 0 1", WIN),
        EndgameLesson("keysquares", PAWNS, N2, "8/3k4/8/4K3/4P3/8/8/8 w - - 0 1", WIN),
        EndgameLesson("lucena", ROOK, N2, "1K1k4/1P6/8/8/8/8/r7/2R5 w - - 0 1", WIN),
        EndgameLesson("philidor", ROOK, N2, "4k3/8/r7/4P3/4K3/8/8/7R b - - 0 1", DRAW),
        EndgameLesson("wrongbishop", MINOR_PIECES, N2, "7k/8/5K2/7P/8/8/B7/8 b - - 0 1", DRAW),
        EndgameLesson("queenvspawn", QUEEN, N3, "8/8/8/8/8/1k6/2p5/K1Q5 w - - 0 1", WIN),
    )

    fun byId(id: String): EndgameLesson? = lessons.firstOrNull { it.id == id }

    fun inGroup(group: EndgameGroup): List<EndgameLesson> = lessons.filter { it.group == group }
}
