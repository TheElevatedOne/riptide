package red.elevated.riptide

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import red.elevated.riptide.data.Prefs
import red.elevated.riptide.ui.AppRoot
import red.elevated.riptide.ui.RiptideTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val config by Prefs.config.collectAsState()
            RiptideTheme(config.theme, config.blackTheme) { AppRoot() }
        }
    }
}
