package app.chesstier

import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.game.AnimationSpeed
import app.chesstier.game.AnimationSpeedPreference
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AnimationSpeedTest {
    @Test
    fun fasterSpeedsSlideForLessTime() {
        assertTrue(AnimationSpeed.FAST.slideMs in 1 until AnimationSpeed.NORMAL.slideMs)
        assertTrue(AnimationSpeed.NORMAL.slideMs < AnimationSpeed.SLOW.slideMs)
    }

    @Test
    fun normalKeepsTheCurrentBoardSlide() = assertEquals(260, AnimationSpeed.NORMAL.slideMs)

    @Test
    fun defaultsToNormalWhenNothingWasChosen() =
        assertEquals(AnimationSpeed.NORMAL, AnimationSpeedPreference(InMemoryKeyValueStore()).selected)

    @Test
    fun choiceSurvivesANewPreferenceOverTheSameStore() {
        val store = InMemoryKeyValueStore()
        AnimationSpeedPreference(store).select(AnimationSpeed.FAST)
        assertEquals(AnimationSpeed.FAST, AnimationSpeedPreference(store).selected)
    }

    @Test
    fun unknownSavedValueFallsBackToNormal() {
        val store = InMemoryKeyValueStore().also { it.putString("animation_speed", "warp") }
        assertEquals(AnimationSpeed.NORMAL, AnimationSpeedPreference(store).selected)
    }
}
