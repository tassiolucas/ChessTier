package app.chesstier.academy

import app.chesstier.academy.endgames.EndgameCatalog
import app.chesstier.academy.endgames.EndgamesArea
import app.chesstier.academy.middlegame.MiddlegameArea
import app.chesstier.academy.middlegame.MiddlegameCatalog
import app.chesstier.academy.middlegame.MiddlegameProgressStore
import app.chesstier.academy.openings.Ficha
import app.chesstier.academy.openings.FichaBook
import app.chesstier.academy.openings.FichaSide
import app.chesstier.academy.openings.Grade
import app.chesstier.academy.openings.OpeningsArea
import app.chesstier.academy.openings.ReviewBook
import app.chesstier.academy.tactics.TacticsArea
import app.chesstier.academy.tactics.TacticsCatalog
import app.chesstier.academy.tactics.TacticsState
import app.chesstier.academy.tactics.TacticsStore
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.navigation.Destination
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Each area remembers where "Continuar" reopens and reports its real progress on the hub (#301). */
class AcademyWiringTest {
    private val kv = InMemoryKeyValueStore()
    private val resume = AcademyStore(kv)
    private fun ficha(id: String) = Ficha(id, "C50", id, FichaSide.WHITE, 1, 2, "e4 e5", "why", listOf("p"), listOf("p"), "s")

    @Test fun openingsRememberTheLastFichaAndCountAgainstTheCatalogTotal() {
        val reviews = ReviewBook(kv)
        val area = OpeningsArea(reviews)
        area.useCatalog(FichaBook(listOf(ficha("italiana"), ficha("ruy"), ficha("siciliana"))))
        reviews.record("italiana", Grade.PASS, 100)
        reviews.record("gone-from-catalog", Grade.PASS, 100)
        assertEquals(AcademyProgress(1, 3), area.progress())
        resume.record(area, "ruy", "Ruy López", "Aberturas · ficha")
        resume.record(area, "no-such-ficha", "x", "x")
        assertEquals(AcademyResume("openings", "ruy", "Ruy López", "Aberturas · ficha"), resume.resume())
    }

    @Test fun middlegameRemembersTheLastLesson() {
        val area = MiddlegameArea(MiddlegameProgressStore(kv))
        val lesson = MiddlegameCatalog.lessons.first()
        resume.record(area, lesson.id, "Lição", "Meio de jogo")
        assertEquals("middlegame", resume.resume()?.areaKey)
        assertEquals(lesson.id, resume.resume()?.itemId)
        resume.record(area, "no-such-lesson", "x", "x")
        assertEquals(lesson.id, resume.resume()?.itemId)
    }

    @Test fun tacticsRememberTheLastThemeOrCycleAndCountThemesStarted() {
        val tactics = TacticsStore(kv)
        val area = TacticsArea(tactics)
        assertEquals(AcademyProgress(0, TacticsCatalog.themes.size), area.progress())
        tactics.save(TacticsState().withSolved("p1", setOf("fork", "pin")).withSolved("p2", setOf("fork")))
        assertEquals(AcademyProgress(2, TacticsCatalog.themes.size), area.progress())
        resume.record(area, "theme:fork", "Garfo", "Táticas")
        assertEquals("theme:fork", resume.resume()?.itemId)
        resume.record(area, "cycle", "Ciclo", "Táticas")
        assertEquals("cycle", resume.resume()?.itemId)
        resume.record(area, "theme:nope", "x", "x")
        assertEquals("cycle", resume.resume()?.itemId)
    }

    @Test fun endgamesRememberTheLastLesson() {
        val area = EndgamesArea(kv)
        val lesson = EndgameCatalog.lessons.first()
        resume.record(area, lesson.id, "Final", "Finais")
        assertEquals(lesson.id, resume.resume()?.itemId)
        resume.record(area, "nope", "x", "x")
        assertEquals(lesson.id, resume.resume()?.itemId)
    }

    @Test fun everyHubCardOpensItsAreaAndBackReturnsToTheHub() {
        val expected = mapOf(
            AcademyAreaId.OPENINGS to Destination.OpeningsList,
            AcademyAreaId.MIDDLEGAME to Destination.AcademyArea("middlegame"),
            AcademyAreaId.TACTICS to Destination.AcademyTactics,
            AcademyAreaId.ENDGAMES to Destination.AcademyArea("endgames"),
        )
        for (id in AcademyAreaId.entries) {
            val destination = Destination.forArea(id)
            assertEquals(expected.getValue(id), destination, id.key)
            assertEquals(destination, Destination.fromKey(destination.key), "saved key of ${id.key}")
        }
    }

    @Test fun continueReopensTheSavedItemOfEachArea() {
        fun r(area: String, item: String) = AcademyResume(area, item, "t", "d")
        assertEquals(Destination.OpeningFicha("ruy"), Destination.forResume(r("openings", "ruy")))
        assertEquals(Destination.AcademyArea("middlegame", "lesson-1"), Destination.forResume(r("middlegame", "lesson-1")))
        assertEquals(Destination.AcademyTacticsPlay("theme:fork"), Destination.forResume(r("tactics", "theme:fork")))
        assertEquals(Destination.AcademyTacticsPlay("cycle"), Destination.forResume(r("tactics", "cycle")))
        assertEquals(Destination.AcademyArea("endgames", "e1"), Destination.forResume(r("endgames", "e1")))
        assertNull(Destination.forResume(r("unknown", "x")))
    }
}
