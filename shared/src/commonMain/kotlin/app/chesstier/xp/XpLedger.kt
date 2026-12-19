package app.chesstier.xp

import app.chesstier.data.KeyValueStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Recompensa de um nível. Vazia na fase 1: o baú é da fase 2 (AC-TRE-23). */
sealed interface LevelReward

/** O gancho da fase 2: devolve a recompensa de [level], ou nada. */
object LevelRewards {
    fun forLevel(level: Int): LevelReward? = null
}

/** Um ganho de XP a celebrar. [id] muda a cada ganho para a tela reanimar mesmo com o mesmo valor. */
data class XpGain(val id: Long, val amount: Int, val levelBefore: Int, val levelAfter: Int) {
    val leveledUp: Boolean get() = levelAfter > levelBefore
}

/** A subida de nível a celebrar, com o gancho de [reward]. */
data class LevelUp(val level: Int, val reward: LevelReward?)

/**
 * XP total da conta, sem teto, guardado no mesmo armazenamento local do progresso (AC-TRE-23, AC-TRE-24).
 * O que a tela celebra sai de [gain] (um "+N XP") e [levelUp]; as fontes pequenas ficam em espera até a próxima celebração.
 */
class XpLedger(private val store: KeyValueStore) {
    private val _total = MutableStateFlow(load())
    private val _progress = MutableStateFlow(AccountLevel.of(_total.value))
    private val _gain = MutableStateFlow<XpGain?>(null)
    private val _levelUp = MutableStateFlow<LevelUp?>(null)
    private var pending = 0
    private var nextId = 1L

    val total: StateFlow<Long> = _total
    val progress: StateFlow<LevelProgress> = _progress
    val gain: StateFlow<XpGain?> = _gain
    val levelUp: StateFlow<LevelUp?> = _levelUp

    fun award(source: XpSource, times: Int = 1): XpGain? = if (times <= 0) null else award(List(times) { source })

    /** Soma todas as [sources] de uma vez, num ganho só. Nulo se não há nada a somar. */
    fun award(sources: List<XpSource>): XpGain? {
        val amount = sources.sumOf { it.amount }
        if (amount <= 0) return null
        val before = _progress.value.level
        val total = _total.value + amount
        _total.value = total
        _progress.value = AccountLevel.of(total)
        runCatching { store.putString(KEY, total.toString()) }
        val after = _progress.value.level
        val shown = if (sources.any { it.celebrated }) amount + pending.also { pending = 0 } else { pending += amount; 0 }
        val gain = XpGain(nextId++, shown.takeIf { it > 0 } ?: amount, before, after)
        if (shown > 0) _gain.value = gain
        if (after > before) _levelUp.value = LevelUp(after, LevelRewards.forLevel(after))
        return gain
    }

    fun dismissGain() { _gain.value = null }

    fun dismissLevelUp() { _levelUp.value = null }

    private fun load(): Long = store.getString(KEY)?.toLongOrNull()?.coerceAtLeast(0) ?: 0L

    private companion object { const val KEY = "engagement_xp" }
}
