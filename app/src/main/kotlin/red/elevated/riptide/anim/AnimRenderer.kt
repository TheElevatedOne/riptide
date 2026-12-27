package red.elevated.riptide.anim

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Point
import android.graphics.PointF
import android.graphics.drawable.Drawable
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToLong

/** The screen edge a trigger sits on. [gravity] is the number the original app stored. */
enum class Edge(val gravity: Int) {
    LEFT(3), RIGHT(5), TOP(48), BOTTOM(80);

    val vertical: Boolean get() = this == LEFT || this == RIGHT

    companion object {
        fun of(gravity: Int): Edge? = entries.firstOrNull { it.gravity == gravity }
    }
}

/**
 * The ways a swipe can be shown. The numbers 1 to 5 are the original app's; [usesLength] is false for the round
 * styles, which have no length along the edge to set.
 */
enum class AnimStyle(val id: Int, val usesLength: Boolean = true) {
    FLUID(1), BUBBLE(2), NONE(3, false), TEARDROP(4), ICON(5, false),
    PILL(6), CIRCLE(7, false), RING(8, false), SPIKE(9), GLOW(10), RIPPLE(11, false);

    fun create(springs: SpringSystem, density: Float, spec: AnimSpec): AnimRenderer = when (this) {
        FLUID -> FluidAnim(springs, density, spec)
        BUBBLE -> BubbleAnim(springs, density, spec)
        NONE -> NoAnim(springs, density, spec)
        TEARDROP -> TeardropAnim(springs, density, spec)
        ICON -> IconAnim(springs, density, spec)
        PILL -> PillAnim(springs, density, spec)
        CIRCLE -> CircleAnim(springs, density, spec)
        RING -> RingAnim(springs, density, spec)
        SPIKE -> SpikeAnim(springs, density, spec)
        GLOW -> GlowAnim(springs, density, spec)
        RIPPLE -> RippleAnim(springs, density, spec)
    }

    companion object {
        fun of(id: Int): AnimStyle = entries.firstOrNull { it.id == id } ?: NONE
    }
}

/**
 * What a renderer is drawn with. [length], [depth] and [icon] are factors of the style's own size: 1 is the size
 * the original app drew at its setting of 100 %.
 */
data class AnimSpec(
    val length: Float = 1f,
    val depth: Float = 1f,
    val icon: Float = 1f,
    val color: Int = Color.BLACK,
    /** The colour the icons are in; some styles draw a second element with it. */
    val accent: Int = Color.WHITE,
    val outline: Boolean = false,
    /** Multiplies the speed of the style's springs. */
    val speed: Float = 1f,
    /** 0 (none) to 20, or -1 for the style's own. */
    val bounce: Int = -1,
    /** A swipe let go of before the shape caught up still shows the whole shape before it leaves. */
    val complete: Boolean = false,
) {
    fun spring(bounciness: Double, speed: Double): SpringConfig = SpringConfig.fromBouncinessAndSpeed(
        if (bounce >= 0) bounce.toDouble() else bounciness,
        clamp(speed * this.speed, 1.0, 40.0),
    )

    private fun clamp(v: Double, lo: Double, hi: Double) = max(lo, min(hi, v))
}

/**
 * What is drawn while a finger pulls on an edge. The shapes and spring settings of the first five styles are those
 * of the original Fluid Navigation Gestures 2.0, so a swipe looks and settles the way it did there.
 */
abstract class AnimRenderer(protected val springs: SpringSystem, private val density: Float, protected val spec: AnimSpec) {
    var edge: Edge? = null
    var width = 0
    var height = 0

    protected val color: Int get() = spec.color
    protected val outline: Boolean get() = spec.outline

    /** Where the shape is rooted on the edge; -1 stands for the far side (width or height). */
    val anchor = Point(0, 0)

    /** The finger, in the overlay's coordinates. */
    val touch = PointF(0f, 0f)

    var dismissing = false
        protected set

    var onInvalidate: () -> Unit = {}
    var onDismissed: () -> Unit = {}

    /** Puts everything at rest on the edge, ready for a new touch. */
    abstract fun prepare()

    /** Follows [touch] and [anchor]. */
    abstract fun update()

    /** Lets go: the shape returns to the edge and [onDismissed] follows. */
    abstract fun dismiss()

    abstract fun draw(canvas: Canvas)

    /** The icon of the action that would run now, or null for none. */
    abstract fun showIcon(icon: Drawable?)

    protected fun anchorX() = if (anchor.x == -1) width else anchor.x
    protected fun anchorY() = if (anchor.y == -1) height else anchor.y

    /** Whole pixels, as the original rounded them. */
    protected fun dp(v: Float): Float = (v * max(density, 1f)).toInt().toFloat()

    /** A size along the edge, a depth out of it and an icon's size, each from its dp at 100 %. */
    protected fun len(atFull: Float): Int = (dp(atFull) * spec.length).toInt()
    protected fun deep(atFull: Float): Int = (dp(atFull) * spec.depth).toInt()
    protected fun iconPx(atFull: Float): Int = (dp(atFull) * spec.icon).toInt()

