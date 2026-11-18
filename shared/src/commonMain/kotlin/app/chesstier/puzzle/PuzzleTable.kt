package app.chesstier.puzzle

import app.chesstier.board.ChessnutBoard
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.chess.differingSquares
import app.chesstier.chess.isOnlyLifted
import app.chesstier.chess.isPartialTransition
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** What the player has to do on the physical board right now; the UI maps it to a text (#66). */
enum class PuzzleTableNotice {
    /** The pieces are not in the puzzle position yet: the lit squares show what to fix. */
    SET_UP,
    /** The last move was not the answer: put the pieces back on the lit squares. */
    UNDO,
    /** Right move: play the opponent's scripted reply for them, on the lit squares. */
    PLAY_REPLY,
}

/**
 * Lets the Chessnut solve a puzzle (#66): a move made on the table becomes an attempt, the LEDs show the script's
 * reply, and a wrong move asks to be undone on the table, like the retry. The table is read in the normal
 * orientation (white at the bottom). [judge] is the facade's puzzle entry (null = no puzzle open) and [fen] the
 * position the player has to move in.
 */
class PuzzleTable(
    private val board: ChessnutBoard,
    private val judge: suspend (String) -> PuzzleAttempt?,
    private val fen: () -> String?,
) {
    private val mutex = Mutex()
    private var open = false
    private var ready = false
    private var expected = ""
    private var replyTarget: String? = null

    private val _notice = MutableStateFlow<PuzzleTableNotice?>(null)
    val notice: StateFlow<PuzzleTableNotice?> = _notice

    /** Starts listening to the table for the puzzle position [startFen]. */
    suspend fun open(startFen: String) = mutex.withLock {
        open = true
        ready = false
        replyTarget = null
        expected = ChessGame.fromFen(startFen).placement
        _notice.value = null
        board.setPlacementListener { raw -> onPlacement(raw) }
        board.startPositionStream()
        board.lastPlacement.value?.let { evaluate(it) }
    }

    suspend fun close() = mutex.withLock {
        if (!open) return@withLock
        open = false
        replyTarget = null
        _notice.value = null
        board.setPlacementListener { }
        board.clearLeds()
    }

    /** Lights the squares of a hint while the table waits for the player's move. */
    suspend fun showHint(squares: Set<String>) = mutex.withLock {
        if (open && ready && _notice.value == null) board.setLeds(squares)
    }

    private suspend fun onPlacement(raw: String) = mutex.withLock { if (open) evaluate(raw) }

    private suspend fun evaluate(raw: String) {
        val reply = replyTarget
        if (reply != null) {
            when {
                raw == reply -> {
                    replyTarget = null
                    expected = reply
                    _notice.value = null
                    board.clearLeds()
                }
                raw == expected || isPartialTransition(expected, raw, reply) -> showReplyLeds(reply)
                else -> light(differingSquares(raw, reply), PuzzleTableNotice.PLAY_REPLY)
            }
            return
        }
        if (raw == expected) {
            ready = true
            _notice.value = null
            board.clearLeds()
            return
        }
        if (!ready) {
            light(differingSquares(raw, expected), PuzzleTableNotice.SET_UP)
            return
        }
        if (isOnlyLifted(expected, raw)) return // a piece in the hand: wait for where it lands
        val game = ChessGame.fromFen(fen() ?: return)
        val move = ChessGame.inferMoveFromPlacements(game, raw)
        if (move == null) {
            light(differingSquares(raw, expected), PuzzleTableNotice.UNDO)
            return
        }
        when (val attempt = judge(move.uci())) {
            is PuzzleAttempt.Correct -> afterCorrect(raw, attempt, game, move)
            else -> light(differingSquares(raw, expected), PuzzleTableNotice.UNDO)
        }
    }

    private suspend fun afterCorrect(raw: String, attempt: PuzzleAttempt.Correct, before: ChessGame, played: Move) {
        expected = raw
        val answer = attempt.reply
        if (answer == null) {
            _notice.value = null
            board.clearLeds()
            return
        }
        val after = before.copy().also { it.applyMove(played) }
        val target = after.placementAfter(answer)
        replyTarget = target
        showReplyLeds(target)
    }

    private suspend fun showReplyLeds(target: String) =
        light(differingSquares(expected, target), PuzzleTableNotice.PLAY_REPLY)

    private suspend fun light(squares: Set<String>?, notice: PuzzleTableNotice) {
        _notice.value = notice
        if (squares.isNullOrEmpty()) board.clearLeds() else board.setLeds(squares)
    }
}
