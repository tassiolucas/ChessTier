package app.chesstier

import android.content.Intent
import app.chesstier.navigation.LaunchRequest
import app.chesstier.navigation.LaunchTarget

private const val SCHEME = "chesstier-debug"
private const val EXTRA_TARGET = "target"
private const val EXTRA_SKIP_WELCOME = "skipWelcome"

/**
 * Debug builds only (emulator scenarios): `chesstier-debug://open/<target>` or the `target` extra,
 * plus the boolean extra `skipWelcome`. The release build has a stub that always returns null.
 */
internal fun debugLaunchFrom(intent: Intent?): LaunchRequest? {
    intent ?: return null
    val uri = intent.data?.takeIf { it.scheme == SCHEME && it.host == "open" }
    val target = uri?.path?.trim('/') ?: intent.getStringExtra(EXTRA_TARGET)
    val stack = LaunchTarget.resolve(target) ?: return null
    return LaunchRequest(stack, intent.getBooleanExtra(EXTRA_SKIP_WELCOME, false))
}
