package red.elevated.riptide.ui

import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import red.elevated.riptide.R
import red.elevated.riptide.anim.AnimStyle
import red.elevated.riptide.anim.Edge
import red.elevated.riptide.data.Config
import red.elevated.riptide.data.IconChoice
import red.elevated.riptide.data.Prefs
import red.elevated.riptide.data.ThemeMode

private fun AnimStyle.title() = when (this) {
    AnimStyle.FLUID -> "Fluid"
    AnimStyle.BUBBLE -> "Bubble"
    AnimStyle.TEARDROP -> "Teardrop"
    AnimStyle.ICON -> "Icon only"
    AnimStyle.NONE -> "None"
}

private val styles = listOf(AnimStyle.FLUID, AnimStyle.BUBBLE, AnimStyle.TEARDROP, AnimStyle.ICON, AnimStyle.NONE)

private val swatches = listOf(
    0xFF000000, 0xFF202124, 0xFF5F6368, 0xFFFFFFFF, 0xFFF44336, 0xFFE91E63, 0xFF9C27B0, 0xFF673AB7,
    0xFF3F51B5, 0xFF2196F3, 0xFF00BCD4, 0xFF009688, 0xFF4CAF50, 0xFFCDDC39, 0xFFFFC107, 0xFFFF5722,
).map { it.toInt() }

/** The colours the animation is drawn in, which follow the wallpaper when the user says so. */
@Composable
internal fun animColors(config: Config): Pair<Int, Int> =
    if (config.systemColors && Build.VERSION.SDK_INT >= 31) {
        MaterialTheme.colorScheme.primaryContainer.toArgb() to MaterialTheme.colorScheme.onPrimaryContainer.toArgb()
    } else {
        config.color to config.iconColor
    }

@Composable
private fun Preview(config: Config, edge: Edge) {
    val (color, iconColor) = animColors(config)
    val style = if (edge == Edge.LEFT) config.animSides else config.animBottom
    val scale = (if (edge == Edge.LEFT) config.scaleSides else config.scaleBottom) / 100f
    Box(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).height(220.dp)
            .clip(MaterialTheme.shapes.extraLarge).background(MaterialTheme.colorScheme.surfaceContainerHighest),
    ) {
        AndroidView(
            factory = { AnimPreviewView(it) },
            update = { it.configure(style, scale, color, iconColor, config.outline, edge, if (edge == Edge.LEFT) Icons.AutoMirrored.Rounded.ArrowBack else Icons.Rounded.Home) },
            modifier = Modifier.fillMaxSize(),
        )
        Text(
            if (edge == Edge.LEFT) "Swipe in from the left to try it" else "Swipe up from the bottom to try it",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 14.dp),
        )
    }
}

@Composable
private fun StyleChips(selected: AnimStyle, onSelect: (AnimStyle) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (s in styles) {
            FilterChip(
                selected = s == selected,
                onClick = { onSelect(s) },
                label = { Text(s.title()) },
                leadingIcon = if (s == selected) { { Icon(Icons.Rounded.Check, null, Modifier.size(18.dp)) } } else null,
            )
        }
    }
}

