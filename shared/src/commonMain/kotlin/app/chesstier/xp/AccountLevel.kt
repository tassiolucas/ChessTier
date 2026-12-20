package app.chesstier.xp

/** Onde a conta está na curva: [level], o XP já feito dentro dele e o que ele pede ([xpForNext]). */
data class LevelProgress(val level: Int, val xpInLevel: Int, val xpForNext: Int) {
    val fraction: Float get() = if (xpForNext <= 0) 1f else (xpInLevel.toFloat() / xpForNext).coerceIn(0f, 1f)
}

/**
 * Curva do nível de conta (AC-TRE-23). Começa no nível 1 com 0 XP; passar do nível n para o n+1 pede `100 + 40·n` XP
 * (140, 180, 220...), então o XP total para estar no nível n é `20·(n−1)·(n+5)`. Não há nível máximo.
 */
object AccountLevel {
    private const val BASE = 100L
    private const val STEP = 40L

    fun xpToNext(level: Int): Int = (BASE + STEP * level).toInt()

    /** XP total em que o [level] começa. */
    fun totalXpAt(level: Int): Long = 20L * (level - 1) * (level + 5)

    fun of(totalXp: Long): LevelProgress {
        val xp = totalXp.coerceAtLeast(0)
        // 20(n-1)(n+5) <= xp  =>  n^2 + 4n - 5 - xp/20 <= 0; parte da raiz e corrige os arredondamentos.
        var level = ((-4.0 + kotlin.math.sqrt(16.0 + 4.0 * (5.0 + xp / 20.0))) / 2.0).toLong().coerceAtLeast(1).toInt()
        while (totalXpAt(level) > xp) level--
        while (totalXpAt(level + 1) <= xp) level++
        return LevelProgress(level, (xp - totalXpAt(level)).toInt(), xpToNext(level))
    }
}
