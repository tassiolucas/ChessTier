package app.chesstier.academy.endgames

import app.chesstier.academy.AcademyArea
import app.chesstier.academy.AcademyAreaId
import app.chesstier.academy.AcademyProgress
import app.chesstier.data.KeyValueStore

/** Finais (6f). Progress = lessons the player has completed, kept under `academy_endgames_done`. */
class EndgamesArea(private val store: KeyValueStore) : AcademyArea {
    override val id = AcademyAreaId.ENDGAMES

    fun done(): Set<String> = emptySet()

    fun markDone(lessonId: String) {}

    override fun progress() = AcademyProgress(0, 0)
}
