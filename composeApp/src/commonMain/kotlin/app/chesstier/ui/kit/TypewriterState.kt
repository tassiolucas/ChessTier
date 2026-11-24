package app.chesstier.ui.kit

/**
 * Typing state of a speech bubble. Immutable: every operation returns the next state.
 * The text is a list of [pages]; the character reveal is driven from outside (by time here,
 * later by voice events). A tap completes the page, a second tap moves to the next one.
 */
data class TypewriterState(
    val pages: List<String>,
    val page: Int = 0,
    val revealedChars: Int = 0,
    private val carry: Long = 0,
) {
    init {
        require(pages.isNotEmpty()) { "A bubble needs at least one page" }
        require(page in pages.indices) { "page $page out of ${pages.size}" }
        require(revealedChars in 0..pages[page].length) { "revealedChars $revealedChars out of range" }
    }

    val currentText: String get() = pages[page]
    val visibleText: String get() = currentText.take(revealedChars)
    val isPageComplete: Boolean get() = revealedChars == currentText.length

    /** True when the current page is fully written and there is another one: shows the "▼". */
    val hasMore: Boolean get() = isPageComplete && page < pages.lastIndex

    /** True when everything has been written and nothing is left to show. */
    val isFinished: Boolean get() = isPageComplete && page == pages.lastIndex

    /** Reveals characters for [elapsedMs] of time at [charsPerSecond]. */
    fun advance(elapsedMs: Long, charsPerSecond: Int = DEFAULT_CHARS_PER_SECOND): TypewriterState {
        require(elapsedMs >= 0 && charsPerSecond > 0) { "elapsed and speed must be positive" }
        if (isPageComplete) return this
        val total = carry + elapsedMs * charsPerSecond
        val next = (revealedChars + (total / MS_PER_SECOND).toInt()).coerceAtMost(currentText.length)
        return copy(revealedChars = next, carry = total % MS_PER_SECOND)
    }

    /** Shows exactly [chars] characters of the page (driven by the voice clock, not by time). */
    fun revealTo(chars: Int): TypewriterState = copy(revealedChars = chars.coerceIn(0, currentText.length), carry = 0)

    /** First tap completes the page; a tap on a complete page with more text turns the page. */
    fun tap(): TypewriterState = when {
        !isPageComplete -> copy(revealedChars = currentText.length, carry = 0)
        page < pages.lastIndex -> copy(page = page + 1, revealedChars = 0, carry = 0)
        else -> this
    }

    companion object {
        const val DEFAULT_CHARS_PER_SECOND = 40
        private const val MS_PER_SECOND = 1000L

        fun of(text: String) = TypewriterState(listOf(text))
    }
}
