package app.chesstier.journey

/** The 11 common board sets a player can pick (Planta stays out until its AGPL license is decided). */
enum class CommonBoardSet(val id: String, val displayName: String) {
    CLASSICO("classico", "Clássico"),
    SPATIAL("spatial", "Spatial"),
    PAPERCUT("papercut", "Papercut"),
    TOTOY("totoy", "Totoy"),
    FIRI("firi", "Firi"),
    CELTIC("celtic", "Celtic"),
    RHOSGFX("rhosgfx", "RhosGFX"),
    FANTASY("fantasy", "Fantasy"),
    KIWEN("kiwen", "Kiwen"),
    FORMAS("formas", "Formas"),
    TINTEIRO("tinteiro", "Tinteiro");

    companion object {
        val DEFAULT = CLASSICO

        /** Boundary parse of the saved id; unknown or missing values fall back to [DEFAULT]. */
        fun fromId(id: String?): CommonBoardSet = entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}
