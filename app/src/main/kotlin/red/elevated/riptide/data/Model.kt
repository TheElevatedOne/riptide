package red.elevated.riptide.data

import org.json.JSONArray
import org.json.JSONObject
import red.elevated.riptide.action.Action
import red.elevated.riptide.anim.AnimStyle
import red.elevated.riptide.anim.Edge

/** One thing a gesture does: an [Action] id and, for apps, shortcuts and key codes, what it acts on. */
data class ActionRef(val type: Int = Action.NONE, val data: String = "") {
    val isSet: Boolean get() = type != Action.NONE

    fun toJson(): JSONObject = JSONObject().put("type", type).put("data", data)

    companion object {
        val None = ActionRef()
        fun of(o: JSONObject?): ActionRef = if (o == null) None else ActionRef(o.optInt("type", Action.NONE), o.optString("data", ""))
    }
}

/** A part of a trigger: quick swipe runs [primary], swipe and hold runs [secondary]. */
data class Slot(val primary: ActionRef = ActionRef.None, val secondary: ActionRef = ActionRef.None) {
    fun toJson(): JSONObject = JSONObject().put("primary", primary.toJson()).put("secondary", secondary.toJson())

    companion object {
        fun of(o: JSONObject) = Slot(ActionRef.of(o.optJSONObject("primary")), ActionRef.of(o.optJSONObject("secondary")))
    }
}

/**
 * A strip on one edge of the phone. The numbers mean what they meant in the original app: [location] and [size]
 * are percentages along the edge, [thickness] is how far the strip reaches into the screen.
 */
data class Trigger(
    val edge: Edge,
    val enabled: Boolean = true,
    val location: Int = 50,
    val size: Int = 60,
    val thickness: Int = 12,
    /** How visible the strip is, 0 (hidden) to 100. */
    val opacity: Int = 0,
    val slots: List<Slot> = listOf(Slot()),
    /** Swipe along the strip: to the left on a horizontal strip, upwards on a vertical one. */
    val alongStart: ActionRef = ActionRef.None,
    /** Swipe along the strip the other way. */
    val alongEnd: ActionRef = ActionRef.None,
    val instantPrimary: Boolean = false,
    val instantSecondary: Boolean = false,
) {
    val hasSlotAction: Boolean get() = slots.any { it.primary.isSet || it.secondary.isSet }

    fun toJson(): JSONObject = JSONObject()
        .put("edge", edge.gravity)
        .put("enabled", enabled)
        .put("location", location)
        .put("size", size)
        .put("thickness", thickness)
        .put("opacity", opacity)
        .put("slots", JSONArray().apply { slots.forEach { put(it.toJson()) } })
        .put("alongStart", alongStart.toJson())
        .put("alongEnd", alongEnd.toJson())
        .put("instantPrimary", instantPrimary)
        .put("instantSecondary", instantSecondary)

    companion object {
        const val MAX_SLOTS = 5

        fun of(o: JSONObject): Trigger? {
            val edge = Edge.of(o.optInt("edge")) ?: return null
            val d = default(edge)
            val arr = o.optJSONArray("slots")
            val slots = if (arr == null) d.slots else (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.let(Slot::of) }
            return Trigger(
                edge = edge,
                enabled = o.optBoolean("enabled", d.enabled),
                location = o.optInt("location", d.location).coerceIn(0, 100),
                size = o.optInt("size", d.size).coerceIn(5, 100),
                thickness = o.optInt("thickness", d.thickness).coerceIn(2, 64),
                opacity = o.optInt("opacity", d.opacity).coerceIn(0, 100),
                slots = slots.take(MAX_SLOTS).ifEmpty { listOf(Slot()) },
                alongStart = ActionRef.of(o.optJSONObject("alongStart")),
                alongEnd = ActionRef.of(o.optJSONObject("alongEnd")),
                instantPrimary = o.optBoolean("instantPrimary", false),
                instantSecondary = o.optBoolean("instantSecondary", false),
            )
        }

        /** What the original app set up on first start. */
        fun default(edge: Edge): Trigger = when (edge) {
            Edge.LEFT, Edge.RIGHT -> Trigger(
                edge, location = 100, size = 60, thickness = 12,
                slots = listOf(Slot(ActionRef(Action.BACK), ActionRef(Action.PREVIOUS_APP))),
            )
            Edge.BOTTOM -> Trigger(
                edge, location = 50, size = 100, thickness = 12,
                slots = listOf(
                    Slot(ActionRef(Action.BACK)),
                    Slot(ActionRef(Action.HOME), ActionRef(Action.RECENTS)),
                    Slot(ActionRef(Action.NOTIFICATIONS)),
                ),
            )
            Edge.TOP -> Trigger(edge, enabled = false, location = 50, size = 60, thickness = 12)
        }
    }
}

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** Which of the two launcher icons shows. AUTO takes the light one by day and the teal one in the dark theme. */
enum class IconChoice { LIGHT, TEAL, AUTO }

