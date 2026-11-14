package app.chesstier

import app.chesstier.insight.Concept
import app.chesstier.ui.createPuzzleBankLoader
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The puzzle asset packaged as an app resource (what the device really reads), loaded off the caller. */
class PuzzleBankResourceTest {
    @Test
    fun bundledBankLoadsInTheBackgroundWithPuzzlesForEveryTacticalTheme() = runBlocking {
        val loader = createPuzzleBankLoader()
        loader.start()
        withTimeout(60_000) { while (loader.bank == null) kotlinx.coroutines.delay(50) }
        val bank = assertNotNull(loader.bank)
        for (concept in listOf(Concept.FORK, Concept.PIN, Concept.CHECKMATE)) {
            assertTrue(bank.puzzles.any { concept in it.concepts }, "no puzzle for $concept")
        }
    }
}
