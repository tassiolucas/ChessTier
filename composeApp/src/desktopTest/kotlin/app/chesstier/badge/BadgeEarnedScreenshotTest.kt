package app.chesstier.badge

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import app.chesstier.journey.FloorProgress
import app.chesstier.journey.JourneyProgress
import app.chesstier.journey.Roster
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.badge.BadgeEarnedScreen
import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import org.jetbrains.skia.EncodedImageFormat

/** Board 2h in day and night, plus the last floor (no next destination). Prints go to build/screenshots and docs. */
class BadgeEarnedScreenshotTest {
    private val out = File("build/screenshots").apply { mkdirs() }
    private val docs = File("../docs/design/redesign-v2/screens").apply { mkdirs() }
    private val density = 2.5f

    private val floorOne = JourneyProgress(listOf(FloorProgress.ChallengeOpen(4)) + List(Roster.FLOORS - 1) { FloorProgress.Locked })
    private val sarah = assertNotNull(resolveChallenge(floorOne, 1, 1.0, 512)?.badge).copy(eloDelta = 48, newElo = 512)
    private val last = assertNotNull(
        resolveChallenge(JourneyProgress(List(Roster.FLOORS - 1) { FloorProgress.Won } + FloorProgress.ChallengeOpen(5)), Roster.FLOORS, 1.0, 2500)?.badge,
    )

    private fun shoot(name: String, state: BadgeEarnedUiState, night: Boolean): ByteArray {
        val scene = ImageComposeScene((412 * density).toInt(), (892 * density).toInt(), Density(density), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            ChessTierTheme(night = night) { PaperBackground { BadgeEarnedScreen(state, onContinue = {}) } }
        }
        var image = scene.render(0)
        for (frame in 1..40) {
            Thread.sleep(40)
            image.close()
            image = scene.render(frame * 40_000_000L)
        }
        val bytes = (image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes
        image.close()
        scene.close()
        File(out, "$name.png").writeBytes(bytes)
        File(docs, "$name.png").writeBytes(bytes)
        return bytes
    }

    @Test
    fun sarahBadgeInDayAndNight() {
        val day = shoot("badge-earned-day", sarah, night = false)
        val night = shoot("badge-earned-night", sarah, night = true)
        assertTrue(day.isNotEmpty())
        assertFalse(day.contentEquals(night))
    }

    @Test
    fun lastFloorRendersWithoutNextDestination() {
        assertTrue(shoot("badge-earned-last-floor", last, night = false).isNotEmpty())
    }

    @Test
    fun placeholderInsigniaRendersForOtherCharacters() {
        val raffi = assertNotNull(
            resolveChallenge(JourneyProgress(listOf(FloorProgress.Won, FloorProgress.ChallengeOpen(4)) + List(10) { FloorProgress.Locked }), 2, 1.0, 600)?.badge,
        )
        assertTrue(shoot("badge-earned-raffi", raffi, night = false).isNotEmpty())
    }
}
