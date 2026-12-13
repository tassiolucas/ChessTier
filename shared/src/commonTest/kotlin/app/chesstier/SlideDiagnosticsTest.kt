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
        "slide slideMs=260 reduceMotionSystem=false reduceMotionApp=false pieces=2 elapsedMs=270 frames=16",
        SlideDiagnostics.line(260, false, false, 2, 270, 16),
    )

    @Test
    fun tagIsChessTierIos() = assertEquals("ChessTier/iOS", SlideDiagnostics.TAG)
}
