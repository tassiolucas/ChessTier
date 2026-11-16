package app.chesstier.endgame.syzygy

/**
 * One Syzygy WDL file (`.rtbw`) for a pawnless material with at least three distinct pieces (kings count),
 * e.g. KRvK, KQvKR. Port of the public format (Fathom, MIT): header, Huffman-like pair tables and the
 * position index. Anything else (pawns, repeated lead pieces) is rejected by [parse] with null.
 */
internal class SyzygyTable private constructor(
    private val data: ByteArray,
    private val num: Int,
    private val symmetric: Boolean,
    private val split: Boolean,
    private val sides: List<Side>,
) {
    private class Side(val pieces: IntArray, val norm: IntArray, val factor: LongArray, val pairs: Pairs)

    private class Pairs(
        val idxBits: Int, val blockSize: Int, val minLen: Int, val base: ULongArray, val offset: IntArray,
        val symLen: IntArray, val symPat: Int, var indexTable: Int, var sizeTable: Int, var blocks: Int,
    )

    /** Win/draw/loss for the side to move: -2 loss, -1 blessed loss, 0 draw, 1 cursed win, 2 win. */
    fun probe(board: SyzygyBoard, nameIsWhiteFirst: Boolean): Int {
        val white = board.whiteToMove
        val flipped = !nameIsWhiteFirst
        val cmirror: Int
        val mirror: Int
        val bside: Int
        if (symmetric) {
            cmirror = if (white) 0 else 8; mirror = if (white) 0 else 0x38; bside = 0
        } else if (flipped) {
            cmirror = 8; mirror = 0x38; bside = if (white) 1 else 0
        } else {
            cmirror = 0; mirror = 0; bside = if (white) 0 else 1
        }
        val side = sides[if (split) bside else 0]
        val pos = IntArray(num)
        var i = 0
        while (i < num) {
            val piece = side.pieces[i] xor cmirror
            for (sq in 0 until 64) if (board.squares[sq] == piece) pos[i++] = sq xor mirror
        }
        return value(side, encode(pos, side)) - 2
    }

    private fun encode(pos: IntArray, side: Side): Long {
        if (pos[0] and 0x20 != 0) for (i in pos.indices) pos[i] = pos[i] xor 0x38
        if (pos[0] and 0x04 != 0) for (i in pos.indices) pos[i] = pos[i] xor 0x07
        for (i in pos.indices) {
            val od = offDiag(pos[i])
            if (od == 0) continue
            if (od > 0 && i < 3) for (j in pos.indices) pos[j] = (pos[j] shr 3 or (pos[j] shl 3)) and 63
            break
        }
        val i = if (pos[1] > pos[0]) 1 else 0
        val j = (if (pos[2] > pos[0]) 1 else 0) + (if (pos[2] > pos[1]) 1 else 0)
        var idx: Long = when {
            offDiag(pos[0]) != 0 -> TRIANGLE[pos[0]] * 63L * 62 + (pos[1] - i) * 62 + (pos[2] - j)
            offDiag(pos[1]) != 0 -> 6 * 63L * 62 + DIAG[pos[0]] * 28L * 62 + LOWER[pos[1]] * 62 + pos[2] - j
            offDiag(pos[2]) != 0 ->
                6 * 63L * 62 + 4 * 28L * 62 + DIAG[pos[0]] * 7L * 28 + (DIAG[pos[1]] - i) * 28 + LOWER[pos[2]]
            else -> 6 * 63L * 62 + 4 * 28L * 62 + 4 * 7L * 28 + DIAG[pos[0]] * 7L * 6 + (DIAG[pos[1]] - i) * 6 + (DIAG[pos[2]] - j)
        }
        idx *= side.factor[0]
        var g = 3
        while (g < num) {
            val t = side.norm[g]
            for (a in g until g + t) for (b in a + 1 until g + t) {
                if (pos[a] > pos[b]) { val x = pos[a]; pos[a] = pos[b]; pos[b] = x }
            }
            var s = 0L
            for (m in g until g + t) {
                val p = pos[m]
                var below = 0
                for (l in 0 until g) if (p > pos[l]) below++
                s += BINOMIAL[m - g + 1][p - below]
            }
            idx += s * side.factor[g]
            g += t
        }
        return idx
    }

    private fun value(side: Side, idx: Long): Int {
        val d = side.pairs
        if (d.idxBits == 0) return d.minLen
        val mainIdx = (idx shr d.idxBits).toInt()
        var lit = (idx and ((1L shl d.idxBits) - 1)) - (1L shl (d.idxBits - 1))
        var block = u32(data, d.indexTable + 6 * mainIdx).toInt()
        lit += u16(data, d.indexTable + 6 * mainIdx + 4)
        fun blockSize(b: Int) = u16(data, d.sizeTable + 2 * b)
        if (lit < 0) while (lit < 0) { block--; lit += blockSize(block) + 1 }
        else while (lit > blockSize(block)) { lit -= blockSize(block) + 1; block++ }
        var ptr = d.blocks + (block shl d.blockSize)
        var buf = u64(data, ptr)
        ptr += 8
        var bits = 64
        while (true) {
            var l = d.minLen
            while (buf < d.base[l - d.minLen]) l++
            var sym = d.offset[l - d.minLen] + ((buf - d.base[l - d.minLen]) shr (64 - l)).toInt()
            buf = buf shl l
            bits -= l
            if (bits <= 32) {
                bits += 32
                buf = buf or (u32be(data, ptr).toULong() shl (64 - bits))
                ptr += 4
            }
            if (lit < d.symLen[sym] + 1) {
                while (d.symLen[sym] != 0) {
                    val w = d.symPat + 3 * sym
                    val s1 = ((u8(data, w + 1) and 0xf) shl 8) or u8(data, w)
                    if (lit < d.symLen[s1] + 1) sym = s1
                    else { lit -= d.symLen[s1] + 1; sym = (u8(data, w + 2) shl 4) or (u8(data, w + 1) shr 4) }
                }
                return u8(data, d.symPat + 3 * sym)
            }
            lit -= d.symLen[sym] + 1
        }
    }

    companion object {
        private val BINOMIAL = Array(7) { k -> LongArray(64) { n -> choose(n, k) } }
        private val LOWER = IntArray(64).also { t ->
            var next = 0
            for (s in 0 until 64) if (offDiag(s) < 0) t[s] = next++
        }
        private val DIAG = IntArray(64) { if (offDiag(it) == 0) it / 9 else 0 }
        private val TRIANGLE = IntArray(64).also { t ->
            var next = 0
            for (s in 0 until 64) if (s % 8 < 4 && offDiag(s) < 0) t[s] = next++
        }
        private const val MAGIC = 0x5d23e871

        private fun offDiag(s: Int) = (s shr 3) - (s and 7)
        private fun choose(n: Int, k: Int): Long {
            if (k > n) return 0
            var r = 1L
            for (i in 1..k) r = r * (n - k + i) / i
            return r
        }
        private fun u8(d: ByteArray, i: Int) = if (i in d.indices) d[i].toInt() and 0xff else 0
        private fun u16(d: ByteArray, i: Int) = u8(d, i) or (u8(d, i + 1) shl 8)
        private fun u32(d: ByteArray, i: Int) = u16(d, i).toLong() or (u16(d, i + 2).toLong() shl 16)
        private fun u32be(d: ByteArray, i: Int) = (u8(d, i) shl 24 or (u8(d, i + 1) shl 16) or (u8(d, i + 2) shl 8) or u8(d, i + 3)).toLong() and 0xffffffffL
        private fun u64(d: ByteArray, i: Int): ULong {
            var r = 0UL
            for (k in 0 until 8) r = (r shl 8) or u8(d, i + k).toULong()
            return r
        }

        /** Parses a WDL file for the material [name] (`KRvK`); null if malformed or not supported. */
        fun parse(data: ByteArray, name: String): SyzygyTable? {
            if (data.size < 8 || u32(data, 0).toInt() != MAGIC) return null
            val num = name.count { it != 'v' }
            val flags = u8(data, 4)
            if (flags and 2 != 0) return null // pawn tables: not supported yet
            val split = flags and 1 != 0
            val symmetric = name.substringBefore('v') == name.substringAfter('v')
            val order = u8(data, 5)
            var p = 5 + 1 + num
            p += p and 1
            val sideCount = if (split) 2 else 1
            val pieces = List(sideCount) { s -> IntArray(num) { i -> u8(data, 6 + i).let { if (s == 0) it and 0xf else it shr 4 } } }
            val orders = listOf(order and 0xf, order shr 4)
            val sides = ArrayList<Side>()
            val sizes = ArrayList<LongArray>()
            for (s in 0 until sideCount) {
                val pcs = pieces[s]
                if (pcs.take(3).toSet().size < 3) return null
                val norm = IntArray(num)
                norm[0] = 3
                var i = 3
                while (i < num) {
                    var run = 0
                    while (i + run < num && pcs[i + run] == pcs[i]) run++
                    norm[i] = run
                    i += run
                }
                val factor = LongArray(num)
                var n = 64 - norm[0]
                var f = 1L
                var k = 0
                i = norm[0]
                while (i < num || k == orders[s]) {
                    if (k == orders[s]) { factor[0] = f; f *= 31332 }
                    else { factor[i] = f; f *= BINOMIAL[norm[i]][n]; n -= norm[i]; i += norm[i] }
                    k++
                }
                val (pairs, size, next) = setupPairs(data, p, f) ?: return null
                p = next
                sides += Side(pcs, norm, factor, pairs)
                sizes += size
            }
            for (s in 0 until sideCount) { sides[s].pairs.indexTable = p; p += sizes[s][0].toInt() }
            for (s in 0 until sideCount) { sides[s].pairs.sizeTable = p; p += sizes[s][1].toInt() }
            for (s in 0 until sideCount) {
                p = (p + 0x3f) and 0x3f.inv()
                sides[s].pairs.blocks = p
                p += sizes[s][2].toInt()
            }
            if (p > data.size + 0x3f) return null
            return SyzygyTable(data, num, symmetric, split, sides)
        }

        private fun setupPairs(d: ByteArray, p: Int, tbSize: Long): Triple<Pairs, LongArray, Int>? {
            val flags = u8(d, p)
            if (flags and 0x80 != 0) {
                val pairs = Pairs(0, 0, u8(d, p + 1), ULongArray(0), IntArray(0), IntArray(0), 0, 0, 0, 0)
                return Triple(pairs, LongArray(3), p + 2)
            }
            val blockSize = u8(d, p + 1)
            val idxBits = u8(d, p + 2)
            val realBlocks = u32(d, p + 4)
            val numBlocks = realBlocks + u8(d, p + 3)
            val maxLen = u8(d, p + 8)
            val minLen = u8(d, p + 9)
            val h = maxLen - minLen + 1
            val numSyms = u16(d, p + 10 + 2 * h)
            val offset = IntArray(h) { u16(d, p + 10 + 2 * it) }
            val symPat = p + 12 + 2 * h
            val base = ULongArray(h)
            for (i in h - 2 downTo 0) base[i] = (base[i + 1] + offset[i].toULong() - offset[i + 1].toULong()) / 2UL
            for (i in 0 until h) base[i] = base[i] shl (64 - (minLen + i))
            val symLen = IntArray(numSyms)
            val seen = BooleanArray(numSyms)
            fun calc(s: Int) {
                val w = symPat + 3 * s
                val s2 = (u8(d, w + 2) shl 4) or (u8(d, w + 1) shr 4)
                if (s2 == 0x0fff) symLen[s] = 0
                else {
                    val s1 = ((u8(d, w + 1) and 0xf) shl 8) or u8(d, w)
                    if (!seen[s1]) calc(s1)
                    if (!seen[s2]) calc(s2)
                    symLen[s] = symLen[s1] + symLen[s2] + 1
                }
                seen[s] = true
            }
            for (s in 0 until numSyms) if (!seen[s]) calc(s)
            var next = symPat + 3 * numSyms
            next += next and 1
            val numIndices = (tbSize + (1L shl idxBits) - 1) shr idxBits
            val sizes = longArrayOf(6 * numIndices, 2 * numBlocks, (1L shl blockSize) * realBlocks)
            return Triple(Pairs(idxBits, blockSize, minLen, base, offset, symLen, symPat, 0, 0, 0), sizes, next)
        }
    }
}
