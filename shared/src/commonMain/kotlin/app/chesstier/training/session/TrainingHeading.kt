package app.chesstier.training.session

import app.chesstier.academy.openings.PortugueseNotation

/** Text of the training heading, built outside the screen. */
object TrainingHeading {
    private const val SHOWN_PLIES = 5

    /** `e4 e5 Nf3 Nc6 Bc4 Bc5` → `1.e4 e5 2.Cf3 Cc6 3.Bc4` (Portuguese piece letters, the first [plies] half-moves). */
    fun moves(pgn: String, plies: Int = SHOWN_PLIES): String =
        pgn.split(' ').filter { it.isNotEmpty() }.take(plies).withIndex().joinToString(" ") { (i, san) ->
            val move = PortugueseNotation.fromSan(san)
            if (i % 2 == 0) "${i / 2 + 1}.$move" else move
        }

    /** The heading moves of one pack line: a variant or trap starts differently from the main line, so it never borrows the main line's. */
    fun line(line: app.chesstier.training.pack.PackLine, plies: Int = SHOWN_PLIES): String = moves(line.moves.joinToString(" ") { it.san }, plies)

    /** `1, 2` → `N1–N2`; one level (or none apart) → `N1`. */
    fun levels(from: Int, to: Int): String = if (from >= to) "N$from" else "N$from–N$to"

    /** First sentence of what the pack plans (or, failing that, why it matters): the line under a theme's title. */
    fun subtitle(pack: app.chesstier.training.pack.TrainingPack): String {
        val text = (pack.intro.plan?.takeIf { it.isNotBlank() } ?: pack.intro.why).trim()
        val end = text.indexOfFirst { it == '.' || it == ':' || it == '!' || it == '?' }
        return if (end in 1 until text.lastIndex) text.substring(0, end + 1).trimEnd(':') else text
    }
}
