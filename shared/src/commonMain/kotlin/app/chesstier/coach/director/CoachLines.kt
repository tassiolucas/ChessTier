package app.chesstier.coach.director

import app.chesstier.coach.threat.Threat
import app.chesstier.insight.PieceType

/**
 * Every line the facade says in the "try again" flow (#63): the hint ladder and the verdict on the new move.
 * One place, in Sarah's tone, so the wording is edited here and nowhere else (shared has no Compose resources).
 */
object CoachLines {
    // Hint ladder
    fun hintPiece(article: String, square: String) = "Olhe para $article de $square."
    fun hintIdea(reason: String?) = reason?.let { "Pense num lance que $it." } ?: "Procure um lance que ajude mais as suas peças."
    const val HINT_ARROW = "Veja a seta: é este lance."

    fun ownPiece(p: PieceType): String = when (p) {
        PieceType.PAWN -> "o seu peão"
        PieceType.KNIGHT -> "o seu cavalo"
        PieceType.BISHOP -> "o seu bispo"
        PieceType.ROOK -> "a sua torre"
        PieceType.QUEEN -> "a sua dama"
        PieceType.KING -> "o seu rei"
    }

    // Verdict on the new attempt
    const val FOUND_ALONE = "Isso! Você achou sozinho um lance bom."
    const val FOUND_WITH_HINT = "Muito bem! Com a dica, você achou um lance bom."

    /** The new move is weak too: say what the best one did that this one does not. [why] = "dava mate", "levava um peão"… */
    fun notYet(bestSan: String, why: String?) =
        "Ainda não foi esse. O melhor era $bestSan, porque ${why ?: GENERIC_WHY}."

    private const val GENERIC_WHY = "ajudava mais as suas peças"

    fun wins(p: PieceType): String = "levava " + when (p) {
        PieceType.PAWN -> "um peão"
        PieceType.KNIGHT -> "um cavalo"
        PieceType.BISHOP -> "um bispo"
        PieceType.ROOK -> "uma torre"
        PieceType.QUEEN -> "a dama"
        PieceType.KING -> "o rei"
    }

    // Threats (#62): "what is the opponent threatening?"
    fun threatAlert(t: Threat) =
        if (t.mate) "Cuidado! O adversário ameaça dar mate no seu rei, em ${t.target}."
        else "Cuidado! O adversário ameaça levar a peça em ${t.target}."

    fun threatAnswer(t: Threat?) =
        if (t == null) "Calma, ele não ameaça nada agora."
        else if (t.mate) "Ele ameaça dar mate no seu rei, em ${t.target}."
        else "Ele ameaça levar a peça em ${t.target}."

    fun threatGuessRight(t: Threat?) =
        if (t == null) "Isso! Ele não ameaça nada agora." else "Isso! É em ${t.target} mesmo que ele ameaça."

    fun threatGuessWrong(t: Threat?) = "Não é aí. " + threatAnswer(t)
}
