package app.chesster

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.lifecycleScope
import app.chesster.ui.ChessTerApp
import app.chesster.ui.createDefaultFacade
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val facade = createDefaultFacade()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lifecycleScope.launch { facade.initialize() }
        setContent {
            ChessTerApp(facade = facade)
        }
    }

    override fun onDestroy() {
        lifecycleScope.launch { facade.shutdown() }
        super.onDestroy()
    }
}
