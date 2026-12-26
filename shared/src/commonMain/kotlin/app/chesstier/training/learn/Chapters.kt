package app.chesstier.training.learn

/** Um capítulo: [count] lances da pessoa a partir do lance [from] (0 = o primeiro). [number] começa em 1. */
data class Chapter(val number: Int, val from: Int, val count: Int)

/** Divide a linha em capítulos de 4 a 6 lances da pessoa (AC-ACA-23). */
object Chapters {
    const val MIN = 4
    const val MAX = 6
    fun of(totalMoves: Int): List<Chapter> {
        if (totalMoves <= 0) return emptyList()
        val count = (totalMoves + MAX - 1) / MAX
        val base = totalMoves / count
        val extra = totalMoves % count // the first chapters take one more move
        var from = 0
        return (0 until count).map { i ->
            val size = base + if (i < extra) 1 else 0
            Chapter(i + 1, from, size).also { from += size }
        }
    }
}
