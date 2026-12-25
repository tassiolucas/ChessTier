package app.chesstier.xp

/**
 * De onde vem o XP (AC-TRE-24) e quanto cada ação paga. [celebrated] diz se a ação abre a celebração "+N XP"; as pequenas
 * (lance certo, estrela) só somam e entram no valor da próxima celebração.
 */
enum class XpSource(val amount: Int, val celebrated: Boolean = true) {
    CORRECT_MOVE(2, celebrated = false),
    STAR(5, celebrated = false),
    PLAN_QUIZ(5, celebrated = false),
    PUZZLE(15),
    LESSON_WON(30),
    /** Um treino da Academia sem capítulos levado até o fim (AC-ACA-26): menos que uma lição, porque pode ser refeito. */
    TRAINING_DONE(20),
    WORKOUT_DONE(50),
    STREAK_KEPT(10),
    FREE_GAME_WIN(40),
    FREE_GAME_DRAW(20),
    FREE_GAME_LOSS(10);

    companion object {
        /** A fonte de uma partida do Jogo livre pelo placar do jogador (1, 0,5 ou 0); sem resultado, nenhuma. */
        fun ofFreeGame(score: Double?): XpSource? = when (score) {
            1.0 -> FREE_GAME_WIN
            0.5 -> FREE_GAME_DRAW
            0.0 -> FREE_GAME_LOSS
            else -> null
        }
    }
}
