package app.chesstier.lessons

import app.chesstier.journey.Opponent

/** Title of the last card of a floor's lessons (#548): "Desafio da Sarah", "Desafio do Raffi". */
fun challengeCardTitle(tutor: Opponent): String = "Desafio ${if (tutor.feminine) "da" else "do"} ${tutor.name}"
