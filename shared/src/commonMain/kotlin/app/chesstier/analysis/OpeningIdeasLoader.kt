package app.chesstier.analysis

import kotlinx.coroutines.CoroutineDispatcher

/** Skeleton. */
class OpeningIdeasLoader(
    private val read: suspend () -> String?,
    private val dispatcher: CoroutineDispatcher,
) {
    val ideas: OpeningIdeas? get() = null
    fun start() {}
}
