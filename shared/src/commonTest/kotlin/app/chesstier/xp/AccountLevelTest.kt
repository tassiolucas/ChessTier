package app.chesstier.xp

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** AC-TRE-23: a curva do nível de conta. Nível n -> n+1 pede 100 + 40·n XP; o total para estar no nível n é 20·(n−1)·(n+5). */
class AccountLevelTest {
    @Test fun `AC-TRE-23 level n asks 100 plus 40 n xp to reach the next`() {
        assertEquals(140, AccountLevel.xpToNext(1))
        assertEquals(180, AccountLevel.xpToNext(2))
        assertEquals(500, AccountLevel.xpToNext(10))
    }

    @Test fun `AC-TRE-23 a new account is level 1 with zero xp`() {
        val p = AccountLevel.of(0)
        assertEquals(1, p.level); assertEquals(0, p.xpInLevel); assertEquals(140, p.xpForNext); assertEquals(0f, p.fraction)
    }

    @Test fun `AC-TRE-23 the level boundaries follow the curve`() {
        assertEquals(1, AccountLevel.of(139).level)
        assertEquals(2, AccountLevel.of(140).level)
        assertEquals(0, AccountLevel.of(140).xpInLevel)
        assertEquals(2, AccountLevel.of(319).level) // 140 + 180 - 1
        assertEquals(3, AccountLevel.of(320).level)
        assertEquals(90, AccountLevel.of(230).xpInLevel)
        assertEquals(0.5f, AccountLevel.of(230).fraction)
    }

    @Test fun `AC-TRE-23 total xp at level n is 20 (n-1)(n+5)`() {
        assertEquals(0L, AccountLevel.totalXpAt(1))
        assertEquals(140L, AccountLevel.totalXpAt(2))
        assertEquals(320L, AccountLevel.totalXpAt(3))
        for (n in 1..200) assertEquals(n, AccountLevel.of(AccountLevel.totalXpAt(n)).level)
        for (n in 2..200) assertEquals(n - 1, AccountLevel.of(AccountLevel.totalXpAt(n) - 1).level)
    }

    @Test fun `AC-TRE-23 the curve only grows and there is no cap`() {
        assertTrue((1..500).all { AccountLevel.xpToNext(it + 1) > AccountLevel.xpToNext(it) })
        assertEquals(1001, AccountLevel.of(AccountLevel.totalXpAt(1001)).level)
        assertTrue(AccountLevel.of(Long.MAX_VALUE / 4).level > 1_000_000)
    }

    @Test fun `AC-TRE-23 negative xp is level 1`() {
        assertEquals(1, AccountLevel.of(-50).level)
    }
}
