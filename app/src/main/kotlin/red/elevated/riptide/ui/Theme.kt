package red.elevated.riptide.ui

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import red.elevated.riptide.data.ThemeMode

/** Material 3 with the system's dynamic colours; the indigo of the icon where there are none. */
@Composable
fun RiptideTheme(mode: ThemeMode, black: Boolean, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val ctx = LocalContext.current
    var colors = when {
        Build.VERSION.SDK_INT >= 31 -> if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        dark -> darkColorScheme(primary = Color(0xFFBAC3FF), secondary = Color(0xFFC3C5DD), tertiary = Color(0xFFE5BAD8))
        else -> lightColorScheme(primary = Color(0xFF4355B9), secondary = Color(0xFF5B5D72), tertiary = Color(0xFF77536D))
    }
    if (dark && black) {
        colors = colors.copy(
            background = Color.Black,
            surface = Color.Black,
            surfaceContainerLowest = Color.Black,
            surfaceContainerLow = Color(0xFF0C0C0E),
            surfaceContainer = Color(0xFF121214),
        )
    }
    MaterialTheme(colorScheme = colors, content = content)
}
