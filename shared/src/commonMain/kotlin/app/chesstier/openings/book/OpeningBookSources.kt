package app.chesstier.openings.book

import app.chesstier.platform.logError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Finds the book: [readers] are tried in order (the downloaded `openings/book` first, the copy embedded in the app last);
 * the first one that reads and parses wins, a missing, failing or garbled one is skipped. Loaded once; null = no book at all.
 */
class OpeningBookSources(private val readers: List<suspend () -> String?>) {
    private val lock = Mutex()
    private var loaded = false
    private var built: OpeningBookTree.Built? = null

    suspend fun load(): OpeningBookTree.Built? = lock.withLock {
        if (!loaded) { built = firstBook(); loaded = true }
        built
    }

    private suspend fun firstBook(): OpeningBookTree.Built? {
        for (read in readers) {
            val lines = try {
                read()?.let(BookFile::parse)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logError("Opening book source unavailable", e)
                null
            }
            if (lines != null && lines.isNotEmpty()) return OpeningBookTree.build(lines)
        }
        return null
    }
}
