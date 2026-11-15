package app.chesstier.journey

/** Square colors of the common sets (provisional palettes, #246); pieces stay generic until each set's art lands. */
object CommonBoards {
    private fun look(dayLight: Long, dayDark: Long, nightLight: Long, nightDark: Long) =
        OpponentBoard(PieceArtSet.GENERIC, BoardSkin(SquareColors(dayLight, dayDark), SquareColors(nightLight, nightDark)))

    fun of(set: CommonBoardSet): OpponentBoard = when (set) {
        CommonBoardSet.CLASSICO -> OpponentBoards.GENERIC
        CommonBoardSet.SPATIAL -> look(0xFFE8EEF4, 0xFF6F86A3, 0xFFA9B6C4, 0xFF4B5D75)
        CommonBoardSet.PAPERCUT -> look(0xFFF7F1E3, 0xFFD9A98C, 0xFFB8AE9A, 0xFF9C7560)
        CommonBoardSet.TOTOY -> look(0xFFFFF0D6, 0xFFE0875A, 0xFFC4B293, 0xFF9A5A3C)
        CommonBoardSet.FIRI -> look(0xFFEDEDE8, 0xFF8C8C86, 0xFFB3B3AD, 0xFF5E5E5A)
        CommonBoardSet.CELTIC -> look(0xFFE9EFD9, 0xFF7B9461, 0xFFAAB398, 0xFF566A45)
        CommonBoardSet.RHOSGFX -> look(0xFFF3E4EE, 0xFFA66E96, 0xFFBBA7B4, 0xFF734A68)
        CommonBoardSet.FANTASY -> look(0xFFE5DDF5, 0xFF7E6BB5, 0xFFB0A8C6, 0xFF54467F)
        CommonBoardSet.KIWEN -> look(0xFFF5EAD0, 0xFF9C7B4A, 0xFFBDAF8E, 0xFF6C5532)
        CommonBoardSet.FORMAS -> look(0xFFFFF4C9, 0xFF3F8F8A, 0xFFC2B98B, 0xFF2B605C)
        CommonBoardSet.TINTEIRO -> look(0xFFE7E7E7, 0xFF2F3A4A, 0xFFA8A8A8, 0xFF1D2531)
    }
}