    /**
     * How wide the icon is in a shape that is [pull] deep: half of the depth and at most [atFull] dp, as in the
     * original, and with a larger icon setting up to four fifths of the depth.
     */
    protected fun iconBox(pull: Float, atFull: Float): Int =
        min(pull * min(0.5f * spec.icon, 0.8f), dp(atFull) * spec.icon).toInt()

    /** Jumps to where the springs are heading, for a still picture. */
    open fun snap() {}

    private val path = Path()

    /** Two cubic curves through seven points. */
    protected fun drawCurve(canvas: Canvas, paint: Paint, p: Array<PointF>) {
        path.rewind()
        path.moveTo(p[0].x, p[0].y)
        path.cubicTo(p[1].x, p[1].y, p[2].x, p[2].y, p[3].x, p[3].y)
        path.cubicTo(p[4].x, p[4].y, p[5].x, p[5].y, p[6].x, p[6].y)
        canvas.drawPath(path, paint)
    }

    protected fun drawIcon(canvas: Canvas, icon: Drawable?, cx: Int, cy: Int, size: Int, alpha: Float) {
        if (icon == null) return
        val half = size / 2
        icon.setBounds(cx - half, cy - half, cx + half, cy + half)
        icon.alpha = (255 * alpha).toInt()
        icon.draw(canvas)
    }

    protected val points = Array(7) { PointF() }
    protected fun pt(i: Int, x: Float, y: Float) = points[i].set(x, y)

    /** Calls back at most every 7 ms, so four springs that move together ask for one redraw. */
    protected inner class Throttled(private val block: () -> Unit) : SpringListener {
        private var last = 0L
        override fun onUpdate(spring: Spring) {
            val now = android.os.SystemClock.uptimeMillis()
            val skip = now - last <= 7
            last = now
            if (!skip) block()
        }
    }

    companion object {
        fun clamp(v: Float, lo: Float, hi: Float) = max(lo, min(hi, v))
        fun clamp(v: Int, lo: Int, hi: Int) = max(lo, min(hi, v))
        fun clamp(v: Double, lo: Double, hi: Double) = max(lo, min(hi, v))
        fun mapRange(v: Float, inLo: Float, inHi: Float, outLo: Float, outHi: Float) =
            outLo + (v - inLo) / (inHi - inLo) * (outHi - outLo)

        fun isDark(color: Int): Boolean =
            1.0 - (Color.red(color) * 0.299 + Color.green(color) * 0.587 + Color.blue(color) * 0.114) / 255.0 > 0.5

        fun withAlpha(color: Int, factor: Float): Int =
            Color.argb(Math.round(Color.alpha(color) * factor), Color.red(color), Color.green(color), Color.blue(color))
    }
}

/**
 * The part the fluid, bubble and icon styles share: a root on the edge and a tip that follows the finger, each on
 * two springs, and a fifth spring that fades the icon.
 */
