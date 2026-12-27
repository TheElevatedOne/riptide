package red.elevated.riptide

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import red.elevated.riptide.action.Action
import red.elevated.riptide.anim.Edge
import red.elevated.riptide.data.ActionRef
import red.elevated.riptide.data.Trigger
import red.elevated.riptide.gesture.Frame
import red.elevated.riptide.gesture.Geometry
import red.elevated.riptide.gesture.GestureRecognizer

/** Swipes as the original app understood them, on a 1080 x 2400 display at density 3. */
class RecognizerTest {
    private val w = 1080
    private val h = 2400
    private val d = 3f
    private var clock = 0L
    private val actions = ArrayList<Int>()
    private val log = ArrayList<String>()

    private val out = object : GestureRecognizer.Output {
        override fun onTouch(frame: Frame) {}
        override fun onStart(edge: Edge, anchorX: Int, anchorY: Int, x: Float, y: Float) { log += "start" }
        override fun onMove(anchorX: Int?, anchorY: Int?, x: Float, y: Float) {}
        override fun onPick(action: ActionRef?, feedback: Boolean) { log += "pick ${action?.type}" }
        override fun onAction(action: ActionRef, x: Int, y: Int) { actions += action.type }
        override fun onFeedback() { log += "buzz" }
        override fun onRelease() { log += "release" }
        override fun onTap(x: Float, y: Float) { log += "tap" }
        override fun schedule(ms: Long) {}
    }

    private fun recognizer(trigger: Trigger, rotation: Int = 0, rotate: Boolean = false): GestureRecognizer {
        val dw = if (rotation % 2 == 1) h else w
        val dh = if (rotation % 2 == 1) w else h
        return GestureRecognizer(d, 24, out) { clock }.also {
            it.trigger = trigger
            it.frame = Geometry.frame(dw, dh, rotation, trigger, rotate, d)
            it.rotation = rotation
        }
    }

    private fun GestureRecognizer.drag(x0: Float, y0: Float, x1: Float, y1: Float, holdMs: Long = 0, lift: Boolean = true) {
        down(x0, y0)
        for (i in 1..20) {
            clock += 8
            move(x0 + (x1 - x0) * i / 20, y0 + (y1 - y0) * i / 20)
        }
        if (holdMs > 0) {
            // A finger held still sends nothing; the hold is noticed by the scheduled tick.
            tick()
            clock += holdMs
            tick()
        }
        if (lift) up(x1, y1)
    }

    @Test fun quickSwipeFromTheLeftGoesBack() {
        val r = recognizer(Trigger.default(Edge.LEFT))
        r.drag(4f, 1500f, 4f + 40 * d, 1500f)
        assertEquals(listOf(Action.BACK), actions)
        assertTrue("pick ${Action.BACK}" in log)
    }

    @Test fun shortSwipeDoesNothing() {
        val r = recognizer(Trigger.default(Edge.LEFT))
        r.drag(4f, 1500f, 4f + 20 * d, 1500f)
        assertEquals(emptyList<Int>(), actions)
    }

    @Test fun swipeAndHoldRunsTheSecondAction() {
        val r = recognizer(Trigger.default(Edge.RIGHT))
        r.drag(w - 4f, 1500f, w - 4f - 120 * d, 1500f, holdMs = 200)
        assertEquals(listOf(Action.PREVIOUS_APP), actions)
    }

    @Test fun longSwipeWithoutHoldingStaysTheFirstAction() {
        val r = recognizer(Trigger.default(Edge.RIGHT))
        r.drag(w - 4f, 1500f, w - 4f - 120 * d, 1500f)
        assertEquals(listOf(Action.BACK), actions)
    }

    @Test fun bottomStripIsSplitInThree() {
        val trigger = Trigger.default(Edge.BOTTOM)
        for ((x, want) in listOf(150f to Action.BACK, 540f to Action.HOME, 930f to Action.NOTIFICATIONS)) {
            actions.clear()
            recognizer(trigger).drag(x, h - 4f, x, h - 4f - 40 * d)
            assertEquals(listOf(want), actions)
        }
        actions.clear()
        recognizer(trigger).drag(540f, h - 4f, 540f, h - 4f - 120 * d, holdMs = 200)
        assertEquals(listOf(Action.RECENTS), actions)
    }

    @Test fun pickFollowsTheFingerWhileNearTheEdge() {
        val r = recognizer(Trigger.default(Edge.BOTTOM))
        r.down(150f, h - 4f)
        for (i in 1..10) r.move(150f, h - 4f - i * 4 * d)
        for (i in 1..20) r.move(150f + i * 20f, h - 4f - 40 * d)
        r.up(550f, h - 4f - 40 * d)
        assertEquals(listOf(Action.HOME), actions)
    }

    @Test fun cancelledTouchRunsNothing() {
        val r = recognizer(Trigger.default(Edge.LEFT))
        r.drag(4f, 1500f, 4f + 60 * d, 1500f, lift = false)
        r.cancel()
        assertEquals(emptyList<Int>(), actions)
        assertEquals("release", log.last())
        assertTrue(!r.active)
    }

    @Test fun touchWithoutMovingIsATap() {
        val r = recognizer(Trigger.default(Edge.LEFT))
        r.down(4f, 1500f)
        clock += 80
        r.up(5f, 1501f)
        assertEquals("tap", log.last())
        assertEquals(emptyList<Int>(), actions)
    }

    @Test fun swipeAlongTheStrip() {
        val trigger = Trigger.default(Edge.LEFT).copy(alongStart = ActionRef(Action.NOTIFICATIONS), alongEnd = ActionRef(Action.QUICK_SETTINGS))
        recognizer(trigger).drag(4f, 1500f, 6f, 1500f - 60 * d)
        assertEquals(listOf(Action.NOTIFICATIONS), actions)
        actions.clear()
        recognizer(trigger).drag(4f, 1500f, 6f, 1500f + 60 * d)
        assertEquals(listOf(Action.QUICK_SETTINGS), actions)
    }

    @Test fun confirmNeedsASecondSwipe() {
        val r = recognizer(Trigger.default(Edge.LEFT))
        clock = 10_000
        r.needsConfirm = true
        r.drag(4f, 1500f, 4f + 40 * d, 1500f)
        assertEquals(emptyList<Int>(), actions)
        assertTrue("buzz" in log)
        clock += 500
        r.drag(4f, 1500f, 4f + 40 * d, 1500f)
        assertEquals(listOf(Action.BACK), actions)
    }

    @Test fun instantActionRunsBeforeTheFingerLifts() {
        val r = recognizer(Trigger.default(Edge.LEFT).copy(instantPrimary = true))
        r.drag(4f, 1500f, 4f + 40 * d, 1500f, lift = false)
        assertEquals(listOf(Action.BACK), actions)
        r.up(4f + 40 * d, 1500f)
        assertEquals(listOf(Action.BACK), actions)
    }

    @Test fun landscapeKeepsTheStripOnTheSameGlass() {
        // Turned 90 degrees, the left strip of the upright phone lies along the bottom.
        val r = recognizer(Trigger.default(Edge.LEFT), rotation = 1)
        assertEquals(Edge.BOTTOM, r.frame.edge)
        val x = (r.frame.box.left + r.frame.box.right) / 2f
        r.drag(x, w - 4f, x, w - 4f - 40 * d)
        assertEquals(listOf(Action.BACK), actions)
    }
}
