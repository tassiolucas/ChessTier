package app.chesstier.badge

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.runComposeUiTest
import app.chesstier.journey.Conquest
import app.chesstier.journey.FloorProgress
import app.chesstier.journey.JourneyProgress
import app.chesstier.journey.Roster
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.badge.BadgeEarnedScreen
import app.chesstier.ui.badge.CollectibleDetail
import kotlin.test.Test
import kotlin.test.assertNotNull

/**
 * AC-AUL-39 (#170, QA do emulador em 4321930b): as telas da Insígnia dizem "entregue por <tutor>" e mostram o retrato dele
 * (a arte quando existe; senão o retrato padrão), nunca só o nome.
 */
@OptIn(ExperimentalTestApi::class)
class InsigniaTutorPortraitTest {
    private val journey = JourneyProgress(
        listOf(FloorProgress.Won, FloorProgress.Won) + List(Roster.FLOORS - 2) { FloorProgress.Locked },
        mapOf("sarah" to Conquest("2026-11-16T10:00:00Z", 1180), "raffi" to Conquest("2026-11-20T10:00:00Z", 1250)),
    )

    @Test fun ac_aul_39_insigniaDetailShowsTheTutorPortrait() = runComposeUiTest {
        for (id in listOf("sarah", "raffi")) {
            val item = collectibles(journey).first { it.opponentId == id }
            setContent { ChessTierTheme(night = false) { PaperBackground { CollectibleDetail(item, 12, onBack = {}) } } }
            onNodeWithTag("tutor-portrait-$id").assertExists()
        }
    }

    @Test fun ac_aul_39_badgeEarnedShowsTheTutorPortrait() = runComposeUiTest {
        val floorOne = JourneyProgress(listOf(FloorProgress.ChallengeOpen(4)) + List(Roster.FLOORS - 1) { FloorProgress.Locked })
        val state = assertNotNull(resolveChallenge(floorOne, 1, 1.0, 512)?.badge)
        setContent { ChessTierTheme(night = false) { PaperBackground { BadgeEarnedScreen(state, onContinue = {}) } } }
        onNodeWithTag("tutor-portrait-sarah").assertExists()
    }
}
