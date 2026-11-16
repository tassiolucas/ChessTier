package app.chesstier

import app.chesstier.board.MockChessnutBoard
import app.chesstier.journey.Roster
import app.chesstier.lessons.LessonFormat
import app.chesstier.lessons.TutorLessons
import app.chesstier.puzzle.LessonPack
import kotlinx.coroutines.runBlocking
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** #289: the packs per theme and band reach the lesson puzzle screen's facade, for every tutor. */
class LessonPacksReachTheLessonsTest {
    private val dir = "../composeApp/src/commonMain/composeResources/files/lessons/"

    private fun pack(floor: Int): LessonPack? {
        val tag = floor.toString().padStart(2, '0')
        fun read(name: String) = File(dir + name).takeIf { it.exists() }?.let { LessonPack.parse(it.readText()) }
        val main = read("floor-$tag.tsv") ?: return null
        return read("floor-$tag-built.tsv")?.let { main + it } ?: main
    }

    @Test fun firstPuzzleLessonOfEveryTutorHasItsThemeAndBand() = runBlocking {
        for (tutor in Roster.all) {
            val trail = TutorLessons.all.first { it.tutorId == tutor.id }
            val stop = trail.lessons.first { it.kind is LessonFormat.Puzzles }
            val kind = stop.kind as LessonFormat.Puzzles
            val full = assertNotNull(pack(tutor.floor))
            val facade = TrainingFacade(board = MockChessnutBoard(), random = Random(1), lessonPacks = { pack(it) })
            facade.initialize()
            facade.onDevShake(); facade.confirmDevMode()
            repeat(kind.positions) { n ->
                assertTrue(facade.startTrailPuzzle(stop, trail), "${tutor.id} #$n")
                val id = facade.puzzleRun.value!!.puzzleId
                val p = assertNotNull(full.positions.firstOrNull { it.id == id }, "${tutor.id}: $id is not a pack position")
                assertTrue(p.rating in full.ratingBand, "${tutor.id}: $id rating ${p.rating} outside ${full.ratingBand}")
                if (kind.theme.lichess.isNotEmpty()) assertTrue(p.themes.any { it in kind.theme.lichess }, "${tutor.id}: $id themes ${p.themes}")
            }
            // never repeats in the session
            val seen = HashSet<String>()
            repeat(kind.positions) { facade.startTrailPuzzle(stop, trail); assertTrue(seen.add(facade.puzzleRun.value!!.puzzleId)) }
        }
    }
}
