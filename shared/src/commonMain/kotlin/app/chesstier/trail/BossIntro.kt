package app.chesstier.trail

import app.chesstier.journey.Roster
import app.chesstier.navigation.Destination

/** Where the boss presentation opens: only after every stop of [trail] is done; null before that. */
fun TrailProgress.bossIntro(trail: Trail): Destination.Intro? {
    if (!bossUnlocked(trail)) return null
    val boss = Roster.all.firstOrNull { it.name == trail.bossName } ?: return null
    return Destination.Intro(boss.id)
}
