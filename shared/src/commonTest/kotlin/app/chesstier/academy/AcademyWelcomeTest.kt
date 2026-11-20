package app.chesstier.academy

import app.chesstier.data.InMemoryKeyValueStore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AcademyWelcomeTest {
    @Test fun opensOnFirstEntryWithCheckboxOff() {
        assertEquals(AcademyWelcomeUi(visible = true, dontShowAgain = false), AcademyWelcome(InMemoryKeyValueStore()).onEntry())
    }

    @Test fun doesNotReopenWithinTheSameRunEvenWithoutTheCheckbox() {
        val w = AcademyWelcome(InMemoryKeyValueStore())
        w.onConfirm(w.onEntry())
        assertFalse(w.onEntry().visible)
    }

    @Test fun reopensNextRunUntilTheCheckboxIsTicked() {
        val kv = InMemoryKeyValueStore()
        val first = AcademyWelcome(kv)
        first.onConfirm(first.onEntry())
        assertTrue(AcademyWelcome(kv).onEntry().visible)
    }

    @Test fun dontShowAgainIsPersistedAcrossRuns() {
        val kv = InMemoryKeyValueStore()
        val first = AcademyWelcome(kv)
        val closed = first.onConfirm(first.onToggle(first.onEntry()))
        assertFalse(closed.visible)
        val next = AcademyWelcome(kv)
        assertTrue(next.suppressed)
        assertFalse(next.onEntry().visible)
    }

    @Test fun helpReopensEvenWhenSuppressedAndShowsSavedChoice() {
        val kv = InMemoryKeyValueStore()
        val w = AcademyWelcome(kv)
        w.onConfirm(w.onToggle(w.onEntry()))
        assertEquals(AcademyWelcomeUi(visible = true, dontShowAgain = true), AcademyWelcome(kv).onHelp())
    }

    @Test fun untickingFromHelpReenablesAutomaticOpening() {
        val kv = InMemoryKeyValueStore()
        val w = AcademyWelcome(kv)
        w.onConfirm(w.onToggle(w.onEntry()))
        val again = AcademyWelcome(kv)
        again.onConfirm(again.onToggle(again.onHelp()))
        assertTrue(AcademyWelcome(kv).onEntry().visible)
    }
}
