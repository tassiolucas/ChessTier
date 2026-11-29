package app.chesstier.ui.match

import app.chesstier.coach.reaction.Expression
import app.chesstier.match.MatchPose
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MatchPortraitsTest {
    @Test
    fun sarahHasADistinctPortraitForEachPose() {
        val idle = assertNotNull(matchPortrait("Sarah", MatchPose.Idle), "no idle portrait for Sarah")
        val thinking = assertNotNull(matchPortrait("Sarah", MatchPose.Thinking), "no thinking portrait for Sarah")
        assertNotEquals(idle, thinking)
    }

    /** #622: the ten faces, one image each, none repeated; the pose only picks the default face. */
    @Test
    fun sarahHasADistinctFaceForEachExpression() {
        val faces = Expression.entries.map { sarahFace(it) }
        assertEquals(10, faces.toSet().size)
        assertEquals(sarahFace(Expression.NEUTRAL), matchPortrait("Sarah", MatchPose.Idle))
        assertEquals(sarahFace(Expression.THINKING), matchPortrait("Sarah", MatchPose.Thinking))
        assertEquals(sarahFace(Expression.ANGRY), matchPortrait("Sarah", MatchPose.Thinking, Expression.ANGRY))
    }

    @Test
    fun tutorsWithoutFacesKeepThePlaceholderEvenWithAnExpression() {
        assertNull(matchPortrait("Raffi", MatchPose.Idle, Expression.CELEBRATING))
    }

    /** #622, #644: the ten HD WebP faces (about 75 KB each, 745 KB in all) stay within 800 KB (the #622 budget of 640 KB was for the 128×193 PNGs). */
    @Test
    fun theTenFacesFitTheSizeBudget() {
        val dir = File("src/commonMain/composeResources/drawable")
        val total = Expression.entries.sumOf { File(dir, "sarah_${it.id}.webp").also { f -> assertTrue(f.exists(), "missing ${f.name}") }.length() }
        assertTrue(total <= 800 * 1024, "faces weigh ${total / 1024} KB")
    }

    @Test
    fun sarahHasABustForTheLessonMatchAndOthersDoNot() {
        assertNotNull(lessonBust("Sarah"), "no bust for Sarah")
        assertNull(lessonBust("Raffi"))
    }

    @Test
    fun opponentsWithoutArtKeepThePlaceholder() {
        assertNull(matchPortrait("Raffi", MatchPose.Idle))
        assertNull(matchPortrait("Raffi", MatchPose.Thinking))
    }

    /** Issue #243: each pose at most 300 KB (the drawable folder is the app's resource set). */
    @Test
    fun everySarahPoseFitsTheSizeBudget() {
        val dir = File("src/commonMain/composeResources/drawable")
        val poses = listOf("profile", "full_body", "bust", "bust_hd") // bust_hd: Tela das Interações (AC-VID-05, #511)
        for (pose in poses) {
            val file = listOf("webp", "png").map { File(dir, "sarah_$pose.$it") }.firstOrNull { it.exists() } ?: File(dir, "sarah_$pose.webp")
            assertTrue(file.exists(), "missing ${file.path}")
            assertTrue(file.length() <= 300 * 1024, "${file.name} is ${file.length() / 1024} KB")
        }
        // the ten faces (#622) plus these poses
        assertEquals(poses.size + Expression.entries.size, dir.listFiles { f -> f.name.startsWith("sarah_") }!!.size)
    }
}
