package red.elevated.riptide.ui

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.graphics.drawable.Drawable
import red.elevated.riptide.anim.AnimRenderer
import red.elevated.riptide.anim.AnimSpec
import red.elevated.riptide.anim.AnimStyle
import red.elevated.riptide.anim.ChoreographerFrames
import red.elevated.riptide.anim.Edge
import red.elevated.riptide.anim.SpringSystem
import kotlin.math.abs

/**
 * The swipe animation inside a settings screen, drawn by the very code the service uses. It plays one swipe
 * whenever a setting changes and holds the shape out; it can be dragged, and comes back after the finger lets go.
 */
@SuppressLint("ViewConstructor")
class AnimPreviewView(context: Context) : View(context) {
    private val frames = ChoreographerFrames()
    private val springs = SpringSystem(frames)
    private val density = resources.displayMetrics.density
    private var renderer: AnimRenderer? = null
    private var edge = Edge.LEFT
    private var icon: Drawable? = null
    private var active = false
    private var started = false
    private var shown = false
    private var downX = 0f
    private var downY = 0f
    private var demo: ValueAnimator? = null
    private var signature = ""

    /** [iconKey] names what [icon] shows, so that a new picture plays the swipe again. */
    fun configure(style: AnimStyle, spec: AnimSpec, edge: Edge, iconKey: String, icon: () -> Drawable?) {
        val sig = "$style $spec $edge $iconKey"
        if (sig == signature) return
        signature = sig
        demo?.cancel()
        this.edge = edge
        this.icon = icon()
        active = false
        renderer = style.create(springs, density, spec).also { r ->
            r.onInvalidate = ::invalidate
            r.onDismissed = {
                if (renderer === r) {
                    active = false
                    invalidate()
                }
            }
        }
        invalidate()
        post { playDemo() }
    }

    private fun begin(x: Float, y: Float) {
        val r = renderer ?: return
        r.width = width
        r.height = height
        r.edge = edge
        r.touch.set(x, y)
        if (edge == Edge.LEFT) r.anchor.set(0, y.toInt()) else r.anchor.set(x.toInt(), -1)
        active = true
        shown = false
        r.prepare()
    }

    private fun moveTo(x: Float, y: Float) {
        val r = renderer ?: return
        r.touch.set(x, y)
        r.update()
        val inward = if (edge == Edge.LEFT) x - downX else downY - y
        val show = inward > 24 * density
        if (show != shown) {
            shown = show
            r.showIcon(if (show) icon else null)
        }
    }

    private fun playDemo() {
        if (width == 0 || !isAttachedToWindow) return
        val reach = 150 * density
        downX = if (edge == Edge.LEFT) 0f else width / 2f
        downY = if (edge == Edge.LEFT) height / 2f else height.toFloat()
        begin(downX, downY)
        demo = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 420
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                val f = it.animatedValue as Float
                if (edge == Edge.LEFT) moveTo(reach * f, downY) else moveTo(downX, downY - reach * f)
            }
            start()
        }
    }

    private val replay = Runnable { if (!started) playDemo() }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                removeCallbacks(replay)
                demo?.cancel()
                renderer?.takeIf { active }?.dismiss()
                downX = if (edge == Edge.LEFT) 0f else e.x
                downY = if (edge == Edge.LEFT) e.y else height.toFloat()
                started = false
            }
            MotionEvent.ACTION_MOVE -> {
                if (!started && (abs(e.x - downX) > 8 * density || abs(e.y - downY) > 8 * density)) {
                    started = true
                    begin(e.x, e.y)
                }
                if (started) moveTo(e.x, e.y)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                renderer?.takeIf { active }?.dismiss()
                started = false
                // Back to the held-out shape, which is what the settings are judged by.
                removeCallbacks(replay)
                postDelayed(replay, 900)
            }
        }
        return true
    }

    override fun onDraw(canvas: Canvas) {
        if (active) renderer?.draw(canvas)
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(replay)
        demo?.cancel()
        frames.stop()
        super.onDetachedFromWindow()
    }
}
