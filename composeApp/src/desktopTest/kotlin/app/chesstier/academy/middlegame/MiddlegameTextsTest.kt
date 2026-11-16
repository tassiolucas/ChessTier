package app.chesstier.academy.middlegame

import app.chesstier.resources.Res
import app.chesstier.resources.academy_middlegame_title
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.getString
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Every lesson shows its title, intro, 3 options and explanation in pt-BR (#306). */
class MiddlegameTextsTest {
    @Test
    fun everyLessonHasCompleteTexts() = runBlocking {
        MiddlegameCatalog.lessons.forEach { l ->
            val t = assertNotNull(MiddlegameTexts.of(l.id), "texts for ${l.id}")
            assertEquals(3, t.options.size, "${l.id}: three options")
            (listOf(t.title, t.intro, t.explanation) + t.options).forEach {
                assertTrue(getString(it).isNotBlank(), "${l.id}: blank text")
            }
        }
    }

    @Test
    fun areaTitleIsPortuguese() = runBlocking {
        assertEquals("Meio de jogo", getString(Res.string.academy_middlegame_title))
    }
}
