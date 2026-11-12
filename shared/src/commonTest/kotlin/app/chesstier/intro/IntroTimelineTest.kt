package app.chesstier.intro

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class IntroTimelineTest {
    private val timeline = IntroTimeline()

    @Test
    fun atZeroNothingHasHappened() {
        val s = timeline.stateAt(0)
        assertEquals(0f, s.scene)
        assertEquals(0f, s.character)
        assertEquals(0f, s.plateDrop)
        assertEquals(0f, s.bubble)
        assertEquals(0f, s.choices)
        assertFalse(s.isFinal)
    }

    @Test
    fun sceneIsInAndCharacterStartsAt600() {
        val s = timeline.stateAt(IntroMarker.CharacterArrives.atMs)
        assertEquals(1f, s.scene)
        assertEquals(0f, s.character)
        assertTrue(timeline.stateAt(700).character > 0f)
    }

    @Test
    fun plateSlamsAt1400AndShakesAfterwards() {
        assertEquals(1f, timeline.stateAt(1400).character)
        assertEquals(0f, timeline.stateAt(1400).plateDrop)
        assertTrue(timeline.stateAt(1500).plateDrop in 0.01f..0.99f)
        assertEquals(1f, timeline.stateAt(1600).plateDrop)
        assertTrue(timeline.stateAt(1700).plateShake != 0f)
        assertEquals(0f, timeline.stateAt(2000).plateShake)
    }

    @Test
    fun bubbleTypesFrom2000To3400() {
        assertEquals(0f, timeline.stateAt(2000).bubble)
        assertEquals(0.5f, timeline.stateAt(2700).bubble, 0.001f)
        assertEquals(1f, timeline.stateAt(3400).bubble)
    }

    @Test
    fun choicesRiseAt3400AndTheClipEndsAt4000() {
        assertEquals(0f, timeline.stateAt(3399).choices)
        assertTrue(timeline.stateAt(3600).choices > 0f)
        assertTrue(timeline.stateAt(4000).isFinal)
        assertEquals(IntroState.Final, timeline.stateAt(9000))
    }

    @Test
    fun skippingAtAnyInstantLandsOnTheFinalFrame() {
        for (t in 0L..4000L step 100) assertEquals(IntroState.Final, timeline.stateAt(t, skipped = true), "t=$t")
    }

    @Test
    fun rematchIsAlwaysTheFinalFrame() {
        assertEquals(IntroState.Final, IntroTimeline(rematch = true).stateAt(0))
    }

    @Test
    fun negativeElapsedIsTreatedAsStart() {
        assertEquals(timeline.stateAt(0), timeline.stateAt(-50))
    }

    @Test
    fun progressNeverGoesBackwards() {
        var last = timeline.stateAt(0)
        for (t in 1L..4000L step 10) {
            val s = timeline.stateAt(t)
            assertTrue(s.scene >= last.scene && s.character >= last.character && s.bubble >= last.bubble && s.choices >= last.choices, "t=$t")
            last = s
        }
    }
}