abstract class TipAnim(
    springs: SpringSystem,
    density: Float,
    spec: AnimSpec,
    bounciness: Double,
    speed: Double,
    iconSpeed: Double = 20.0,
) : AnimRenderer(springs, density, spec) {
    private val main = spec.spring(bounciness, speed)
    private val iconConfig = SpringConfig.fromBouncinessAndSpeed(0.0, iconSpeed)
    protected val rootX = springs.createSpring()
    protected val rootY = springs.createSpring()
    protected val tipX = springs.createSpring()
    protected val tipY = springs.createSpring()
    protected val iconFade = springs.createSpring()
    protected var icon: Drawable? = null

    /** How far past [reach] the tip keeps following the finger, as a share of the extra distance. */
    protected abstract val stretch: Float

    /** How far from the edge the tip follows the finger one to one. */
    protected abstract fun reach(): Int

    init {
        val redraw = Throttled(::onSpringMoved)
        // The order matters: the first spring of a frame is the one that asks for the redraw.
        for (s in arrayOf(rootX, rootY, tipX, tipY)) {
            s.addListener(redraw)
            s.setCurrent(0.0)
            s.config = main
        }
        iconFade.setCurrent(0.0)
        iconFade.config = iconConfig
        iconFade.addListener(object : SpringListener {
            override fun onAtRest(spring: Spring) {
                if (spring.value == 0.0) icon = null
            }
        })
        // A spring can come to rest on a frame whose redraw was skipped, so its rest is watched as well.
        val arrived = object : SpringListener {
            override fun onAtRest(spring: Spring) {
                if (leaving) leave()
            }
        }
        tipX.addListener(arrived)
        tipY.addListener(arrived)
    }

    /** The finger is gone and the shape is still on its way out; it leaves once it is there. */
    private var leaving = false

    protected open fun onSpringMoved() {
        if (edge == null) return
        if (leaving && arrivedOut()) leave()
        if (dismissing && isHome()) finish() else onInvalidate()
    }

    /** Whether the tip has come most of the way from the edge to where it is heading. */
    private fun arrivedOut(): Boolean {
        val vertical = edge?.vertical ?: return true
        val tip = if (vertical) tipX else tipY
        val home = if (vertical) homeX() else homeY()
        return abs(tip.endValue - tip.value) <= 0.12 * abs(tip.endValue - home) + 1.0
    }

    private fun leave() {
        leaving = false
        tipX.setEnd(homeX())
        tipY.setEnd(homeY())
        iconFade.setEnd(0.0)
        if (isHome()) finish() else dismissing = true
    }

    protected fun homeX(): Double = when (edge) {
        Edge.LEFT -> 0.0
        Edge.RIGHT -> width.toDouble()
        Edge.TOP, Edge.BOTTOM -> rootX.value
        null -> 0.0
    }

    protected fun homeY(): Double = when (edge) {
        Edge.LEFT, Edge.RIGHT -> rootY.value
        Edge.BOTTOM -> height.toDouble()
        Edge.TOP, null -> 0.0
    }

    protected fun isHome(): Boolean = when (edge) {
        Edge.LEFT -> tipX.value.roundToLong() <= homeX()
        Edge.RIGHT -> tipX.value.roundToLong() >= homeX()
        Edge.TOP -> tipY.value.roundToLong() <= homeY()
        Edge.BOTTOM -> tipY.value.roundToLong() >= homeY()
        null -> true
    }

    protected open fun finish() {
        leaving = false
        tipY.setAtRest()
        tipX.setAtRest()
        rootY.setAtRest()
        rootX.setAtRest()
        dismissing = false
        icon = null
        onDismissed()
    }

    override fun prepare() {
        dismissing = false
        leaving = false
        rootX.setAtRest().setCurrent(anchorX().toDouble())
        rootY.setAtRest().setCurrent(anchorY().toDouble())
        tipX.setAtRest().setCurrent(homeX())
        tipY.setAtRest().setCurrent(homeY())
    }

    /** Where the tip should go for the finger's place: inside [reach] with it, beyond that only [stretch] of the way. */
    protected fun target(out: PointF) {
        var x = touch.x
        var y = touch.y
        when (edge) {
            Edge.LEFT -> {
                val c = clamp(touch.x.toInt(), 0, reach()).toFloat()
                x = c + abs(touch.x - c) * stretch
            }
            Edge.RIGHT -> {
                val c = clamp(touch.x.toInt(), width - reach(), width).toFloat()
                x = c - abs(touch.x - c) * stretch
            }
            Edge.TOP -> {
                val c = clamp(touch.y.toInt(), 0, reach()).toFloat()
                y = c + abs(touch.y - c) * stretch
            }
            Edge.BOTTOM -> {
                val c = clamp(touch.y.toInt(), height - reach(), height).toFloat()
                y = c - abs(touch.y - c) * stretch
            }
            null -> {}
        }
        out.set(x, y)
    }

    private val goal = PointF()

    override fun update() {
        rootX.setEnd(anchorX().toDouble())
        rootY.setEnd(anchorY().toDouble())
        target(goal)
        tipX.setEnd(goal.x.toDouble())
        tipY.setEnd(goal.y.toDouble())
    }

    override fun dismiss() {
        if (spec.complete && !dismissing && !arrivedOut()) leaving = true else leave()
    }

    override fun showIcon(icon: Drawable?) {
        if (dismissing) return
        if (icon == null) {
            iconFade.setEnd(0.0)
        } else {
            this.icon = icon
            iconFade.setEnd(1.0)
        }
    }

    protected fun iconAlpha() = clamp(iconFade.value, 0.0, 1.0).toFloat()

    override fun snap() {
        for (s in arrayOf(rootX, rootY, tipX, tipY)) s.setCurrent(s.endValue)
        iconFade.setCurrent(if (icon != null) 1.0 else 0.0)
    }

    protected val fill = Paint()
    protected val stroke = Paint()

    protected fun preparePaints(strokeDp: Float, fillColor: Int = color) {
        fill.isAntiAlias = true
        fill.style = Paint.Style.FILL_AND_STROKE
        fill.color = fillColor
        stroke.isAntiAlias = true
        stroke.style = Paint.Style.STROKE
        stroke.strokeWidth = dp(strokeDp)
        stroke.color = withAlpha(if (isDark(color)) Color.WHITE else 0xFF444444.toInt(), 0.1f)
    }
}

/** Draws nothing; the gesture still works. */
class NoAnim(springs: SpringSystem, density: Float, spec: AnimSpec) : AnimRenderer(springs, density, spec) {
    override fun prepare() {}
    override fun update() {}
    override fun draw(canvas: Canvas) {}
    override fun showIcon(icon: Drawable?) {}
    override fun dismiss() = onDismissed()
}
