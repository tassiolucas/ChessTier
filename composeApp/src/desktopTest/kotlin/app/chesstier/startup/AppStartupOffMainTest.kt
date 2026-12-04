package app.chesstier.startup

import app.chesstier.TrainingFacade
import app.chesstier.board.MockChessnutBoard
import app.chesstier.data.InMemoryProgressRepository
import app.chesstier.data.PlayerProfile
import app.chesstier.data.ProgressRepository
import app.chesstier.platform.StartupTrace
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.Executors
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * #601: the cold start built the facade, started Firebase and ran `initialize()` on Main (12–21 s on the emulator, FocusEvent ANR).
 * These tests fail if any of that runs on the caller again.
 */
class AppStartupOffMainTest {
    private val main = Executors.newSingleThreadExecutor { Thread(it, "fake-main") }.asCoroutineDispatcher()
    private val worker = Executors.newSingleThreadExecutor { Thread(it, "startup-bg") }.asCoroutineDispatcher()
    private val ran = mutableListOf<Pair<String, String>>()
    private fun note(what: String) { synchronized(ran) { ran += what to Thread.currentThread().name } }

    private val progress = object : ProgressRepository by InMemoryProgressRepository() {
        override suspend fun getProfile(): PlayerProfile { note("profile"); return InMemoryProgressRepository().getProfile() }
    }

    private fun startup(trace: StartupTrace = StartupTrace({ 0 }, sink = {})) = AppStartup(
        trace = trace, dispatcher = worker,
        initFirebase = { note("firebase"); true },
        createFacade = { note("facade"); TrainingFacade(board = MockChessnutBoard(), progress = progress, random = Random(1)) },
    )

    @Test fun firebaseFacadeAndInitializeRunOffTheCaller() = runBlocking {
        val started = withContext(main) { startup().run() }
        assertTrue(started.firebaseActive)
        assertEquals(listOf("firebase", "facade", "profile"), ran.map { it.first })
        assertTrue(ran.none { it.second.startsWith("fake-main") }, "ran on Main: $ran")
    }

    @Test fun theTraceNamesEachStepInOrder() = runBlocking {
        val trace = StartupTrace({ 0 }, sink = {})
        startup(trace).run()
        assertEquals(
            listOf("firebase:start", "firebase:end", "facade:start", "facade:end", "initialize:start", "initialize:end"),
            trace.snapshot().map { it.label },
        )
    }

    private val activity = File("src/androidMain/kotlin/app/chesstier/MainActivity.kt").readText()

    @Test fun onCreateDoesNotTouchTheHeavyStartupOutsideTheBackgroundRun() {
        val onCreate = activity.substringAfter("override fun onCreate").substringBefore("lifecycleScope.launch {\n            val started")
        val heavy = listOf("AndroidBoardRegistry.facade()", "FirebaseBootstrap", ".initialize()", "platformAppConfig", "createDefaultFacade")
        assertEquals(emptyList(), heavy.filter { onCreate.contains(it) }, "heavy work back in onCreate (Main)")
        val run = activity.substringAfter("val started")
        assertTrue(run.contains("dispatcher = Dispatchers.Default"), "startup must run on Dispatchers.Default")
        assertTrue(run.contains("launch(Dispatchers.Default) { app.chesstier.config.platformAppConfig().refresh() }"), "Remote Config refresh must stay off Main")
    }

    /** #707: o "first-frame" é a janela em branco; o que o Tássio e o QA medem é o 1º quadro COM o app, que fecha com reportFullyDrawn. */
    @Test fun theFirstContentFrameIsMarkedAndReportedAsFullyDrawn() {
        val afterPublish = activity.substringAfter("facade = started.facade").substringBefore("if (started.firebaseActive)")
        assertTrue(afterPublish.contains("first-content-frame"), "no trace mark for the first frame with content")
        assertTrue(afterPublish.contains("reportFullyDrawn()"), "reportFullyDrawn missing: 'Fully drawn' never reaches logcat")
        assertTrue(afterPublish.indexOf("OnPreDrawListener") in 0 until afterPublish.indexOf("reportFullyDrawn()"), "must report from a draw, not right after publishing")
    }

    @Test fun theApplicationIsDeclaredSoTheTraceStartsAtTheProcess() {
        assertTrue(File("src/androidMain/AndroidManifest.xml").readText().contains("android:name=\".ChessTierApplication\""))
    }

    @Test fun theScenarioAnrCheckOnlyLooksAtTheApp() {
        val lines = File("../scripts/emulator/scenarios.sh").readLines().filter { it.contains("grep") && (it.contains("Not Responding") || it.contains("ANR in")) }
        assertTrue(lines.isNotEmpty())
        assertTrue(lines.all { it.contains("chesstier") }, "ANR check not filtered by the app: $lines")
    }
}
