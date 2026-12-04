package app.chesstier.ui

import app.chesstier.journey.Opponent

/** The coach of the moment: the floor character inside the journey, the chosen coach outside it. */
fun momentCoach(chosen: CoachCharacter, opponent: Opponent?): CoachCharacter {
    if (opponent == null) return chosen
    return CoachCharacter(
        id = opponent.id,
        name = opponent.name,
        portrait = TutorArt.coach(opponent.id) ?: chosen.portrait,
        feminine = opponent.feminine,
        voice = chosen.voice,
    )
}
