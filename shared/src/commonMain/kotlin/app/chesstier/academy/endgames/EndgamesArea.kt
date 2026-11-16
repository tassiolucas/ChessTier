package app.chesstier.academy.endgames

import app.chesstier.academy.AcademyArea
import app.chesstier.academy.AcademyAreaId
import app.chesstier.academy.AcademyProgress
import app.chesstier.data.KeyValueStore

/** Finais (6f). Progress = lessons the player has completed, kept under `academy_endgames_done`. */
class EndgamesArea(private val store: KeyValueStore) : AcademyArea {
    override val id = AcademyAreaId.ENDGAMES

    /** Only ids still in the catalog count; the saved text is a boundary and may be stale. */
    fun done(): Set<String> =
        store.getString(KEY).orEmpty().split(',').filter { EndgameCatalog.byId(it) != null }.toSet()

    fun markDone(lessonId: String) {
        if (EndgameCatalog.byId(lessonId) == null) return
        store.putString(KEY, (done() + lessonId).joinToString(","))
    }

    override fun progress() = AcademyProgress(done().size, EndgameCatalog.lessons.size)

    override fun accepts(itemId: String) = EndgameCatalog.byId(itemId) != null

    private companion object { const val KEY = "academy_endgames_done" }
}
