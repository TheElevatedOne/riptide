package red.elevated.riptide.gesture

import red.elevated.riptide.anim.Edge
import red.elevated.riptide.data.ActionRef
import red.elevated.riptide.data.Slot
import red.elevated.riptide.data.Trigger
import kotlin.math.abs
import kotlin.math.max

/**
 * Turns the touches on one trigger strip into Riptide's gestures, with the distances and timings of the original app:
 *
 * - pull into the screen 24 dp and one of the strip's slots is picked (the part of the strip under the finger);
 *   within 56 dp the pick still follows the finger sideways, beyond that it is locked,
 * - let go: the slot's quick-swipe action runs,
 * - pull 102 dp and stay out for [holdMs]: the slot's swipe-and-hold action is picked instead, if it has one,
 * - slide 40 dp along the strip instead of into the screen: the strip's own "along" action runs at once.
 *
 * It knows nothing of Android: coordinates are display pixels and the clock is handed in, so it is tested on the PC.
 */
class GestureRecognizer(
    private val density: Float,
    private val touchSlop: Int,
    private val out: Output,
    private val now: () -> Long,
) {
    interface Output {
        /** A finger came down: get the animation layer ready. */
        fun onTouch(frame: Frame)

        /** The swipe has a direction: start drawing. -1 for an anchor means the far edge. */
        fun onStart(edge: Edge, anchorX: Int, anchorY: Int, x: Float, y: Float)

        /** The finger moved. A null anchor stays where it was. */
        fun onMove(anchorX: Int?, anchorY: Int?, x: Float, y: Float)

        /** Another slot or its other action is picked now; [action] is null when nothing is. */
        fun onPick(action: ActionRef?, feedback: Boolean)

        fun onAction(action: ActionRef, x: Int, y: Int)

        /** A buzz without a pick, for the along-the-strip gestures. */
        fun onFeedback()

        /** The animation goes back into the edge. */
        fun onRelease()

        /** The finger came up again without ever moving: a tap that was meant for what is under the strip. */
        fun onTap(x: Float, y: Float) {}

        /** Call [tick] in [ms] milliseconds unless the touch ended. */
        fun schedule(ms: Long)
    }

    var trigger: Trigger = Trigger.default(Edge.BOTTOM)
    var frame: Frame = Frame(Edge.BOTTOM, Box(0, 0, 0, 0), false)
    var rotation = 0
    var holdMs = 130L

    /** While set, the first swipe of a touch only buzzes; a swipe within [CONFIRM_MS] after it works. */
    var needsConfirm = false

    /**
     * On the bottom edge a slide along the strip only counts when it begins below this display row. While a keyboard is
     * up that is where its keys end: a thumb that slides over the space bar is not switching apps.
     */
    var alongBelow = 0

    private val lockDist = dp(8)
    private val pickDist = dp(24)
    private val pickDistInstant = dp(16)
    private val followDist = dp(56)
    private val holdDist = dp(102)
    private val alongDist = dp(40)
    private val alongSlack = dp(14)
    private val confirmDist = dp(16)

    private var down = false
    private var downX = 0f
    private var downY = 0f
    private var lastX = 0f
    private var lastY = 0f
    private var scrolling = false
    private var locked = false
    private var started = false
    private var done = false
    private var alongChecked = false
    private var index = -1
    private var secondary = false
    private var holdStart = -1L
    private var lastConfirm = 0L
    private var downTime = 0L

    val active: Boolean get() = down

    private fun dp(v: Int) = (v * max(density, 1f)).toInt()

    private fun reset() {
        index = -1
        secondary = false
        holdStart = -1L
        done = false
        alongChecked = false
        scrolling = false
        locked = false
        started = false
    }

    fun down(x: Float, y: Float) {
        reset()
        down = true
        downX = x
        downY = y
        lastX = x
        lastY = y
        downTime = now()
        out.onTouch(frame)
    }

    fun move(x: Float, y: Float) {
        if (!down) return
        val dx = x - downX
        val dy = y - downY
        if (!scrolling) {
            // Android's gesture detector reports nothing inside the touch slop.
            if (dx * dx + dy * dy <= touchSlop.toFloat() * touchSlop) return
            scrolling = true
        } else if (abs(x - lastX) < 1f && abs(y - lastY) < 1f) {
            return
        }
        lastX = x
        lastY = y
        if (!locked && (abs(dx) > lockDist || abs(dy) > lockDist)) {
            locked = true
            start(x, y)
        }
        scroll(x, y)
    }

    /** Lets time pass for a finger that holds still. */
    fun tick() {
        if (down && scrolling) scroll(lastX, lastY)
    }

    fun up(x: Float, y: Float) {
        if (!down) return
        down = false
        if (started && !done && index != -1) {
            slot(index)?.let { run(if (secondary) it.secondary else it.primary, x, y) }
        }
        out.onRelease()
        if (!scrolling && now() - downTime <= TAP_MS) out.onTap(x, y)
        reset()
    }

    fun cancel() {
        if (!down) return
        down = false
        out.onRelease()
        reset()
    }

    private fun start(x: Float, y: Float) {
        if (!trigger.hasSlotAction) return
        val ax: Int
        val ay: Int
        when (frame.edge) {
            Edge.LEFT -> { ax = 0; ay = y.toInt() }
            Edge.RIGHT -> { ax = -1; ay = y.toInt() }
            Edge.TOP -> { ax = x.toInt(); ay = 0 }
            Edge.BOTTOM -> { ax = x.toInt(); ay = -1 }
        }
        started = true
        out.onStart(frame.edge, ax, ay, x, y)
    }

    private fun scroll(x: Float, y: Float) {
        val dx = x - downX
        val dy = y - downY
        val box = frame.box

        if (!done && needsConfirm && max(abs(dx), abs(dy)) > confirmDist && lastConfirm + CONFIRM_MS < now()) {
            lastConfirm = now()
            finishWithFeedback()
        }

        if (!done && !alongChecked && max(abs(dx), abs(dy)) > alongDist) {
            alongChecked = true
            val horizontal = if (dx > 0) Edge.RIGHT else Edge.LEFT
            val verticalDir = if (dy > 0) Edge.BOTTOM else Edge.TOP
            val dir = if (frame.edge.vertical) {
                if (abs(dx) > alongSlack) horizontal else if (abs(dx) > abs(dy)) horizontal else verticalDir
            } else {
                if (abs(dy) > alongSlack) verticalDir else if (abs(dx) > abs(dy)) horizontal else verticalDir
            }
            val action = alongAction(dir).takeUnless { frame.edge == Edge.BOTTOM && downY < alongBelow }
            if (action != null) {
                out.onPick(action, false)
                pullOut(x, y)
                out.onAction(action, x.toInt(), y.toInt())
                finishWithFeedback()
            }
        }

        if (!started || done) return

        val count = trigger.slots.size
        val inward = when (frame.edge) {
            Edge.LEFT -> x - downX
            Edge.RIGHT -> downX - x
            Edge.TOP -> y - downY
            Edge.BOTTOM -> downY - y
        }
        val across = frame.edge.vertical
        val past = inward > if (trigger.instantPrimary) pickDistInstant else pickDist
        // Still close enough to the edge for the pick to follow the finger along the strip.
        val near = abs(if (across) downX - x else downY - y) < followDist
        var newIndex = index
        var anchorX: Int? = null
        var anchorY: Int? = null
        if (count > 1) {
            val length = max(box.width, box.height)
            val seg = max(1, length / count)
            val origin = if (across) box.top else box.left
            val under = (((if (across) y else x) - origin).toInt() / seg).coerceIn(0, count - 1)
            if (!past) newIndex = -1 else if (index == -1 || near) newIndex = under
            if (near) {
                val centre = origin + under * seg + seg / 2
                if (across) anchorY = centre else anchorX = centre
            }
        } else {
            newIndex = if (past) 0 else -1
        }

        // Where holding has no action of its own it is still the swipe: a slow Back is a Back.
        var sec = newIndex != -1 && inward > holdDist && holdStart + holdMs < now() && slot(newIndex)?.secondary?.isSet == true
        if (sec && holdStart == -1L) {
            holdStart = now()
            sec = false
            out.schedule(holdMs + 1)
        }
        pick(newIndex, sec)
        out.onMove(anchorX, anchorY, x, y)

        if ((trigger.instantPrimary && newIndex != -1) || (trigger.instantSecondary && newIndex != -1 && sec)) {
            done = true
            out.onRelease()
            slot(newIndex)?.let { run(if (sec) it.secondary else it.primary, x, y) }
        }
    }

    private fun pick(newIndex: Int, sec: Boolean) {
        if (newIndex == index && sec == secondary) return
        index = newIndex
        secondary = sec
        val slot = if (newIndex == -1) null else slot(newIndex)
        val action = slot?.let { if (sec) it.secondary else it.primary }
        out.onPick(if (trigger.instantPrimary) null else action, newIndex != -1)
    }

    private fun run(action: ActionRef, x: Float, y: Float) {
        if (action.isSet) out.onAction(action, x.toInt(), y.toInt())
    }

    /**
     * A finger that slides along the edge pulls out no more than a sliver. The shape is sent all the way out where the
     * finger is, so that it shows what is being done before it goes.
     */
    private fun pullOut(x: Float, y: Float) {
        val box = frame.box
        when (frame.edge) {
            Edge.LEFT -> out.onMove(null, y.toInt(), box.left + holdDist.toFloat(), y)
            Edge.RIGHT -> out.onMove(null, y.toInt(), box.right - holdDist.toFloat(), y)
            Edge.TOP -> out.onMove(x.toInt(), null, x, box.top + holdDist.toFloat())
            Edge.BOTTOM -> out.onMove(x.toInt(), null, x, box.bottom - holdDist.toFloat())
        }
    }

    private fun finishWithFeedback() {
        done = true
        out.onRelease()
        out.onFeedback()
    }

    private fun slot(i: Int): Slot? {
        val slots = trigger.slots
        return slots.getOrNull(if (frame.reversed) slots.size - 1 - i else i)
    }

    /** Up or left along the strip is the "start" action, down or right the "end" one. */
    private fun alongAction(dir: Edge): ActionRef? {
        val start = trigger.alongStart.takeIf { it.isSet }
        val end = trigger.alongEnd.takeIf { it.isSet }
        return if (frame.edge.vertical) {
            // The bottom trigger on the right edge, in the 90 degree turn, has the phone's own right at the top.
            when (dir) {
                Edge.TOP -> if (frame.reversed) end else start
                Edge.BOTTOM -> if (frame.reversed) start else end
                else -> null
            }
        } else {
            // A side trigger that lies across the top or bottom in the 270 degree turn reads the other way round.
            val flipped = rotation == 3 && trigger.edge.vertical
            when (dir) {
                Edge.LEFT -> if (flipped) end else start
                Edge.RIGHT -> if (flipped) start else end
                else -> null
            }
        }
    }

    companion object {
        const val TAP_MS = 350L
        const val CONFIRM_MS = 2500L
    }
}
