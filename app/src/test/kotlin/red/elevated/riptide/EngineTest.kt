package red.elevated.riptide

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import red.elevated.riptide.action.Action
import red.elevated.riptide.action.IconSet
import red.elevated.riptide.anim.AnimSpec
import red.elevated.riptide.anim.AnimStyle
import red.elevated.riptide.anim.Edge
import red.elevated.riptide.anim.Spring
import red.elevated.riptide.anim.SpringConfig
import red.elevated.riptide.anim.SpringListener
import red.elevated.riptide.anim.SpringSystem
import red.elevated.riptide.data.ActionRef
import red.elevated.riptide.data.Config
import red.elevated.riptide.data.CustomIcon
import red.elevated.riptide.data.Look
import red.elevated.riptide.data.Slot
import red.elevated.riptide.data.Trigger
import red.elevated.riptide.gesture.Box
import red.elevated.riptide.gesture.Geometry
import red.elevated.riptide.service.AppHistory
import red.elevated.riptide.service.Screen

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

    @Test fun sideStripsKeepTheirLengthWhenTheScreenTurns() {
        val d = 3f
        val margin = 48 * 3
        val upright = Geometry.frame(1080, 2400, 0, Trigger.default(Edge.RIGHT), true, d).box
        // The default is longer than the short edge, so it takes all of it but the margins.
        for (rotation in listOf(1, 3)) {
            val box = Geometry.frame(2400, 1080, rotation, Trigger.default(Edge.RIGHT), true, d).box
            assertEquals(Box(2400 - 36, margin, 2400, 1080 - margin), box)
        }
        // A short one keeps its length and its place at the lower end.
        val short = Trigger.default(Edge.LEFT).copy(size = 20)
        val length = Geometry.frame(1080, 2400, 0, short, true, d).box.height
        val turned = Geometry.frame(2400, 1080, 1, short, true, d).box
        assertEquals(length, turned.height)
        assertEquals(1080 - margin, turned.bottom)
        // Upside down is upright, and with a keyboard up it still ends above it.
        assertEquals(upright, Geometry.frame(1080, 2400, 2, Trigger.default(Edge.RIGHT), true, d).box)
        val typing = Geometry.frame(2400, 1080, 1, Trigger.default(Edge.LEFT), true, d, keyboardTop = 500).box
        assertTrue("$typing", typing.top >= margin && typing.bottom <= 500 && typing.height > 0)
        // Strips that stay on the phone's own edges are laid out as before.
        assertEquals(upright.height, Geometry.frame(2400, 1080, 1, Trigger.default(Edge.RIGHT), false, d).box.width)
    }

    @Test fun settingsSurviveJson() {
        val c = Config(
            enabled = true, sides = Look(AnimStyle.TEARDROP, 55, 180, 140), bottom = Look(AnimStyle.RING, 100, 60, 90),
            speed = 150, bounce = 12, completeShape = false, opacity = 70, showIcons = false, iconSet = IconSet.CLASSIC,
            customIcons = mapOf("2" to CustomIcon("0123456789abcdef.png", tint = true), "14:a.b/a.b.Main" to CustomIcon("x_1-2.png")),
            pausedApps = setOf("a.b"), holdMs = 200,
        )
        assertEquals(c, Config.of(JSONObject(c.toJson().toString())))
        assertEquals(Config(), Config.of(JSONObject("{}")))
    }

    @Test fun oldSizeBecomesLengthDepthAndIcon() {
        // 0.0.1 stored a style and one size per group of edges.
        val c = Config.of(JSONObject("""{"animSides":2,"scaleSides":120,"animBottom":1,"scaleBottom":80}"""))
        assertEquals(Look(AnimStyle.BUBBLE, length = 90, depth = 150, icon = 150), c.sides)
        assertEquals(Look(AnimStyle.FLUID, length = 60, depth = 100, icon = 100), c.bottom)
        // A size left at its old default takes the new defaults, with the style kept.
        val untouched = Config.of(JSONObject("""{"animSides":4,"scaleSides":70,"animBottom":1}"""))
        assertEquals(Config().sides.copy(style = AnimStyle.TEARDROP), untouched.sides)
        assertEquals(Config().bottom, untouched.bottom)
        // Out of range values are pulled in, and a style this version does not know shows nothing.
        val odd = Config.of(JSONObject("""{"sides":{"style":99,"length":5,"depth":900,"icon":-3}}"""))
        assertEquals(Look(AnimStyle.NONE, Look.LENGTH.first, Look.DEPTH.last, Look.ICON.first), odd.sides)
    }

    @Test fun triggersTurnWithTheScreenAfterVersionOne() {
        // What 0.0.1 wrote: its default, which was not a choice.
        assertTrue(Config.of(JSONObject("""{"version":1,"rotateTriggers":false}""")).rotateTriggers)
        assertTrue(Config.of(JSONObject("""{"rotateTriggers":false}""")).rotateTriggers)
        // From version 2 on the stored value is the user's.
        val off = Config(rotateTriggers = false)
        assertEquals(off, Config.of(JSONObject(off.toJson().toString())))
        assertTrue(Config().rotateTriggers)
    }

    @Test fun iconFileNamesFromABackupAreChecked() {
        val json = JSONObject("""{"customIcons":{"1":{"file":"../../x.png"},"2":{"file":"ok_1.png","tint":true},"3":{"file":"a.jpg"},"4":"no"}}""")
        assertEquals(mapOf("2" to CustomIcon("ok_1.png", true)), Config.of(json).customIcons)
    }

    @Test fun actionsInUseAreListedOnce() {
        val back = ActionRef(Action.BACK)
        val app = ActionRef(Action.APP, "a.b/a.b.Main")
        val c = Config(triggers = listOf(
            Trigger(Edge.LEFT, slots = listOf(Slot(back, app))),
            Trigger(Edge.RIGHT, slots = listOf(Slot(back)), alongStart = app),
            Trigger(Edge.BOTTOM, enabled = false, slots = listOf(Slot(ActionRef(Action.HOME)))),
        ))
        assertEquals(listOf(back, app), c.actionsInUse())
        assertEquals("14:a.b/a.b.Main", app.iconKey)
        assertEquals("2", back.iconKey)
    }

    @Test fun specCarriesSizesAndOpacity() {
        val c = Config(opacity = 50, speed = 200, bounce = 4)
        val s = c.spec(Look(AnimStyle.PILL, 50, 200, 150), 0xFF102030.toInt(), -1)
        assertEquals(0.5f, s.length, 0f)
        assertEquals(2f, s.depth, 0f)
        assertEquals(1.5f, s.icon, 0f)
        assertEquals(0x7F102030, s.color)
        assertEquals(2f, s.speed, 0f)
        // The user's bounce replaces the style's own, and the speed scales it.
        val own = AnimSpec().spring(7.0, 10.0)
        val set = s.spring(7.0, 10.0)
        assertTrue(set.tension > own.tension)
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

    @Test fun anAppOpenedAfterAWalkComesBeforeTheOneTheWalkEndedOn() {
        var now = 0L
        val h = AppHistory({ now }) { it != "home" }
        for (app in listOf("a", "b", "c")) h.onForeground(app)
        assertEquals("b", h.previous())
        h.onForeground("b")
        now += 5000
        h.onForeground("d")
        assertEquals("b", h.previous())
        assertEquals(listOf("d", "b", "c", "a"), h.apps)
    }

    @Test fun theAppsSurviveARestartOfTheService() {
        var kept = emptyList<String>()
        val before = AppHistory({ 0L }, onChange = { kept = it.toList() }) { it != "home" }
        for (app in listOf("a", "b", "gone", "c", "home")) before.onForeground(app)
        assertEquals(listOf("c", "gone", "b", "a"), kept)
        // One of them was uninstalled in between.
        val after = AppHistory({ 0L }, kept, { kept = it.toList() }) { it != "home" && it != "gone" }
        after.onForeground("home")
        assertEquals("c", after.previous())
        assertEquals("b", after.previous())
        assertEquals("c", after.next())
        assertEquals(listOf("c", "b", "a"), kept)
    }

    @Test fun slidesAlongTheBottomAreSetForThoseWhoHadNone() {
        val back = ActionRef(Action.BACK)
        fun stored(version: Int, t: Trigger) = JSONObject(Config(triggers = listOf(t)).toJson().toString()).put("version", version)
        val bare = Trigger.default(Edge.BOTTOM).copy(size = 80, alongStart = ActionRef.None, alongEnd = ActionRef.None)
        val moved = Config.of(stored(2, bare)).trigger(Edge.BOTTOM)!!
        assertEquals(bare.copy(alongStart = ActionRef(Action.NEXT_APP), alongEnd = ActionRef(Action.PREVIOUS_APP)), moved)
        // A choice stays, also the choice of nothing once this version has written it.
        assertEquals(bare.copy(alongEnd = back), Config.of(stored(2, bare.copy(alongEnd = back))).trigger(Edge.BOTTOM))
        assertEquals(bare, Config.of(stored(3, bare)).trigger(Edge.BOTTOM))
        val side = Trigger.default(Edge.LEFT)
        assertEquals(side, Config.of(stored(2, side)).trigger(Edge.LEFT))
    }

    @Test fun sectionsThatWereNeverChangedFollowTheNewDefaults() {
        fun stored(version: Int, vararg t: Trigger) = JSONObject(Config(triggers = t.toList()).toJson().toString()).put("version", version)
        val sides = listOf(Edge.LEFT, Edge.RIGHT).map { Trigger.default(it).copy(slots = Trigger.slotsBefore3(it)!!) }
        val bottom = Trigger.default(Edge.BOTTOM).copy(
            slots = Trigger.slotsBefore3(Edge.BOTTOM)!!, alongStart = ActionRef.None, alongEnd = ActionRef.None,
        )
        for (version in 1..2) assertEquals(Config().triggers, Config.of(stored(version, sides[0], sides[1], bottom)).triggers)
        // Position, length and width are the user's own, whatever the sections are.
        val moved = Config.of(stored(2, bottom.copy(size = 40, location = 10, thickness = 20))).trigger(Edge.BOTTOM)
        assertEquals(Trigger.default(Edge.BOTTOM).copy(size = 40, location = 10, thickness = 20), moved)
        // One changed section and they all stay.
        val own = bottom.copy(slots = bottom.slots.dropLast(1) + Slot(ActionRef(Action.SCREENSHOT)))
        assertEquals(own.slots, Config.of(stored(2, own)).trigger(Edge.BOTTOM)!!.slots)
        // Somebody who sets up the old sections in this version means them.
        assertEquals(bottom, Config.of(stored(3, bottom)).trigger(Edge.BOTTOM))
    }

    @Test fun keysEndAboveTheNavigationBarWhileAKeyboardIsUp() {
        val s = Screen(1080, 2400, 0, 3f, navBottom = 72)
        assertEquals(0, s.keysEnd)
        assertEquals(2400 - 72, s.copy(keyboardTop = 1500).keysEnd)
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
