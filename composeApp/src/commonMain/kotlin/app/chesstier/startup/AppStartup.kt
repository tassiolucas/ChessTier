package app.chesstier.startup

import app.chesstier.TrainingFacade
import app.chesstier.platform.StartupTrace
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

/**
 * #601: everything the app needs before its first screen that is not a view, kept off Main. The cold start measured 12–21 s on
 * the emulator (ANR of FocusEvent): Main built the facade (stores, JSON of the profile, journey and mistakes, speech, board),
 * started Firebase and ran `initialize()` before the first frame. Now the Activity only draws a blank window and waits for [run].
 *
 * [run] executes on [dispatcher] (never the caller), in this order: Firebase, facade, `initialize()`. The Remote Config refresh is
 * launched by the Activity after [run] returns, also off Main, so it does not hold the first screen.
 */
class AppStartup(
    private val trace: StartupTrace,
    private val dispatcher: CoroutineDispatcher,
    private val initFirebase: () -> Boolean,
    private val createFacade: () -> TrainingFacade,
) {
    suspend fun run(): Started = withContext(dispatcher) {
        val firebase = trace.span("firebase") { initFirebase() }
        val facade = trace.span("facade") { createFacade() }
        trace.mark("initialize:start")
        facade.initialize()
        trace.mark("initialize:end")
        Started(facade, firebase)
    }

    class Started(val facade: TrainingFacade, val firebaseActive: Boolean)
}
