package app.chesstier.journey

import app.chesstier.data.PlayerProfile
import app.chesstier.dev.released
import app.chesstier.home.BadgeSlot
import app.chesstier.home.HomeUiState
import kotlin.test.Test
import kotlin.test.assertEquals

class InsigniaArtTest {
    @Test fun sarahHasSmallAndRewardArt() {
        assertEquals("badge_sarah_small", InsigniaArt.smallKey("sarah"))
        assertEquals("badge_sarah_reward", InsigniaArt.rewardKey("sarah"))
    }

    /** #583: a insígnia do caranguejo-arqueiro do Raffi. */
    @Test fun raffiHasSmallAndRewardArt() {
        assertEquals("badge_raffi_small", InsigniaArt.smallKey("raffi"))
        assertEquals("badge_raffi_reward", InsigniaArt.rewardKey("raffi"))
    }

    /** #583: the keys follow the file-name convention for every tutor; whether the file exists is the UI's lookup (TutorArtTest). */
    @Test fun keysFollowTheFileNameConventionForEveryTutor() {
        for (o in Roster.all) {
            assertEquals("badge_${o.id}_small", InsigniaArt.smallKey(o.id))
            assertEquals("badge_${o.id}_reward", InsigniaArt.rewardKey(o.id))
        }
    }

    private fun sarahSlot(journey: JourneyProgress) =
        HomeUiState.from(PlayerProfile(), journey, null).badges.first()

    @Test fun devModeShowsSarahInsigniaEarnedWithoutTouchingRealProgress() {
        val real = JourneyProgress()
        assertEquals(BadgeSlot.Earned("sarah"), sarahSlot(real.released(devMode = true)))
        assertEquals(BadgeSlot.InPlay, sarahSlot(real.released(devMode = false)))
        assertEquals(JourneyProgress(), real)
    }
}
