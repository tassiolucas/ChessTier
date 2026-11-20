package app.chesstier.ui.match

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
        val poses = listOf("idle", "thinking", "profile", "full_body", "bust")
        for (pose in poses) {
            val file = listOf("webp", "png").map { File(dir, "sarah_$pose.$it") }.firstOrNull { it.exists() } ?: File(dir, "sarah_$pose.webp")
            assertTrue(file.exists(), "missing ${file.path}")
            assertTrue(file.length() <= 300 * 1024, "${file.name} is ${file.length() / 1024} KB")
        }
        assertEquals(poses.size, dir.listFiles { f -> f.name.startsWith("sarah_") }!!.size)
    }
}
