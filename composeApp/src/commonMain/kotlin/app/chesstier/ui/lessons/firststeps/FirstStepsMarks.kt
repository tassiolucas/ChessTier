package app.chesstier.ui.lessons.firststeps

import app.chesstier.lessons.firststeps.FirstStepsFlow
import app.chesstier.lessons.firststeps.FirstStepsStage
import app.chesstier.ui.BoardMark
import app.chesstier.ui.MarkKind

/** What the board draws in each stage of lição 1. Pure: the screen only passes the result to the board. */
fun firstStepsMarks(flow: FirstStepsFlow): List<BoardMark> = when (flow.stage) {
    FirstStepsStage.BOARD -> {
        val file = flow.boardSquare[0]
        val rank = flow.boardSquare[1]
        val line = ('a'..'h').flatMap { f -> (1..8).map { "$f$it" } }.filter { (it[0] == file || it[1] == rank) && it != flow.boardSquare }
        line.map { BoardMark(it, MarkKind.Line) } + BoardMark(flow.boardSquare, MarkKind.Chosen)
    }
    FirstStepsStage.START_POSITION -> flow.nextSquares.map { BoardMark(it, MarkKind.Dashed) }
    FirstStepsStage.PIECE, FirstStepsStage.CHALLENGE -> flow.run?.let { run ->
        run.reach.map { BoardMark(it, MarkKind.Lit) } +
            run.remaining.map { BoardMark(it, MarkKind.Star) } +
            listOfNotNull(flow.hintStar?.takeIf { flow.challengeHint }?.let { BoardMark(it, MarkKind.Chosen) })
    }.orEmpty()
    FirstStepsStage.CAPTURE -> {
        val puzzle = flow.puzzle
        buildList {
            if (flow.hints >= 1) puzzle.values.forEach { (sq, pts) -> add(BoardMark(sq, MarkKind.Value, pts)) }
            if (flow.hints >= 2) puzzle.path.forEach { add(BoardMark(it, MarkKind.Path)) }
            if (flow.hints >= 2 || flow.outcome == app.chesstier.lessons.firststeps.CaptureOutcome.RIGHT) add(BoardMark(puzzle.target, MarkKind.Ring))
        }
    }
    else -> emptyList()
}
