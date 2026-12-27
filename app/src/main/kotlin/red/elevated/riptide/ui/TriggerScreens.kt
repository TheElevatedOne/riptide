package red.elevated.riptide.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BorderBottom
import androidx.compose.material.icons.rounded.BorderLeft
import androidx.compose.material.icons.rounded.BorderRight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import red.elevated.riptide.action.Action
import red.elevated.riptide.anim.Edge
import red.elevated.riptide.data.ActionRef
import red.elevated.riptide.data.Config
import red.elevated.riptide.data.Prefs
import red.elevated.riptide.data.Slot
import red.elevated.riptide.data.Trigger
import red.elevated.riptide.gesture.Geometry

private val edges = listOf(Edge.LEFT, Edge.RIGHT, Edge.BOTTOM)

internal fun Edge.title() = when (this) {
    Edge.LEFT -> "Left edge"
    Edge.RIGHT -> "Right edge"
    Edge.BOTTOM -> "Bottom edge"
    Edge.TOP -> "Top edge"
}

private fun Edge.icon() = when (this) {
    Edge.LEFT -> Icons.Rounded.BorderLeft
    Edge.RIGHT -> Icons.Rounded.BorderRight
    else -> Icons.Rounded.BorderBottom
}

/** A small phone with the strips where they will be, the chosen one in the accent colour. */
@Composable
fun PhonePreview(config: Config, highlight: Edge?, modifier: Modifier = Modifier) {
    val body = MaterialTheme.colorScheme.surfaceContainerHighest
    val rim = MaterialTheme.colorScheme.outline
    val on = MaterialTheme.colorScheme.primary
    val dim = MaterialTheme.colorScheme.outlineVariant
    val gap = MaterialTheme.colorScheme.surfaceContainerHighest
    Box(modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.height(232.dp).aspectRatio(1080f / 2340f)) {
            val r = CornerRadius(20.dp.toPx())
            drawRoundRect(body, cornerRadius = r)
            drawRoundRect(rim, cornerRadius = r, style = Stroke(1.5.dp.toPx()))
            val k = size.width / 1080f
            val thick = 5.dp.toPx()
            for (t in config.triggers) {
                if (!t.enabled || t.edge == Edge.TOP) continue
                val b = Geometry.frame(1080, 2340, 0, t, false, 3f).box
                val color = if (highlight == null || highlight == t.edge) on else dim
                val vertical = t.edge.vertical
                val left = when (t.edge) {
                    Edge.RIGHT -> size.width - thick
                    else -> b.left * k
                }
                val top = if (t.edge == Edge.BOTTOM) size.height - thick else b.top * k
                val w = if (vertical) thick else b.width * k
                val h = if (vertical) b.height * k else thick
                drawRoundRect(color, Offset(left, top), Size(w, h), CornerRadius(thick / 2))
                val n = t.slots.size
                for (i in 1 until n) {
                    // The cuts between the sections.
                    if (vertical) drawRect(gap, Offset(left, top + h * i / n - 1.dp.toPx()), Size(w, 2.dp.toPx()))
                    else drawRect(gap, Offset(left + w * i / n - 1.dp.toPx(), top), Size(2.dp.toPx(), h))
                }
            }
        }
    }
}

@Composable
internal fun actionLabel(ref: ActionRef): String = actionText(LocalContext.current, ref)

private fun summary(t: Trigger, ctx: android.content.Context): String {
    if (!t.enabled) return "Off"
    return t.slots.joinToString(" · ") { s ->
        actionText(ctx, s.primary) + if (s.secondary.isSet) " / " + actionText(ctx, s.secondary) else ""
    }
}

@Composable
fun TriggersScreen(go: (String) -> Unit, back: () -> Unit) {
    val ctx = LocalContext.current
    val config by Prefs.config.collectAsState()
    Page("Triggers", back) {
        PhonePreview(config, null)
        Group("Edges") {
            for (edge in edges) {
                val t = config.trigger(edge) ?: Trigger.default(edge)
                ItemRow(
                    edge.title(), summary(t, ctx), edge.icon(),
                    onClick = { go("trigger:${edge.name}") },
                    trailing = { Switch(checked = t.enabled, onCheckedChange = { on -> Prefs.update { it.withTrigger(t.copy(enabled = on)) } }) },
                )
            }
        }
        Group("When the phone is turned") {
            SwitchRow(
                "Turn the triggers with the screen",
                if (config.rotateTriggers) "Left stays on the left as you see it" else "Each trigger stays on its piece of glass",
                config.rotateTriggers,
            ) { on -> Prefs.update { it.copy(rotateTriggers = on) } }
        }
        Group("Help") {
            SwitchRow("Show the trigger zones", "Tints the touch strips red so you can see where they are", config.showTriggers) { on ->
                Prefs.update { it.copy(showTriggers = on) }
            }
        }
    }
}

