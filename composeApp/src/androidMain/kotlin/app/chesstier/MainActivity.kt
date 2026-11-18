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
import androidx.lifecycle.lifecycleScope
import app.chesstier.ui.AndroidBoardRegistry
import app.chesstier.ui.ChessTierApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private lateinit var facade: app.chesstier.TrainingFacade

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { result ->
        if (result.values.all { it }) {
            lifecycleScope.launch { facade.connectBoard() }
        } else {
            facade.markBoardUnavailable("Permissão de Bluetooth necessária para achar o Chessnut.")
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
        AndroidBoardRegistry.context = applicationContext
        if (app.chesstier.config.FirebaseBootstrap.init(applicationContext)) {
            lifecycleScope.launch { app.chesstier.config.platformAppConfig().refresh() }
        }
        facade = AndroidBoardRegistry.facade()
        lifecycleScope.launch { facade.initialize() }
        val launch = debugLaunchFrom(intent)
        setContent {
            ChessTierApp(
                facade = facade,
                onConnectBoard = ::requestBoardConnection,
                initialStack = launch?.stack ?: app.chesstier.navigation.BackStack(),
                skipWelcome = launch?.skipWelcome ?: false,
            )
        }
    }

    private val shakeListener by lazy { ShakeListener(this) { facade.onDevShake() } }

    override fun onResume() {
        super.onResume()
        shakeListener.start()
    }

    override fun onPause() {
        shakeListener.stop()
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
            lifecycleScope.launch { facade.connectBoard() }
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
}