/** Everything the user can set. Immutable: a change makes a new one, which the service picks up as a whole. */
data class Config(
    val enabled: Boolean = false,
    val triggers: List<Trigger> = listOf(Trigger.default(Edge.LEFT), Trigger.default(Edge.RIGHT), Trigger.default(Edge.BOTTOM)),
    val animSides: AnimStyle = AnimStyle.BUBBLE,
    val animBottom: AnimStyle = AnimStyle.FLUID,
    /** Percent, 50 to 120. */
    val scaleSides: Int = 70,
    val scaleBottom: Int = 85,
    /** Follow the system's Material You colours instead of [color] and [iconColor]. */
    val systemColors: Boolean = false,
    val color: Int = 0xFF000000.toInt(),
    val iconColor: Int = 0xFFFFFFFF.toInt(),
    val outline: Boolean = true,
    val systemHaptics: Boolean = true,
    /** 0 (off) to 16; the buzz lasts level / 16 * 80 ms. */
    val hapticLevel: Int = 2,
    val sound: Boolean = false,
    /** How long the finger has to stay out for the swipe-and-hold action, in ms. */
    val holdMs: Int = 130,
    /** Triggers turn with the screen instead of staying on the phone's edges. */
    val rotateTriggers: Boolean = false,
    val sidesAvoidKeyboard: Boolean = true,
    val pauseOnLockScreen: Boolean = true,
    val pauseInFullscreenLandscape: Boolean = false,
    /** In a fullscreen app the first swipe only announces itself and the next one within 2.5 s acts. */
    val confirmInFullscreen: Boolean = false,
    val pausedApps: Set<String> = emptySet(),
    val showTriggers: Boolean = false,
    /** Hold the system's navigation bar hidden (Xiaomi), needs WRITE_SECURE_SETTINGS. */
    val keepNavBarHidden: Boolean = false,
    /** A silent foreground notification, so HyperOS does not freeze the service. */
    val keepAlive: Boolean = true,
    /** Strips also cover the rows the system keeps for its own swipes, so a swipe can begin above them. */
    val coverSystemArea: Boolean = true,
    /** A touch on a strip that never became a swipe is passed on to the app as a tap. */
    val tapReplay: Boolean = false,
    /** Other apps may pause, resume and toggle Riptide with a broadcast. */
    val automation: Boolean = false,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val blackTheme: Boolean = false,
    val icon: IconChoice = IconChoice.LIGHT,
) {
    fun trigger(edge: Edge): Trigger? = triggers.firstOrNull { it.edge == edge }

    fun withTrigger(t: Trigger): Config =
        copy(triggers = if (triggers.any { it.edge == t.edge }) triggers.map { if (it.edge == t.edge) t else it } else triggers + t)

    fun toJson(): JSONObject = JSONObject()
        .put("version", 1)
        .put("enabled", enabled)
        .put("triggers", JSONArray().apply { triggers.forEach { put(it.toJson()) } })
        .put("animSides", animSides.id)
        .put("animBottom", animBottom.id)
        .put("scaleSides", scaleSides)
        .put("scaleBottom", scaleBottom)
        .put("systemColors", systemColors)
        .put("color", color)
        .put("iconColor", iconColor)
        .put("outline", outline)
        .put("systemHaptics", systemHaptics)
        .put("hapticLevel", hapticLevel)
        .put("sound", sound)
        .put("holdMs", holdMs)
        .put("rotateTriggers", rotateTriggers)
        .put("sidesAvoidKeyboard", sidesAvoidKeyboard)
        .put("pauseOnLockScreen", pauseOnLockScreen)
        .put("pauseInFullscreenLandscape", pauseInFullscreenLandscape)
        .put("confirmInFullscreen", confirmInFullscreen)
        .put("pausedApps", JSONArray(pausedApps.sorted()))
        .put("showTriggers", showTriggers)
        .put("keepNavBarHidden", keepNavBarHidden)
        .put("keepAlive", keepAlive)
        .put("coverSystemArea", coverSystemArea)
        .put("tapReplay", tapReplay)
        .put("automation", automation)
        .put("theme", theme.name)
        .put("blackTheme", blackTheme)
        .put("icon", icon.name)

    companion object {
        fun of(o: JSONObject): Config {
            val d = Config()
            val arr = o.optJSONArray("triggers")
            val triggers = if (arr == null) d.triggers else (0 until arr.length())
                .mapNotNull { arr.optJSONObject(it)?.let(Trigger::of) }
                .distinctBy { it.edge }
                .ifEmpty { d.triggers }
            val apps = o.optJSONArray("pausedApps")
            return Config(
                enabled = o.optBoolean("enabled", d.enabled),
                triggers = triggers,
                animSides = AnimStyle.of(o.optInt("animSides", d.animSides.id)),
                animBottom = AnimStyle.of(o.optInt("animBottom", d.animBottom.id)),
                scaleSides = o.optInt("scaleSides", d.scaleSides).coerceIn(50, 120),
                scaleBottom = o.optInt("scaleBottom", d.scaleBottom).coerceIn(50, 120),
                systemColors = o.optBoolean("systemColors", d.systemColors),
                color = o.optInt("color", d.color),
                iconColor = o.optInt("iconColor", d.iconColor),
                outline = o.optBoolean("outline", d.outline),
                systemHaptics = o.optBoolean("systemHaptics", d.systemHaptics),
                hapticLevel = o.optInt("hapticLevel", d.hapticLevel).coerceIn(0, 16),
                sound = o.optBoolean("sound", d.sound),
                holdMs = o.optInt("holdMs", d.holdMs).coerceIn(0, 1500),
                rotateTriggers = o.optBoolean("rotateTriggers", d.rotateTriggers),
                sidesAvoidKeyboard = o.optBoolean("sidesAvoidKeyboard", d.sidesAvoidKeyboard),
                pauseOnLockScreen = o.optBoolean("pauseOnLockScreen", d.pauseOnLockScreen),
                pauseInFullscreenLandscape = o.optBoolean("pauseInFullscreenLandscape", d.pauseInFullscreenLandscape),
                confirmInFullscreen = o.optBoolean("confirmInFullscreen", d.confirmInFullscreen),
                pausedApps = if (apps == null) d.pausedApps else (0 until apps.length()).map { apps.optString(it) }.filter { it.isNotBlank() }.toSet(),
                showTriggers = o.optBoolean("showTriggers", d.showTriggers),
                keepNavBarHidden = o.optBoolean("keepNavBarHidden", d.keepNavBarHidden),
                keepAlive = o.optBoolean("keepAlive", d.keepAlive),
                coverSystemArea = o.optBoolean("coverSystemArea", d.coverSystemArea),
                tapReplay = o.optBoolean("tapReplay", d.tapReplay),
                automation = o.optBoolean("automation", d.automation),
                theme = runCatching { ThemeMode.valueOf(o.optString("theme", d.theme.name)) }.getOrDefault(d.theme),
                blackTheme = o.optBoolean("blackTheme", d.blackTheme),
                icon = runCatching { IconChoice.valueOf(o.optString("icon", d.icon.name)) }.getOrDefault(d.icon),
            )
        }
    }
}
