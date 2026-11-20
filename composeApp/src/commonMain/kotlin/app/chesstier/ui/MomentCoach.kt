package app.chesstier.ui

import app.chesstier.journey.Opponent
import app.chesstier.lessons.FloorOneGuide
import app.chesstier.lessons.Speaker
import app.chesstier.resources.Res
import app.chesstier.resources.coach_sara
import org.jetbrains.compose.resources.DrawableResource

/** Portraits registered per floor character; a missing entry falls back to the chosen coach's portrait. */
private val floorPortraits: Map<String, DrawableResource> = mapOf("sarah" to Res.drawable.coach_sara)

/** The coach of the moment: the floor character inside the journey, the chosen coach outside it. */
fun momentCoach(chosen: CoachCharacter, opponent: Opponent?, speaker: Speaker? = null): CoachCharacter {
    if (opponent == null) return chosen
    // Floor 1 before exam day: Tutor Tássio coaches in Sarah's place (#528); his empty portrait is drawn by CoachPortrait.
    if (speaker != null && opponent.id == FloorOneGuide.SARAH.id && speaker.id != opponent.id) {
        return CoachCharacter(id = speaker.id, name = speaker.name, portrait = chosen.portrait, feminine = speaker.feminine, voice = chosen.voice)
    }
    return CoachCharacter(
        id = opponent.id,
        name = opponent.name,
        portrait = floorPortraits[opponent.id] ?: chosen.portrait,
        feminine = opponent.feminine,
        voice = chosen.voice,
    )
}
