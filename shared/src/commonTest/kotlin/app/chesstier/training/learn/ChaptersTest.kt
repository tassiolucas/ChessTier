package app.chesstier.training.learn

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** AC-ACA-23 e AC-ACA-24. */
class ChaptersTest {
    @Test fun noMovesNoChapters() = assertEquals(emptyList(), Chapters.of(0))

    @Test fun shortLinesAreOneChapter() {
        assertEquals(listOf(Chapter(1, 0, 3)), Chapters.of(3))
        assertEquals(listOf(Chapter(1, 0, 6)), Chapters.of(6))
    }

    @Test fun sevenMovesBecomeFourPlusThree() = assertEquals(listOf(4, 3), Chapters.of(7).map { it.count })

    @Test fun chaptersCoverEveryMoveOnceInOrderAndStayBetweenFourAndSix() {
        for (n in 4..80) {
            val cs = Chapters.of(n)
            assertEquals(n, cs.sumOf { it.count }, "n=$n")
            var next = 0
            cs.forEachIndexed { i, c -> assertEquals(i + 1, c.number); assertEquals(next, c.from); next += c.count }
            if (n != 7) assertTrue(cs.all { it.count in Chapters.MIN..Chapters.MAX }, "n=$n ${cs.map { it.count }}")
        }
    }

    @Test fun thirteenMovesAreFivePlusFourPlusFour() = assertEquals(listOf(5, 4, 4), Chapters.of(13).map { it.count })
}

class ChapterMasteryTest {
    @Test fun noChaptersNoMedal() = assertEquals(null, ChapterMastery.of(emptyList()))
    @Test fun anUnplayedChapterBlocksEveryMedal() = assertEquals(null, ChapterMastery.of(listOf(3, 3, 0)))
    @Test fun allDoneIsBronze() = assertEquals(Medal.BRONZE, ChapterMastery.of(listOf(1, 3, 2)))
    @Test fun allWithTwoOrMoreIsSilver() = assertEquals(Medal.SILVER, ChapterMastery.of(listOf(2, 3, 2)))
    @Test fun allWithThreeIsGold() = assertEquals(Medal.GOLD, ChapterMastery.of(listOf(3, 3)))
}
