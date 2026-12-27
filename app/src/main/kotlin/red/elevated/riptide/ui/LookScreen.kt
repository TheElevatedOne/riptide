package red.elevated.riptide.ui

import android.graphics.drawable.Drawable
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import red.elevated.riptide.R
import red.elevated.riptide.action.Action
import red.elevated.riptide.action.ActionIcons
import red.elevated.riptide.action.IconSet
import red.elevated.riptide.action.IconSets
import red.elevated.riptide.action.VectorIconDrawable
import red.elevated.riptide.anim.AnimSpec
import red.elevated.riptide.anim.AnimStyle
import red.elevated.riptide.anim.Edge
import red.elevated.riptide.anim.SpringSystem
import red.elevated.riptide.data.ActionRef
import red.elevated.riptide.data.Config
import red.elevated.riptide.data.CustomIcon
import red.elevated.riptide.data.IconChoice
import red.elevated.riptide.data.Look
import red.elevated.riptide.data.Prefs
import red.elevated.riptide.data.ThemeMode

internal fun AnimStyle.title() = when (this) {
    AnimStyle.FLUID -> "Fluid"
    AnimStyle.BUBBLE -> "Bubble"
    AnimStyle.TEARDROP -> "Teardrop"
    AnimStyle.PILL -> "Pill"
    AnimStyle.CIRCLE -> "Circle"
    AnimStyle.RING -> "Ring"
    AnimStyle.SPIKE -> "Spike"
    AnimStyle.GLOW -> "Glow"
    AnimStyle.RIPPLE -> "Ripple"
    AnimStyle.ICON -> "Icon only"
    AnimStyle.NONE -> "None"
}

private val styles = listOf(
    AnimStyle.FLUID, AnimStyle.BUBBLE, AnimStyle.TEARDROP, AnimStyle.PILL, AnimStyle.CIRCLE, AnimStyle.RING,
    AnimStyle.SPIKE, AnimStyle.GLOW, AnimStyle.RIPPLE, AnimStyle.ICON, AnimStyle.NONE,
)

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

/** The action whose icon the preview shows: the first one on that edge, as a swipe there would. */
private fun previewAction(config: Config, edge: Edge): ActionRef =
    config.trigger(edge)?.slots?.firstOrNull { it.primary.isSet }?.primary
        ?: ActionRef(if (edge.vertical) Action.BACK else Action.HOME)

/** The swipe as the service draws it, held out so that a setting can be judged, and free to be dragged. */
@Composable
internal fun SwipePreview(config: Config, edge: Edge) {
    val ctx = LocalContext.current
    val (color, iconColor) = animColors(config)
    val look = config.look(edge)
    val spec = config.spec(look, color, iconColor)
    val action = previewAction(config, edge)
    val iconKey = "${config.showIcons} ${config.iconSet} ${action.iconKey} ${config.customIcons[action.iconKey]}"
    Box(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).height(200.dp)
            .clip(MaterialTheme.shapes.extraLarge).background(MaterialTheme.colorScheme.surfaceContainerHighest),
    ) {
        AndroidView(
            factory = { AnimPreviewView(it) },
            update = { v ->
                v.configure(look.style, spec, edge, iconKey) {
                    if (config.showIcons) ActionIcons.drawable(ctx, config, action, iconColor) else null
                }
            },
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
private fun EdgeTabs(edge: Edge, onSelect: (Edge) -> Unit) =
    SegmentedRow(listOf(Edge.LEFT to "Side edges", Edge.BOTTOM to "Bottom edge"), edge, onSelect = onSelect)

private object StillFrames : SpringSystem.FrameSource {
    override fun start(onFrame: (Double) -> Unit) {}
    override fun stop() {}
}

/** One style as a still picture, drawn by the renderer itself with its springs put at their ends. */
@Composable
private fun StyleThumb(style: AnimStyle, spec: AnimSpec, icon: Drawable?, modifier: Modifier = Modifier) {
    val density = LocalDensity.current.density
    val renderer = remember(style, spec) { style.create(SpringSystem(StillFrames), density, spec) }
    Canvas(modifier) {
        renderer.width = size.width.toInt()
        renderer.height = size.height.toInt()
        renderer.edge = Edge.LEFT
        // "Icon only" hangs its icon above the finger, so its finger goes to the bottom of the tile.
        renderer.anchor.set(0, if (style == AnimStyle.ICON) renderer.height else renderer.height / 2)
        renderer.touch.set(size.width, renderer.anchor.y.toFloat())
        renderer.prepare()
        renderer.update()
        renderer.showIcon(icon)
        renderer.snap()
        drawIntoCanvas { renderer.draw(it.nativeCanvas) }
    }
}

@Composable
private fun StyleTile(style: AnimStyle, selected: Boolean, spec: AnimSpec, icon: Drawable?, modifier: Modifier, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        color = if (selected) scheme.secondaryContainer else scheme.surfaceContainerHighest,
        border = if (selected) BorderStroke(2.dp, scheme.primary) else BorderStroke(1.dp, scheme.outlineVariant),
        modifier = modifier,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.fillMaxWidth().height(64.dp).clipToBounds(), contentAlignment = Alignment.Center) {
                if (style == AnimStyle.NONE) {
                    Icon(Icons.Rounded.Block, null, tint = scheme.onSurfaceVariant)
                } else {
                    StyleThumb(style, if (style == AnimStyle.ICON) spec.copy(icon = 0.6f) else spec, icon, Modifier.fillMaxSize())
                }
            }
            Text(
                style.title(),
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) scheme.onSecondaryContainer else scheme.onSurface,
                maxLines = 1,
                modifier = Modifier.padding(top = 6.dp, bottom = 10.dp),
            )
        }
    }
}

