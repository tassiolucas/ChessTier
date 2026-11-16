package app.chesstier.lessons

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

class IntroVideoAssetTest {
    private val video = File("../composeApp/src/commonMain/composeResources/files/sarah_intro.mp4")

    @Test
    fun sarahVideoIsBundledAndWithinTheApkBudget() {
        assertTrue(video.isFile, "missing ${video.path}")
        assertTrue(video.length() <= 8L * 1024 * 1024, "video is ${video.length()} bytes, budget is 8 MB")
    }
}
