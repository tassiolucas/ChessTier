package app.chesstier.journey

/**
 * Square colors of the common sets, derived from each set's design tint (#236): the day dark square is the tint,
 * the day light square is the tint washed toward white; night uses the design's explicit colors when it has them,
 * otherwise a darkened tint. Pieces are each set's own art.
 */
object CommonBoards {
    private const val DAY_WASH = 0.82
    private const val NIGHT_DARKEN = 0.72

    private fun mix(color: Long, toward: Int, amount: Double): Long {
        fun ch(shift: Int): Long {
            val c = ((color shr shift) and 0xFF).toDouble()
            return (c + (toward - c) * amount).toInt().toLong().coerceIn(0, 255)
        }
        return 0xFF000000 or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }

    private fun tinted(art: PieceArtSet, tint: Long, night: SquareColors? = null): OpponentBoard {
        val day = SquareColors(light = mix(tint, 255, DAY_WASH), dark = tint)
        val nightColors = night ?: SquareColors(
            light = mix(mix(tint, 255, DAY_WASH), 0, 1 - NIGHT_DARKEN),
            dark = mix(tint, 0, 1 - NIGHT_DARKEN),
        )
        return OpponentBoard(art, BoardSkin(day, nightColors))
    }

    fun of(set: CommonBoardSet): OpponentBoard = when (set) {
        CommonBoardSet.CLASSICO -> OpponentBoards.GENERIC
        CommonBoardSet.SPATIAL -> tinted(PieceArtSet.SPATIAL, 0xFF8A5A78, SquareColors(light = 0xFF8E6C82, dark = 0xFF6E4D63))
        CommonBoardSet.PAPERCUT -> tinted(PieceArtSet.PAPERCUT, 0xFF5D5A9A)
        CommonBoardSet.TOTOY -> tinted(PieceArtSet.TOTOY, 0xFF8A8478, SquareColors(light = 0xFF9C978C, dark = 0xFF7A756B))
        CommonBoardSet.FIRI -> tinted(PieceArtSet.FIRI, 0xFFC9A227)
        CommonBoardSet.CELTIC -> tinted(PieceArtSet.CELTIC, 0xFF7A5E3E)
        CommonBoardSet.RHOSGFX -> tinted(PieceArtSet.RHOSGFX, 0xFFC0623A)
        CommonBoardSet.FANTASY -> tinted(PieceArtSet.FANTASY, 0xFF4F7A5A)
        CommonBoardSet.KIWEN -> tinted(PieceArtSet.KIWEN, 0xFF1E9A9A)
        CommonBoardSet.FORMAS -> tinted(PieceArtSet.FORMAS, 0xFFD0448C)
        CommonBoardSet.TINTEIRO -> tinted(PieceArtSet.TINTEIRO, 0xFF2B3F73)
    }
}
