package red.elevated.riptide.anim

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.Drawable

/**
 * "Teardrop": a round drop on a thin neck. When the finger lets go over an action the drop pops forward and
 * shrinks away while the neck falls back.
 */
class TeardropAnim(springs: SpringSystem, density: Float) : TipAnim(
    springs, density,
    SpringConfig.fromBouncinessAndSpeed(5.0, 5.0),
    SpringConfig.fromBouncinessAndSpeed(0.0, 20.0),
) {
    override val stretch = 0.25f
    private val lagShare = 0.1f
    private val dropX = springs.createSpring()
    private val dropY = springs.createSpring()

    /** The drop's size, 1 while held: [iconFade] of the shared part does that job here. */
    private val grow get() = iconFade
    private var armed = false

    init {
        val redraw = Throttled(::onSpringMoved)
        for (s in arrayOf(dropX, dropY)) {
            s.addListener(redraw)
            s.setCurrent(0.0)
            s.config = SpringConfig.fromBouncinessAndSpeed(0.0, 5.0)
        }
    }

    override fun reach() = sized(48f, 102f)
    private fun drop() = (mapRange(scale, 0.5f, 1.2f, dp(40f), dp(50f)) * grow.value).toInt()
    private fun span() = sized(156f, 192f)

    override fun prepare() {
        armed = false
        preparePaints(1.2f, Color.argb(255, Color.red(color), Color.green(color), Color.blue(color)))
        super.prepare()
        grow.setAtRest().setCurrent(1.0)
        dropX.setCurrent(homeX()).setAtRest()
        dropY.setCurrent(homeY()).setAtRest()
    }

    override fun update() {
        super.update()
        dropX.setEnd(tipX.endValue)
        dropY.setEnd(tipY.endValue)
    }

    override fun showIcon(icon: Drawable?) {
        if (dismissing) return
        this.icon = icon
        armed = icon != null
    }

    override fun dismiss() {
        val out = dp(16f).toInt() * if (edge == Edge.LEFT || edge == Edge.TOP || edge == null) 1 else -1
        grow.setEnd(if (armed) 0.0 else 1.0)
        dropX.setCurrent(tipX.value)
        dropX.setEnd(if (armed && edge?.vertical == true) tipX.value + out else homeX())
        dropY.setCurrent(tipY.value)
        dropY.setEnd(if (armed && edge?.vertical == false) tipY.value + out else homeY())
        if (edge == Edge.TOP || edge == Edge.BOTTOM) tipY.setEnd(homeY()) else tipX.setEnd(homeX())
        if (isHome()) finish() else dismissing = true
    }

    override fun draw(canvas: Canvas) {
        val edge = edge ?: return
        val ax = rootX.value.toInt()
        val ay = rootY.value.toInt()
        val span = span()
        val half = span / 2f
        val drop = drop()
        val rad = drop / 2f
        val popping = dismissing && armed
        val w = width.toFloat()
        val h = height.toFloat()
        val inset = -(dp(4f) * scale)
        val cx: Float
        val cy: Float
        val layer = canvas.saveLayerAlpha(0f, 0f, canvas.width.toFloat(), canvas.height.toFloat(), Color.alpha(color))
        when (edge) {
            Edge.LEFT -> {
                val tip = tipX.value.toInt().toFloat()
                val lag = (tipY.value.toInt() - ay) * lagShare
                val e = dp(-1f)
                val at = (if (popping) dropX else tipX).value.toInt() - drop
                val y = ay + lag
                val neck = tip - drop
                if (popping) {
                    val k = clamp(neck, 0f, 0.12f * half) + e
                    val s = 0.8f * rad
                    pt(0, e, ay - half)
                    pt(1, k, y)
                    pt(2, neck, y - s)
                    pt(3, neck, y)
                    pt(4, neck, s + y)
                    pt(5, k, y)
                    pt(6, e, ay + half)
                } else {
                    val bulge = mapRange(clamp(tip, 0f, reach().toFloat()), 0f, reach().toFloat(), half, -(span * 0.25f))
                    val x = e + neck + 0.55f * rad
                    val s = 0.85f * rad
                    pt(0, x, y + s)
                    pt(1, inset, y + bulge)
                    pt(2, inset, (span + ay).toFloat())
                    pt(3, inset, ay.toFloat())
                    pt(4, inset, (ay - span).toFloat())
                    pt(5, inset, y - bulge)
                    pt(6, x, y - s)
                }
                cx = at + rad
                cy = y
            }
            Edge.RIGHT -> {
                val pulled = (width - tipX.value.toInt()).toFloat()
                val lag = (tipY.value.toInt() - ay) * lagShare
                val e = w + dp(1f)
                val at = (if (popping) dropX else tipX).value.toInt()
                val y = lag + ay
                val neck = w - (pulled - drop)
                if (popping) {
                    val s = 0.8f * rad
                    pt(0, e, ay - half)
                    pt(1, e, y)
                    pt(2, neck, y - s)
                    pt(3, neck, y)
                    pt(4, neck, s + y)
                    pt(5, e, y)
                    pt(6, e, half + ay)
                } else {
                    val bulge = mapRange(clamp(pulled, 0f, reach().toFloat()), 0f, reach().toFloat(), span * 0.5f, -(span * 0.25f))
                    val x = neck - (rad - 0.55f * rad)
                    val s = 0.85f * rad
                    val far = w - inset
                    pt(0, x, y + s)
                    pt(1, far, y + bulge)
                    pt(2, far, (span + ay).toFloat())
                    pt(3, far, ay.toFloat())
                    pt(4, far, (ay - span).toFloat())
                    pt(5, far, y - bulge)
                    pt(6, x, y - s)
                }
                cx = at + rad
                cy = y
            }
            Edge.TOP -> {
                val tip = tipY.value.toInt().toFloat()
                val lag = (tipX.value.toInt() - ax) * lagShare
                val e = dp(-2f)
                val at = (if (popping) dropY else tipY).value.toInt()
                val x = ax + lag
                val neck = tip - drop
                if (popping) {
                    val k = clamp(neck, 0f, 0.12f * half) + e
                    val s = 0.8f * rad
                    pt(0, ax - half, e)
                    pt(1, ax.toFloat(), k)
                    pt(2, (ax - s) + lag, neck)
                    pt(3, ax + lag, neck)
                    pt(4, s + ax + lag, neck)
                    pt(5, ax.toFloat(), k)
                    pt(6, ax + half, e)
                } else {
                    val bulge = mapRange(clamp(tip, 0f, reach().toFloat()), 0f, reach().toFloat(), half, -(span * 0.25f))
                    val s = 0.85f * rad
                    val y = e + neck + 0.55f * rad
                    pt(0, x + s, y)
                    pt(1, ax + bulge, inset)
                    pt(2, (span + ax).toFloat(), inset)
                    pt(3, ax.toFloat(), inset)
                    pt(4, (ax - span).toFloat(), inset)
                    pt(5, ax - bulge, inset)
                    pt(6, x - s, y)
                }
                cx = x
                cy = at - rad
            }
            Edge.BOTTOM -> {
                val pulled = (height - tipY.value.toInt()).toFloat()
                val lag = (tipX.value.toInt() - ax) * lagShare
                val e = h + dp(1f)
                val at = (if (popping) dropY else tipY).value.toInt()
                val x = ax + lag
                val neck = pulled - drop
                if (popping) {
                    val k = (h - clamp(neck, 0f, half * 0.12f)) + dp(1f)
                    val s = 0.8f * rad
                    pt(0, ax - half, e)
                    pt(1, ax.toFloat(), k)
                    pt(2, (ax - s) + lag, h - neck)
                    pt(3, ax + lag, h - neck)
                    pt(4, s + ax + lag, h - neck)
                    pt(5, ax.toFloat(), k)
                    pt(6, ax + half, e)
                } else {
                    val bulge = mapRange(clamp(pulled, 0f, reach().toFloat()), 0f, reach().toFloat(), half, -(span * 0.25f))
                    val s = 0.85f * rad
                    val y = (h - neck) - (rad - 0.55f * rad)
                    val far = h - inset
                    pt(0, x + s, y)
                    pt(1, ax + bulge, far)
                    pt(2, (span + ax).toFloat(), far)
                    pt(3, ax.toFloat(), far)
                    pt(4, (ax - span).toFloat(), far)
                    pt(5, ax - bulge, far)
                    pt(6, x - s, y)
                }
                cx = x
                cy = at + rad
            }
        }
        if (outline) {
            drawCurve(canvas, stroke, points)
            canvas.drawCircle(cx, cy, rad, stroke)
        }
        drawCurve(canvas, fill, points)
        canvas.drawCircle(cx, cy, rad, fill)
        drawIcon(canvas, icon, cx.toInt(), cy.toInt(), (drop * 0.5f).toInt(), 1f)
        canvas.restoreToCount(layer)
    }
}
