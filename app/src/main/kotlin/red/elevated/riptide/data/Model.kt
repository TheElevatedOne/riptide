package red.elevated.riptide.data

import org.json.JSONArray
import org.json.JSONObject
import red.elevated.riptide.action.Action
import red.elevated.riptide.action.IconSet
import red.elevated.riptide.anim.AnimSpec
import red.elevated.riptide.anim.AnimStyle
import red.elevated.riptide.anim.Edge

/** One thing a gesture does: an [Action] id and, for apps, shortcuts and key codes, what it acts on. */
data class ActionRef(val type: Int = Action.NONE, val data: String = "") {
    val isSet: Boolean get() = type != Action.NONE

    /** What an icon of the user's own is stored under: the action, and for an app or a key code which one. */
    val iconKey: String get() = Action.migrate(type).let { if (data.isEmpty()) "$it" else "$it:$data" }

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

    /** For settings stored before [Config.VERSION] 3: what the user never touched follows the defaults of today. */
    fun fromBefore3(): Trigger {
        val d = default(edge)
        val along = alongStart.isSet || alongEnd.isSet
        return copy(
            slots = if (slots == slotsBefore3(edge)) d.slots else slots,
            alongStart = if (along) alongStart else d.alongStart,
            alongEnd = if (along) alongEnd else d.alongEnd,
        )
    }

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

        /** As on phones with gesture navigation: the sides go back, the bottom goes home or, held, to the recent apps. */
        fun default(edge: Edge): Trigger = when (edge) {
            Edge.LEFT, Edge.RIGHT -> Trigger(
                edge, location = 100, size = 60, thickness = 12,
                slots = listOf(Slot(ActionRef(Action.BACK))),
            )
            Edge.BOTTOM -> Trigger(
                edge, location = 50, size = 100, thickness = 12,
                slots = listOf(Slot(ActionRef(Action.HOME), ActionRef(Action.RECENTS))),
                // Right along the edge goes back through the apps, left forward again.
                alongStart = ActionRef(Action.NEXT_APP), alongEnd = ActionRef(Action.PREVIOUS_APP),
            )
            Edge.TOP -> Trigger(edge, enabled = false, location = 50, size = 60, thickness = 12)
        }

        /** The default sections up to 0.0.3, which were those of the original app. */
        internal fun slotsBefore3(edge: Edge): List<Slot>? = when (edge) {
            Edge.LEFT, Edge.RIGHT -> listOf(Slot(ActionRef(Action.BACK), ActionRef(Action.PREVIOUS_APP)))
            Edge.BOTTOM -> listOf(
                Slot(ActionRef(Action.BACK)),
                Slot(ActionRef(Action.HOME), ActionRef(Action.RECENTS)),
                Slot(ActionRef(Action.NOTIFICATIONS)),
            )
            Edge.TOP -> null
        }
    }
}

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/**
 * Which launcher icon shows. TEAL is the one the app calls "Dark"; AUTO takes the light one by day and that one in
 * the dark theme. BEACH is on its own and follows no theme.
 */
enum class IconChoice { LIGHT, TEAL, AUTO, BEACH }

/**
 * How the swipe is shown on one group of edges. The three sizes are percentages of the style's own: 100 is what
 * the original app drew at its size of 100 %.
 */
data class Look(
    val style: AnimStyle,
    /** Along the edge. */
    val length: Int = 100,
    /** Out of the edge. */
    val depth: Int = 100,
    val icon: Int = 100,
) {
    fun toJson(): JSONObject = JSONObject().put("style", style.id).put("length", length).put("depth", depth).put("icon", icon)

    companion object {
        val LENGTH = 40..200
        val DEPTH = 40..250
        val ICON = 40..250

        fun of(o: JSONObject, d: Look) = Look(
            AnimStyle.of(o.optInt("style", d.style.id)),
            o.optInt("length", d.length).coerceIn(LENGTH),
            o.optInt("depth", d.depth).coerceIn(DEPTH),
            o.optInt("icon", d.icon).coerceIn(ICON),
        )

        /**
         * From the one size of earlier versions (50 to 120). That number mostly made a shape longer, which left it
         * long, flat and with a small icon; the same number now gives less length and more depth and icon.
         */
        fun ofScale(style: AnimStyle, scale: Int) = Look(
            style,
            (scale * 0.75f).toInt().coerceIn(LENGTH),
            (scale * 1.25f).toInt().coerceIn(DEPTH),
            (scale * 1.25f).toInt().coerceIn(ICON),
        )
    }
}

/** An image of the user's own for one action. [file] is its name in the app's icons folder. */
data class CustomIcon(val file: String, /** Drawn in the icon colour instead of its own colours. */ val tint: Boolean = false) {
    fun toJson(): JSONObject = JSONObject().put("file", file).put("tint", tint)
}