@Composable
private fun StyleGrid(config: Config, selected: AnimStyle, onSelect: (AnimStyle) -> Unit) {
    val (color, iconColor) = animColors(config)
    // Small enough for a tile, and the same for every style, so that the shapes can be compared.
    val spec = config.spec(Look(selected, length = 35, depth = 80, icon = 90), color, iconColor)
    val icon = remember(iconColor, config.iconSet) { VectorIconDrawable(IconSets.vector(Action.BACK, config.iconSet), iconColor) }
    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (row in styles.chunked(3)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (s in row) StyleTile(s, s == selected, spec, icon, Modifier.weight(1f)) { onSelect(s) }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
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
private fun IconSample(icon: Int, name: String, selected: Boolean, onClick: () -> Unit) {
    val ctx = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val picture = remember(icon) { ContextCompat.getDrawable(ctx, icon)?.toBitmap(192, 192)?.asImageBitmap() }
    Column(
        Modifier.clip(MaterialTheme.shapes.large).selectable(selected, role = Role.RadioButton, onClick = onClick)
            .background(if (selected) scheme.secondaryContainer else Color.Transparent).padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (picture != null) Image(picture, null, Modifier.size(64.dp))
        Text(
            name,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) scheme.onSecondaryContainer else scheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}

@Composable
fun LookScreen(go: (String) -> Unit, back: () -> Unit) {
    val config by Prefs.config.collectAsState()
    var edge by rememberSaveable { mutableStateOf(Edge.LEFT) }
    val own = config.customIcons.size
    Page("Look and feel", back) {
        SwipePreview(config, edge)
        EdgeTabs(edge) { edge = it }
        Group {
            ItemRow(
                "Animation",
                "${config.sides.style.title()} on the sides, ${config.bottom.style.title()} at the bottom · sizes, speed",
                Icons.Rounded.Animation, onClick = { go("look:animation") },
            )
            ItemRow(
                "Icons",
                when {
                    !config.showIcons -> "Hidden"
                    own == 0 -> "${config.iconSet.title} set"
                    else -> "${config.iconSet.title} set, $own of your own"
                },
                Icons.Rounded.Category, onClick = { go("look:icons") },
            )
            ItemRow(
                "Colours",
                if (config.systemColors && Build.VERSION.SDK_INT >= 31) "The system's colours" else "Your own colours",
                Icons.Rounded.Palette, onClick = { go("look:colours") },
            )
        }
        Group("This app") {
            ItemRow("App icon and theme", "How Riptide itself looks", Icons.Rounded.PhoneAndroid, onClick = { go("look:app") })
        }
    }
}

@Composable
fun AnimationScreen(back: () -> Unit) {
    val config by Prefs.config.collectAsState()
    var edge by rememberSaveable { mutableStateOf(Edge.LEFT) }
    val look = config.look(edge)
    val sides = edge.vertical
    fun set(change: (Look) -> Look) = Prefs.update { if (sides) it.copy(sides = change(it.sides)) else it.copy(bottom = change(it.bottom)) }
    val shown = look.style != AnimStyle.NONE
    // The preview stays in view while the settings under it scroll.
    Page("Animation", back, scroll = false) {
        SwipePreview(config, edge)
        EdgeTabs(edge) { edge = it }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 32.dp)) {
            Group(if (sides) "Style on the sides" else "Style at the bottom") {
                StyleGrid(config, look.style) { s -> set { it.copy(style = s) } }
            }
            Group("Size") {
                SliderRow("Length along the edge", look.length, Look.LENGTH, step = 5, label = { "$it %" }, enabled = look.style.usesLength) { v ->
                    set { it.copy(length = v) }
                }
                SliderRow("Depth into the screen", look.depth, Look.DEPTH, step = 5, label = { "$it %" }, enabled = shown) { v ->
                    set { it.copy(depth = v) }
                }
                SliderRow("Icon size", look.icon, Look.ICON, step = 5, label = { "$it %" }, enabled = shown && config.showIcons) { v ->
                    set { it.copy(icon = v) }
                }
            }
            Group("Movement") {
                SliderRow("Speed", config.speed, 50..200, step = 10, label = { "$it %" }) { v -> Prefs.update { it.copy(speed = v) } }
                SliderRow("Bounce", config.bounce, -1..20, label = { if (it < 0) "As the style has it" else "$it" }) { v ->
                    Prefs.update { it.copy(bounce = v) }
                }
                SwitchRow(
                    "Show the whole shape on quick swipes",
                    "A fast flick is over before the shape is out. With this on it still comes out fully before it leaves",
                    config.completeShape,
                ) { on -> Prefs.update { it.copy(completeShape = on) } }
            }
            Note("Sizes are set for the side edges and the bottom edge apart. Speed and bounce are the same on all edges.")
        }
    }
}

@Composable
private fun ActionIconDot(config: Config, ref: ActionRef) {
    val ctx = LocalContext.current
    val (color, iconColor) = animColors(config)
    val picture = remember(ref, config.iconSet, config.customIcons[ref.iconKey], iconColor) {
        ActionIcons.drawable(ctx, config, ref, iconColor)?.toBitmap(96, 96)?.asImageBitmap()
    }
    Box(
        Modifier.size(40.dp).clip(CircleShape).background(Color(color)).border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (picture != null) Image(picture, null, Modifier.size(24.dp))
    }
}

@Composable
private fun IconSetRow(set: IconSet, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(start = 4.dp, end = 16.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Text(set.title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        for (type in intArrayOf(Action.BACK, Action.HOME, Action.RECENTS, Action.NOTIFICATIONS, Action.SCREENSHOT)) {
            Icon(IconSets.vector(type, set), null, Modifier.padding(start = 10.dp).size(22.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun IconsScreen(back: () -> Unit) {
    val config by Prefs.config.collectAsState()
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    // Type and data of the action whose icon is being changed; kept while the file picker is open.
    var editing by rememberSaveable { mutableStateOf<Pair<Int, String>?>(null) }
    var failed by remember { mutableStateOf(false) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        val ref = editing?.let { ActionRef(it.first, it.second) }
        if (uri != null && ref != null) {
            scope.launch {
                val name = withContext(Dispatchers.IO) { ActionIcons.import(ctx, uri) }
                if (name == null) {
                    failed = true
                } else {
                    Prefs.update { it.copy(customIcons = it.customIcons + (ref.iconKey to CustomIcon(name, it.customIcons[ref.iconKey]?.tint ?: false))) }
                    withContext(Dispatchers.IO) { ActionIcons.prune(ctx, Prefs.config.value) }
                }
            }
        }
    }
    val used = config.actionsInUse()
    val others = Action.all.map { ActionRef(it.id) }.filter { ref -> used.none { it.iconKey == ref.iconKey } }

    @Composable
    fun row(ref: ActionRef) = ItemRow(
        actionLabel(ref),
        if (config.customIcons.containsKey(ref.iconKey)) "Your picture" else null,
        leading = { ActionIconDot(config, ref) },
        onClick = { editing = ref.type to ref.data },
    )

    Page("Icons", back) {
        Group {
            SwitchRow("Show the action's icon", "In the shape, while you swipe", config.showIcons) { on -> Prefs.update { it.copy(showIcons = on) } }
        }
        Group("Icon set") {
            for (set in IconSet.entries) IconSetRow(set, set == config.iconSet) { Prefs.update { it.copy(iconSet = set) } }
        }
        Note("Tap an action below to give it a picture of your own. A PNG or WebP file with a transparent background works best.")
        if (used.isNotEmpty()) Group("Actions on your triggers") { used.forEach { row(it) } }
        Group("Other actions") { others.forEach { row(it) } }
    }

    editing?.let { (type, data) ->
        val ref = ActionRef(type, data)
        val ownIcon = config.customIcons[ref.iconKey]
        AlertDialog(
            onDismissRequest = { editing = null },
            icon = { ActionIconDot(config, ref) },
            title = { Text(actionLabel(ref)) },
            text = {
                Column {
                    Text(
                        if (ownIcon == null) "This action shows the icon from the ${config.iconSet.title} set."
                        else "This action shows your picture.",
                    )
                    if (ownIcon != null) {
                        val tint: (Boolean) -> Unit = { on ->
                            Prefs.update { it.copy(customIcons = it.customIcons + (ref.iconKey to ownIcon.copy(tint = on))) }
                        }
                        Row(
                            Modifier.padding(top = 12.dp).clip(MaterialTheme.shapes.medium)
                                .toggleable(ownIcon.tint, role = Role.Switch, onValueChange = tint).padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Colour it like the other icons", Modifier.weight(1f))
                            Switch(checked = ownIcon.tint, onCheckedChange = null)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { pick.launch("image/*") }) { Text(if (ownIcon == null) "Choose a picture" else "Change picture") }
            },
            dismissButton = {
                Row {
                    if (ownIcon != null) {
                        TextButton(onClick = {
                            Prefs.update { it.copy(customIcons = it.customIcons - ref.iconKey) }
                            ActionIcons.prune(ctx, Prefs.config.value)
                        }) { Text("Remove") }
                    }
                    TextButton(onClick = { editing = null }) { Text("Close") }
                }
            },
        )
    }
    if (failed) {
        AlertDialog(
            onDismissRequest = { failed = false },
            title = { Text("That picture could not be read") },
            text = { Text("Use a PNG, WebP or JPEG file. SVG files are not supported.") },
            confirmButton = { TextButton(onClick = { failed = false }) { Text("OK") } },
        )
    }
}

@Composable
fun ColoursScreen(back: () -> Unit) {
    val config by Prefs.config.collectAsState()
    var edge by rememberSaveable { mutableStateOf(Edge.LEFT) }
    var colorFor by remember { mutableIntStateOf(0) }
    Page("Colours", back) {
        SwipePreview(config, edge)
        EdgeTabs(edge) { edge = it }
        Group {
            if (Build.VERSION.SDK_INT >= 31) {
                SwitchRow("Use the system colours", "Follows your wallpaper and the dark theme", config.systemColors) { on ->
                    Prefs.update { it.copy(systemColors = on) }
                }
            }
            val own = !config.systemColors || Build.VERSION.SDK_INT < 31
            ItemRow("Shape colour", null, enabled = own, onClick = { colorFor = 1 }, trailing = { ColorDot(config.color) })
            ItemRow("Icon colour", null, enabled = own, onClick = { colorFor = 2 }, trailing = { ColorDot(config.iconColor) })
        }
        Group {
            SliderRow("Opacity of the shape", config.opacity, 20..100, step = 5, label = { "$it %" }) { v -> Prefs.update { it.copy(opacity = v) } }
            SwitchRow("Outline", "A thin line around the shape, so it shows on any background", config.outline) { on ->
                Prefs.update { it.copy(outline = on) }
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

@Composable
fun AppLookScreen(back: () -> Unit) {
    val config by Prefs.config.collectAsState()
    Page("App icon and theme", back) {
        Group("App icon") {
            Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 4.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                IconSample(R.mipmap.ic_launcher, "Light", config.icon == IconChoice.LIGHT) { Prefs.update { it.copy(icon = IconChoice.LIGHT) } }
                IconSample(R.mipmap.ic_launcher_alt, "Dark", config.icon == IconChoice.TEAL) { Prefs.update { it.copy(icon = IconChoice.TEAL) } }
                IconSample(R.mipmap.ic_launcher_beach, "Beach", config.icon == IconChoice.BEACH) { Prefs.update { it.copy(icon = IconChoice.BEACH) } }
            }
            SwitchRow("Light or dark by theme", "The light icon in the light theme, the dark one in the dark theme", config.icon == IconChoice.AUTO) { on ->
                Prefs.update { it.copy(icon = if (on) IconChoice.AUTO else IconChoice.LIGHT) }
            }
        }
        Note("Beach follows no theme. Some launchers put the icon back in the app list when it changes.")
        Group("App theme") {
            SegmentedRow(listOf(ThemeMode.SYSTEM to "System", ThemeMode.LIGHT to "Light", ThemeMode.DARK to "Dark"), config.theme) { m ->
                Prefs.update { it.copy(theme = m) }
            }
            SwitchRow("Black dark theme", "Pure black backgrounds for OLED screens", config.blackTheme) { on ->
                Prefs.update { it.copy(blackTheme = on) }
            }
        }
    }
}