@Composable
private fun ColorDot(color: Int, size: Int = 32) {
    Box(Modifier.size(size.dp).clip(CircleShape).background(Color(color)).border(1.dp, MaterialTheme.colorScheme.outline, CircleShape))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColorDialog(title: String, current: Int, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    var hex by remember { mutableStateOf("%06X".format(current and 0xFFFFFF)) }
    val parsed = hex.takeIf { it.length == 6 }?.toIntOrNull(16)?.let { it or 0xFF000000.toInt() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    for (c in swatches) {
                        Box(Modifier.clip(CircleShape).clickable { onPick(c) }, contentAlignment = Alignment.Center) {
                            ColorDot(c, 44)
                            if (c == current) Icon(Icons.Rounded.Check, null, tint = if (Color(c).luminance() > 0.5f) Color.Black else Color.White)
                        }
                    }
                }
                OutlinedTextField(
                    value = hex,
                    onValueChange = { v -> hex = v.uppercase().filter { it in "0123456789ABCDEF" }.take(6) },
                    label = { Text("Hex colour") },
                    prefix = { Text("#") },
                    singleLine = true,
                    trailingIcon = { parsed?.let { ColorDot(it, 28) } },
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                )
            }
        },
        confirmButton = { TextButton(enabled = parsed != null, onClick = { parsed?.let(onPick) }) { Text("Use") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun IconSample(icon: Int, name: String) {
    val ctx = LocalContext.current
    val picture = remember(icon) { ContextCompat.getDrawable(ctx, icon)?.toBitmap(192, 192)?.asImageBitmap() }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        if (picture != null) Image(picture, name, Modifier.size(64.dp))
        Text(name, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
    }
}

@Composable
fun LookScreen(back: () -> Unit) {
    val config by Prefs.config.collectAsState()
    var edge by remember { mutableStateOf(Edge.LEFT) }
    var colorFor by remember { mutableIntStateOf(0) }
    Page("Look and feel", back) {
        Preview(config, edge)
        SegmentedRow(listOf(Edge.LEFT to "Side edges", Edge.BOTTOM to "Bottom edge"), edge) { edge = it }
        if (edge == Edge.LEFT) {
            Group("Animation on the sides") {
                StyleChips(config.animSides) { s -> Prefs.update { it.copy(animSides = s) } }
                SliderRow("Size", config.scaleSides, 50..120, step = 5, label = { "$it %" }, enabled = config.animSides != AnimStyle.NONE) { v ->
                    Prefs.update { it.copy(scaleSides = v) }
                }
            }
        } else {
            Group("Animation at the bottom") {
                StyleChips(config.animBottom) { s -> Prefs.update { it.copy(animBottom = s) } }
                SliderRow("Size", config.scaleBottom, 50..120, step = 5, label = { "$it %" }, enabled = config.animBottom != AnimStyle.NONE) { v ->
                    Prefs.update { it.copy(scaleBottom = v) }
                }
            }
        }
        Group("Colours") {
            if (Build.VERSION.SDK_INT >= 31) {
                SwitchRow("Use the system colours", "Follows your wallpaper and the dark theme", config.systemColors) { on ->
                    Prefs.update { it.copy(systemColors = on) }
                }
            }
            val own = !config.systemColors || Build.VERSION.SDK_INT < 31
            ItemRow("Shape colour", null, enabled = own, onClick = { colorFor = 1 }, trailing = { ColorDot(config.color) })
            ItemRow("Icon colour", null, enabled = own, onClick = { colorFor = 2 }, trailing = { ColorDot(config.iconColor) })
            SwitchRow("Outline", "A thin line around the shape, so it shows on any background", config.outline) { on ->
                Prefs.update { it.copy(outline = on) }
            }
        }
        Group("App icon") {
            Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                IconSample(R.mipmap.ic_launcher, "Light")
                IconSample(R.mipmap.ic_launcher_alt, "Teal")
            }
            SegmentedRow(listOf(IconChoice.LIGHT to "Light", IconChoice.TEAL to "Teal", IconChoice.AUTO to "By theme"), config.icon) { c ->
                Prefs.update { it.copy(icon = c) }
            }
        }
        Note("By theme shows the light icon in the light theme and the teal one in the dark theme. Some launchers put the icon back in the app list when it changes.")
        Group("App theme") {
            SegmentedRow(listOf(ThemeMode.SYSTEM to "System", ThemeMode.LIGHT to "Light", ThemeMode.DARK to "Dark"), config.theme) { m ->
                Prefs.update { it.copy(theme = m) }
            }
            SwitchRow("Black dark theme", "Pure black backgrounds for OLED screens", config.blackTheme) { on ->
                Prefs.update { it.copy(blackTheme = on) }
            }
        }
    }
    if (colorFor != 0) {
        val shape = colorFor == 1
        ColorDialog(if (shape) "Shape colour" else "Icon colour", if (shape) config.color else config.iconColor, { colorFor = 0 }) { c ->
            Prefs.update { if (shape) it.copy(color = c) else it.copy(iconColor = c) }
            colorFor = 0
        }
    }
}
