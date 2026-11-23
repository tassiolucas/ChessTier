package app.chesstier.navigation

import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.journey.BoardPreference
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class LaunchTargetTest {
    @Test
    fun `home resolves to the default stack`() {
        assertEquals(BackStack(), LaunchTarget.resolve("home"))
    }

    @Test
    fun `lessons opens the Aulas tab`() {
        assertEquals(listOf("lessons-map"), LaunchTarget.resolve("lessons")?.toKeys())
    }

    @Test
    fun `lesson 1 opens Sarah's presentation video over the Aulas tab`() {
        assertEquals(listOf("lessons-map", "intro-video:sarah"), LaunchTarget.resolve("lessons/1")?.toKeys())
    }

    @Test
    fun `free play opens the Jogo livre tab`() {
        assertEquals(listOf("free-play"), LaunchTarget.resolve("free-play")?.toKeys())
    }

    @Test
    fun `academy opens the Academia tab`() {
        assertEquals(listOf("academy"), LaunchTarget.resolve("academy")?.toKeys())
    }

    @Test
    fun `academy theme opens that tactics theme session over the tactics hub`() {
        assertEquals(
            listOf("academy", "academy-tactics", "academy-tactics:theme:fork"),
            LaunchTarget.resolve("academy/fork")?.toKeys(),
        )
    }

    @Test
    fun `academy theme keys are camelCase like the Lichess ones`() {
        assertEquals(
            listOf("academy", "academy-tactics", "academy-tactics:theme:hangingPiece"),
            LaunchTarget.resolve("academy/hangingPiece")?.toKeys(),
        )
    }

    @Test
    fun `review opens free training over home`() {
        assertEquals(listOf("home", "lesson-review"), LaunchTarget.resolve("review")?.toKeys())
    }

    @Test
    fun `anything unknown or malformed resolves to nothing`() {
        listOf(null, "", " ", "nope", "lessons/2", "lessons/", "academy/", "academy/a:b", "academy/fork/x", "review/1", "LESSONS")
            .forEach { assertNull(LaunchTarget.resolve(it), "target '$it'") }
    }

    @Test
    fun `a scripted target skips the welcome even on a fresh install`() {
        val fresh = BoardPreference(InMemoryKeyValueStore())
        val base = LaunchTarget.resolve("home")!!
        assertEquals(listOf("home", "welcome"), FirstRun.initialStack(base, fresh).toKeys())
        assertEquals(base, FirstRun.initialStack(base, fresh, skipWelcome = true))
    }
}
