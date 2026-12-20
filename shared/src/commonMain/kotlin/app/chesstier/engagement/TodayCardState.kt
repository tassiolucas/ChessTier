package app.chesstier.engagement

/** Tudo o que o cartão "Treino de hoje" da Início mostra, sem Compose (AC-TRE-19..22). */
data class TodayCardState(
    val started: Boolean,
    val total: Int,
    val done: Int,
    val completed: Boolean,
    val nextKind: StepKind?,
    /** A ofensiva que vale hoje (zero se já não dá para salvá-la). */
    val streak: Int,
    val freezes: Int,
    /** A meta de hoje já foi cumprida. */
    val goalMet: Boolean,
    /** Há ofensiva e a meta de hoje ainda não foi cumprida. */
    val atRisk: Boolean,
) {
    /** "Passo n de N": o passo em andamento, contado a partir de 1. */
    val stepNumber: Int get() = (done + 1).coerceAtMost(total)

    companion object {
        fun of(workout: TodayWorkout?, streak: Streak, today: Long): TodayCardState {
            val w = workout?.takeIf { it.day == today }
            val shown = streak.shown(today)
            val met = streak.doneOn(today)
            return TodayCardState(
                started = w != null, total = w?.total ?: 0, done = w?.doneCount ?: 0, completed = w?.completed == true,
                nextKind = w?.nextStep?.kind, streak = shown, freezes = streak.sync(today).freezes, goalMet = met,
                atRisk = shown > 0 && !met,
            )
        }
    }
}
