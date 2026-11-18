package app.chesstier.training.pack

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

private val openingsDir = File("../composeApp/src/commonMain/composeResources/files/training/openings")

/** Trap lines added to the opening packs whose student is the side that springs the trap: pack id -> line id. */
private val trapLines = mapOf(
    "italiana" to "legal",
    "budapeste" to "mate-em-d3",
    "gambito-dama-recusado" to "elefante",
    "vienense" to "frankenstein-dracula",
)

class ShippedOpeningTrapsTest {
    private val packs = trapLines.mapValues { (id, _) ->
        assertNotNull(TrainingPackReader.parse(File(openingsDir, "$id.json").readText()), "$id does not parse")
    }

    private fun lineOf(pack: String) = packs.getValue(pack).lines.single { it.id == trapLines.getValue(pack) }

    private fun isStudent(pack: TrainingPack, ply: Int) = (ply % 2 == 1) == (pack.side == PackSide.WHITE)

    @Test fun everyTrapLineExplainsEveryStudentMoveWithReplyExceptTheLast() = packs.forEach { (id, pack) ->
        val line = lineOf(id)
        line.moves.forEachIndexed { i, m ->
            if (!isStudent(pack, i + 1)) return@forEachIndexed
            assertTrue(m.why != null && m.plan != null && m.tags.isNotEmpty(), "$id ply ${i + 1}")
            if (i + 1 < line.moves.size) assertNotNull(m.reply, "$id ply ${i + 1} announces what the opponent answers")
        }
    }

    @Test fun trapStudentMovesAreWithinTheEngineToleranceRecordedAtAuthoring() {
        val steps = packs.flatMap { (id, pack) -> lineOf(id).moves.indices.filter { isStudent(pack, it + 1) }.map { "$id/${trapLines.getValue(id)}/${it + 1}" } }
        assertEquals(steps.toSet(), trapStudentLoss.keys)
        trapStudentLoss.forEach { (at, loss) -> assertTrue(loss <= MAX_LOSS_CP, "$at loses $loss cp") }
    }

    @Test fun everyTrapLineHasAnOpponentErrorTheEngineConfirms() {
        packs.forEach { (id, pack) ->
            val errors = trapOpponentLoss.filterKeys { it.startsWith("$id/${trapLines.getValue(id)}/") }
            assertTrue(errors.isNotEmpty(), "$id: no recorded opponent error")
            errors.forEach { (at, loss) ->
                val ply = at.substringAfterLast('/').toInt()
                assertTrue(!isStudent(pack, ply), "$at is a student move")
                assertTrue(loss >= MIN_ERROR_CP, "$at loses only $loss cp")
            }
        }
    }

    private companion object {
        const val MAX_LOSS_CP = 60 // the gambit pawn of the Budapest (e5) costs 52 cp on purpose
        const val MIN_ERROR_CP = 70
    }
}
