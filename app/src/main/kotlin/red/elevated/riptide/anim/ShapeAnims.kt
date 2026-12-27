package red.elevated.riptide.anim

import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.max
import kotlin.math.min

/**
 * The styles this app adds to the original's five. Each is drawn once, as if for the left edge: x is the distance
 * from the edge and y runs along it. A matrix then puts that picture on the edge in use, and the icon is drawn
 * after it, upright.
 */
abstract class LocalAnim(
    springs: SpringSystem,
    density: Float,
    spec: AnimSpec,
    bounciness: Double,
    speed: Double,
) : TipAnim(springs, density, spec, bounciness, speed) {
    private val matrix = Matrix()
    private val values = floatArrayOf(1f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f)

    /** How much of the finger's way along the edge the shape leans after it. */
    protected open val lagShare = 0.25f

    /** Where the icon goes, in the same left-edge terms; a width of 0 leaves it out. */
    protected var iconU = 0f
    protected var iconV = 0f
    protected var iconW = 0

    /** [pull] is how far the tip is out, [at] where on the edge the shape is rooted, [lean] its sideways lag. */
    protected abstract fun drawLocal(canvas: Canvas, pull: Float, at: Float, lean: Float)

    override fun prepare() {
        preparePaints(0.7f)
        super.prepare()
    }

    final override fun draw(canvas: Canvas) {
        val edge = edge ?: return
        val w = width.toFloat()
        val h = height.toFloat()
        val pull: Float
        val at: Float
        val along: Float
        when (edge) {
            Edge.LEFT -> {
                pull = tipX.value.toFloat(); at = rootY.value.toFloat(); along = tipY.value.toFloat()
                set(1f, 0f, 0f, 0f, 1f, 0f)
            }
            Edge.RIGHT -> {
                pull = w - tipX.value.toFloat(); at = rootY.value.toFloat(); along = tipY.value.toFloat()
                set(-1f, 0f, w, 0f, 1f, 0f)
            }
            Edge.TOP -> {
                pull = tipY.value.toFloat(); at = rootX.value.toFloat(); along = tipX.value.toFloat()
                set(0f, 1f, 0f, 1f, 0f, 0f)
            }
            Edge.BOTTOM -> {
                pull = h - tipY.value.toFloat(); at = rootX.value.toFloat(); along = tipX.value.toFloat()
                set(0f, 1f, 0f, -1f, 0f, h)
            }
        }
        iconW = 0
        val count = canvas.save()
        canvas.concat(matrix)
        drawLocal(canvas, max(pull, 0f), at, (along - at) * lagShare)
        canvas.restoreToCount(count)
        if (iconW <= 0) return
        val x = values[0] * iconU + values[1] * iconV + values[2]
        val y = values[3] * iconU + values[4] * iconV + values[5]
        drawIcon(canvas, icon, x.toInt(), y.toInt(), iconW, iconAlpha())
    }

    private fun set(a: Float, b: Float, c: Float, d: Float, e: Float, f: Float) {
        values[0] = a; values[1] = b; values[2] = c
        values[3] = d; values[4] = e; values[5] = f
        matrix.setValues(values)
    }

    /** 0 at the edge, 1 when the tip is as far out as it follows the finger one to one. */
    protected fun progress(pull: Float): Float = clamp(pull / max(reach(), 1), 0f, 1f)
}

/** "Pill": a tab with round corners that slides out of the edge. */
class PillAnim(springs: SpringSystem, density: Float, spec: AnimSpec) : LocalAnim(springs, density, spec, 4.0, 12.0) {
    override val stretch = 0.12f
    private val rect = RectF()

    override fun reach() = deep(44f)

    override fun drawLocal(canvas: Canvas, pull: Float, at: Float, lean: Float) {
        if (pull < 1f) return
        val half = len(48f).toFloat()
        val round = min(half, pull * 0.9f)
        val c = at + lean
        // The left corners lie outside the screen, so what shows is the tab alone.
        rect.set(-round - dp(2f), c - half, pull, c + half)
        canvas.drawRoundRect(rect, round, round, fill)
        if (outline) canvas.drawRoundRect(rect, round, round, stroke)
        iconU = pull / 2f
        iconV = c
        iconW = iconBox(pull, 24f)
    }
}

/** "Circle": a disc that comes out of the edge and floats beside it. */
class CircleAnim(springs: SpringSystem, density: Float, spec: AnimSpec) : LocalAnim(springs, density, spec, 6.0, 12.0) {
    override val stretch = 0.15f

    private fun diameter() = deep(46f)
    override fun reach() = diameter() + dp(10f).toInt()

    override fun drawLocal(canvas: Canvas, pull: Float, at: Float, lean: Float) {
        if (pull < 1f) return
        val d = diameter().toFloat()
        val rad = d / 2f * (0.7f + 0.3f * progress(pull))
        val cx = pull - d / 2f
        val cy = at + lean
        canvas.drawCircle(cx, cy, rad, fill)
        if (outline) canvas.drawCircle(cx, cy, rad, stroke)
        iconU = cx
        iconV = cy
        iconW = min(rad * 2f * 0.8f, rad * spec.icon).toInt()
    }
}

