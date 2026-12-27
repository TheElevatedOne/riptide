package red.elevated.riptide.anim

import android.graphics.Canvas
import kotlin.math.min

/** "Fluid": a wave pulled out of the edge whose tip trails the finger sideways. */
class FluidAnim(springs: SpringSystem, density: Float) : TipAnim(
    springs, density,
    SpringConfig.fromBouncinessAndSpeed(7.0, 10.0),
    SpringConfig.fromBouncinessAndSpeed(0.0, 20.0),
) {
    override val stretch = 0.2f
    private val lagShare = 0.4f

    override fun reach() = sized(48f, 72f)
    private fun iconSize() = sized(32f, 48f)
    private fun span() = sized(100f, 148f)

    override fun prepare() {
        preparePaints(0.7f)
        super.prepare()
    }

    override fun draw(canvas: Canvas) {
        val ax = rootX.value.toInt()
        val ay = rootY.value.toInt()
        val span = span()
        val half = span / 2f
        val cx: Int
        val cy: Int
        val size: Int
        when (edge) {
            Edge.LEFT -> {
                val tip = tipX.value.toInt()
                val lag = (tipY.value.toInt() - ay) * lagShare
                val e = dp(-1f)
                val x = tip.toFloat()
                val y = ay + lag
                pt(0, e, (ay - span).toFloat())
                pt(1, e, (ay - span) + half)
                pt(2, x, y - half)
                pt(3, x, y)
                pt(4, x, y + half)
                pt(5, e, (span + ay) - half)
                pt(6, e, (ay + span).toFloat())
                size = min(tip / 2, iconSize() / 2)
                cx = (x / 2f).toInt()
                cy = (ay + lag * 0.7f).toInt()
            }
            Edge.RIGHT -> {
                val pulled = width - tipX.value.toFloat()
                val lag = (tipY.value.toInt() - ay) * lagShare
                val e = width + dp(1f)
                val x = width - pulled
                val y = ay + lag
                pt(0, e, (ay - span).toFloat())
                pt(1, e, (ay - span) + half)
                pt(2, x, y - half)
                pt(3, x, y)
                pt(4, x, y + half)
                pt(5, e, (span + ay) - half)
                pt(6, e, (ay + span).toFloat())
                val h = pulled / 2
                size = min(h.toInt(), iconSize() / 2)
                cx = (width - h).toInt()
                cy = (ay + lag * 0.7f).toInt()
            }
            Edge.TOP -> {
                val tip = tipY.value.toInt()
                val lag = (tipX.value.toInt() - ax) * lagShare
                val e = dp(-1f)
                // The top edge leans the other way in the original; kept.
                val x = ax - lag
                val y = tip.toFloat()
                pt(0, (ax - span).toFloat(), e)
                pt(1, (ax - span) + half, e)
                pt(2, x - half, y)
                pt(3, x, y)
                pt(4, x + half, y)
                pt(5, (span + ax) - half, e)
                pt(6, (ax + span).toFloat(), e)
                size = min(tip / 2, iconSize() / 2)
                cx = (ax + lag * 0.7f).toInt()
                cy = (y / 2f).toInt()
            }
            Edge.BOTTOM -> {
                val pulled = height - tipY.value.toFloat()
                val lag = (tipX.value.toInt() - ax) * lagShare
                val e = height + dp(1f)
                val x = ax + lag
                val y = height - pulled
                pt(0, (ax - span).toFloat(), e)
                pt(1, (ax - span) + half, e)
                pt(2, x - half, y)
                pt(3, x, y)
                pt(4, x + half, y)
                pt(5, (span + ax) - half, e)
                pt(6, (ax + span).toFloat(), e)
                val h = pulled / 2
                size = min(h.toInt(), iconSize() / 2)
                cx = (ax + lag * 0.7f).toInt()
                cy = (height - h).toInt()
            }
            null -> return
        }
        drawCurve(canvas, fill, points)
        if (outline) drawCurve(canvas, stroke, points)
        drawIcon(canvas, icon, cx, cy, size, iconAlpha())
    }
}

/** "Bubble": a rounder bump that stays where the swipe began and only grows with the finger. */
class BubbleAnim(springs: SpringSystem, density: Float) : TipAnim(
    springs, density,
    SpringConfig.fromBouncinessAndSpeed(0.0, 10.0),
    SpringConfig.fromBouncinessAndSpeed(0.0, 20.0),
) {
    override val stretch = 0f

    override fun reach() = sized(24f, 36f)
    private fun iconSize() = sized(24f, 48f)
    private fun span() = sized(90f, 164f)

    override fun prepare() {
        preparePaints(0.7f)
        super.prepare()
    }

    override fun draw(canvas: Canvas) {
        val ax = rootX.value.toInt()
        val ay = rootY.value.toInt()
        val span = span()
        val half = span / 2f
        val neck = half * 0.6f
        val cx: Int
        val cy: Int
        val size: Int
        when (edge) {
            Edge.LEFT, Edge.RIGHT -> {
                val left = edge == Edge.LEFT
                val e = if (left) -dp(1f) else width + dp(1f)
                val shoulder = 0.85f * half
                val x = tipX.value.toInt().toFloat()
                val y = ay.toFloat()
                pt(0, e, (ay - span).toFloat())
                pt(1, e, (ay - span) + shoulder)
                pt(2, x, y - neck)
                pt(3, x, y)
                pt(4, x, neck + y)
                pt(5, e, (span + ay) - shoulder)
                pt(6, e, (ay + span).toFloat())
                if (left) {
                    cx = (x / 2).toInt()
                    size = min(x.toInt() / 2, iconSize() / 2)
                } else {
                    cx = (width - (width - x) / 2).toInt()
                    size = min((width - x).toInt() / 2, iconSize() / 2)
                }
                cy = y.toInt()
            }
            Edge.TOP, Edge.BOTTOM -> {
                val top = edge == Edge.TOP
                val e = if (top) -dp(1f) else height + dp(1f)
                val shoulder = (if (top) 0.7f else 0.85f) * half
                val x = ax.toFloat()
                val y = tipY.value.toInt().toFloat()
                pt(0, (ax - span).toFloat(), e)
                pt(1, (ax - span) + shoulder, e)
                pt(2, x - neck, y)
                pt(3, x, y)
                pt(4, neck + x, y)
                pt(5, (span + ax) - shoulder, e)
                pt(6, (ax + span).toFloat(), e)
                cx = x.toInt()
                if (top) {
                    cy = (y / 2f).toInt()
                    size = min(y / 2f, iconSize() / 2f).toInt()
                } else {
                    cy = (y + (height - y) / 2).toInt()
                    size = min((height - y) / 2, iconSize() / 2f).toInt()
                }
            }
            null -> return
        }
        drawCurve(canvas, fill, points)
        if (outline) drawCurve(canvas, stroke, points)
        drawIcon(canvas, icon, cx, cy, size, iconAlpha())
    }
}