/** Everything the user can set. Immutable: a change makes a new one, which the service picks up as a whole. */
data class Config(
    val enabled: Boolean = false,
    val triggers: List<Trigger> = listOf(Trigger.default(Edge.LEFT), Trigger.default(Edge.RIGHT), Trigger.default(Edge.BOTTOM)),
    val sides: Look = Look(AnimStyle.BUBBLE, length = 60, depth = 120, icon = 120),
    val bottom: Look = Look(AnimStyle.FLUID, length = 85, depth = 85, icon = 100),
    /** Percent of the style's own spring speed, 50 to 200. */
    val speed: Int = 100,
    /** 0 (none) to 20, or -1 for the style's own. */
    val bounce: Int = -1,
    /** A quick swipe still shows the whole shape before it leaves. */
    val completeShape: Boolean = true,
    /** How solid the shape is, 20 to 100 percent. */
    val opacity: Int = 100,
    val showIcons: Boolean = true,
    val iconSet: IconSet = IconSet.ROUNDED,
    /** By [ActionRef.iconKey]. */
    val customIcons: Map<String, CustomIcon> = emptyMap(),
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
    /** Triggers turn with the screen: left is the left of the picture, also when the phone lies on its side. */
    val rotateTriggers: Boolean = true,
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

    fun look(edge: Edge): Look = if (edge.vertical) sides else bottom

    /** What a renderer needs for [look], in the colours given (the system's or the user's). */
    fun spec(look: Look, color: Int, accent: Int) = AnimSpec(
        length = look.length / 100f,
        depth = look.depth / 100f,
        icon = look.icon / 100f,
        color = (color and 0xFFFFFF) or ((((color ushr 24) and 0xFF) * opacity / 100) shl 24),
        accent = accent,
        outline = outline,
        speed = speed / 100f,
        bounce = bounce,
        complete = completeShape,
    )

    /** Every action a trigger runs, each once. */
    fun actionsInUse(): List<ActionRef> = triggers.filter { it.enabled }
        .flatMap { t -> t.slots.flatMap { listOf(it.primary, it.secondary) } + t.alongStart + t.alongEnd }
        .filter { it.isSet }
        .distinctBy { it.iconKey }

    fun withTrigger(t: Trigger): Config =
        copy(triggers = if (triggers.any { it.edge == t.edge }) triggers.map { if (it.edge == t.edge) t else it } else triggers + t)

    fun toJson(): JSONObject = JSONObject()
        .put("version", VERSION)
        .put("enabled", enabled)
        .put("triggers", JSONArray().apply { triggers.forEach { put(it.toJson()) } })
        .put("sides", sides.toJson())
        .put("bottom", bottom.toJson())
        .put("speed", speed)
        .put("bounce", bounce)
        .put("completeShape", completeShape)
        .put("opacity", opacity)
        .put("showIcons", showIcons)
        .put("iconSet", iconSet.name)
        .put("customIcons", JSONObject().apply { customIcons.toSortedMap().forEach { (k, v) -> put(k, v.toJson()) } })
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
        /**
         * 2: triggers turn with the screen unless the user says otherwise.
         * 3: the sides only go back, the bottom is one section, and a swipe along it switches between apps.
         */
        const val VERSION = 3

        fun of(o: JSONObject): Config {
            val d = Config()
            val version = o.optInt("version", 1)
            val arr = o.optJSONArray("triggers")
            val triggers = if (arr == null) d.triggers else (0 until arr.length())
                .mapNotNull { arr.optJSONObject(it)?.let(Trigger::of) }
                .distinctBy { it.edge }
                .map { if (version < 3) it.fromBefore3() else it }
                .ifEmpty { d.triggers }
            val apps = o.optJSONArray("pausedApps")
            // Up to 0.0.1 a group of edges had a style and one size.
            // A size that was never moved from its default (70 on the sides, 85 at the bottom) gets today's.
            fun look(key: String, d: Look, oldStyle: String, oldScale: String, oldDefault: Int): Look = when {
                o.has(key) -> Look.of(o.optJSONObject(key) ?: JSONObject(), d)
                o.has(oldStyle) || o.has(oldScale) -> {
                    val style = AnimStyle.of(o.optInt(oldStyle, d.style.id))
                    val scale = o.optInt(oldScale, oldDefault).coerceIn(50, 120)
                    if (scale == oldDefault) d.copy(style = style) else Look.ofScale(style, scale)
                }
                else -> d
            }
            val custom = o.optJSONObject("customIcons")
            return Config(
                enabled = o.optBoolean("enabled", d.enabled),
                triggers = triggers,
                sides = look("sides", d.sides, "animSides", "scaleSides", 70),
                bottom = look("bottom", d.bottom, "animBottom", "scaleBottom", 85),
                speed = o.optInt("speed", d.speed).coerceIn(50, 200),
                bounce = o.optInt("bounce", d.bounce).coerceIn(-1, 20),
                completeShape = o.optBoolean("completeShape", d.completeShape),
                opacity = o.optInt("opacity", d.opacity).coerceIn(20, 100),
                showIcons = o.optBoolean("showIcons", d.showIcons),
                iconSet = runCatching { IconSet.valueOf(o.optString("iconSet", d.iconSet.name)) }.getOrDefault(d.iconSet),
                customIcons = if (custom == null) d.customIcons else custom.keys().asSequence().mapNotNull { k ->
                    val e = custom.optJSONObject(k) ?: return@mapNotNull null
                    // Only a plain file name: the name comes out of a backup file and is opened later.
                    val file = e.optString("file").takeIf { it.matches(Regex("[A-Za-z0-9_-]{1,64}\\.png")) } ?: return@mapNotNull null
                    k to CustomIcon(file, e.optBoolean("tint", false))
                }.toMap(),
                systemColors = o.optBoolean("systemColors", d.systemColors),
                color = o.optInt("color", d.color),
                iconColor = o.optInt("iconColor", d.iconColor),
                outline = o.optBoolean("outline", d.outline),
                systemHaptics = o.optBoolean("systemHaptics", d.systemHaptics),
                hapticLevel = o.optInt("hapticLevel", d.hapticLevel).coerceIn(0, 16),
                sound = o.optBoolean("sound", d.sound),
                holdMs = o.optInt("holdMs", d.holdMs).coerceIn(0, 1500),
                // Version 1 kept every trigger on its piece of glass by default, which put Back on the long upper edge
                // of a video in landscape. Its stored "false" was that default, not a choice.
                rotateTriggers = if (version < 2) true else o.optBoolean("rotateTriggers", d.rotateTriggers),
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
