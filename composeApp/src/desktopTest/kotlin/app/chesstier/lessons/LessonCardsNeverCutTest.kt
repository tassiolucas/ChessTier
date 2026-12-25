package app.chesstier.lessons

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.chesstier.gate.LayoutChecks
import app.chesstier.journey.Roster
import app.chesstier.runScreenTest
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.lessons.LessonRow
import app.chesstier.ui.lessons.LessonRowKind
import app.chesstier.ui.lessons.LessonRowState
import app.chesstier.ui.lessons.lessonKindLabel
import app.chesstier.ui.lessons.stopSubtitle
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image

/**
 * AC-AUL-52: no hint line (150: lessons of floors 3 to 12) and no title of the lesson list is ever cut or ellipsized in the card:
 * the card grows with the text. Walks every lesson of floors 3 to 12 in the three row states, on a small phone, in portrait and
 * landscape, at font 1.0 and 1.3, with the same measure of the print gate ([LayoutChecks.cutTexts]).
 */
@OptIn(ExperimentalTestApi::class)
class LessonCardsNeverCutTest {
    private class Case(val slug: String, val w: Int, val h: Int, val font: Float)

    private val cases = listOf(
        Case("pequeno-retrato-fonte10", 320, 568, 1f), Case("pequeno-retrato-fonte13", 320, 568, 1.3f),
        Case("pequeno-paisagem-fonte10", 568, 320, 1f), Case("pequeno-paisagem-fonte13", 568, 320, 1.3f),
    )
    private val trails = TutorLessons.all.filter { (Roster.byId(it.tutorId)?.floor ?: 0) >= 3 }

    /** The three states of a row; Current is the narrowest (the "Jogar" button sits beside the text). */
    private val states = listOf(LessonRowState.Current, LessonRowState.Done, LessonRowState.Locked)

