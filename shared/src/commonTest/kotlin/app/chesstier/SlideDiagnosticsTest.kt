package app.chesstier

import app.chesstier.game.SlideDiagnostics
import kotlin.test.Test
import kotlin.test.assertEquals

/** AC-ANI-01 (#923, #924): the iOS log carries the effective slideMs and reduce motion for the device test. */
class SlideDiagnosticsTest {
    @Test
    fun startLineCarriesEffectiveSlideMsAndReduceMotion() = assertEquals(
        "slide-start slideMs=260 reduceMotionSystem=true reduceMotionApp=false pieces=1",
        SlideDiagnostics.startLine(260, reduceMotionSystem = true, reduceMotionApp = false, pieces = 1),
    )

    @Test
    fun endLineCarriesElapsedAndFrames() = assertEquals(
        "slide slideMs=260 reduceMotionSystem=false reduceMotionApp=false pieces=2 elapsedMs=270 frames=16 verdict=OK",
        SlideDiagnostics.line(260, false, false, 2, 270, 16),
    )

    @Test
    fun tagIsChessTierIos() = assertEquals("ChessTier/iOS", SlideDiagnostics.TAG)

    @Test
    fun verdictTellsSmoothFromFewFramesFromStoppedClock() {
        assertEquals("OK", SlideDiagnostics.verdict(260, 270, 16))
        // 6 fps in a 260 ms slide: the clock ran but too slow to be seen as a glide (Debug build, slow draw).
        assertEquals("SLOW_FRAMES", SlideDiagnostics.verdict(260, 270, 2))
        // No frame and the animation ended long before slideMs: the frame clock did not drive the tween.
        assertEquals("NO_CLOCK", SlideDiagnostics.verdict(260, 3, 0))
        assertEquals("NO_CLOCK", SlideDiagnostics.verdict(260, 40, 1))
    }
}
