package app.chesstier.academy.openings

import java.io.File
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Every variant and every intent of the shipped fichas must be playable, or the tap-to-travel would do nothing. */
class FichaVariantsDataTest {
    private val book = assertNotNull(FichaBookReader.parse(File("src/commonMain/composeResources/files/academy/openings/fichas.json").readText()))

    @Test fun everyVariantReplaysLegally() {
        val bad = book.fichas.flatMap { f -> f.variations.filter { PlayFromHere.variant(f, it) == null }.map { "${f.id}/${it.name}" } }
        assertTrue(bad.isEmpty(), "variants that do not replay: $bad")
    }

    @Test fun everyPlyOfEveryMainLineHasAnIntent() {
        book.fichas.forEach { f ->
            val r = assertNotNull(PlayFromHere.replay(f), f.id)
            (1..r.sans.size).forEach { assertTrue(MoveIntents.dialogue(r, it).isNotEmpty(), "${f.id} ply $it") }
        }
    }
}
