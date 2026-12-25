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
    private fun sarahFace(e: Expression) = assertNotNull(matchPortrait("Sarah", MatchPose.Idle, e))
    private fun raffiFace(e: Expression) = assertNotNull(matchPortrait("Raffi", MatchPose.Idle, e))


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
        assertNull(matchPortrait("Carol", MatchPose.Idle, Expression.CELEBRATING))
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
        assertNull(lessonBust("Carol"))
    }

    @Test
    fun opponentsWithoutArtKeepThePlaceholder() {
        assertNull(matchPortrait("Carol", MatchPose.Idle))
        assertNull(matchPortrait("Carol", MatchPose.Thinking))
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

    /** AC-AUL-23 (o tutor do andar aparece nas lições), #583: o Raffi tem as mesmas dez faces e o mesmo busto da Sarah, nenhuma repetida. */
    @Test
    fun raffiHasADistinctFaceForEachExpressionAndABust() {
        val faces = Expression.entries.map { assertNotNull(raffiFace(it)) }
        assertEquals(10, faces.toSet().size)
        assertEquals(raffiFace(Expression.NEUTRAL), matchPortrait("Raffi", MatchPose.Idle))
        assertEquals(raffiFace(Expression.THINKING), matchPortrait("Raffi", MatchPose.Thinking))
        assertEquals(raffiFace(Expression.ANGRY), matchPortrait("Raffi", MatchPose.Thinking, Expression.ANGRY))
        assertNotNull(lessonBust("Raffi"), "no bust for Raffi")
        assertNotEquals(sarahFace(Expression.NEUTRAL), matchPortrait("Raffi", MatchPose.Idle))
    }

    /** #583: o conjunto do Raffi espelha o da Sarah (mesmos nomes), em WebP, com o mesmo teto de peso. */
    @Test
    fun raffiSetMirrorsSarahsNamesAndBudget() {
        val dir = File("src/commonMain/composeResources/drawable")
        fun names(prefix: String) = dir.listFiles { f -> f.name.startsWith(prefix) }!!.map { it.name.removePrefix(prefix) }.toSet()
        assertEquals(names("sarah_").map { it.substringBefore('.') }.toSet(), names("raffi_").map { it.substringBefore('.') }.toSet())
        assertTrue(names("raffi_").all { it.endsWith(".webp") }, "Raffi art must be WebP")
        val total = Expression.entries.sumOf { File(dir, "raffi_${it.id}.webp").length() }
        // AC-AUL-53: the official set (final art, not re-encoded) weighs 838 KB in the ten faces; the old ceiling was 800 KB.
        assertTrue(total <= 900 * 1024, "faces weigh ${total / 1024} KB")
        for (pose in listOf("profile", "full_body", "bust", "bust_hd")) assertTrue(File(dir, "raffi_$pose.webp").length() <= 300 * 1024, pose)
    }
}
