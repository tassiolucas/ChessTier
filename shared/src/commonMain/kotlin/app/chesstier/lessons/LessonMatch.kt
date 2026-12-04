package app.chesstier.lessons


/** The position a game stop starts from; null for the initial one and for puzzle stops. */
fun Lesson.startFen(): String? = (kind as? LessonFormat.ShortGame)?.startFen

/** What the coach introduces when a lesson game starts: the subject is the lesson's own title, not the next knowledge of the tree (#625, AC-AUL-38). */
fun Lesson.startSpec() = app.chesstier.coach.director.UtteranceSpec(
    app.chesstier.coach.director.Intent.INTRODUCE_KNOWLEDGE, tone = app.chesstier.coach.director.Tone.WARM, priority = 45, detail = name,
)
