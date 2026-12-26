package app.chesstier

import app.chesstier.academy.mastery.Mastery
import app.chesstier.academy.mastery.TrainingResult
import app.chesstier.board.MockChessnutBoard
import app.chesstier.data.InMemoryKeyValueStore
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

/** AC-ACA-26: um treino da Academia concluído guarda estrelas e medalha e paga XP; refazer sem melhorar não vira farm. */
class AcademyTrainingRewardFacadeTest {
    private val clean = TrainingResult(errors = 0, helps = 0, bestCombo = 6)
    private val withErrors = TrainingResult(errors = 1, helps = 0)

    private suspend fun facade(store: InMemoryKeyValueStore = InMemoryKeyValueStore()) =
        TrainingFacade(board = MockChessnutBoard(), random = Random(1), boardStore = store).also { it.initialize() }

    @Test fun aFinishedTrainingPaysItsXpAndEachNewStar() = runTest {
        val f = facade()
        val update = checkNotNull(f.recordAcademyTraining("openings", "italiana", withErrors))
        assertEquals(2, update.stars); assertEquals(Mastery.BRONZE, update.after.mastery)
        assertEquals(20L + 2 * 5, f.xp.total.value, "treino (20) + duas estrelas novas (5 cada)")
    }

    @Test fun repeatingWithoutImprovingPaysOnlyTheTraining() = runTest {
        val f = facade()
        f.recordAcademyTraining("openings", "italiana", clean)
        val before = f.xp.total.value
        val again = checkNotNull(f.recordAcademyTraining("openings", "italiana", clean))
        assertEquals(0, again.starsGained)
        assertEquals(before + 20L, f.xp.total.value, "sem estrela nova: só o XP do treino")
    }

    @Test fun improvingPaysOnlyTheStarsAboveTheBest() = runTest {
        val f = facade()
        f.recordAcademyTraining("endgames", "lucena", withErrors)
        val before = f.xp.total.value
        f.recordAcademyTraining("endgames", "lucena", clean)
        assertEquals(before + 20L + 5L, f.xp.total.value, "de duas para três estrelas: uma estrela nova")
    }

    @Test fun theMedalStaysAfterTheAppReopens() = runTest {
        val store = InMemoryKeyValueStore()
        facade(store).recordAcademyTraining("middlegame", "pin", clean)
        assertEquals(Mastery.SILVER, facade(store).academyMastery.book.value.of("middlegame", "pin").mastery)
    }

    @Test fun devModeNeitherSavesNorPays() = runTest {
        val f = facade()
        f.onDevShake(); f.confirmDevMode()
        val before = f.xp.total.value
        assertEquals(null, f.recordAcademyTraining("endgames", "lucena", clean))
        assertEquals(Mastery.NONE, f.academyMastery.book.value.of("endgames", "lucena").mastery)
        assertEquals(before, f.xp.total.value)
    }
}
