package app.chesstier.engagement

import kotlinx.serialization.Serializable

/**
 * Ofensiva de dias seguidos (AC-TRE-21, AC-TRE-22). Imutável e pura: os dias são dias locais do aparelho (dias desde 1970-01-01
 * já deslocados pelo fuso, ver [LocalDay]); quem chama injeta "hoje", então o relógio é sempre falsificável nos testes.
 *
 * Um dia conta quando a meta do dia é cumprida ([recordGoalMet]). Faltar dias gasta 1 congelar por dia faltado; sem congelares
 * suficientes a ofensiva zera (e nenhum é gasto). Um congelar é ganho a cada [FREEZE_EVERY] dias seguidos, até [MAX_FREEZES].
 * [milestone] é o último marco batido e [milestoneDay] o dia em que foi batido (para a celebração da conclusão).
 */
@Serializable
data class Streak(
    val current: Int = 0,
    val best: Int = 0,
    val lastDay: Long? = null,
    val freezes: Int = 0,
    val milestone: Int = 0,
    val milestoneDay: Long? = null,
) {
    /**
     * Fecha as contas dos dias que já passaram sem a meta: congela (gasta) ou zera. Idempotente. Hoje ainda não conta como
     * perdido, e um relógio que anda para trás não muda nada.
     */
    fun sync(today: Long): Streak {
        val last = lastDay ?: return this
        val missed = today - last - 1
        if (missed <= 0 || current == 0) return this
        return if (missed <= freezes) copy(freezes = freezes - missed.toInt(), lastDay = today - 1) else copy(current = 0)
    }

    /** A meta de [today] foi cumprida. No mesmo dia (ou num dia anterior ao último) não muda nada. */
    fun recordGoalMet(today: Long): Streak {
        val s = sync(today)
        if (s.lastDay != null && today <= s.lastDay) return s
        val next = s.current + 1
        return s.copy(
            current = next,
            best = maxOf(s.best, next),
            lastDay = today,
            freezes = if (next % FREEZE_EVERY == 0) minOf(MAX_FREEZES, s.freezes + 1) else s.freezes,
            milestone = if (next in MILESTONES) next else s.milestone,
            milestoneDay = if (next in MILESTONES) today else s.milestoneDay,
        )
    }

    /** A ofensiva que a Início mostra em [today]: zero se ela já não tem como ser salva. */
    fun shown(today: Long): Int = sync(today).current

    /** A meta de [today] já foi cumprida. */
    fun doneOn(today: Long): Boolean = lastDay == today && current > 0

    /** O marco batido em [today], se foi hoje. */
    fun milestoneOn(today: Long): Int? = milestone.takeIf { milestoneDay == today && it > 0 }

    /** Hoje a meta fechou um múltiplo de [FREEZE_EVERY] dias: a pessoa ganhou (ou já tinha o teto de) um congelar. */
    fun freezeEarnedOn(today: Long): Boolean = doneOn(today) && current % FREEZE_EVERY == 0

    /** Dado salvo é fronteira: números absurdos viram valores possíveis. */
    fun sanitized(): Streak = copy(
        current = current.coerceAtLeast(0), best = maxOf(best, current).coerceAtLeast(0),
        freezes = freezes.coerceIn(0, MAX_FREEZES), milestone = milestone.coerceAtLeast(0),
    )

    companion object {
        val MILESTONES = listOf(3, 7, 30, 100)
        const val FREEZE_EVERY = 7
        const val MAX_FREEZES = 2
    }
}
