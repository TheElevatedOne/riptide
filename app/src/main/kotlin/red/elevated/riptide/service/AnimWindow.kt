package red.elevated.riptide.service

import android.content.Context
import android.graphics.Canvas
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import red.elevated.riptide.anim.AnimRenderer
import red.elevated.riptide.anim.AnimStyle
import red.elevated.riptide.anim.Edge
import red.elevated.riptide.anim.ChoreographerFrames
import red.elevated.riptide.anim.SpringSystem

/**
 * The layer the swipe animation is drawn on: one window over the whole display that never takes a touch.
 * It stays attached for as long as the service runs and only hides its view between gestures, so no window has to
 * be created while a finger is already moving.
 */
class AnimWindow(private val context: Context, private val wm: WindowManager) {
    private val frames = ChoreographerFrames()
    private val springs = SpringSystem(frames)
    private val density = context.resources.displayMetrics.density
    private var sides: AnimRenderer = AnimStyle.BUBBLE.create(springs, density)
    private var bottom: AnimRenderer = AnimStyle.FLUID.create(springs, density)
    private var current: AnimRenderer? = null
    private var drawing = false
    private var attached = false

    private val view = object : View(context) {
        override fun onDraw(canvas: Canvas) {
            if (drawing) current?.draw(canvas)
        }
    }

    val isAttached: Boolean get() = attached && view.isAttachedToWindow

    private fun params() = WindowManager.LayoutParams(
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.TOP or Gravity.START
        edgeToEdge()
        title = "Riptide animation"
    }

    /** Returns false when the window manager refuses. */
    fun attach(): Boolean {
        if (isAttached) return true
        runCatching { wm.removeViewImmediate(view) }
        view.visibility = View.INVISIBLE
        attached = runCatching { wm.addView(view, params()) }.isSuccess
        return attached
    }

    fun detach() {
        frames.stop()
        drawing = false
        current = null
        runCatching { wm.removeViewImmediate(view) }
        attached = false
    }

    fun configure(sideStyle: AnimStyle, bottomStyle: AnimStyle, scaleSides: Float, scaleBottom: Float, color: Int, outline: Boolean) {
        if (drawing) finish()
        sides = sideStyle.create(springs, density)
        bottom = bottomStyle.create(springs, density)
        for ((r, s) in listOf(sides to scaleSides, bottom to scaleBottom)) {
            r.scale = s
            r.color = color
            r.outline = outline
            r.onInvalidate = view::invalidate
            r.onDismissed = { if (current === r) finish() }
        }
    }

    private fun finish() {
        drawing = false
        current = null
        view.invalidate()
        view.visibility = View.INVISIBLE
    }

    /** [triggerEdge] picks the style (sides or bottom), [edge] is where on the display it is drawn. */
    fun start(triggerEdge: Edge, edge: Edge, anchorX: Int, anchorY: Int, x: Float, y: Float) {
        if (!isAttached && !attach()) return
        val r = if (triggerEdge.vertical) sides else bottom
        current = r
        view.visibility = View.VISIBLE
        val w = view.width.takeIf { it > 0 } ?: Screen.size(wm).x
        val h = view.height.takeIf { it > 0 } ?: Screen.size(wm).y
        r.width = w
        r.height = h
        r.edge = edge
        r.touch.set(x, y)
        r.anchor.set(anchorX, anchorY)
        drawing = true
        r.prepare()
        view.invalidate()
    }

    fun move(anchorX: Int?, anchorY: Int?, x: Float, y: Float) {
        val r = current ?: return
        if (!drawing) return
        r.touch.set(x, y)
        if (anchorX != null) r.anchor.x = anchorX
        if (anchorY != null) r.anchor.y = anchorY
        r.update()
    }

    fun setIcon(icon: Drawable?) {
        if (drawing) current?.showIcon(icon)
    }

    fun dismiss() {
        if (drawing) current?.dismiss()
    }
}

/** Up to the very edge of the glass, also where the camera cut-out or a system bar is. */
internal fun WindowManager.LayoutParams.edgeToEdge() {
    if (Build.VERSION.SDK_INT >= 30) {
        layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        fitInsetsTypes = 0
    } else {
        layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
    }
}
