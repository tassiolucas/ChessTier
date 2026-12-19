package app.chesstier.xp

import app.chesstier.data.InMemoryKeyValueStore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** AC-TRE-23 (persistência, sem teto, gancho) e AC-TRE-24 (fontes de XP). */
class XpLedgerTest {
    private val store = InMemoryKeyValueStore()
    private fun ledger() = XpLedger(store)

    @Test fun `AC-TRE-24 each action pays its fixed xp`() {
        assertEquals(2, XpSource.CORRECT_MOVE.amount)
        assertEquals(5, XpSource.STAR.amount)
        assertEquals(15, XpSource.PUZZLE.amount)
        assertEquals(30, XpSource.LESSON_WON.amount)
        assertEquals(50, XpSource.WORKOUT_DONE.amount)
        assertEquals(10, XpSource.STREAK_KEPT.amount)
        assertEquals(40, XpSource.FREE_GAME_WIN.amount)
        assertEquals(20, XpSource.FREE_GAME_DRAW.amount)
        assertEquals(10, XpSource.FREE_GAME_LOSS.amount)
    }

    @Test fun `AC-TRE-24 a free game win pays more than a draw and a draw more than a loss`() {
        assertTrue(XpSource.FREE_GAME_WIN.amount > XpSource.FREE_GAME_DRAW.amount)
        assertTrue(XpSource.FREE_GAME_DRAW.amount > XpSource.FREE_GAME_LOSS.amount)
        assertEquals(XpSource.FREE_GAME_WIN, XpSource.ofFreeGame(1.0))
        assertEquals(XpSource.FREE_GAME_DRAW, XpSource.ofFreeGame(0.5))
        assertEquals(XpSource.FREE_GAME_LOSS, XpSource.ofFreeGame(0.0))
        assertNull(XpSource.ofFreeGame(null))
    }

    @Test fun `AC-TRE-24 awarding adds the xp to the total`() {
        val l = ledger()
        l.award(XpSource.LESSON_WON); l.award(XpSource.CORRECT_MOVE, times = 3)
        assertEquals(36L, l.total.value)
    }

    @Test fun `AC-TRE-24 zero or negative times pay nothing`() {
        val l = ledger()
        assertNull(l.award(XpSource.STAR, times = 0)); assertNull(l.award(XpSource.STAR, times = -2))
        assertEquals(0L, l.total.value)
    }

    @Test fun `AC-TRE-23 xp is saved with the progress and survives a restart`() {
        ledger().award(XpSource.WORKOUT_DONE)
        assertEquals(50L, ledger().total.value)
    }

    @Test fun `AC-TRE-23 corrupted or negative saved xp is zero`() {
        store.putString("engagement_xp", "lixo"); assertEquals(0L, ledger().total.value)
        store.putString("engagement_xp", "-30"); assertEquals(0L, ledger().total.value)
    }

    @Test fun `AC-TRE-23 xp has no cap`() {
        val l = ledger()
        l.award(XpSource.WORKOUT_DONE, times = 10_000)
        assertEquals(500_000L, l.total.value)
        assertEquals(AccountLevel.of(500_000).level, l.progress.value.level)
    }

    @Test fun `AC-TRE-23 crossing a level raises the level up with the hook and does not otherwise`() {
        val l = ledger()
        l.award(XpSource.LESSON_WON, times = 4) // 120: still level 1
        assertNull(l.levelUp.value)
        val gain = l.award(XpSource.LESSON_WON)!! // 150
        assertEquals(1, gain.levelBefore); assertEquals(2, gain.levelAfter)
        assertEquals(2, l.levelUp.value?.level)
        assertNull(l.levelUp.value?.reward) // gancho da fase 2: ainda sem recompensa
        l.dismissLevelUp(); assertNull(l.levelUp.value)
    }

    @Test fun `AC-TRE-23 a big gain that jumps two levels reports the last one`() {
        val l = ledger()
        l.award(XpSource.WORKOUT_DONE, times = 7) // 350 = level 3
        assertEquals(3, l.levelUp.value?.level)
    }

    @Test fun `AC-TRE-25 a celebrated gain is shown with the small gains that came before it`() {
        val l = ledger()
        l.award(XpSource.CORRECT_MOVE); l.award(XpSource.CORRECT_MOVE); l.award(XpSource.STAR)
        assertNull(l.gain.value) // lances e estrelas não abrem celebração sozinhos
        l.award(XpSource.LESSON_WON)
        assertEquals(30 + 2 + 2 + 5, l.gain.value?.amount)
        l.dismissGain(); assertNull(l.gain.value)
        l.award(XpSource.PUZZLE)
        assertEquals(15, l.gain.value?.amount) // o acumulado foi pago uma vez só
    }

    @Test fun `AC-TRE-25 awarding several sources at once makes one gain`() {
        val l = ledger()
        l.award(listOf(XpSource.WORKOUT_DONE, XpSource.STREAK_KEPT))
        assertEquals(60, l.gain.value?.amount); assertEquals(60L, l.total.value)
    }

    @Test fun `AC-TRE-25 two equal gains in a row are two events`() {
        val l = ledger()
        l.award(XpSource.PUZZLE); val a = assertNotNull(l.gain.value)
        l.award(XpSource.PUZZLE); val b = assertNotNull(l.gain.value)
        assertTrue(b.id != a.id)
    }
}
