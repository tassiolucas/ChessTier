package app.chesstier.academy.mastery

import app.chesstier.data.KeyValueStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** The [MasteryBook] on the device, next to the rest of the Academy progress; the single writer of the book. */
class MasteryStore(private val store: KeyValueStore) {
    private val _book = MutableStateFlow(MasteryBook.restore(store.getString(KEY)))
    val book: StateFlow<MasteryBook> = _book

    fun record(track: String, id: String, result: TrainingResult, day: Long): MasteryUpdate {
        val (next, update) = _book.value.record(track, id, result, day)
        _book.value = next
        runCatching { store.putString(KEY, MasteryBook.encode(next)) }
        return update
    }

    private companion object { const val KEY = "academy-mastery.v1" }
}
