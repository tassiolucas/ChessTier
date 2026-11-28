package app.chesstier.coach.reaction

/**
 * As expressões do rosto de um tutor (#622). O [id] em minúsculas é o que o catálogo escreve no campo `expressao`
 * e o sufixo do recurso de imagem (`sarah_<id>`).
 */
enum class Expression {
    NEUTRAL, WELCOMING, WORRIED, SCARED, SURPRISED, CELEBRATING, CONFIDENT, CHALLENGING, ANGRY, THINKING;

    val id: String get() = name.lowercase()

    companion object {
        fun byId(id: String?): Expression? = entries.firstOrNull { it.id == id }
    }
}

/** Um passo de uma reação: a expressão e por quanto tempo ela fica (antes do passo seguinte ou da volta ao neutro). */
data class Step(val expression: Expression, val holdMs: Long) {
    init { require(holdMs > 0) { "tempo de exibição positivo: $holdMs" } }
}

/** Uma reação: passos em sequência (surpresa e depois comemorando) e a [priority] (0–100) contra outra reação em curso. */
data class Cue(val steps: List<Step>, val priority: Int) {
    init { require(steps.isNotEmpty()) { "uma reação tem ao menos um passo" } }

    val totalMs: Long get() = steps.sumOf { it.holdMs }

    /** O passo que vale [elapsedMs] depois do início, ou null quando a reação acabou. */
    fun stepAt(elapsedMs: Long): Expression? {
        var left = elapsedMs
        for (step in steps) {
            if (left < step.holdMs) return step.expression
            left -= step.holdMs
        }
        return null
    }

    companion object {
        fun of(expression: Expression, holdMs: Long, priority: Int) = Cue(listOf(Step(expression, holdMs)), priority)
    }
}
