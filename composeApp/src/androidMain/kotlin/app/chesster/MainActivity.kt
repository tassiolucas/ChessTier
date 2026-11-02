package app.chesster

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import app.chesster.ui.AndroidBoardRegistry
import app.chesster.ui.ChessTerApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private lateinit var facade: app.chesster.TrainingFacade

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
        AndroidBoardRegistry.context = applicationContext
        facade = AndroidBoardRegistry.facade()
        lifecycleScope.launch { facade.initialize() }
        setContent {
            ChessTerApp(
                facade = facade,
                onConnectBoard = ::requestBoardConnection,
            )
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
