package app.chesstier.lessons

/** A character that speaks on a screen: [id] keys the portrait asset pack, [name] is what the screen prints. */
data class Speaker(val id: String, val name: String, val feminine: Boolean)

/**
 * Who speaks on each floor 1 screen (#528). Tutor Tássio, the starting teacher, leads Primeiros passos, the
 * lessons, the challenges and the entrance presentation; Sarah only shows up on exam day (Dia da prova).
 */
object FloorOneGuide {
    /** The starting teacher. His portrait is an empty placeholder until a photo asset is added under [id]. */
    val TUTOR_TASSIO = Speaker(id = "tutor-tassio", name = "Tássio", feminine = false)
    val SARAH = Speaker(id = "sarah", name = "Sarah", feminine = true)

    /** Exam day is when all lessons are done and the exam is open. */
    fun speaker(examDay: Boolean): Speaker = if (examDay) SARAH else TUTOR_TASSIO

    fun speaker(progress: LessonProgress): Speaker = speaker(progress.examUnlocked(TutorLessons.SARAH))

    /**
     * Who speaks in a match whose floor opponent is Sarah: she only plays the exam ([examMatch], the challenge against her);
     * lesson matches are against the resident with Tutor Tássio coaching, and anything else follows [progress].
     */
    fun matchSpeaker(examMatch: Boolean, lessonMatch: Boolean, progress: LessonProgress): Speaker = when {
        examMatch -> SARAH
        lessonMatch -> TUTOR_TASSIO
        else -> speaker(progress)
    }
}
