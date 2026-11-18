package app.chesstier.training.pack

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

private val trainingDir = File("../composeApp/src/commonMain/composeResources/files/training")

/** Every shipped pack (any track) must not state falsehoods about its own positions; see [PackClaimCheck]. */
class ShippedPackClaimsTest {
    private val files = trainingDir.walkTopDown().filter { it.isFile && it.extension == "json" }.sortedBy { it.path }.toList()

    @Test fun thereArePacksToCheck() = assertTrue(files.size >= 11)

    @Test fun noShippedPackMakesAFalseClaimOrStartsInLowercase() {
        val problems = files.flatMap { f ->
            val text = f.readText()
            val pack = assertNotNull(TrainingPackReader.parse(text), "${f.name} does not parse")
            PackClaimCheck.problems(pack, f.relativeTo(trainingDir).path, text)
        }
        assertEquals(emptyList(), problems.map { it.toString() })
    }
}
