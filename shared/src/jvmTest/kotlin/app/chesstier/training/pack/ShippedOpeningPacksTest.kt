package app.chesstier.training.pack

import app.chesstier.academy.openings.LineTrainer
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

private val packsDir = File("../composeApp/src/commonMain/composeResources/files/training/openings")

/** Every shipped opening pack must parse, pass the content gate and explain each student move. */
class ShippedOpeningPacksTest {
    private val packs by lazy {
        val files = packsDir.listFiles { f -> f.extension == "json" }.orEmpty().sortedBy { it.name }
        files.map { it.name to assertNotNull(TrainingPackReader.parse(it.readText()), "${it.name} does not parse") }
    }

    @Test fun thereAreAtLeastTenPacks() = assertTrue(packs.size >= 11)

    @Test fun fileNameMatchesPackId() = packs.forEach { (name, p) -> assertEquals("${p.id}.json", name) }

    @Test fun everyPackPassesTheContentGate() = assertEquals(emptyList(), packs.flatMap { TrainingPackCheck.problems(it.second) })

    @Test fun everyStudentMoveBecomesACardWithWhy() = packs.forEach { (_, p) ->
        val cards = TrainingCards.of(p)
        assertTrue(cards.isNotEmpty(), p.id)
        assertTrue(cards.all { it.why.length >= 20 }, p.id)
    }

    @Test fun everyPackRunsInTheLineTrainer() = packs.forEach { (_, p) ->
        val ficha = assertNotNull(p.toFicha(), p.id)
        assertNotNull(LineTrainer.of(ficha, ficha.side), p.id)
    }
}
