package app.chesstier.lessons


/** The position a game stop starts from; null for the initial one and for puzzle stops. */
fun Lesson.startFen(): String? = (kind as? LessonFormat.ShortGame)?.startFen
