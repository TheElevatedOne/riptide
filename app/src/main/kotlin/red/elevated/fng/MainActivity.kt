package red.elevated.fng

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import red.elevated.fng.data.Prefs
import red.elevated.fng.ui.AppRoot
import red.elevated.fng.ui.FngTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val config by Prefs.config.collectAsState()
            FngTheme(config.theme, config.blackTheme) { AppRoot() }
        }
    }
}