/** "Ring": a disc whose rim fills up, in the icons' colour, the further the finger pulls. */
class RingAnim(springs: SpringSystem, density: Float, spec: AnimSpec) : LocalAnim(springs, density, spec, 5.0, 12.0) {
    override val stretch = 0.1f
    private val oval = RectF()
    private val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    private fun diameter() = deep(52f)
    override fun reach() = diameter() + dp(10f).toInt()

    override fun drawLocal(canvas: Canvas, pull: Float, at: Float, lean: Float) {
        if (pull < 1f) return
        val rad = diameter() / 2f
        val cx = pull - rad
        val cy = at + lean
        canvas.drawCircle(cx, cy, rad, fill)
        if (outline) canvas.drawCircle(cx, cy, rad, stroke)
        val line = max(rad * 0.13f, dp(2f))
        val inset = line / 2f + rad * 0.12f
        oval.set(cx - rad + inset, cy - rad + inset, cx + rad - inset, cy + rad - inset)
        arc.strokeWidth = line
        arc.color = withAlpha(spec.accent, 0.2f)
        canvas.drawOval(oval, arc)
        arc.color = spec.accent
        canvas.drawArc(oval, -90f, 360f * progress(pull), false, arc)
        iconU = cx
        iconV = cy
        iconW = min((rad - inset - line) * 2f * 0.8f, rad * 0.9f * spec.icon).toInt()
    }
}

/** "Spike": a pointed fin that leans after the finger. */
class SpikeAnim(springs: SpringSystem, density: Float, spec: AnimSpec) : LocalAnim(springs, density, spec, 8.0, 11.0) {
    override val stretch = 0.3f
    override val lagShare = 0.5f
    private val path = Path()

    override fun reach() = deep(60f)

    override fun drawLocal(canvas: Canvas, pull: Float, at: Float, lean: Float) {
        if (pull < 1f) return
        val half = len(72f).toFloat()
        val e = -dp(1f)
        val tip = at + lean
        path.rewind()
        path.moveTo(e, at - half)
        path.cubicTo(e, at - half * 0.6f, pull * 0.55f, tip - half * 0.16f, pull, tip)
        path.cubicTo(pull * 0.55f, tip + half * 0.16f, e, at + half * 0.6f, e, at + half)
        path.close()
        canvas.drawPath(path, fill)
        if (outline) canvas.drawPath(path, stroke)
        iconU = pull * 0.3f
        iconV = at + lean * 0.3f
        iconW = min(pull * min(0.4f * spec.icon, 0.5f), dp(22f) * spec.icon).toInt()
    }
}

/** "Glow": light that spreads from the edge and fades out, without a hard outline. */
class GlowAnim(springs: SpringSystem, density: Float, spec: AnimSpec) : LocalAnim(springs, density, spec, 3.0, 12.0) {
    override val stretch = 0.25f
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun reach() = deep(64f)

    override fun prepare() {
        // One gradient of radius 1; the canvas is scaled to the size wanted, so nothing is made per frame.
        glow.shader = RadialGradient(
            0f, 0f, 1f,
            intArrayOf(color, withAlpha(color, 0.6f), withAlpha(color, 0f)),
            floatArrayOf(0f, 0.45f, 1f),
            Shader.TileMode.CLAMP,
        )
        super.prepare()
    }

    override fun drawLocal(canvas: Canvas, pull: Float, at: Float, lean: Float) {
        if (pull < 1f) return
        val out = pull * 1.7f
        val along = len(110f) * (0.45f + 0.55f * progress(pull))
        val count = canvas.save()
        canvas.translate(0f, at + lean)
        canvas.scale(out, along)
        canvas.drawRect(-1f, -1f, 1f, 1f, glow)
        canvas.restoreToCount(count)
        iconU = pull * 0.45f
        iconV = at + lean
        iconW = iconBox(pull, 24f)
    }
}

/** "Ripple": a half disc on the edge with two rings running ahead of it. */
class RippleAnim(springs: SpringSystem, density: Float, spec: AnimSpec) : LocalAnim(springs, density, spec, 9.0, 12.0) {
    override val stretch = 0.2f
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

    override fun reach() = deep(58f)

    override fun drawLocal(canvas: Canvas, pull: Float, at: Float, lean: Float) {
        if (pull < 1f) return
        val c = at + lean
        val core = pull * 0.62f
        ring.strokeWidth = max(pull * 0.035f, dp(1.5f))
        ring.color = withAlpha(color, 0.25f)
        canvas.drawCircle(0f, c, pull * 1.1f, ring)
        ring.color = withAlpha(color, 0.5f)
        canvas.drawCircle(0f, c, pull * 0.86f, ring)
        canvas.drawCircle(0f, c, core, fill)
        if (outline) canvas.drawCircle(0f, c, core, stroke)
        iconU = core * 0.48f
        iconV = c
        iconW = min(core * min(0.62f * spec.icon, 0.8f), dp(22f) * spec.icon).toInt()
    }
}
