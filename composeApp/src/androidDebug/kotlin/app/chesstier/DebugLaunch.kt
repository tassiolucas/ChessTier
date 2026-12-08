package app.chesstier

import android.content.Context
import android.content.Intent
import app.chesstier.data.SharedPreferencesStore
import app.chesstier.qa.DebugSeed
import app.chesstier.qa.DebugFreeSpeech
import app.chesstier.qa.DebugListScroll
import app.chesstier.qa.debugFreeMatch
import app.chesstier.navigation.LaunchRequest
import app.chesstier.navigation.LaunchTarget
import kotlinx.coroutines.runBlocking

private const val SCHEME = "chesstier-debug"
private const val EXTRA_TARGET = "target"
private const val EXTRA_SKIP_WELCOME = "skipWelcome"

/** Launch parameters: the URI query (`?elo=900&completed=10`) over the intent extras of the same name (`-e elo 900`). */
private fun paramsOf(intent: Intent): Map<String, String> {
    val keys = DebugSeed.KEYS + setOf("fen", "color", "engine", "board", "solve", "oelo", "fala", "scroll", "moves", "tutor")
    val fromExtras = keys.mapNotNull { k -> intent.extras?.get(k)?.toString()?.let { k to it } }.toMap()
    val uri = intent.data?.takeIf { it.scheme == SCHEME }
    val fromUri = uri?.queryParameterNames?.associateWith { uri.getQueryParameter(it).orEmpty() }.orEmpty()
    return fromExtras + fromUri
}

/**
 * Debug builds only (emulator scenarios and Maestro scripts, see docs/qa/atalhos.md):
 * `chesstier-debug://open/<target>?<params>` or the `target` extra, plus the boolean extra `skipWelcome`.
 * `chesstier-debug://seed?<params>` only seeds (profile, lessons, animation), then opens the home.
 * The release build has a stub that always returns null.
 */
internal fun debugLaunchFrom(intent: Intent?): LaunchRequest? {
    intent ?: return null
    // `chesstier-debug://challenge?floor=N` (AC-DEV-05): the challenge of floor N, card open, straight into the match.
    if (intent.data?.let { it.scheme == SCHEME && it.host == LaunchTarget.CHALLENGE_HOST } == true) return LaunchTarget.challenge(paramsOf(intent))
    val uri = intent.data?.takeIf { it.scheme == SCHEME && (it.host == "open" || it.host == "seed") }
    val target = if (uri?.host == "seed") "home" else uri?.path?.trim('/') ?: intent.getStringExtra(EXTRA_TARGET)
    val stack = LaunchTarget.resolve(target) ?: return null
    val params = paramsOf(intent)
    // `fala=` is only for free-match; an unknown value refuses the launch like any other bad parameter.
    val speech = DebugFreeSpeech.parse(params).getOrElse { return null }
    // `scroll=` is only for `lessons/trail`; an unknown value, or the param on another target, refuses the launch.
    val scroll = DebugListScroll.parse(params).getOrElse { return null }
    val action = LaunchTarget.action(target, debugFreeMatch(params), solve = params["solve"] == "1", fen = params["fen"], speech = speech, scroll = scroll)
    if (scroll != null && action == null) return null
    // A `free-match` with an invalid setup (or a `lesson-match` with a bad `fen`) is no launch at all, rather than an empty screen.
    if ((target == "free-match" || target?.startsWith("lesson-match/") == true) && action == null) return null
    return LaunchRequest(stack, intent.getBooleanExtra(EXTRA_SKIP_WELCOME, false) || uri?.host == "seed" || params.isNotEmpty(), action)
}

/**
 * Writes the seed of [intent] (if any) before the facade reads its stores. Called on the startup thread, once per launch.
 * An invalid parameter aborts the launch with a clear error instead of seeding half a state.
 */
internal fun debugSeedFrom(context: Context, intent: Intent?) {
    intent ?: return
    if (intent.data?.let { it.scheme == SCHEME && it.host == LaunchTarget.CHALLENGE_HOST } == true) {
        val seed = DebugSeed.forChallenge(paramsOf(intent)) ?: error("chesstier-debug: challenge exige floor=1..12: ${paramsOf(intent)}")
        runBlocking { seed.apply(SharedPreferencesStore(context)) }
        return
    }
    val params = paramsOf(intent).filterKeys { it in DebugSeed.KEYS }
    if (params.isEmpty()) return
    val seed = DebugSeed.parse(params) ?: error("chesstier-debug: parâmetro de semente inválido: $params")
    runBlocking { seed.apply(SharedPreferencesStore(context)) }
}
