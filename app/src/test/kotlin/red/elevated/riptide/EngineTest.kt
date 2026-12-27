package red.elevated.riptide

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import red.elevated.riptide.anim.AnimStyle
import red.elevated.riptide.anim.Edge
import red.elevated.riptide.anim.Spring
import red.elevated.riptide.anim.SpringConfig
import red.elevated.riptide.anim.SpringListener
import red.elevated.riptide.anim.SpringSystem
import red.elevated.riptide.data.Config
import red.elevated.riptide.data.Trigger
import red.elevated.riptide.gesture.Geometry
import red.elevated.riptide.service.AppHistory

class EngineTest {
    private class Frames : SpringSystem.FrameSource {
        var tick: ((Double) -> Unit)? = null
        override fun start(onFrame: (Double) -> Unit) { tick = onFrame }
        override fun stop() { tick = null }
    }

    private fun run(config: SpringConfig, watch: (Spring) -> Unit = {}): Pair<Spring, Int> {
        val frames = Frames()
        val spring = SpringSystem(frames).createSpring()
        spring.config = config
        var rests = 0
        spring.addListener(object : SpringListener {
            override fun onUpdate(spring: Spring) = watch(spring)
            override fun onAtRest(spring: Spring) { rests++ }
        })
        spring.setEnd(1.0)
        var n = 0
        while (frames.tick != null && n++ < 2000) frames.tick?.invoke(16.0)
        return spring to rests
    }

    @Test fun springSettlesOnItsTargetAndStops() {
        val (spring, rests) = run(SpringConfig.fromBouncinessAndSpeed(0.0, 20.0))
        assertEquals(1.0, spring.value, 0.001)
        assertTrue(spring.isAtRest())
        assertEquals(1, rests)
    }

    @Test fun bouncySpringOvershoots() {
        var peak = 0.0
        run(SpringConfig.fromBouncinessAndSpeed(7.0, 10.0)) { peak = maxOf(peak, it.value) }
        assertTrue("peak $peak", peak > 1.01)
        var flat = 0.0
        run(SpringConfig.fromBouncinessAndSpeed(0.0, 10.0)) { flat = maxOf(flat, it.value) }
        assertTrue("flat $flat", flat < 1.01)
    }

    @Test fun origamiNumbersAreRebounds() {
        val c = SpringConfig.fromOrigami(40.0, 7.0)
        assertEquals(230.2, c.tension, 0.001)
        assertEquals(22.0, c.friction, 0.001)
    }

    @Test fun stripsSitOnTheirEdges() {
        val d = 3f
        val left = Geometry.frame(1080, 2400, 0, Trigger.default(Edge.LEFT), false, d).box
        val right = Geometry.frame(1080, 2400, 0, Trigger.default(Edge.RIGHT), false, d).box
        val bottom = Geometry.frame(1080, 2400, 0, Trigger.default(Edge.BOTTOM), false, d).box
        assertEquals(0, left.left)
        assertEquals(36, left.width)
        assertEquals(1080, right.right)
        assertEquals(2400, bottom.bottom)
        // The sides sit low (location 100) and take 60 % of the height less its margins; the bottom the width less its.
        assertEquals(2400 - 144, left.bottom)
        assertEquals((2400 - 288) * 60 / 100, left.height)
        assertEquals(1080 - 2 * 72, bottom.width)
    }

    @Test fun sideStripsStopAboveTheKeyboard() {
        val box = Geometry.frame(1080, 2400, 0, Trigger.default(Edge.LEFT), false, 3f, keyboardTop = 1500).box
        assertTrue("bottom ${box.bottom}", box.bottom <= 1500)
    }

    @Test fun turnedSidewaysEveryStripStaysOnTheDisplay() {
        for (rotation in 0..3) for (rotate in listOf(false, true)) for (edge in listOf(Edge.LEFT, Edge.RIGHT, Edge.BOTTOM)) {
            val w = if (rotation % 2 == 1) 2400 else 1080
            val h = if (rotation % 2 == 1) 1080 else 2400
            val b = Geometry.frame(w, h, rotation, Trigger.default(edge), rotate, 3f).box
            assertTrue("$rotation $rotate $edge $b", b.left >= 0 && b.top >= 0 && b.right <= w && b.bottom <= h && b.width > 0 && b.height > 0)
        }
    }

    @Test fun settingsSurviveJson() {
        val c = Config(enabled = true, animSides = AnimStyle.TEARDROP, pausedApps = setOf("a.b"), holdMs = 200)
        assertEquals(c, Config.of(JSONObject(c.toJson().toString())))
        assertEquals(Config(), Config.of(JSONObject("{}")))
    }

    @Test fun previousAppWalksBackAndForth() {
        var now = 0L
        val h = AppHistory({ now }) { it != "home" }
        for (app in listOf("a", "b", "c")) h.onForeground(app)
        assertEquals("b", h.previous())
        h.onForeground("b")
        assertEquals("a", h.previous())
        h.onForeground("a")
        assertNull(h.previous())
        assertEquals("b", h.next())
        h.onForeground("b")
        // After a pause the app the walk ended on is the newest one.
        now += 5000
        assertEquals("c", h.previous())
        h.onForeground("c")
        now += 5000
        assertEquals("b", h.previous())
    }

    @Test fun fromTheHomeScreenPreviousAppIsTheNewestOne() {
        var now = 0L
        val h = AppHistory({ now }) { it != "home" }
        h.onForeground("a")
        h.onForeground("b")
        h.onForeground("home")
        assertEquals("b", h.previous())
        now += 1
    }
}
