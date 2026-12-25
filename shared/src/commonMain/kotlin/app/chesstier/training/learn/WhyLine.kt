package app.chesstier.training.learn

/** O porquê do lance em UMA linha (AC-ACA-21): até [MAX] caracteres, cortado na última palavra inteira, com reticências. */
data class WhyLine(val text: String, val truncated: Boolean) {
    companion object {
        const val MAX = 90
        fun of(why: String, max: Int = MAX): WhyLine {
            val text = why.trim()
            if (text.length <= max) return WhyLine(text, false)
            val room = max - 1 // one character for the ellipsis
            val space = text.lastIndexOf(' ', room)
            val cut = if (space > 0) text.substring(0, space) else text.substring(0, room)
            return WhyLine(cut.trimEnd(',', ';', ':', '.', ' ', '-') + "…", true)
        }
    }
}
