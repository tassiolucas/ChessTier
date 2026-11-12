package app.chesstier.intro

import kotlin.math.PI
import kotlin.math.sin

/** The five beats of the opponent intro (board 2d). Same script for every opponent; only the art changes. */
enum class IntroMarker(val atMs: Long) {
    SceneEnters(0),
    CharacterArrives(600),
    PlateSlams(1400),
    BubbleTypes(2000),
    ChoicesRise(3400),
}

/**
 * What every layer of the intro shows at one instant. Progress values are linear in 0..1;
 * easing is the screen's business. [plateShake] is a damped oscillation in -1..1 (the screen scales it to 4 dp).
 */
data class IntroState(
    val scene: Float,
    val character: Float,
    val plateDrop: Float,
    val plateShake: Float,
    val bubble: Float,
    val choices: Float,
) {
    init {
        require(listOf(scene, character, plateDrop, bubble, choices).all { it in 0f..1f }) { "progress out of 0..1: $this" }
        require(plateShake in -1f..1f) { "plateShake out of -1..1: $plateShake" }
    }

    val isFinal: Boolean get() = this == Final

    companion object {
        /** The still frame of board 3a: everything in place, nothing moving. */
        val Final = IntroState(1f, 1f, 1f, 0f, 1f, 1f)
    }
}

/**
 * Pure clock of the intro. [stateAt] maps elapsed time to the frame; skipping or a [rematch]
 * collapses straight to [IntroState.Final], so the screen has no special cases.
 */
data class IntroTimeline(val rematch: Boolean = false) {
    val durationMs: Long get() = DURATION_MS

    fun stateAt(elapsedMs: Long, skipped: Boolean = false): IntroState {
        if (rematch || skipped || elapsedMs >= DURATION_MS) return IntroState.Final
        val t = elapsedMs.coerceAtLeast(0)
        return IntroState(
            scene = span(t, IntroMarker.SceneEnters.atMs, SCENE_MS),
            character = span(t, IntroMarker.CharacterArrives.atMs, CHARACTER_MS),
            plateDrop = span(t, IntroMarker.PlateSlams.atMs, PLATE_DROP_MS),
            plateShake = shake(t),
            bubble = span(t, IntroMarker.BubbleTypes.atMs, BUBBLE_MS),
            choices = span(t, IntroMarker.ChoicesRise.atMs, CHOICES_MS),
        )
    }

    private fun shake(t: Long): Float {
        val p = span(t, IntroMarker.PlateSlams.atMs + PLATE_DROP_MS, SHAKE_MS)
        if (p == 0f || p == 1f) return 0f
        return ((1f - p) * sin(p * SHAKE_CYCLES * 2 * PI.toFloat())).coerceIn(-1f, 1f)
    }

    private fun span(t: Long, start: Long, length: Long): Float = ((t - start).toFloat() / length).coerceIn(0f, 1f)

    companion object {
        const val DURATION_MS = 4000L
        private const val SCENE_MS = 600L
        private const val CHARACTER_MS = 800L
        private const val PLATE_DROP_MS = 150L
        private const val SHAKE_MS = 450L
        private const val BUBBLE_MS = 1400L
        private const val CHOICES_MS = 600L
        private const val SHAKE_CYCLES = 3f
    }
}
