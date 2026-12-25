package app.chesstier.academy.tactics

import app.chesstier.data.KeyValueStore

/** O melhor placar da corrida, guardado no armazenamento local (AC-TRE-32). */
class RushRecord(private val store: KeyValueStore) {
    val best: Int get() = store.getString(KEY)?.toIntOrNull()?.coerceAtLeast(0) ?: 0
    /** True quando [score] bate o recorde (maior que ele e que 0); só então ele é trocado. */
    fun submit(score: Int): Boolean {
        if (score <= 0 || score <= best) return false
        runCatching { store.putString(KEY, score.toString()) }
        return true
    }

    private companion object { const val KEY = "puzzle_rush_best" }
}
