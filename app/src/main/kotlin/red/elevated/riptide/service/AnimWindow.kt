package red.elevated.riptide.service

import android.content.Context
import android.graphics.Canvas
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import red.elevated.riptide.anim.AnimRenderer
import red.elevated.riptide.anim.AnimSpec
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
    private var sides: AnimRenderer = AnimStyle.NONE.create(springs, density, AnimSpec())
    private var bottom: AnimRenderer = AnimStyle.NONE.create(springs, density, AnimSpec())
    private var current: AnimRenderer? = null
    private var drawing = false
    private var attached = false

    /** Android 10 leaves the navigation bar out of a window that asks for all there is, so there the place is given. */
    private var legacyPlace: Rect? = null

    private val view = object : View(context) {
        override fun onDraw(canvas: Canvas) {
            val r = current ?: return
            if (!drawing) return
            // The display turned under the swipe, which may be the swipe's own doing: Back out of a video in landscape.
            // The edge the shape hangs on is gone, and anywhere else it would stand in the middle of the picture.
            if ((width > height) == (r.width > r.height)) r.draw(canvas)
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
        legacyPlace?.let {
            width = it.width()
            height = it.height()
            x = it.left
            y = it.top
        }
    }

    /** Covers the display as it is now; from Android 11 on the window does so by itself. */
    fun place(screen: Screen) {
        if (Build.VERSION.SDK_INT >= 30) return
        val place = Rect(0, 0, screen.width, screen.height).apply { offset(-screen.originX, -screen.originY) }
        if (place == legacyPlace) return
        legacyPlace = place
        if (isAttached) runCatching { wm.updateViewLayout(view, params()) }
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

    fun configure(sideStyle: AnimStyle, sideSpec: AnimSpec, bottomStyle: AnimStyle, bottomSpec: AnimSpec) {
        if (drawing) finish()
        sides = sideStyle.create(springs, density, sideSpec)
        bottom = bottomStyle.create(springs, density, bottomSpec)
        for (r in arrayOf(sides, bottom)) {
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

    /**
     * [screen] is the display the strips are laid out for, [triggerEdge] picks the style (sides or bottom) and [edge]
     * is where on the display it is drawn.
     *
     * The size must not come from the view: while hidden it is not told that the display turned, so on the first swipe
     * after a turn it still has the old size and the shape would hang on an edge in the middle of the picture.
     */
    fun start(screen: Screen, triggerEdge: Edge, edge: Edge, anchorX: Int, anchorY: Int, x: Float, y: Float) {
        if (!isAttached && !attach()) return
        val r = if (triggerEdge.vertical) sides else bottom
        current = r
        view.visibility = View.VISIBLE
        r.width = screen.width
        r.height = screen.height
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
