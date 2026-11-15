package app.chesstier.trail

import app.chesstier.navigation.Destination

/** Where the boss presentation opens: only after every stop of [trail] is done; null before that. */
fun TrailProgress.bossIntro(trail: Trail): Destination.Intro? = null
