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
    private var move = emptyList<Int?>()

    private val out = object : GestureRecognizer.Output {
        override fun onTouch(frame: Frame) {}
        override fun onStart(edge: Edge, anchorX: Int, anchorY: Int, x: Float, y: Float) { log += "start" }
        override fun onMove(anchorX: Int?, anchorY: Int?, x: Float, y: Float) { move = listOf(anchorX, anchorY, x.toInt(), y.toInt()) }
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

    private val three = Trigger.default(Edge.BOTTOM).copy(slots = Trigger.slotsBefore3(Edge.BOTTOM)!!)

    @Test fun aPhoneWithGesturesOutOfTheBox() {
        // The sides go back, however slowly and wherever the finger rests.
        for (edge in listOf(Edge.LEFT, Edge.RIGHT)) for (hold in listOf(0L, 200L, 2000L)) {
            actions.clear(); log.clear()
            val x = if (edge == Edge.LEFT) 4f else w - 4f
            val to = if (edge == Edge.LEFT) 4f + 120 * d else w - 4f - 120 * d
            recognizer(Trigger.default(edge)).drag(x, 1500f, to, 1500f, holdMs = hold)
            assertEquals("$edge $hold", listOf(Action.BACK), actions)
            // One pick and one buzz, not a second one that takes the icon away.
            assertEquals(listOf("pick ${Action.BACK}"), log.filter { it.startsWith("pick") })
        }
        // The whole bottom goes home; far out and resting there, to the recent apps.
        for (x in listOf(60f, 300f, 540f, 800f, 1020f)) {
            actions.clear()
            recognizer(Trigger.default(Edge.BOTTOM)).drag(x, h - 4f, x, h - 4f - 40 * d)
            recognizer(Trigger.default(Edge.BOTTOM)).drag(x, h - 4f, x, h - 4f - 200 * d)
            recognizer(Trigger.default(Edge.BOTTOM)).drag(x, h - 4f, x, h - 4f - 120 * d, holdMs = 200)
            assertEquals("$x", listOf(Action.HOME, Action.HOME, Action.RECENTS), actions)
        }
        // A long swipe that takes its time needs no rest at its end.
        actions.clear()
        val r = recognizer(Trigger.default(Edge.BOTTOM))
        r.down(540f, h - 4f)
        for (i in 1..40) { clock += 12; r.move(540f, h - 4f - i * 6 * d) }
        r.up(540f, h - 4f - 240 * d)
        assertEquals(listOf(Action.RECENTS), actions)
    }

    @Test fun swipeAndHoldRunsTheSecondAction() {
        val r = recognizer(Trigger.default(Edge.RIGHT).copy(slots = Trigger.slotsBefore3(Edge.RIGHT)!!))
        r.drag(w - 4f, 1500f, w - 4f - 120 * d, 1500f, holdMs = 200)
        assertEquals(listOf(Action.PREVIOUS_APP), actions)
    }

    @Test fun longSwipeWithoutHoldingStaysTheFirstAction() {
        val r = recognizer(Trigger.default(Edge.RIGHT).copy(slots = Trigger.slotsBefore3(Edge.RIGHT)!!))
        r.drag(w - 4f, 1500f, w - 4f - 120 * d, 1500f)
        assertEquals(listOf(Action.BACK), actions)
    }

    @Test fun bottomStripIsSplitInThree() {
        val trigger = three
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
        val r = recognizer(three)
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

    /** Plays the points of a finger, 16 ms apart, and lifts it at the last one. */
    private fun GestureRecognizer.play(points: List<Pair<Int, Int>>) {
        down(points[0].first.toFloat(), points[0].second.toFloat())
        for ((x, y) in points.drop(1)) {
            clock += 16
            move(x.toFloat(), y.toFloat())
        }
        up(points.last().first.toFloat(), points.last().second.toFloat())
    }

    /** The user's phone: 1280 x 2772 at 3.25, with a bottom strip that reaches over the system's own rows. */
    private fun phone(trigger: Trigger = Trigger.default(Edge.BOTTOM)) = GestureRecognizer(3.25f, 26, out) { clock }.also {
        val f = Geometry.frame(1280, 2772, 0, trigger, true, 3.25f)
        it.trigger = trigger
        it.frame = f.copy(box = f.box.copy(top = f.box.top - 156))
    }

    @Test fun slidingAlongTheBottomSwitchesApps() {
        // Measured in a video of the phone: the finger slides over the dock, half a hundred dp above the edge.
        val slides = listOf(
            listOf(508 to 2613, 551 to 2625, 616 to 2611, 679 to 2604, 748 to 2601, 842 to 2589, 924 to 2580, 998 to 2559),
            listOf(499 to 2607, 553 to 2610, 605 to 2605, 689 to 2594, 748 to 2587, 835 to 2576, 947 to 2571, 951 to 2570),
            listOf(511 to 2621, 544 to 2626, 585 to 2609, 657 to 2599, 747 to 2606, 855 to 2596, 848 to 2595),
            listOf(495 to 2621, 544 to 2610, 609 to 2597, 686 to 2592, 789 to 2593, 903 to 2592, 950 to 2581),
            listOf(497 to 2604, 539 to 2581, 583 to 2585, 665 to 2566, 753 to 2551, 866 to 2536, 1036 to 2529),
        )
        for (s in slides) {
            actions.clear(); log.clear()
            phone().play(s)
            assertEquals("$s", listOf(Action.PREVIOUS_APP), actions)
            // The shape comes out all the way where the finger is and shows the action's icon before it goes.
            assertEquals(listOf("start", "pick ${Action.PREVIOUS_APP}", "release", "buzz", "release"), log)
            assertTrue("$move", move[0]!! in s[1].first..s.maxOf { it.first } && move[1] == null && move[3]!! < 2772 - 100 * 3)
            actions.clear()
            phone().play(s.map { (x, y) -> 1280 - x to y })
            assertEquals("$s", listOf(Action.NEXT_APP), actions)
        }
    }

    @Test fun aSlantedSwipeFromTheBottomIsNoSlide() {
        for (dx in listOf(-90, -50, 0, 50, 90)) {
            actions.clear()
            recognizer(Trigger.default(Edge.BOTTOM)).drag(540f, 2396f, 540f + dx * d, 2396f - 90 * d)
            assertEquals("$dx", 1, actions.size)
            assertTrue("$dx $actions", actions[0] !in listOf(Action.PREVIOUS_APP, Action.NEXT_APP))
        }
    }

    @Test fun aThumbOnTheSpaceBarSwitchesNothing() {
        // The keys end 24 dp above the edge; a slide that begins on them is the keyboard's.
        val r = phone().also { it.alongBelow = 2772 - 78 }
        r.play(listOf(500 to 2640, 560 to 2640, 700 to 2640, 900 to 2640))
        assertEquals(emptyList<Int>(), actions)
        r.play(listOf(500 to 2730, 560 to 2730, 700 to 2730, 900 to 2730))
        assertEquals(listOf(Action.PREVIOUS_APP), actions)
        // The other edges have no keys to look out for.
        actions.clear()
        val side = Trigger.default(Edge.LEFT).copy(alongEnd = ActionRef(Action.QUICK_SETTINGS))
        recognizer(side).also { it.alongBelow = 2300 }.drag(4f, 1500f, 6f, 1500f + 60 * d)
        assertEquals(listOf(Action.QUICK_SETTINGS), actions)
    }

    @Test fun aSlideNeedsConfirmingToo() {
        val r = recognizer(Trigger.default(Edge.BOTTOM))
        clock = 10_000
        r.needsConfirm = true
        r.drag(400f, 2396f, 400f + 80 * d, 2396f)
        assertEquals(emptyList<Int>(), actions)
        clock += 500
        r.drag(400f, 2396f, 400f + 80 * d, 2396f)
        assertEquals(listOf(Action.PREVIOUS_APP), actions)
    }

    @Test fun aSlideFollowsThePhoneWhenTriggersStayOnTheGlass() {
        // Upright, to the right is the previous app. The bottom trigger of a phone turned to the left lies on the right
        // of the picture with the phone's right at the top; turned to the right it lies on the left, the other way round.
        val t = Trigger.default(Edge.BOTTOM)
        recognizer(t, rotation = 1).drag(2396f, 800f, 2396f, 800f - 80 * d)
        recognizer(t, rotation = 3).drag(4f, 300f, 4f, 300f + 80 * d)
        assertEquals(listOf(Action.PREVIOUS_APP, Action.PREVIOUS_APP), actions)
        // Triggers that turn with the screen read as they do upright.
        actions.clear()
        recognizer(t, rotation = 1, rotate = true).drag(1000f, 1076f, 1000f + 80 * d, 1076f)
        assertEquals(listOf(Action.PREVIOUS_APP), actions)
    }

    @Test fun aShortThickStripStillKnowsItsEdge() {
        val t = Trigger.default(Edge.BOTTOM).copy(size = 10)
        val r = recognizer(t)
        r.frame = r.frame.copy(box = r.frame.box.copy(top = r.frame.box.top - 150))
        val x = (r.frame.box.left + r.frame.box.right) / 2f
        r.drag(x, 2300f, x + 80 * d, 2300f)
        assertEquals(listOf(Action.PREVIOUS_APP), actions)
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
