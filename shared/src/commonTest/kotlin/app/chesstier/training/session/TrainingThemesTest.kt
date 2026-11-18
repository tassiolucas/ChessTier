package app.chesstier.training.session

import app.chesstier.academy.endgames.EndgameCatalog
import app.chesstier.academy.middlegame.MiddlegameCatalog
import app.chesstier.academy.openings.Grade
import app.chesstier.academy.openings.ReviewBook
import app.chesstier.data.InMemoryKeyValueStore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TrainingThemesTest {
    @Test fun middlegameThemesPointToRealLessons() {
        val ids = listOf(
            "fund-open-file", "fund-outpost", "struct-iqp", "imb-bishop-pair", "imb-space", "struct-hanging",
            "struct-carlsbad", "struct-french-chain", "struct-maroczy", "calc-candidates", "calc-staged",
        )
        ids.forEach { id ->
            assertTrue(MiddlegameCatalog.lessons.any { it.id == id }, id)
            assertNotNull(TrainingThemes.packFor(TrainingTrack.MIDDLEGAME, id), id)
        }
    }

    @Test fun endgameThemesPointToRealLessons() {
        listOf("krk", "square", "opposition", "kqk", "k2rk", "keysquares", "lucena", "philidor", "wrongbishop", "queenvspawn").forEach { id ->
            assertNotNull(EndgameCatalog.byId(id), id)
            assertNotNull(TrainingThemes.packFor(TrainingTrack.ENDGAMES, id), id)
        }
    }

    @Test fun everyCatalogEndgameHasAPack() {
        assertEquals(emptyList(), EndgameCatalog.lessons.map { it.id }.filter { TrainingThemes.packFor(TrainingTrack.ENDGAMES, it) == null })
        assertEquals("posicao-de-lucena", TrainingThemes.packFor(TrainingTrack.ENDGAMES, "lucena"))
    }

    @Test fun aThemeWithoutPackHasNoButtonAndOpeningsAreNotThemes() {
        assertNull(TrainingThemes.packFor(TrainingTrack.MIDDLEGAME, "struct-kings-indian"))
        assertNull(TrainingThemes.packFor(TrainingTrack.OPENINGS, "italiana"))
        assertEquals("regra-do-quadrado", TrainingThemes.packFor(TrainingTrack.ENDGAMES, "square"))
    }

    @Test fun themeReviewsStayApartFromOpeningReviews() {
        val store = InMemoryKeyValueStore()
        ReviewBook(store, ReviewBook.THEMES_KEY).record("regra-do-quadrado", Grade.PASS, 10)
        assertEquals(emptyMap(), ReviewBook(store).all())
        assertEquals(setOf("regra-do-quadrado"), ReviewBook(store, ReviewBook.THEMES_KEY).all().keys)
    }
}
