package app.chesstier.coach.director

import kotlin.random.Random

/**
 * Start-of-game lines (#438), said after the tutor already introduced themself ("Prazer em te conhecer", once).
 * One bank per tutor, in their tone; a tutor without a bank says nothing here until #437 fills theirs.
 */
object OpeningLines {
    private val sarah = listOf(
        "Peças no lugar? Então vamos jogar.",
        "Respira fundo e boa partida.",
        "Sem pressa: pense antes de cada lance.",
        "Hoje vale tentar algo novo, certo?",
        "Estou aqui do seu lado. Pode começar.",
        "Centro, desenvolvimento, rei seguro. Vamos lá!",
        "Vamos treinar! Errar também ensina.",
        "Mais uma partida boa pela frente.",
        "Confio no seu jogo. Faça o primeiro lance.",
    )

    private val banks = mapOf("sarah" to sarah)

    fun forTutor(tutorId: String): List<String> = banks[tutorId].orEmpty()

    /** A line for [tutorId] different from [last]; null when the tutor has no bank. */
    fun pick(tutorId: String, last: String?, random: Random): String? =
        forTutor(tutorId).takeIf { it.isNotEmpty() }?.let { choose(it, last, random) }

    /** Draws from [bank] skipping [last]; a one-line bank can only repeat. */
    fun choose(bank: List<String>, last: String?, random: Random): String {
        val options = bank.filter { it != last }.ifEmpty { bank }
        return options[random.nextInt(options.size)]
    }
}
