package app.chesstier.lessons.firststeps

/** Where the player is in the Aula 1 "Primeiros passos" flow. */
enum class FirstStepsStage { INTRO, BOARD, START_POSITION, PIECE, CHALLENGE, VALUES, CAPTURE, FINISH, TEST }

/** The five groups of the starting-position builder, in the order they are placed. */
enum class SetupGroup(private val whiteFiles: String, private val whiteRank: Int, private val pieces: String) {
    PAWNS("abcdefgh", 2, "P"),
    ROOKS("ah", 1, "R"),
    KNIGHTS("bg", 1, "N"),
    BISHOPS("cf", 1, "B"),
    QUEEN_AND_KING("de", 1, "QK"),
    ;

    /** Squares of this group, both colours. */
    val squares: List<String> get() = whiteFiles.flatMap { listOf("$it$whiteRank", "$it${9 - whiteRank}") }

    /** The pieces of this group as (square, piece letter), white upper case, black lower case. */
    val pieceMap: Map<String, Char> get() = whiteFiles.withIndex().flatMap { (i, f) ->
        val letter = pieces[if (pieces.length == 1) 0 else i]
        listOf("$f$whiteRank" to letter, "$f${9 - whiteRank}" to letter.lowercaseChar())
    }.toMap()
}

/** What the player did on the capture position (lesson or test). */
enum class CaptureOutcome { NONE, RIGHT, WRONG }

/**
 * The whole Aula 1 as one immutable state with pure transitions, so the screen only renders it and forwards taps.
 * Progress is "step n of 10": board 1, starting position 2, the six pieces 3-8, values 9, capture 10.
 */
