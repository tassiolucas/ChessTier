package app.chesstier.lessons

/** Elo step per stop: stop 1 plays at 25 and stop 15 at 375, inside the 0-400 band and below the boss. */
private const val ELO_PER_STOP = 25

/** Engine strength of a resident's game: grows with the stop number, always below the boss. */
fun Lesson.engineElo(): Int = number * ELO_PER_STOP

/** The position a game stop starts from; null for the initial one and for puzzle stops. */
fun Lesson.startFen(): String? = (kind as? LessonFormat.ShortGame)?.startFen
