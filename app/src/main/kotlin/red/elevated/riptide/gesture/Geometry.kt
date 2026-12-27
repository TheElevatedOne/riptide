package red.elevated.riptide.gesture

import red.elevated.riptide.anim.Edge
import red.elevated.riptide.data.Trigger
import kotlin.math.max
import kotlin.math.min

/** A rectangle on the display, in pixels. Plain numbers, so the gesture code runs without Android. */
data class Box(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top

    fun contains(x: Float, y: Float): Boolean = x >= left && x < right && y >= top && y < bottom
}

/**
 * Where a trigger's strip lies on the display right now.
 * [edge] is the display edge it sits on, which in landscape differs from the trigger's own edge while triggers
 * stay on the phone's physical edges. [reversed] tells that its slots run the other way round then.
 */
data class Frame(val edge: Edge, val box: Box, val reversed: Boolean)

object Geometry {
    private const val MARGIN_ACROSS_DP = 24
    private const val MARGIN_ALONG_DP = 48

    /**
     * The original app's layout rules, but for one: a side strip that turns with the screen keeps the length it has
     * upright, as far as the edge goes. The original took the same share of an edge less than half as long, which left
     * the middle of it, where a thumb swipes in landscape, without a strip.
     *
     * [rotation] is Surface.ROTATION_*, [keyboardTop] the display row where the keyboard begins (or the display
     * height), which strips on the left and right stop above.
     */
    fun frame(
        displayW: Int,
        displayH: Int,
        rotation: Int,
        trigger: Trigger,
        rotateWithScreen: Boolean,
        density: Float,
        keyboardTop: Int = displayH,
    ): Frame {
        val landscape = rotation == 1 || rotation == 3
        val physical = landscape && !rotateWithScreen
        // The space the percentages are taken in: the display as it is, or as it would be upright.
        val w = if (physical) displayH else displayW
        val h = if (physical) displayW else displayH
        val maxW = (min(displayW, displayH) * if (physical || !landscape) 1.0f else 1.4f).toInt()
        val maxH = max(displayW, displayH)
        val marginX = (MARGIN_ACROSS_DP * density).toInt()
        val marginY = (MARGIN_ALONG_DP * density).toInt()
        val thick = max(1, (trigger.thickness * density).toInt())
        val side = trigger.edge.vertical

        val available = if (side) h - (if (physical) 0 else max(0, displayH - keyboardTop)) else w
        val usable = if (side) min(available, maxH) - marginY * 2 else min(w, maxW) - marginX * 2
        val whole = if (side && landscape && !physical) maxH - marginY * 2 else usable
        val length = max(thick, min(usable, whole * trigger.size / 100))
        val room = if (side) max(0, available - marginY * 2 - length) else max(0, w - marginX * 2 - length)
        val start = (if (side) marginY else marginX) + room * trigger.location / 100

        if (!physical) {
            val box = when (trigger.edge) {
                Edge.LEFT -> Box(0, start, thick, start + length)
                Edge.RIGHT -> Box(displayW - thick, start, displayW, start + length)
                Edge.TOP -> Box(start, 0, start + length, thick)
                Edge.BOTTOM -> Box(start, displayH - thick, start + length, displayH)
            }
            return Frame(trigger.edge, box, false)
        }
        // The phone lies on its side and the strip stays on the same piece of glass.
        return if (rotation == 1) {
            when (trigger.edge) {
                Edge.LEFT -> Frame(Edge.BOTTOM, Box(start, displayH - thick, start + length, displayH), false)
                Edge.RIGHT -> Frame(Edge.TOP, Box(start, 0, start + length, thick), false)
                // Laid out from the top as the original did, with the slots read backwards to make up for it.
                Edge.BOTTOM -> Frame(Edge.RIGHT, Box(displayW - thick, start, displayW, start + length), true)
                Edge.TOP -> Frame(Edge.LEFT, Box(0, start, thick, start + length), false)
            }
        } else {
            when (trigger.edge) {
                Edge.LEFT -> Frame(Edge.TOP, Box(displayW - start - length, 0, displayW - start, thick), false)
                Edge.RIGHT -> Frame(Edge.BOTTOM, Box(displayW - start - length, displayH - thick, displayW - start, displayH), false)
                Edge.BOTTOM -> Frame(Edge.LEFT, Box(0, start, thick, start + length), false)
                Edge.TOP -> Frame(Edge.RIGHT, Box(displayW - thick, start, displayW, start + length), false)
            }
        }
    }
}
