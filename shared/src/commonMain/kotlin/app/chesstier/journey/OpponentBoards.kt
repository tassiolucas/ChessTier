package app.chesstier.journey

/** Piece art owned by an opponent. [GENERIC] is the fallback until a floor's art arrives. */
enum class PieceArtSet {
    SARAH, RAFFI, CAROL, ROBERTO, THIELE, IGOR, GENERIC,

    // Common sets chosen by the player (#236).
    SPATIAL, PAPERCUT, TOTOY, FIRI, CELTIC, RHOSGFX, FANTASY, KIWEN, FORMAS, TINTEIRO,
}

/** Square colors as 0xAARRGGBB. */
data class SquareColors(val light: Long, val dark: Long) {
    init {
        require(light != dark) { "light and dark squares must differ" }
    }
}

/** The four board colors of an opponent: light/dark squares by day and by night. */
data class BoardSkin(val day: SquareColors, val night: SquareColors) {
    fun colors(night: Boolean): SquareColors = if (night) this.night else day
}

/** Board identity of one opponent: which pieces and which four colors. */
data class OpponentBoard(val pieces: PieceArtSet, val skin: BoardSkin)

object OpponentBoards {
    /** Classic wooden look used by floors whose art is still pending. */
    val GENERIC = OpponentBoard(
        PieceArtSet.GENERIC,
        BoardSkin(
            day = SquareColors(light = 0xFFEFE2C6, dark = 0xFFB58863),
            night = SquareColors(light = 0xFFB9AA8C, dark = 0xFF6E5440),
        ),
    )

    private fun board(pieces: PieceArtSet, dayLight: Long, dayDark: Long, nightLight: Long, nightDark: Long) =
        OpponentBoard(pieces, BoardSkin(SquareColors(dayLight, dayDark), SquareColors(nightLight, nightDark)))

    private val byOpponentId: Map<String, OpponentBoard> = mapOf(
        "sarah" to board(PieceArtSet.SARAH, 0xFFF0ECE0, 0xFFB6C4B3, 0xFFADBDB2, 0xFF8A9E94),
        "raffi" to board(PieceArtSet.RAFFI, 0xFFF4EBDF, 0xFFBECAD1, 0xFFB1BEC7, 0xFF899BA9),
        "carol" to board(PieceArtSet.CAROL, 0xFFEDF1ED, 0xFFBACBD1, 0xFFB2C0C9, 0xFF899DA9),
        "roberto" to board(PieceArtSet.ROBERTO, 0xFFFDF6E4, 0xFF0000FF, 0xFF777F8A, 0xFF07070C),
        "thiele" to board(PieceArtSet.THIELE, 0xFFFFF8E5, 0xFF0F5C58, 0xFF3D5470, 0xFF001030),
        "igor" to board(PieceArtSet.IGOR, 0xFFFFF6E3, 0xFF0B5A30, 0xFF60778F, 0xFF0B1A12),
    )

    /** True when the opponent has its own palette; the others still wear [GENERIC] and show as a silhouette (#495). */
    fun hasOwnPalette(opponent: Opponent): Boolean = opponent.id in byOpponentId

    fun forOpponent(opponent: Opponent): OpponentBoard = byOpponentId[opponent.id] ?: GENERIC
}
