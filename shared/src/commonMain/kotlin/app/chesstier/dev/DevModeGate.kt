package app.chesstier.dev

/**
 * Who may open the Dev Mode with the shake gesture. Pure: the platform only says how the build was made.
 */
object DevModeGate {
    /** [debuggable]: the build has the debuggable flag. [devModeBuild]: `chesstier.devMode` was on when it was built. */
    fun gestureEnabled(debuggable: Boolean, devModeBuild: Boolean): Boolean = debuggable || devModeBuild
}

/** The shake gesture wired to [onShake]; does nothing when the build is not allowed to have it ([DevModeGate]). */
class DevShakeGesture(
    debuggable: Boolean,
    devModeBuild: Boolean,
    private val onShake: () -> Unit,
    private val detector: ShakeDetector = ShakeDetector(),
) {
    val enabled: Boolean = DevModeGate.gestureEnabled(debuggable, devModeBuild)

    /** One accelerometer sample ([x], [y], [z] in m/s²). */
    fun onSample(timeMs: Long, x: Float, y: Float, z: Float) {
        if (enabled && detector.onSample(timeMs, x, y, z)) onShake()
    }
}
