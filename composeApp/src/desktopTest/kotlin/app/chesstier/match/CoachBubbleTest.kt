package app.chesstier.match

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerButtons
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.chesstier.coach.writer.parseTermMarks
import app.chesstier.resources.Res
import app.chesstier.resources.allStringResources
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.kit.TypingSpeechBubble
import app.chesstier.ui.kit.visibleTermSpans
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import org.jetbrains.skia.EncodedImageFormat

/** The match bubble keeps the coach's glossary terms clickable and hands a tap on a finished bubble to the history. */
@OptIn(org.jetbrains.compose.resources.ExperimentalResourceApi::class)
class CoachBubbleTest {
    private val density = 2.5f
    private val width = (392 * density).toInt()
    private val height = (200 * density).toInt()
    private var clock = 2_000_000_000L
    private val text = "Cuide do [[centro]] agora."

    @Test
    fun onlyTheTypedPartOfATermIsMarked() {
        val parsed = parseTermMarks(text)
        val start = parsed.plain.indexOf("centro")
        assertTrue(visibleTermSpans(parsed, start).isEmpty())
        assertEquals(2, visibleTermSpans(parsed, start + 2).single().let { it.end - it.start })
        assertEquals("centro", visibleTermSpans(parsed, parsed.plain.length).single().term)
    }

    private fun scene(onTerm: (String) -> Unit, onFinished: () -> Unit) = ImageComposeScene(width, height, Density(density), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
        ChessTierTheme(night = false) {
            PaperBackground {
                Box(Modifier.fillMaxWidth().padding(16.dp)) {
                    TypingSpeechBubble(listOf(text), onTermClick = onTerm, onFinishedTap = onFinished)
                }
            }
        }
    }

    private fun settle(scene: ImageComposeScene) {
        for (frame in 1..30) {
            Thread.sleep(40)
            scene.render(frame * 40_000_000L).close()
        }
    }

    private fun tap(scene: ImageComposeScene, xDp: Float, yDp: Float) {
        val p = Offset(xDp * density, yDp * density)
        clock += 100_000_000L
        scene.sendPointerEvent(PointerEventType.Move, p)
        scene.render(clock).close()
        scene.sendPointerEvent(PointerEventType.Press, p, buttons = PointerButtons(isPrimaryPressed = true))
        clock += 100_000_000L
        scene.render(clock).close()
        scene.sendPointerEvent(PointerEventType.Release, p)
        clock += 100_000_000L
        scene.render(clock).close()
    }

    @Test
    fun tappingTheFinishedBubbleOpensTheHistoryWithoutFiringATerm() {
        val terms = mutableListOf<String>()
        var finished = 0
        val scene = scene({ terms += it }, { finished++ })
        try {
            scene.render(0).close()
            settle(scene)
            tap(scene, 355f, 40f)
            assertEquals(1, finished)
            assertTrue(terms.isEmpty())
            val image = scene.render(2_100_000_000L)
            File("build/screenshots").apply { mkdirs() }.resolve("match-bubble-term.png")
                .writeBytes((image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes)
            image.close()
        } finally {
            scene.close()
        }
    }

    @Test
    fun menuAndCoachStringsExist() {
        listOf(
            "match_menu_lessons", "match_menu_coach_lines", "match_coach_history_title", "match_menu_new_game",
            "match_menu_tab_game", "match_menu_tab_coach", "match_menu_teach_title",
            "match_teach_always", "match_teach_blunders", "match_teach_never",
            "match_review_moment", "match_review_previous", "match_review_next", "match_review_close", "match_review_open",
            "match_tier_up_title", "match_tier_up_body", "match_continue", "match_intro_title", "match_intro_coach_comments",
            "match_intro_menu", "match_intro_good_luck", "match_intro_start", "match_game_over_title",
        ).forEach { assertNotNull(Res.allStringResources[it], "missing string resource $it") }
    }
}