data class FirstStepsFlow(
    val stage: FirstStepsStage = FirstStepsStage.INTRO,
    /** Square named by the board lesson. */
    val boardSquare: String = "e4",
    /** Groups already placed in the starting-position builder (0..5). */
    val placed: Int = 0,
    val pieceIndex: Int = 0,
    val run: StarRun? = null,
    /** Pieces tapped on the values screen (at most two, oldest first). */
    val compared: List<FirstPiece> = emptyList(),
    val hints: Int = 0,
    val outcome: CaptureOutcome = CaptureOutcome.NONE,
    val testIndex: Int = 0,
    /** The challenge "Dica" is showing. */
    val challengeHint: Boolean = false,
) {
    val piece: FirstPiece get() = FirstPiece.entries[pieceIndex]

    val step: Int get() = when (stage) {
        FirstStepsStage.INTRO -> 0
        FirstStepsStage.BOARD -> 1
        FirstStepsStage.START_POSITION -> 2
        FirstStepsStage.PIECE, FirstStepsStage.CHALLENGE -> 3 + pieceIndex
        FirstStepsStage.VALUES -> 9
        FirstStepsStage.CAPTURE -> 10
        FirstStepsStage.FINISH, FirstStepsStage.TEST -> 0
    }

    /** Squares of the group being placed now (dashed), empty once everything is placed. */
    val nextSquares: List<String> get() = SetupGroup.entries.getOrNull(placed)?.squares.orEmpty()

    /** FEN placement of what is on the board in this stage. */
    val placement: String get() = when (stage) {
        FirstStepsStage.START_POSITION -> fenOf(SetupGroup.entries.take(placed).flatMap { it.pieceMap.entries }.associate { it.key to it.value })
        FirstStepsStage.PIECE, FirstStepsStage.CHALLENGE -> run?.let { fenOf(mapOf(it.at to it.piece.symbol)) } ?: ""
        FirstStepsStage.CAPTURE, FirstStepsStage.TEST -> puzzle.placement
        else -> fenOf(emptyMap())
    }

    val puzzle: CapturePuzzle get() = if (stage == FirstStepsStage.TEST) CapturePuzzle.TEST[testIndex] else CapturePuzzle.LESSON

    /** The primary button is locked until the star run (or the capture) is done. */
    val canContinue: Boolean get() = when (stage) {
        FirstStepsStage.CHALLENGE -> run?.done == true
        FirstStepsStage.PIECE -> true
        FirstStepsStage.CAPTURE -> outcome == CaptureOutcome.RIGHT
        else -> true
    }

    fun start(): FirstStepsFlow = copy(stage = FirstStepsStage.BOARD)

    fun nameSquare(square: String): FirstStepsFlow = if (stage == FirstStepsStage.BOARD) copy(boardSquare = square) else this

    /** The "Continuar" / primary button of each screen. */
    fun next(): FirstStepsFlow = when (stage) {
        FirstStepsStage.INTRO -> start()
        FirstStepsStage.BOARD -> copy(stage = FirstStepsStage.START_POSITION, placed = 0)
        FirstStepsStage.START_POSITION ->
            if (placed < SetupGroup.entries.size) copy(placed = placed + 1)
            else copy(stage = FirstStepsStage.PIECE, pieceIndex = 0, run = StarRun.demo(FirstPiece.entries[0]))
        FirstStepsStage.PIECE -> copy(stage = FirstStepsStage.CHALLENGE, run = StarRun.challenge(piece))
        FirstStepsStage.CHALLENGE ->
            if (!canContinue) this
            else if (pieceIndex < FirstPiece.entries.lastIndex) copy(stage = FirstStepsStage.PIECE, pieceIndex = pieceIndex + 1, run = StarRun.demo(FirstPiece.entries[pieceIndex + 1]))
            else copy(stage = FirstStepsStage.VALUES, run = null, compared = emptyList())
        FirstStepsStage.VALUES -> copy(stage = FirstStepsStage.CAPTURE, hints = 0, outcome = CaptureOutcome.NONE)
        FirstStepsStage.CAPTURE -> if (canContinue) copy(stage = FirstStepsStage.FINISH) else this
        FirstStepsStage.FINISH, FirstStepsStage.TEST -> this
    }

    /** Tap on a square of the single-piece board; ignored when the piece cannot go there. */
    fun tapSquare(square: String): FirstStepsFlow {
        if (stage != FirstStepsStage.PIECE && stage != FirstStepsStage.CHALLENGE) return this
        val moved = run?.moveTo(square) ?: return this
        return copy(run = moved, challengeHint = false)
    }

    /** The star the challenge hint points at: one the piece reaches now, else the first one left. */
    val hintStar: String? get() = run?.let { r -> r.remaining.sorted().let { left -> left.firstOrNull { r.moveTo(it)?.let { _ -> true } == true } ?: left.firstOrNull() } }

    fun showChallengeHint(): FirstStepsFlow = if (stage == FirstStepsStage.CHALLENGE && run?.done == false) copy(challengeHint = true) else this

    /** "Recomeçar" of the challenge. */
    fun restartChallenge(): FirstStepsFlow = if (stage == FirstStepsStage.CHALLENGE) copy(run = StarRun.challenge(piece), challengeHint = false) else this

    /** Tap on a value card: two cards are compared; a third tap starts a new pair. */
    fun compare(piece: FirstPiece): FirstStepsFlow {
        if (stage != FirstStepsStage.VALUES) return this
        val next = when {
            piece in compared -> compared - piece
            compared.size >= 2 -> listOf(piece)
            else -> compared + piece
        }
        return copy(compared = next)
    }

    /** "Dica" / "Outra dica": climbs the two-step ladder; none in the test. */
    fun hint(): FirstStepsFlow =
        if (stage == FirstStepsStage.CAPTURE && hints < CapturePuzzle.HINTS) copy(hints = hints + 1, outcome = CaptureOutcome.NONE) else this

    val hintsLeft: Boolean get() = stage == FirstStepsStage.CAPTURE && hints < CapturePuzzle.HINTS

    /** The player moved a piece on the capture board (lesson or test). */
    fun capture(from: String, to: String): FirstStepsFlow {
        if (stage != FirstStepsStage.CAPTURE && stage != FirstStepsStage.TEST) return this
        if (outcome == CaptureOutcome.RIGHT) return this
        val right = puzzle.isBest(from + to)
        return when {
            stage == FirstStepsStage.CAPTURE -> copy(outcome = if (right) CaptureOutcome.RIGHT else CaptureOutcome.WRONG)
            !right -> copy(outcome = CaptureOutcome.WRONG)
            testIndex < CapturePuzzle.TEST.lastIndex -> copy(testIndex = testIndex + 1, outcome = CaptureOutcome.NONE)
            else -> copy(outcome = CaptureOutcome.RIGHT)
        }
    }

    /** "Já sei jogar": the three-position test. */
    fun startTest(): FirstStepsFlow = copy(stage = FirstStepsStage.TEST, testIndex = 0, outcome = CaptureOutcome.NONE)

    /** The test is over and passed: every position answered. */
    val testPassed: Boolean get() = stage == FirstStepsStage.TEST && outcome == CaptureOutcome.RIGHT

    /** A wrong answer in the test sends the player to the lesson from the start. */
    val testFailed: Boolean get() = stage == FirstStepsStage.TEST && outcome == CaptureOutcome.WRONG

    fun restartFromBoard(): FirstStepsFlow = FirstStepsFlow(stage = FirstStepsStage.BOARD)
}

/** FEN piece-placement field from a square -> piece map. */
internal fun fenOf(pieces: Map<String, Char>): String = (8 downTo 1).joinToString("/") { rank ->
    buildString {
        var gap = 0
        for (file in 'a'..'h') {
            val p = pieces["$file$rank"]
            if (p == null) gap++ else { if (gap > 0) append(gap); gap = 0; append(p) }
        }
        if (gap > 0) append(gap)
    }
}