    private fun cutProblems(case: Case, only: List<Pair<TutorLessons, Lesson>>, shot: File? = null): List<String> {
        var found = emptyList<String>()
        runScreenTest {
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f, case.font)) {
                    ChessTierTheme(night = false) {
                        PaperBackground {
                            Box(Modifier.wrapContentSize(androidx.compose.ui.Alignment.TopStart, unbounded = true).requiredWidth(case.w.dp).testTag("frame")) {
                                // The list column of the real screen: 16dp on the left, 21dp on the right, 12dp between cards.
                                Column(Modifier.padding(start = 16.dp, end = 21.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    for ((trail, stop) in only) for (state in states) {
                                        LessonRow(
                                            number = stop.number, title = stop.name, subtitle = stopSubtitle(trail, stop),
                                            level = stop.level, state = state,
                                            kind = if (stop.kind is LessonFormat.Puzzles) LessonRowKind.Puzzle else LessonRowKind.Game,
                                            playLabel = "Jogar", onClick = {},
                                            kindLabel = lessonKindLabel(stop, state == LessonRowState.Done),
                                            stars = if (state == LessonRowState.Done) 3 else null,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            val frame = onNodeWithTag("frame").fetchSemanticsNode().boundsInRoot
            val nodes: List<SemanticsNode> = onAllNodes(SemanticsMatcher("any") { true }, useUnmergedTree = true).fetchSemanticsNodes()
            found = LayoutChecks.cutTexts(nodes, Rect(frame.left, frame.top, frame.right, frame.bottom), modal = true)
            if (shot != null) {
                val bytes = Image.makeFromBitmap(onNodeWithTag("frame").captureToImage().asSkiaBitmap()).encodeToData(EncodedImageFormat.PNG)!!.bytes
                shot.parentFile.mkdirs(); shot.writeBytes(bytes)
            }
        }
        return found
    }

    @Test fun `AC-AUL-52 the 150 hints and the titles of floors 3 to 12 are never cut, with ellipsis or broken in a small phone`() {
        assertEquals(150, trails.sumOf { it.lessons.size }, "floors 3 to 12: 10 tutors x 15 lessons")
        val problems = cases.flatMap { case ->
            trails.flatMap { trail -> cutProblems(case, trail.lessons.map { trail to it }).map { "${case.slug} ${trail.tutorId}: $it" } }
        }
        File("build/lesson-cuts.txt").writeText(problems.joinToString("\n"))
        assertTrue(problems.isEmpty(), "${problems.size} texts cut:\n" + problems.take(40).joinToString("\n"))
    }

    /** The text node whose text is [text] (unmerged tree), with its layout. */
    private fun androidx.compose.ui.test.ComposeUiTest.textNode(text: String): Pair<SemanticsNode, androidx.compose.ui.text.TextLayoutResult> {
        val node = onAllNodes(SemanticsMatcher("text=$text") { n ->
            n.config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.Text)?.joinToString("") { it.text } == text
        }, useUnmergedTree = true).fetchSemanticsNodes().first()
        val out = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
        node.config[androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult].action?.invoke(out)
        return node to out.first()
    }

    /**
     * AC-AUL-52 (formatting): when a text of the card breaks, its lines sit at the design system spacing (1,3 x the size for the
     * Newsreader text, 1,25 x for the Archivo Narrow label) and the label never runs into the title. Before, the texts inherited the
     * 26 sp line of the base style: 12 sp lines 26 px apart and glued to the title.
     */
    @Test fun `AC-AUL-52 broken lines of the card follow the design system line height and the label stays clear of the title`() {
        val trail = trails.first { it.tutorId == "vitor" }
        val stop = trail.lessons.first { it.number == 14 }
        val problems = mutableListOf<String>()
        var broke = 0
        for (case in cases) for (state in listOf(LessonRowState.Done, LessonRowState.Locked)) runScreenTest {
            lateinit var hint: String
            lateinit var label: String
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f, case.font)) {
                    ChessTierTheme(night = false) { PaperBackground {
                        hint = stopSubtitle(trail, stop); label = lessonKindLabel(stop, state == LessonRowState.Done)
                        Box(Modifier.wrapContentSize(androidx.compose.ui.Alignment.TopStart, unbounded = true).requiredWidth(case.w.dp)) {
                            Column(Modifier.padding(start = 16.dp, end = 21.dp)) {
                                LessonRow(
                                    number = stop.number, title = stop.name, subtitle = hint, level = stop.level, state = state,
                                    kind = LessonRowKind.Game, playLabel = "Jogar", onClick = {}, kindLabel = label,
                                    stars = if (state == LessonRowState.Done) 3 else null,
                                )
                            }
                        }
                    } }
                }
            }
            fun pitch(t: androidx.compose.ui.text.TextLayoutResult) = t.getLineBottom(1) - t.getLineTop(1)
            val (hintNode, hintLayout) = textNode(hint)
            val (labelNode, labelLayout) = textNode(label)
            val (titleNode, titleLayout) = textNode(stop.name)
            val tag = "${case.slug} $state"
            if (hintLayout.lineCount >= 2) broke++
            if (hintLayout.lineCount >= 2 && kotlin.math.abs(pitch(hintLayout) - 12f * 1.3f * case.font) > 1f) problems += "$tag: hint lines ${pitch(hintLayout)} px apart, expected ${12f * 1.3f * case.font}"
            if (titleLayout.lineCount >= 2 && kotlin.math.abs(pitch(titleLayout) - 16f * 1.3f * case.font) > 1.5f) problems += "$tag: title lines ${pitch(titleLayout)} px apart, expected ${16f * 1.3f * case.font}"
            if (labelLayout.lineCount >= 2 && kotlin.math.abs(pitch(labelLayout) - 11f * 1.25f * case.font) > 1f) problems += "$tag: label lines ${pitch(labelLayout)} px apart, expected ${11f * 1.25f * case.font}"
            val gap = titleNode.boundsInRoot.top - labelNode.boundsInRoot.bottom
            if (gap < 0f) problems += "$tag: the label runs into the title ($gap px)"
            if (hintNode.boundsInRoot.top < titleNode.boundsInRoot.bottom - 1f) problems += "$tag: the hint runs into the title"
        }
        assertTrue(broke >= 4, "the hint must break in some cases or the test measures nothing ($broke)")
        assertTrue(problems.isEmpty(), problems.joinToString("\n"))
    }

    /** Evidence (docs/screenshots): the longest hint of the 150 in the four cases. Writes only when LESSONS_SHOTS=<dir> is given. */
    @Test fun `AC-AUL-52 print of the longest hint in the four cases`() {
        val dir = System.getenv("LESSONS_SHOTS") ?: return
        val worst = trails.flatMap { t -> t.lessons.map { t to it } }
        var longest: Pair<TutorLessons, Lesson>? = null
        var longestLen = -1
        runScreenTest { setContent { for (p in worst) { val len = stopSubtitle(p.first, p.second).length; if (len > longestLen) { longestLen = len; longest = p } } } }
        val pick = checkNotNull(longest)
        println("LONGEST ${pick.first.tutorId} #${pick.second.number} (${longestLen} chars)")
        for (case in cases) {
            val problems = cutProblems(case, listOf(pick), File(dir, "pior-dica-${case.slug}.png"))
            assertTrue(problems.isEmpty(), "${case.slug}: $problems")
        }
    }
}
