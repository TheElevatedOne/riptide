package red.elevated.riptide.service

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.os.Build
import android.os.SystemClock
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import red.elevated.riptide.anim.Edge
import red.elevated.riptide.data.Trigger
import red.elevated.riptide.gesture.Box
import red.elevated.riptide.gesture.Frame
import red.elevated.riptide.gesture.GestureRecognizer
import red.elevated.riptide.log.Journal
import red.elevated.riptide.nav.Device
import kotlin.math.max
import kotlin.math.min

/**
 * One trigger strip: a thin window on a display edge that takes the touches and hands them to a
 * [GestureRecognizer]. The window is never removed while the service runs. When gestures are paused it is only
 * made untouchable, because a service left without any window gets frozen by HyperOS.
 */
@SuppressLint("ViewConstructor")
class TriggerWindow(
    context: Context,
    private val wm: WindowManager,
    val edge: Edge,
    output: GestureRecognizer.Output,
    private val onTouchState: (TriggerWindow, Boolean) -> Unit,
) {
    val recognizer = GestureRecognizer(
        context.resources.displayMetrics.density,
        ViewConfiguration.get(context).scaledTouchSlop,
        output,
        SystemClock::uptimeMillis,
    )
    var frame: Frame = Frame(edge, Box(0, 0, 1, 1), false)
        private set
    private var touchable = true
    private var originX = 0
    private var originY = 0
    private var added = false
    private var pointerId = -1
    private var lastEvent = 0L
    private var applied: List<Any>? = null

    /** The time the current touch last sent anything, or 0 while no finger is down. */
    val touchingSince: Long get() = if (recognizer.active) lastEvent else 0L

    private val view = StripView(context)

    val isAttached: Boolean get() = added && view.isAttachedToWindow

    init {
        @SuppressLint("ClickableViewAccessibility")
        view.setOnTouchListener { _, e -> onTouch(e); true }
    }

    private fun onTouch(e: MotionEvent) {
        lastEvent = SystemClock.uptimeMillis()
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                // The strip was moved or switched off while this touch was on its way: it was aimed at something else.
                if (!touchable || !frame.box.contains(e.rawX, e.rawY)) return
                pointerId = e.getPointerId(0)
                recognizer.down(e.rawX, e.rawY)
                onTouchState(this, true)
            }
            MotionEvent.ACTION_MOVE -> {
                val i = e.findPointerIndex(pointerId)
                if (i >= 0) recognizer.move(e.getRawX(i), e.getRawY(i))
            }
            MotionEvent.ACTION_POINTER_UP -> {
                if (e.getPointerId(e.actionIndex) == pointerId) end(e, e.actionIndex, false)
            }
            MotionEvent.ACTION_UP -> end(e, 0, false)
            // The system took the touch for itself, or the window went away under the finger.
            MotionEvent.ACTION_CANCEL -> {
                if (recognizer.active) Journal.add("${edge.name.lowercase()}: the system took the touch away")
                end(e, 0, true)
            }
        }
    }

    private fun end(e: MotionEvent, index: Int, cancelled: Boolean) {
        if (!recognizer.active) return
        if (cancelled) recognizer.cancel() else recognizer.up(e.getRawX(index), e.getRawY(index))
        pointerId = -1
        onTouchState(this, false)
    }

    /** Ends a touch the system never finished. */
    fun abandonTouch() {
        if (!recognizer.active) return
        recognizer.cancel()
        pointerId = -1
        onTouchState(this, false)
    }

    private fun params() = WindowManager.LayoutParams(
        frame.box.width,
        frame.box.height,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            // Without it a second finger anywhere on the display would be sent to the strip as well.
            WindowManager.LayoutParams.FLAG_SPLIT_TOUCH or
            (if (touchable) 0 else WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE),
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.TOP or Gravity.START
        x = frame.box.left - originX
        y = frame.box.top - originY
        edgeToEdge()
        title = "Riptide trigger ${edge.name.lowercase()}"
    }

    /**
     * Places the strip. Returns false when the window manager refuses, which the caller retries.
     * A size or place change only reaches touches that begin after it.
     */
    fun apply(trigger: Trigger, frame: Frame, screen: Screen, touchable: Boolean, debug: Boolean): Boolean {
        val signature = listOf(frame, screen.originX, screen.originY, touchable, trigger.slots.size, trigger.opacity, debug)
        val same = signature == applied && isAttached
        applied = signature
        this.frame = frame
        this.touchable = touchable
        originX = screen.originX
        originY = screen.originY
        recognizer.trigger = trigger
        recognizer.frame = frame
        if (same) return true
        view.set(frame, trigger.slots.size, trigger.opacity, debug)
        return try {
            if (isAttached) {
                wm.updateViewLayout(view, params())
            } else {
                runCatching { wm.removeViewImmediate(view) }
                wm.addView(view, params())
                added = true
            }
            true
        } catch (e: RuntimeException) {
            added = false
            applied = null
            false
        }
    }

    fun setTouchable(touchable: Boolean): Boolean {
        if (this.touchable == touchable && isAttached) return true
        this.touchable = touchable
        applied = null
        if (!isAttached) return false
        return runCatching { wm.updateViewLayout(view, params()) }.isSuccess
    }

    fun remove() {
        abandonTouch()
        runCatching { wm.removeViewImmediate(view) }
        added = false
        applied = null
    }

    fun haptic(feedbackConstant: Int) {
        view.performHapticFeedback(feedbackConstant)
    }

    /** Draws the strip when the user made it visible, one bar per slot. */
    private class StripView(context: Context) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private var frame: Frame? = null
        private var slots = 1
        private var opacity = 0
        private var debug = false
        private val exclusion = listOf(Rect())
        private val density = resources.displayMetrics.density

        fun set(frame: Frame, slots: Int, opacity: Int, debug: Boolean) {
            this.frame = frame
            this.slots = max(1, slots)
            this.opacity = opacity
            this.debug = debug
            invalidate()
        }

        override fun onAttachedToWindow() {
            super.onAttachedToWindow()
            if (Device.isXiaomi || Build.VERSION.SDK_INT < 30) return
            // Android only keeps its own back swipe off 200 dp of an edge, unless the window asks for bars that hide
            // and come back on a swipe. A window that can never have the focus does not hide any bar by asking.
            windowInsetsController?.let {
                it.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                it.hide(WindowInsets.Type.navigationBars())
            }
        }

        override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
            super.onLayout(changed, left, top, right, bottom)
            // Keeps the system's own back gesture off these pixels.
            exclusion[0].set(0, 0, width, height)
            systemGestureExclusionRects = exclusion
        }

        override fun onDraw(canvas: Canvas) {
            val f = frame ?: return
            if (debug) canvas.drawColor(Color.argb(128, 255, 0, 0))
            if (opacity <= 0) return
            val thick = min(min(width, height).toFloat(), 4f * density)
            val length = max(width, height).toFloat()
            val seg = length / slots
            val gap = min(seg * 0.15f, 12f * density)
            val alpha = opacity * 255 / 100
            for (i in 0 until slots) {
                val a = i * seg + gap
                val b = (i + 1) * seg - gap
                for (pass in 0..1) {
                    // A dark rim under a light bar, so it shows on any background.
                    paint.color = if (pass == 0) Color.argb(alpha / 3, 0, 0, 0) else Color.argb(alpha, 255, 255, 255)
                    val grow = if (pass == 0) density else 0f
                    val t = thick + grow * 2
                    when (f.edge) {
                        Edge.LEFT -> canvas.drawRoundRect(-grow, a - grow, t - grow, b + grow, t / 2, t / 2, paint)
                        Edge.RIGHT -> canvas.drawRoundRect(width - t + grow, a - grow, width + grow, b + grow, t / 2, t / 2, paint)
                        Edge.TOP -> canvas.drawRoundRect(a - grow, -grow, b + grow, t - grow, t / 2, t / 2, paint)
                        Edge.BOTTOM -> canvas.drawRoundRect(a - grow, height - t + grow, b + grow, height + grow, t / 2, t / 2, paint)
                    }
                }
            }
        }
    }
}
