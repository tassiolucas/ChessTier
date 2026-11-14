package app.chesstier.lesson

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class LessonParserTest {
    private val forkFen = "r3k3/8/8/8/4N3/8/8/4K3 w - - 0 1"

    private fun lesson(id: String = "tatica-garfo", steps: String) =
        """{"id":"$id","title":"Garfo","steps":[$steps]}"""

    private val explain = """{"type":"explain","text":"Um garfo ataca duas peças."}"""
    private val ask = """{"type":"ask","fen":"$forkFen","prompt":"Ataque as duas torres.","expected":["e4c5"],"hints":["Olhe o cavalo."],"feedback":"Isso!"}"""

    private fun invalid(json: String): String = assertIs<LessonParse.Invalid>(LessonParser.parse(json)).reason

    @Test fun `parses a well formed lesson with every step type`() {
        val json = lesson(steps = listOf(
            explain,
            """{"type":"show","fen":"$forkFen","text":"Veja.","arrows":["e4c5"]}""",
            ask,
            """{"type":"practice","theme":"fork","count":4}""",
        ).joinToString(","))
        val parsed = assertIs<LessonParse.Valid>(LessonParser.parse(json)).lesson
        assertEquals("tatica-garfo", parsed.id)
        assertEquals(listOf("Explain", "Show", "Ask", "Practice"), parsed.steps.map { it::class.simpleName })
    }

    @Test fun `rejects text that is not json`() {
        assertTrue(invalid("not json").isNotBlank())
    }

    @Test fun `rejects a lesson that presents no knowledge node`() {
        assertTrue("id" in invalid(lesson(id = "aula-inventada", steps = explain)))
    }

    @Test fun `rejects a lesson without steps`() {
        assertTrue("steps" in invalid(lesson(steps = "")))
    }

    @Test fun `rejects an unknown step type`() {
        assertTrue("type" in invalid(lesson(steps = """{"type":"dance"}""")))
    }

    @Test fun `rejects an explain step with blank text`() {
        assertTrue("text" in invalid(lesson(steps = """{"type":"explain","text":" "}""")))
    }

    @Test fun `rejects an ask with an illegal expected move`() {
        val bad = ask.replace("e4c5", "e4e8")
        assertTrue("expected" in invalid(lesson(steps = bad)))
    }

    @Test fun `rejects an ask without hints`() {
        val bad = ask.replace("""["Olhe o cavalo."]""", "[]")
        assertTrue("hints" in invalid(lesson(steps = bad)))
    }

    @Test fun `rejects an invalid fen`() {
        val bad = ask.replace(forkFen, "garbage")
        assertTrue("fen" in invalid(lesson(steps = bad)))
    }

    @Test fun `rejects an arrow that is not a move`() {
        val bad = """{"type":"show","fen":"$forkFen","text":"Veja.","arrows":["zz"]}"""
        assertTrue("arrow" in invalid(lesson(steps = bad)))
    }

    @Test fun `rejects a practice step with a count outside 3 to 5`() {
        assertTrue("count" in invalid(lesson(steps = """{"type":"practice","theme":"fork","count":9}""")))
    }

    @Test fun `rejects a practice step that is not last`() {
        assertTrue("practice" in invalid(lesson(steps = """{"type":"practice","theme":"fork","count":4},$explain""")))
    }
}
