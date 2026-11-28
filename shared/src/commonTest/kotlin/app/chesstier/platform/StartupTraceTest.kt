package app.chesstier.platform

import kotlin.test.Test
import kotlin.test.assertEquals

class StartupTraceTest {
    @Test fun marksCarryTimeThreadAndAreLogged() {
        var now = 0L
        val lines = mutableListOf<String>()
        val trace = StartupTrace({ now }, { "main" }, lines::add)
        now = 120; trace.mark("a")
        now = 300; val r = trace.span("b") { now = 450; 7 }
        assertEquals(7, r)
        assertEquals(listOf("a", "b:start", "b:end"), trace.snapshot().map { it.label })
        assertEquals("Startup a +120 ms (main)", lines.first())
        assertEquals(450, trace.snapshot().last().atMs)
    }
}
