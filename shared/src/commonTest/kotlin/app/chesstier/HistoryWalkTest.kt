package app.chesstier

import app.chesstier.match.HistoryWalker
import app.chesstier.match.JumpPacing
import app.chesstier.match.PgnMoves
import app.chesstier.match.placementsAlong
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

/**
 * #773: pular para longe no histórico anima todos os lances do caminho (AC-REV-06), toques repetidos seguem
 * para o destino mais recente (AC-REV-07), capturas, roques e promoções ficam certos (AC-REV-08) e
 * "reduzir animações" salta direto (AC-REV-09). Todo o tempo é virtual (runTest), sem sleep.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class HistoryWalkTest {
    private val normalMs = 300L

    private class Shown(val ply: Int, val ms: Long, val at: Long)

    private fun TestScope.walker(
        start: Int = 0,
        reduce: () -> Boolean = { false },
        log: MutableList<Shown> = mutableListOf(),
    ): Pair<HistoryWalker, MutableList<Shown>> {
        val scope = this
        return HistoryWalker(scope, JumpPacing(normalMs), start, reduce) { ply, ms -> log += Shown(ply, ms, currentTime) } to log
    }

    @Test
    fun `AC-REV-06 um salto de N lances termina em ate 1,5 s qualquer que seja N`() = runTest {
        for (n in listOf(2, 3, 10, 40, 90, 150, 1_000, 20_000)) {
            val (w, log) = walker()
            val t0 = currentTime
            w.goTo(n)
            advanceTimeBy(10_000)
            runCurrent()
            assertEquals(n, w.shown, "N=$n: chegou ao destino")
            // o fim da animação do último lance (instante em que foi mostrado + a duração dele)
            val end = log.last().at + log.last().ms - t0
            assertTrue(end <= 1_500, "N=$n: o salto durou $end ms (> 1500)")
        }
    }

    @Test
    fun `AC-REV-06 mostra todos os lances do caminho, na ordem, e o ultimo na velocidade normal`() = runTest {
        for (n in listOf(2, 5, 30, 40)) {
            val (w, log) = walker()
            w.goTo(n)
            advanceTimeBy(10_000)
            assertEquals((1..n).toList(), log.map { it.ply }, "N=$n: todos os lances, em ordem")
            assertEquals(normalMs, log.last().ms, "N=$n: o último lance dura o normal do jogo")
        }
    }

    @Test
    fun `AC-REV-06 comeca rapido e desacelera, nunca acelera`() = runTest {
        val (w, log) = walker()
        w.goTo(60)
        advanceTimeBy(10_000)
        val ms = log.map { it.ms }
        assertTrue(ms.zipWithNext().all { (a, b) -> a <= b }, "a duração dos passos só cresce: $ms")
        assertTrue(ms.first() < normalMs / 4, "o primeiro passo é bem mais rápido que o normal: ${ms.first()}")
    }

    @Test
    fun `AC-REV-06 voltar anima de tras para frente`() = runTest {
        val (w, log) = walker(start = 40)
        w.goTo(10)
        advanceTimeBy(10_000)
        assertEquals((39 downTo 10).toList(), log.map { it.ply })
        assertEquals(normalMs, log.last().ms)
    }

    @Test
    fun `AC-REV-06 um lance so anda na velocidade normal`() = runTest {
        val (w, log) = walker(start = 4)
        w.goTo(5)
        advanceTimeBy(1_000)
        assertEquals(listOf(5), log.map { it.ply })
        assertEquals(normalMs, log.single().ms)
    }

    @Test
    fun `AC-REV-06 salto muito longo mostra no maximo um lance por quadro e termina no destino`() = runTest {
        val (w, log) = walker()
        w.goTo(20_000)
        advanceTimeBy(10_000)
        assertEquals(20_000, log.last().ply)
        assertTrue(log.size <= 1_500 / 16 + 2, "no máximo ~1 passo por quadro de 16 ms: ${log.size}")
        assertTrue(log.zipWithNext().all { (a, b) -> b.ply > a.ply })
    }

    @Test
    fun `AC-REV-07 toques repetidos so trocam o destino, sem recomecar nem empilhar`() = runTest {
        val (w, log) = walker()
        w.goTo(20)
        advanceTimeBy(100)
        val before = log.size
        val at = w.shown
        assertTrue(at in 1 until 20, "no meio do caminho: $at")
        w.goTo(35)
        w.goTo(50)
        w.goTo(45)
        runCurrent()
        assertTrue(w.shown >= at, "não voltou ao começo")
        advanceTimeBy(10_000)
        assertEquals(45, w.shown, "o último toque manda")
        assertEquals(45, log.last().ply)
        // nenhum lance foi mostrado duas vezes: não houve segunda animação empilhada
        assertEquals(log.map { it.ply }.distinct(), log.map { it.ply })
        assertTrue(log.size > before)
    }

    @Test
    fun `AC-REV-07 inverter o sentido no meio do caminho volta animando e para no ultimo toque`() = runTest {
        val (w, log) = walker()
        w.goTo(30)
        advanceTimeBy(150)
        val turned = w.shown
        assertTrue(turned in 2 until 30)
        w.goTo(5)
        advanceTimeBy(10_000)
        assertEquals(5, w.shown)
        val after = log.dropWhile { it.ply != turned }.map { it.ply }
        assertTrue(after.zipWithNext().any { (a, b) -> b < a }, "voltou passo a passo: $after")
        assertEquals(5, log.last().ply)
    }

    @Test
    fun `AC-REV-07 rajada de toques termina sincronizada no ultimo destino e dentro do prazo`() = runTest {
        val (w, log) = walker()
        val targets = listOf(10, 25, 12, 40, 3, 60, 59, 61, 20)
        val t0 = currentTime
        for (t in targets) {
            w.goTo(t)
            advanceTimeBy(60)
        }
        advanceTimeBy(10_000)
        assertEquals(targets.last(), w.shown)
        assertEquals(w.target, w.shown)
        val spent = log.last().at + log.last().ms - t0
        assertTrue(spent <= targets.size * 60L + 1_500, "depois do último toque, no máximo 1,5 s: $spent")
    }

    @Test
    fun `AC-REV-07 snapTo cancela a caminhada e mostra a posicao na hora`() = runTest {
        val (w, log) = walker()
        w.goTo(50)
        advanceTimeBy(100)
        w.snapTo(7)
        advanceTimeBy(10_000)
        assertEquals(7, w.shown)
        assertEquals(7, log.last().ply)
        assertEquals(0, log.last().ms)
    }

    @Test
    fun `AC-REV-09 com reduzir animacoes o salto e direto`() = runTest {
        val (w, log) = walker(reduce = { true })
        w.goTo(80)
        runCurrent()
        assertEquals(listOf(80), log.map { it.ply })
        assertEquals(0L, log.single().ms)
        assertEquals(0L, currentTime)
    }

    // --- AC-REV-08: as posições do caminho são exatamente as da partida -------------------------------------

    /** Casa -> peça de uma posição ("rnbq.../8/..."): linha 8 primeiro, dígitos são casas vazias. */
    private fun squares(placement: String): Map<String, Char> = buildMap {
        placement.split('/').forEachIndexed { r, row ->
            var f = 0
            for (c in row) if (c.isDigit()) f += c.digitToInt() else { put("${'a' + f}${8 - r}", c); f++ }
        }
    }

    /** Posições que o andador mostra, uma por lance, comparadas com as da partida. */
    private fun TestScope.shownAlong(sans: List<String>): List<Map<String, Char>> {
        val placements = assertNotNull(placementsAlong(sans), "a partida de teste é legal")
        assertEquals(sans.size + 1, placements.size)
        val (w, log) = walker()
        w.goTo(sans.size)
        advanceTimeBy(10_000)
        assertEquals((1..sans.size).toList(), log.map { it.ply }, "todos os lances do caminho")
        return listOf(squares(placements[0])) + log.map { squares(placements[it.ply]) }
    }

    @Test
    fun `AC-REV-08 captura e promocao ficam certas em cada passo`() = runTest {
        val sans = listOf("e4", "d5", "exd5", "c6", "dxc6", "Nf6", "cxb7", "Bd7", "bxa8=Q")
        val at = shownAlong(sans)
        assertEquals(32, at[0].size)
        assertEquals('P', at[3]["d5"], "exd5: o peão branco ocupa d5")
        assertEquals(null, at[3]["e4"])
        assertEquals(7, at[3].values.count { it == 'p' }, "exd5: o peão preto foi capturado")
        assertEquals('P', at[5]["c6"], "dxc6")
        assertEquals(null, at[5]["d5"])
        assertEquals('Q', at[9]["a8"], "bxa8=Q: a dama branca na casa da torre capturada")
        assertEquals(null, at[9]["b7"], "o peão que promoveu saiu de b7")
        assertEquals(1, at[9].values.count { it == 'r' }, "a torre preta de a8 foi capturada")
    }

    @Test
    fun `AC-REV-08 roque curto e longo movem rei e torre`() = runTest {
        val at = shownAlong(listOf("d4", "d5", "Nc3", "Nc6", "Bf4", "Bf5", "Qd2", "Qd7", "O-O-O", "O-O-O"))
        val white = at[9]
        assertEquals('K', white["c1"]); assertEquals('R', white["d1"])
        assertEquals(null, white["e1"]); assertEquals(null, white["a1"])
        val black = at[10]
        assertEquals('k', black["c8"]); assertEquals('r', black["d8"])
        assertEquals(null, black["e8"]); assertEquals(null, black["a8"])
        assertEquals(white["c1"], at[10]["c1"], "o roque branco segue lá nos lances seguintes")

        val short = shownAlong(listOf("e4", "e5", "Nf3", "Nf6", "Be2", "Be7", "O-O", "O-O"))
        assertEquals('K', short[7]["g1"]); assertEquals('R', short[7]["f1"]); assertEquals(null, short[7]["h1"])
        assertEquals('k', short[8]["g8"]); assertEquals('r', short[8]["f8"]); assertEquals(null, short[8]["h8"])
    }

    @Test
    fun `AC-REV-08 en passant remove o peao capturado e voltar restaura`() = runTest {
        val sans = listOf("e4", "a6", "e5", "d5", "exd6")
        val at = shownAlong(sans)
        assertEquals('p', at[4]["d5"])
        assertEquals('P', at[5]["d6"], "exd6 e.p.")
        assertEquals(null, at[5]["d5"], "o peão capturado em passagem sumiu de d5")
        // voltando de 5 para 4: o andador passa pelo lance 4 e a posição tem o peão de volta
        val placements = assertNotNull(placementsAlong(sans))
        val (w, log) = walker(start = 5)
        w.goTo(3)
        advanceTimeBy(10_000)
        assertEquals(listOf(4, 3), log.map { it.ply })
        assertEquals('p', squares(placements[4])["d5"])
    }

    @Test
    fun `AC-REV-08 PgnMoves le os lances do PGN exportado`() {
        val pgn = """
            [Event "ChessTier"]
            [Result "1-0"]

            1. e4 e5 2. Nf3 Nc6 3. Bb5 {comentário} a6 (3...Nf6) 4. Bxc6 dxc6 5. O-O 1-0
        """.trimIndent()
        assertEquals(listOf("e4", "e5", "Nf3", "Nc6", "Bb5", "a6", "Bxc6", "dxc6", "O-O"), PgnMoves.sans(pgn))
        assertEquals(listOf("g4", "g5"), PgnMoves.sans("[X \"y\"]\n\n1. g4 g5 *"))
        assertEquals(emptyList(), PgnMoves.sans(""))
    }
}
