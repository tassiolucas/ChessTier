package app.chesstier

import app.chesstier.journey.Roster
import app.chesstier.lessons.LessonFormat
import app.chesstier.lessons.TutorLessons
import app.chesstier.puzzle.LessonPack
import app.chesstier.puzzle.PuzzleHint
import app.chesstier.puzzle.PuzzleSession
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** #480: the Dica of every lesson puzzle (all tutors, all puzzle stops, all shipped positions) is a real three-rung ladder. */
class LessonHintLadderTest {
    private val dir = "../composeApp/src/commonMain/composeResources/files/lessons/"

    private fun pack(floor: Int): LessonPack? {
        val name = "floor-%02d".format(floor)
        val main = File("$dir$name.tsv").takeIf { it.exists() }?.let { LessonPack.parse(it.readText()) } ?: return null
        val built = File("$dir$name-built.tsv").takeIf { it.exists() }?.let { LessonPack.parse(it.readText()) }
        return if (built != null) main + built else main
    }

    @Test fun everyLessonPuzzleOfEveryTutorGivesGoalThenPieceThenMove() {
        var checked = 0
        for (trail in TutorLessons.all) {
            val floor = Roster.all.first { it.id == trail.tutorId }.floor
            val pack = pack(floor) ?: continue
            for (stop in trail.lessons) {
                val kind = stop.kind as? LessonFormat.Puzzles ?: continue
                for (position in pack.select(kind.theme.lichess, Int.MIN_VALUE..Int.MAX_VALUE)) {
                    val where = "${trail.tutorId} #${stop.number} ${position.id}"
                    val session = assertNotNull(PuzzleSession.of(position.toPuzzle()), where)
                    val goal = assertIs<PuzzleHint.Goal>(session.hint(), where)
                    assertTrue(goal.worth.all { it.points in 1..9 }, where)
                    val from = assertIs<PuzzleHint.FromSquare>(session.hint(), where)
                    assertTrue(from.square.length == 2, where)
                    val full = assertIs<PuzzleHint.FullMove>(session.hint(), where)
                    assertEquals(from.square, full.move.from, where)
                    checked++
                }
            }
        }
        assertTrue(checked > 100, "walked only $checked positions")
    }

    @Test fun everyPuzzleStopOfTheCatalogueIsCovered() {
        val stops = TutorLessons.all.flatMap { t -> t.lessons.filter { it.kind is LessonFormat.Puzzles }.map { t.tutorId to it.number } }
        assertTrue(stops.isNotEmpty())
        for ((tutor, _) in stops) assertNotNull(pack(Roster.all.first { it.id == tutor }.floor), "no pack for $tutor")
    }
}
