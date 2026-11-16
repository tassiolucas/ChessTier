package app.chesstier.coach.director

/**
 * Frequência automática (#259): começa em Normal; sobe para Muito com [ERRORS_TO_RAISE]+ erros nos últimos [WINDOW]
 * lances do jogador e desce para Pouco quando os últimos [WINDOW] lances vieram sem erro.
 */
internal class AutoFrequency {
    private val recent = ArrayDeque<Boolean>()

    fun record(isError: Boolean) {
        recent.addLast(isError)
        if (recent.size > WINDOW) recent.removeFirst()
    }

    fun reset() = recent.clear()

    fun level(): CoachFrequency {
        val errors = recent.count { it }
        return when {
            errors >= ERRORS_TO_RAISE -> CoachFrequency.MANY
            recent.size == WINDOW && errors == 0 -> CoachFrequency.FEW
            else -> CoachFrequency.NORMAL
        }
    }

    private companion object {
        const val WINDOW = 6
        const val ERRORS_TO_RAISE = 2
    }
}
