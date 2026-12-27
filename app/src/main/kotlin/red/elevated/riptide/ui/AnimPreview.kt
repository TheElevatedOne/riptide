package red.elevated.riptide.ui

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import androidx.compose.ui.graphics.vector.ImageVector
import red.elevated.riptide.action.VectorIconDrawable
import red.elevated.riptide.anim.AnimRenderer
import red.elevated.riptide.anim.AnimStyle
import red.elevated.riptide.anim.ChoreographerFrames
import red.elevated.riptide.anim.Edge
import red.elevated.riptide.anim.SpringSystem
import kotlin.math.abs

/**
 * The swipe animation inside a settings screen, drawn by the very code the service uses. It can be dragged, and
 * it plays one swipe by itself whenever a setting changes.
 */
@SuppressLint("ViewConstructor")
class AnimPreviewView(context: Context) : View(context) {
    private val frames = ChoreographerFrames()
    private val springs = SpringSystem(frames)
    private val density = resources.displayMetrics.density
    private var renderer: AnimRenderer? = null
    private var edge = Edge.LEFT
    private var icon: VectorIconDrawable? = null
    private var active = false
    private var started = false
    private var shown = false
    private var downX = 0f
    private var downY = 0f
    private var demo: ValueAnimator? = null
    private var signature = ""

    fun configure(style: AnimStyle, scale: Float, color: Int, iconColor: Int, outline: Boolean, edge: Edge, vector: ImageVector) {
        val sig = "$style $scale $color $iconColor $outline $edge"
        if (sig == signature) return
        signature = sig
        demo?.cancel()
        this.edge = edge
        icon = VectorIconDrawable(vector, iconColor)
        active = false
        renderer = style.create(springs, density).also { r ->
            r.scale = scale
            r.color = color
            r.outline = outline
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
        val reach = 96 * density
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
        postDelayed({ if (demo?.isRunning != true && !started) renderer?.dismiss() }, 1300)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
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
                if (started) renderer?.dismiss()
                started = false
            }
        }
        return true
    }

    override fun onDraw(canvas: Canvas) {
        if (active) renderer?.draw(canvas)
    }

    override fun onDetachedFromWindow() {
        demo?.cancel()
        frames.stop()
        super.onDetachedFromWindow()
    }
}
