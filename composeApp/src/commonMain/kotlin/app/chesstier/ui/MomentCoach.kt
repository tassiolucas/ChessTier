package app.chesstier.ui

import app.chesstier.journey.Opponent
import app.chesstier.resources.Res
import app.chesstier.resources.coach_raffi
import app.chesstier.resources.coach_sara
import org.jetbrains.compose.resources.DrawableResource

/** Portraits registered per floor character; a missing entry falls back to the chosen coach's portrait. */
private val floorPortraits: Map<String, DrawableResource> = mapOf("sarah" to Res.drawable.coach_sara, "raffi" to Res.drawable.coach_raffi)

/** The coach of the moment: the floor character inside the journey, the chosen coach outside it. */
fun momentCoach(chosen: CoachCharacter, opponent: Opponent?): CoachCharacter {
    if (opponent == null) return chosen
    return CoachCharacter(
        id = opponent.id,
        name = opponent.name,
        portrait = floorPortraits[opponent.id] ?: chosen.portrait,
        feminine = opponent.feminine,
        voice = chosen.voice,
    )
}
