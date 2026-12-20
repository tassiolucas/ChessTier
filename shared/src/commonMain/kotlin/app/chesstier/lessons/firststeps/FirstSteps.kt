package app.chesstier.lessons.firststeps

/** Where the player is in the lição 1 "Primeiros passos" flow. */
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

/** Why a dropped piece went back to the tray in the starting-position step: the piece kind, or the wrong side of the board. */
enum class SetupHint { PAWN, ROOK, KNIGHT, BISHOP, QUEEN, KING, SIDE }

/** What the player did on the capture position (lesson or test). */
enum class CaptureOutcome { NONE, RIGHT, WRONG }

/**
 * The whole lição 1 as one immutable state with pure transitions, so the screen only renders it and forwards taps.
 * Progress is "step n of 10": board 1, starting position 2, the six pieces 3-8, values 9, capture 10.
 */
data class FirstStepsFlow(
    val stage: FirstStepsStage = FirstStepsStage.INTRO,
    /** Square named by the board lesson. */
    val boardSquare: String = "e4",
    /** Groups already placed in the starting-position builder (0..5). */
    val placed: Int = 0,
    /** Pieces of the group being placed that already sit on their square (square -> letter). */
    val groupPlaced: Map<String, Char> = emptyMap(),
    /** The last drop that missed: the hint the teacher gives, until the next drop. */
    val setupHint: SetupHint? = null,
    val pieceIndex: Int = 0,
    val run: StarRun? = null,
    /** Pieces tapped on the values screen (at most two, oldest first). */
    val compared: List<FirstPiece> = emptyList(),
    val hints: Int = 0,
    val outcome: CaptureOutcome = CaptureOutcome.NONE,
    val testIndex: Int = 0,
    /** The challenge "Dica" is showing. */
    val challengeHint: Boolean = false,
    /** Taps (or drops) in the challenge on squares the piece cannot reach since the last good move, hint or restart: the teacher answers each. */
    val challengeMisses: Int = 0,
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

    private val group: SetupGroup? get() = SetupGroup.entries.getOrNull(placed)

    /** Empty target squares of the group being placed now (the outlined indicators), none once everything is placed. */
    val nextSquares: List<String> get() = group?.squares.orEmpty().filter { it !in groupPlaced }

    /** Pieces of the group still in the tray, letter -> how many (white first). */
    val tray: Map<Char, Int> get() = group?.pieceMap.orEmpty().filterKeys { it !in groupPlaced }.values
        .groupingBy { it }.eachCount().toList().sortedWith(compareBy({ it.first.isLowerCase() }, { it.first })).toMap()

    /** FEN placement of what is on the board in this stage. */
    val placement: String get() = when (stage) {
        FirstStepsStage.START_POSITION -> fenOf(SetupGroup.entries.take(placed).flatMap { it.pieceMap.entries }.associate { it.key to it.value } + groupPlaced)
        FirstStepsStage.PIECE, FirstStepsStage.CHALLENGE -> run?.let { fenOf(mapOf(it.at to it.piece.symbol)) } ?: ""
        FirstStepsStage.CAPTURE, FirstStepsStage.TEST -> puzzle.placement
        else -> fenOf(emptyMap())
    }

    val puzzle: CapturePuzzle get() = if (stage == FirstStepsStage.TEST) CapturePuzzle.TEST[testIndex] else CapturePuzzle.LESSON

    /** The primary button is locked until the star run (or the capture) is done. */
    val canContinue: Boolean get() = when (stage) {
        FirstStepsStage.CHALLENGE -> run?.done == true
        FirstStepsStage.PIECE -> true
        FirstStepsStage.START_POSITION -> group == null || nextSquares.isEmpty()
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
            if (!canContinue) this
            else if (placed < SetupGroup.entries.size) copy(placed = placed + 1, groupPlaced = emptyMap(), setupHint = null)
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

    /**
     * A tray piece [letter] dropped on [square] (by dragging or by tap-tap). On its own square it snaps in; anywhere else
     * it goes back to the tray with a hint ([setupHint]). Ignored outside the starting-position step.
     */
    fun dropPiece(letter: Char, square: String): FirstStepsFlow {
        val g = group
        if (stage != FirstStepsStage.START_POSITION || g == null || tray[letter] == null) return this
        if (square !in groupPlaced && g.pieceMap[square] == letter) return copy(groupPlaced = groupPlaced + (square to letter), setupHint = null)
        return copy(setupHint = missHint(letter, square))
    }

    private fun missHint(letter: Char, square: String): SetupHint {
        val onOwnSide = (square[1] <= '4') == letter.isUpperCase()
        if (!onOwnSide) return SetupHint.SIDE
        return when (letter.uppercaseChar()) {
            'P' -> SetupHint.PAWN
            'R' -> SetupHint.ROOK
            'N' -> SetupHint.KNIGHT
            'B' -> SetupHint.BISHOP
            'Q' -> SetupHint.QUEEN
            else -> SetupHint.KING
        }
    }

    /** Tap on a square of the single-piece board; ignored when the piece cannot go there. */
    fun tapSquare(square: String): FirstStepsFlow {
        if (stage != FirstStepsStage.PIECE && stage != FirstStepsStage.CHALLENGE) return this
        val moved = run?.moveTo(square) ?: return this
        return copy(run = moved, challengeHint = false, challengeMisses = 0)
    }

    /** The player tried [square] in the challenge: when the piece cannot reach it, that is a miss ([challengeMisses]). */
    fun missSquare(square: String): FirstStepsFlow {
        val r = run ?: return this
        if (stage != FirstStepsStage.CHALLENGE || r.done || square in r.reach) return this
        return copy(challengeHint = false, challengeMisses = challengeMisses + 1)
    }

    /** The star the challenge hint points at: one the piece reaches now, else the first one left. */
    val hintStar: String? get() = run?.let { r -> r.remaining.sorted().let { left -> left.firstOrNull { r.moveTo(it)?.let { _ -> true } == true } ?: left.firstOrNull() } }

    fun showChallengeHint(): FirstStepsFlow = if (stage == FirstStepsStage.CHALLENGE && run?.done == false) copy(challengeHint = true, challengeMisses = 0) else this

    /** "Recomeçar" of the challenge. */
    fun restartChallenge(): FirstStepsFlow = if (stage == FirstStepsStage.CHALLENGE) copy(run = StarRun.challenge(piece), challengeHint = false, challengeMisses = 0) else this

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

    /** The whole state as one string that survives a configuration change (#609); [restore] reads it back. */
    val saved: String get() = listOf(
        stage.ordinal, boardSquare, placed, groupPlaced.entries.joinToString(",") { "${it.key}:${it.value}" }, setupHint?.ordinal ?: "-", pieceIndex,
        run?.let { r -> listOf(r.piece.ordinal, r.at, r.remaining.sorted().joinToString(","), r.total, r.moves).joinToString(";") } ?: "-",
        compared.joinToString(",") { it.ordinal.toString() }, hints, outcome.ordinal, testIndex, if (challengeHint) 1 else 0,
    ).joinToString("|")

    companion object {
        /** Estrelas pegas no desafio entre [from] e [to] (AC-TRE-24); a demonstração e o reinício não contam. */
        fun starsCollected(from: FirstStepsFlow, to: FirstStepsFlow): Int {
            if (from.stage != FirstStepsStage.CHALLENGE || to.stage != FirstStepsStage.CHALLENGE) return 0
            val before = from.run?.remaining?.size ?: return 0
            val after = to.run?.remaining?.size ?: return 0
            return (before - after).coerceAtLeast(0)
        }

        /** Reads [saved]; null when it is not a state this version wrote, so the lesson starts over instead of crashing. */
        fun restore(saved: String): FirstStepsFlow? = runCatching {
            val p = saved.split('|')
            require(p.size == 12)
            val stage = FirstStepsStage.entries[p[0].toInt()]
            val run = p[6].takeIf { it != "-" }?.split(';')?.let { r ->
                StarRun(FirstPiece.entries[r[0].toInt()], r[1], r[2].split(',').filter { it.isNotEmpty() }.toSet(), r[3].toInt(), r[4].toInt())
            }
            val flow = FirstStepsFlow(
                stage = stage, boardSquare = p[1], placed = p[2].toInt().also { require(it in 0..SetupGroup.entries.size) },
                groupPlaced = p[3].split(',').filter { it.isNotEmpty() }.associate { it.substringBefore(':') to it.substringAfter(':').single() },
                setupHint = p[4].takeIf { it != "-" }?.let { SetupHint.entries[it.toInt()] }, pieceIndex = FirstPiece.entries.indices.let { r -> p[5].toInt().also { require(it in r) } },
                run = run, compared = p[7].split(',').filter { it.isNotEmpty() }.map { FirstPiece.entries[it.toInt()] },
                hints = p[8].toInt(), outcome = CaptureOutcome.entries[p[9].toInt()],
                testIndex = p[10].toInt().also { require(it in CapturePuzzle.TEST.indices) }, challengeHint = p[11] == "1",
            )
            flow
        }.getOrNull()
    }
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
