package app.chesstier.lessons

/**
 * Regra do produto (#779, AC-VOZ-16): os tutores são adversários liberados um depois do outro, e um tutor só fala com a pessoa
 * (saudação, convite, voz no Início, no Mapa e no Jogo livre) depois de ter sido apresentado no modo Lições.
 */
object TutorPresentation {
    /**
     * [tutorId] foi apresentado: a pessoa viu o cartão ou o vídeo dele ([seen], `markIntroVideoSeen`) ou já começou as lições dele
     * (saves de antes da regra: quem passou da apresentação não volta a ficar calado).
     */
    fun presented(tutorId: String, seen: Set<String>, lessons: LessonsProgress): Boolean {
        if (tutorId in seen) return true
        val progress = lessons.of(tutorId)
        return progress.completed > 0 || progress.positionsSolved > 0
    }
}
