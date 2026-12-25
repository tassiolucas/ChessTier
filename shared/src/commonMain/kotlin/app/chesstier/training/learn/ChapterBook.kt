package app.chesstier.training.learn

import app.chesstier.data.KeyValueStore
import app.chesstier.stars.StarBook
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Melhores estrelas por capítulo de cada abertura (AC-ACA-23), guardadas no armazenamento local do progresso.
 * Refazer nunca baixa a nota; [record] devolve só as estrelas a mais, que é o que rende XP.
 */
class ChapterBook(private val store: KeyValueStore) {
    private val _book = MutableStateFlow(StarBook.restore(store.getString(KEY)))

    /** O livro atual, para a tela se redesenhar quando uma nota sobe. */
    val book: StateFlow<StarBook> = _book

    fun stars(packId: String, chapter: Int): Int = _book.value.of(packId, chapter)

    /** Estrelas de cada um dos [count] capítulos, na ordem (0 = ainda não feito). */
    fun starsOf(packId: String, count: Int): List<Int> = (1..count).map { stars(packId, it) }

    fun medal(packId: String, count: Int): Medal? = ChapterMastery.of(starsOf(packId, count))

    fun record(packId: String, chapter: Int, stars: Int): Int {
        val before = stars(packId, chapter)
        val next = _book.value.record(packId, chapter, stars.coerceIn(1, 3))
        if (next === _book.value) return 0
        _book.value = next
        runCatching { store.putString(KEY, StarBook.encode(next)) }
        return (stars.coerceIn(1, 3) - before).coerceAtLeast(0)
    }

    private companion object { const val KEY = "academy-chapter-stars.v1" }
}
