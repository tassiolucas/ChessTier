package app.chesstier

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import app.chesstier.ui.AndroidBoardRegistry
import app.chesstier.ui.ChessTierApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    /** Null while [app.chesstier.startup.AppStartup] runs off Main (#601); the window is blank until then. */
    private var facade by mutableStateOf<app.chesstier.TrainingFacade?>(null)

    /** #728: conta esta Activity no primeiro plano do PROCESSO (compartilhado entre MainActivities; o onStart pode vir antes do facade). */
    private val foreground = app.chesstier.speech.ForegroundSync(processForeground)

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { result ->
        if (result.values.all { it }) {
            lifecycleScope.launch { facade?.connectBoard() }
        } else {
            facade?.markBoardUnavailable("Permissão de Bluetooth necessária para achar o Chessnut.")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes.layoutInDisplayCutoutMode =
                android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        hideSystemBars()
        val trace = ChessTierApplication.trace
        trace.mark("activity:onCreate")
        AndroidBoardRegistry.context = applicationContext
        val request = debugLaunchFrom(intent)
        setContent {
            // Primeiro quadro sem o facade: nada de disco, JSON ou motor na main antes de a janela aparecer (#601).
            facade?.let {
                ChessTierApp(
                    facade = it,
                    onConnectBoard = ::requestBoardConnection,
                    initialStack = request?.stack ?: app.chesstier.navigation.BackStack(),
                    skipWelcome = request?.skipWelcome ?: false,
                    launchAction = request?.action,
                )
            }
        }
        window.decorView.viewTreeObserver.addOnPreDrawListener(object : android.view.ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                window.decorView.viewTreeObserver.removeOnPreDrawListener(this)
                trace.mark("first-frame")
                return true
            }
        })
        lifecycleScope.launch {
            val started = app.chesstier.startup.AppStartup(
                trace = trace,
                dispatcher = Dispatchers.Default,
                initFirebase = { app.chesstier.config.FirebaseBootstrap.init(applicationContext) },
                createFacade = { debugSeedFrom(applicationContext, intent); AndroidBoardRegistry.facade() },
            ).run()
            facade = started.facade
            foreground.attach(started.facade::setAppForeground)
            trace.mark("facade-published")
            // #707: o "first-frame" acima é a janela em branco. O primeiro quadro com o app é o próximo desenho depois de publicar o facade:
            // marca no trace e chama reportFullyDrawn (logcat "Fully drawn app.chesstier/.MainActivity: +Nms"; `am start -W` só vê a janela em branco).
            window.decorView.viewTreeObserver.addOnPreDrawListener(object : android.view.ViewTreeObserver.OnPreDrawListener {
                override fun onPreDraw(): Boolean {
                    window.decorView.viewTreeObserver.removeOnPreDrawListener(this)
                    trace.mark("first-content-frame")
                    reportFullyDrawn()
                    return true
                }
            })
            if (started.firebaseActive) {
                launch(Dispatchers.Default) { app.chesstier.config.platformAppConfig().refresh() }
            }
        }
    }

    private val shakeListener by lazy { ShakeListener(this) { facade?.onDevShake() } }

    override fun onResume() {
        super.onResume()
        shakeListener.start()
        // #653: volta ao primeiro plano (também de diálogo/multi-janela): o relógio anda de novo.
        lifecycleScope.launch { facade?.resumeFromBackground() }
    }

    // Em segundo plano o coach não fala (#612): o áudio é cortado e o texto continua no balão.
    override fun onStart() {
        super.onStart()
        foreground.onStart()
    }

    override fun onStop() {
        foreground.onStop(changingConfigurations = isChangingConfigurations)
        super.onStop()
    }

    override fun onPause() {
        shakeListener.stop()
        // #653: o onStop chega ~1 s depois do HOME e o force-stop o antecede; salva (commit síncrono) e para o relógio já
        // no onPause. Diálogo ou multi-janela também passam por aqui: pausar o relógio nesses casos é aceitável.
        lifecycleScope.launch { facade?.pauseForBackground() }
        super.onPause()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    /** Tela cheia: barras do Android escondidas; aparecem por um instante com um deslizar da borda. */
    private fun hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    override fun onDestroy() {
        // Só encerra motor e Bluetooth quando o app fecha de verdade (não em rotação/recriação).
        // lifecycleScope já está cancelado aqui, então usamos um escopo próprio.
        if (isFinishing && !isChangingConfigurations) {
            AndroidBoardRegistry.release()?.let { closing ->
                CoroutineScope(Dispatchers.Default).launch { runCatching { closing.shutdown() } }
            }
        }
        super.onDestroy()
    }

    private fun requestBoardConnection() {
        val missing = requiredPermissions().filter { permission ->
            ContextCompat.checkSelfPermission(this, permission) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isEmpty()) {
            lifecycleScope.launch { facade?.connectBoard() }
        } else {
            permissionLauncher.launch(missing.toTypedArray())
        }
    }

    private fun requiredPermissions(): Array<String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }

    private companion object {
        /** #728: um por processo (várias MainActivities podem coexistir, p. ex. `am start` com o app aberto). */
        val processForeground = app.chesstier.speech.ProcessForeground()
    }
}
