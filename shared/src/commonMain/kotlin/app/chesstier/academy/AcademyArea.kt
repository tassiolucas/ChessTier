package app.chesstier.academy

/** The four studies of the Academia, in the order of the main screen (6b). */
enum class AcademyAreaId(val key: String) {
    OPENINGS("openings"), MIDDLEGAME("middlegame"), TACTICS("tactics"), ENDGAMES("endgames");

    companion object {
        fun fromKey(key: String?): AcademyAreaId? = entries.firstOrNull { it.key == key }
    }
}

/** Items done out of the total of an area, e.g. 3 of 44 openings. */
data class AcademyProgress(val done: Int, val total: Int) {
    init { require(total >= 0 && done in 0..total) { "invalid progress $done/$total" } }

    /** 0f..1f for the progress bar; an empty area is 0. */
    val fraction: Float get() = if (total == 0) 0f else done.toFloat() / total
}

/**
 * What an area of the Academia implements to plug into the main screen.
 * Each area lives in its own package (`app.chesstier.academy.<area>`) and is registered in [AcademyCatalog].
 * The UI side maps [id] to the screen the card opens (see `AcademyAreaScreens` in composeApp).
 */
interface AcademyArea {
    val id: AcademyAreaId

    /** Progress shown on the card. Read from the area's own persisted state. */
    fun progress(): AcademyProgress

    /** True when [itemId] is something this area can reopen ("Continuar"); saved ids may be stale (boundary). */
    fun accepts(itemId: String): Boolean
}
