package app.chesstier.academy.endgames

import app.chesstier.academy.AcademyLevel
import app.chesstier.chess.ChessGame
import app.chesstier.endgame.EndgameOutcome

/** Groups of the catalog (6f), in screen order. */
enum class EndgameGroup { BASIC_MATES, PAWNS, ROOK, MINOR_PIECES, QUEEN }

/** What the player must achieve from the start position, with the side to move playing for it. */
enum class EndgameGoal(val outcome: EndgameOutcome) { WIN(EndgameOutcome.WIN), DRAW(EndgameOutcome.DRAW) }

/**
 * One theoretical ending. [id] keys the texts (`academy_endgames_<id>_*`) and the progress.
 * [fen] has the player to move; [goal] is the theoretical result with best play (checked against a tablebase).
 */
class EndgameLesson(
    val id: String,
    val group: EndgameGroup,
    val level: AcademyLevel,
    val fen: String,
    val goal: EndgameGoal,
) {
    init {
        require(runCatching { ChessGame.fromFen(fen) }.isSuccess) { "invalid FEN for $id: $fen" }
    }

    val playerIsWhite: Boolean get() = fen.split(' ')[1] == "w"
}