private fun sectionName(edge: Edge, i: Int, n: Int): String = when {
    n == 1 -> "Whole strip"
    edge.vertical && n == 2 -> listOf("Upper half", "Lower half")[i]
    edge.vertical && n == 3 -> listOf("Upper third", "Middle", "Lower third")[i]
    !edge.vertical && n == 2 -> listOf("Left half", "Right half")[i]
    !edge.vertical && n == 3 -> listOf("Left", "Middle", "Right")[i]
    else -> "Section ${i + 1} of $n"
}

@Composable
fun TriggerEditScreen(edge: Edge, back: () -> Unit) {
    val config by Prefs.config.collectAsState()
    val t = config.trigger(edge) ?: Trigger.default(edge)
    val set: ((Trigger) -> Trigger) -> Unit = { change ->
        Prefs.update { c -> c.withTrigger(change(c.trigger(edge) ?: Trigger.default(edge))) }
    }
    var picking by remember { mutableStateOf<Pair<String, (ActionRef) -> Unit>?>(null) }
    val pick: (String, (ActionRef) -> Unit) -> Unit = { title, done -> picking = title to done }

    Page(edge.title(), back, actions = { TextButton(onClick = { set { Trigger.default(edge) } }) { Text("Reset") } }) {
        PhonePreview(config, edge)
        Group {
            SwitchRow("Use this edge", null, t.enabled) { on -> set { it.copy(enabled = on) } }
        }
        Group("Position and size") {
            SliderRow("Position", t.location, 0..100, label = { "$it %" }, enabled = t.enabled) { v -> set { it.copy(location = v) } }
            SliderRow("Length", t.size, 10..100, step = 5, label = { "$it %" }, enabled = t.enabled) { v -> set { it.copy(size = v) } }
            SliderRow("Sensitivity (strip width)", t.thickness, 4..40, label = { "$it dp" }, enabled = t.enabled) { v -> set { it.copy(thickness = v) } }
            SliderRow("Visibility", t.opacity, 0..100, step = 5, label = { if (it == 0) "Hidden" else "$it %" }, enabled = t.enabled) { v -> set { it.copy(opacity = v) } }
        }
        Group("Sections") {
            val counts = (1..if (edge.vertical) 3 else Trigger.MAX_SLOTS).map { it to it.toString() }
            SegmentedRow(counts, t.slots.size) { n ->
                set { old -> old.copy(slots = List(n) { i -> old.slots.getOrNull(i) ?: Slot() }) }
            }
        }
        t.slots.forEachIndexed { i, slot ->
            Group(sectionName(edge, i, t.slots.size)) {
                val put: ((Slot) -> Slot) -> Unit = { change ->
                    set { old -> old.copy(slots = old.slots.mapIndexed { j, s -> if (j == i) change(s) else s }) }
                }
                ActionRow("Swipe", slot.primary) { pick("Swipe") { a -> put { it.copy(primary = a) } } }
                ActionRow("Swipe and hold", slot.secondary, none = "Same as the swipe") { pick("Swipe and hold") { a -> put { it.copy(secondary = a) } } }
            }
        }
        Group("Swipe along the edge") {
            val first = if (edge.vertical) "Upwards" else "To the left"
            val second = if (edge.vertical) "Downwards" else "To the right"
            ActionRow(first, t.alongStart) { pick(first) { a -> set { it.copy(alongStart = a) } } }
            ActionRow(second, t.alongEnd) { pick(second) { a -> set { it.copy(alongEnd = a) } } }
        }
        Group("Speed") {
            SwitchRow("Run the swipe action at once", "Without waiting for the finger to lift. No hold action then.", t.instantPrimary) { on ->
                set { it.copy(instantPrimary = on) }
            }
            SwitchRow("Run the hold action at once", "As soon as the hold time is over", t.instantSecondary, enabled = !t.instantPrimary) { on ->
                set { it.copy(instantSecondary = on) }
            }
        }
    }

    picking?.let { (title, done) ->
        ActionPicker(title, onDismiss = { picking = null }) { action ->
            done(action)
            picking = null
        }
    }
}

@Composable
private fun ActionRow(title: String, action: ActionRef, none: String? = null, onClick: () -> Unit) {
    val info = Action.info(action.type)
    ItemRow(title, none.takeUnless { action.isSet } ?: actionLabel(action), onClick = onClick, leading = { ActionIcon(action, info.icon) })
}
