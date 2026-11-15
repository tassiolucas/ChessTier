package app.chesstier.trail

/** Elo step per stop: stop 1 plays at 25 and stop 15 at 375, inside the 0-400 band and below the boss. */
private const val ELO_PER_STOP = 25

/** Engine strength of a resident's game: grows with the stop number, always below the boss. */
fun TrailStop.engineElo(): Int = number * ELO_PER_STOP

/** The position a game stop starts from; null for the initial one and for puzzle stops. */
fun TrailStop.startFen(): String? = (kind as? StopKind.ShortGame)?.startFen
