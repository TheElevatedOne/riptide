package red.elevated.riptide.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.annotation.SuppressLint
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Point
import android.graphics.drawable.Drawable
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.inputmethod.InputMethodManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import red.elevated.riptide.action.Action
import red.elevated.riptide.action.ActionRunner
import red.elevated.riptide.action.ActionIcons
import red.elevated.riptide.anim.Edge
import red.elevated.riptide.data.ActionRef
import red.elevated.riptide.data.Config
import red.elevated.riptide.data.Prefs
import red.elevated.riptide.data.Trigger
import red.elevated.riptide.gesture.Box
import red.elevated.riptide.gesture.Frame
import red.elevated.riptide.gesture.Geometry
import red.elevated.riptide.gesture.GestureRecognizer
import red.elevated.riptide.log.Journal
import red.elevated.riptide.nav.NavBarKeeper
import java.util.EnumMap
import kotlin.math.max

/** What the screens show about the running service. */
data class ServiceStatus(
    val screen: Screen,
    val paused: String?,
    val strips: Map<Edge, Box>,
    val navBarKept: Boolean,
)

/**
 * The accessibility service: it owns the trigger strips and the animation layer and runs the actions.
 * It asks the system for nothing but window changes (to know which app is in front) and never reads what is
 * on the screen.
 */
class GestureService : AccessibilityService() {
    private val handler = Handler(Looper.getMainLooper())
    private var scope: CoroutineScope? = null
    private lateinit var wm: WindowManager
    private lateinit var anim: AnimWindow
    private lateinit var feedback: Feedback
    private lateinit var history: AppHistory
    private lateinit var runner: ActionRunner
    private val windows = EnumMap<Edge, TriggerWindow>(Edge::class.java)
    private var probe: View? = null
    private var config = Config()
    private var screen: Screen? = null
    private var connected = false
    private var installed = false
    private var locked = false
    private var touching: TriggerWindow? = null
    private var refreshWaiting = false
    private var iconColor = 0
    private val icons = HashMap<ActionRef, Drawable?>()
    private val launchable = HashMap<String, Boolean>()
    private var homePackages = emptySet<String>()
    private var keyboardPackages = emptySet<String>()
    private var failures = 0
    private var replaying = false
    private var replayGuard = Runnable {}

    private val refreshRun = Runnable { refresh("scheduled") }
    private val lateRefresh = Runnable { refresh("settled") }
    private val watchdog = object : Runnable {
        override fun run() {
            watch()
            handler.postDelayed(this, WATCH_MS)
        }
    }

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) {}
        override fun onDisplayRemoved(displayId: Int) {}
        override fun onDisplayChanged(displayId: Int) = scheduleRefresh(0)
    }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    handler.removeCallbacks(watchdog)
                    windows.values.forEach { it.abandonTouch() }
                    Journal.save()
                }
                Intent.ACTION_SCREEN_ON -> {
                    handler.removeCallbacks(watchdog)
                    handler.postDelayed(watchdog, WATCH_MS)
                }
                Intent.ACTION_PACKAGE_ADDED, Intent.ACTION_PACKAGE_REMOVED, Intent.ACTION_PACKAGE_CHANGED -> {
                    launchable.clear()
                    icons.clear()
                    readPackages()
                }
            }
            checkLock()
            scheduleRefresh(0)
            // The keyguard reports itself gone a little after the screen came on.
            scheduleLockCheck()
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        Prefs.init(this)
        Journal.init(this)
        wm = getSystemService(WindowManager::class.java)
        anim = AnimWindow(this, wm)
        feedback = Feedback(this)
        // Kept over restarts of the service, which an update of the app or the phone brings with it.
        val seen = getSharedPreferences("history", MODE_PRIVATE)
        history = AppHistory(
            SystemClock::uptimeMillis,
            seen.getString("apps", null).orEmpty().lines().filter { it.isNotBlank() },
            { apps -> seen.edit().putString("apps", apps.joinToString("\n")).apply() },
        ) { isLaunchable(it) && it !in homePackages }
        runner = ActionRunner(this, history)
        readPackages()
        connected = true
        runningFlow.value = true
        Journal.add("service connected, Android ${Build.VERSION.RELEASE} (${Build.VERSION.SDK_INT}), ${Build.MODEL}")

        getSystemService(DisplayManager::class.java).registerDisplayListener(displayListener, handler)
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        registerReceiver(receiver, filter)
        val packages = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        }
        registerReceiver(receiver, packages)
        checkLock()

        scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).also { s ->
            s.launch { Prefs.config.collect { applyConfig(it) } }
        }
        handler.postDelayed(watchdog, WATCH_MS)
    }

    override fun onInterrupt() {}

    override fun onUnbind(intent: Intent?): Boolean {
        // The window token dies with the binding: strips left behind would be dead glass over the screen.
        shutDown("unbound")
        return false
    }

    override fun onDestroy() {
        shutDown("destroyed")
        super.onDestroy()
    }

    private fun shutDown(why: String) {
        if (!connected) return
        connected = false
        Journal.add("service $why")
        handler.removeCallbacksAndMessages(null)
        scope?.cancel()
        scope = null
        runCatching { unregisterReceiver(receiver) }
        runCatching { getSystemService(DisplayManager::class.java).unregisterDisplayListener(displayListener) }
        uninstall()
        NavBarKeeper.release(this, restore = true)
        KeepAliveService.stop(this)
        feedback.release()
        runningFlow.value = false
        statusFlow.value = null
        Journal.save()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        icons.clear()
        if (connected) {
            applyColors()
            scheduleRefresh(0)
            // Once more when the turn is over: the first read can still be the old picture.
            handler.postDelayed({ refresh("after turn") }, 350)
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString()
        // Only a window that belongs to an activity says that it fills the screen. Bubbles, popups and overlays of other
        // apps do not, and neither do Riptide's own strips: none of them is an app that came to the front.
        if (pkg != null && event.isFullScreen && pkg !in keyboardPackages && pkg != SYSTEM_UI) {
            if (pkg in homePackages || isLaunchable(pkg)) history.onForeground(pkg)
        }
        checkLock()
        scheduleRefresh(60)
        // A keyboard is still sliding in at the first look.
        refreshLater()
    }

    // ---- settings ----

    private fun applyConfig(c: Config) {
        val old = config
        config = c
        if (old.color != c.color || old.iconColor != c.iconColor || old.systemColors != c.systemColors ||
            old.iconSet != c.iconSet || old.customIcons != c.customIcons
        ) {
            icons.clear()
        }
        applyColors()
        if (c.enabled) {
            refresh("settings")
            if (c.keepAlive) KeepAliveService.start(this) else KeepAliveService.stop(this)
            if (c.keepNavBarHidden) NavBarKeeper.keep(this, handler) else NavBarKeeper.release(this, restore = old.keepNavBarHidden)
        } else {
            uninstall()
            KeepAliveService.stop(this)
            NavBarKeeper.release(this, restore = true)
            statusFlow.value = null
        }
    }

    private fun applyColors() {
        var color = config.color
        iconColor = config.iconColor
        if (config.systemColors && Build.VERSION.SDK_INT >= 31) {
            val night = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
            // The tones Material 3 calls primaryContainer and onPrimaryContainer, as the preview in the settings shows.
            color = getColor(if (night) android.R.color.system_accent1_700 else android.R.color.system_accent1_100)
            iconColor = getColor(if (night) android.R.color.system_accent1_100 else android.R.color.system_accent1_900)
        }
        anim.configure(
            config.sides.style, config.spec(config.sides, color, iconColor),
            config.bottom.style, config.spec(config.bottom, color, iconColor),
        )
    }

    // ---- windows ----

    /** Once more when what is changing now has settled. */
    private fun refreshLater() {
        handler.removeCallbacks(lateRefresh)
        handler.postDelayed(lateRefresh, SETTLE_MS)
    }

    private fun scheduleRefresh(delay: Long) {
        handler.removeCallbacks(refreshRun)
        handler.postDelayed(refreshRun, delay)
    }

    /** Puts every strip where it belongs for the display as it is now, and adds what is missing. */
    private fun refresh(why: String) {
        if (!connected || !config.enabled) return
        if (touching != null) {
            // A strip that changes under a finger loses the touch. It is done when the finger lifts.
            refreshWaiting = true
            return
        }
        refreshWaiting = false
        val s = try {
            if (Build.VERSION.SDK_INT < 30) readLegacyOrigin()
            Screen.read(this, wm)
        } catch (e: RuntimeException) {
            Journal.add("could not read the display ($why)", e)
            retry()
            return
        }
        val before = screen
        screen = s
        if (before == null || before.width != s.width || before.height != s.height || before.rotation != s.rotation) {
            Journal.add("display ${s.width}x${s.height} turn ${s.rotation}, bars: left ${s.navLeft} right ${s.navRight} bottom ${s.navBottom}, system swipe rows ${s.gestureBottom} ($why)")
        }
        val paused = pauseReason(s)
        // On the lock screen nobody needs the buttons; in a paused app they are the only way out.
        if (config.keepNavBarHidden) NavBarKeeper.yieldBar(this, paused != null && !locked)
        var ok = true
        val strips = EnumMap<Edge, Box>(Edge::class.java)
        for (trigger in config.triggers) {
            if (!trigger.enabled) {
                windows.remove(trigger.edge)?.remove()
                continue
            }
            val frame = frameOf(trigger, s)
            val w = windows.getOrPut(trigger.edge) { TriggerWindow(this, wm, trigger.edge, Output(trigger.edge), ::onTouchState) }
            w.recognizer.rotation = s.rotation
            w.recognizer.alongBelow = s.keysEnd
            w.recognizer.holdMs = config.holdMs.toLong()
            if (w.apply(trigger, frame, s, paused == null && !replaying, config.showTriggers)) strips[trigger.edge] = frame.box else ok = false
        }
        for (edge in Edge.entries) {
            if (config.triggers.none { it.edge == edge }) windows.remove(edge)?.remove()
        }
        anim.place(s)
        if (!anim.attach()) ok = false
        if (probe == null) addProbe()
        if (!installed && ok) Journal.add("strips on: ${strips.keys.joinToString { it.name.lowercase() }}")
        installed = true
        statusFlow.value = ServiceStatus(s, paused, strips, NavBarKeeper.keeping)
        if (ok) failures = 0 else retry()
    }

    /** Where [trigger]'s strip belongs on [s]. */
    private fun frameOf(trigger: Trigger, s: Screen): Frame {
        val frame = Geometry.frame(
            s.width, s.height, s.rotation, trigger, config.rotateTriggers, s.density,
            if (config.sidesAvoidKeyboard) s.keyboardTop else s.height,
        )
        return if (config.coverSystemArea) frame.cover(s) else frame
    }

    private fun retry() {
        failures++
        if (failures == 1 || failures % 20 == 0) Journal.add("the window manager refused a strip, trying again (try $failures)")
        scheduleRefresh(if (failures < 5) 500 else 3000)
    }

    /**
     * The strip reaches over the rows the system keeps for its own swipes, plus its own thickness. Not over a bar
     * with buttons on it, which would be covered whole and could no longer be tapped.
     */
    private fun Frame.cover(s: Screen): Frame {
        val buttons = (BUTTON_BAR_DP * s.density).toInt()
        val extra = when (edge) {
            Edge.LEFT -> s.navLeft.takeIf { it < buttons } ?: 0
            Edge.RIGHT -> s.navRight.takeIf { it < buttons } ?: 0
            Edge.BOTTOM -> if (s.navBottom < buttons) max(s.navBottom, s.gestureBottom) else 0
            Edge.TOP -> 0
        }
        if (extra <= 0) return this
        val b = box
        val grown = when (edge) {
            Edge.LEFT -> b.copy(right = b.right + extra)
            Edge.RIGHT -> b.copy(left = b.left - extra)
            Edge.BOTTOM -> b.copy(top = b.top - extra)
            Edge.TOP -> b
        }
        return copy(box = grown)
    }

    private fun uninstall() {
        if (!installed && windows.isEmpty()) return
        installed = false
        touching = null
        windows.values.forEach { it.remove() }
        windows.clear()
        if (::anim.isInitialized) anim.detach()
        probe?.let { runCatching { wm.removeViewImmediate(it) } }
        probe = null
    }

    /** A dot that takes no touch but is told when one begins anywhere, which is when the keyboard is looked for. */
    @SuppressLint("ClickableViewAccessibility")
    private fun addProbe() {
        val v = object : View(this) {
            override fun onTouchEvent(event: MotionEvent): Boolean {
                if (event.actionMasked == MotionEvent.ACTION_OUTSIDE) onTouchAnywhere()
                return false
            }
        }
        val p = WindowManager.LayoutParams(
            1, 1,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                // As the strips have it: there the probe also shows where they are placed from.
                (if (Build.VERSION.SDK_INT < 30) WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN else 0),
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            alpha = 0f
            title = "Riptide probe"
        }
        if (Build.VERSION.SDK_INT < 30) {
            // Android 10 tells any window with this listener when an app hides the status bar.
            @Suppress("DEPRECATION")
            v.setOnSystemUiVisibilityChangeListener { flags ->
                Screen.legacyFullscreen = flags and View.SYSTEM_UI_FLAG_FULLSCREEN != 0
                scheduleRefresh(0)
                refreshLater()
            }
        }
        if (runCatching { wm.addView(v, p) }.isSuccess) probe = v
        if (Build.VERSION.SDK_INT < 30) refreshLater()
    }

    /** The probe is placed at 0, 0; where it really lies is where Android 10 counts from. */
    private fun readLegacyOrigin() {
        val v = probe?.takeIf { it.isAttachedToWindow } ?: return
        val at = IntArray(2)
        v.getLocationOnScreen(at)
        Screen.legacyOrigin = Point(at[0], at[1])
    }

    private fun onTouchAnywhere() {
        val s = screen ?: return
        val now = runCatching { Screen.read(this, wm) }.getOrNull() ?: return
        if (now.keyboardTop != s.keyboardTop || now.fullscreen != s.fullscreen || now.rotation != s.rotation || now.width != s.width) {
            val w = touching
            if (w != null && pauseReason(now) == null && config.trigger(w.edge)?.let { frameOf(it, now) } == w.frame) {
                // The strip under the finger lies where it belongs. The others follow when the finger lifts.
                w.recognizer.alongBelow = now.keysEnd
                refreshWaiting = true
            } else {
                // The strip lies where it no longer belongs, most often over a keyboard that has just come up. The touch
                // was aimed at what is on the screen now: it is given up and the strips are moved.
                w?.abandonTouch()
                refresh("touch")
            }
        }
        if (now.keyboardTop < now.height) refreshLater()
    }

    private fun watch() {
        if (!connected || !config.enabled) return
        val now = SystemClock.uptimeMillis()
        for (w in windows.values) {
            val since = w.touchingSince
            if (since != 0L && now - since > STUCK_MS) {
                Journal.add("${w.edge.name.lowercase()} strip: a touch never ended, let go of it")
                w.abandonTouch()
            }
        }
        val missing = windows.values.filter { !it.isAttached }
        if (missing.isNotEmpty() || !anim.isAttached) {
            Journal.add("strips lost: ${missing.joinToString { it.edge.name.lowercase() }}${if (!anim.isAttached) " animation" else ""}, putting them back")
            refresh("repair")
        } else if ((screen?.keyboardTop ?: Int.MAX_VALUE) < (screen?.height ?: 0)) {
            // A keyboard can go without a word; look again for as long as one was up.
            scheduleRefresh(0)
        }
    }

    // ---- pausing ----

    private fun checkLock() {
        val now = getSystemService(KeyguardManager::class.java)?.isKeyguardLocked == true
        if (now != locked) {
            locked = now
            scheduleRefresh(0)
        }
    }

    private fun scheduleLockCheck() {
        for (delay in longArrayOf(400, 1200, 2500)) handler.postDelayed(::checkLock, delay)
    }

    private fun pauseReason(s: Screen): String? = when {
        locked && config.pauseOnLockScreen -> "lock screen"
        history.current != null && history.current in config.pausedApps -> "paused in ${history.current}"
        config.pauseInFullscreenLandscape && s.fullscreen && s.landscape -> "fullscreen landscape"
        else -> null
    }

    // ---- apps ----

    private fun readPackages() {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        homePackages = packageManager.queryIntentActivities(home, 0)
            // Below 0 is the stand-in for the time before the first unlock, which is part of the Settings app.
            .filter { it.priority >= 0 }
            .mapNotNull { it.activityInfo?.packageName }.toSet()
        keyboardPackages = runCatching {
            getSystemService(InputMethodManager::class.java).enabledInputMethodList.map { it.packageName }.toSet()
        }.getOrDefault(emptySet())
    }

    private fun isLaunchable(pkg: String): Boolean =
        launchable.getOrPut(pkg) { packageManager.getLaunchIntentForPackage(pkg) != null }

    private fun iconFor(action: ActionRef): Drawable? =
        if (config.showIcons) icons.getOrPut(action) { ActionIcons.drawable(this, config, action, iconColor) } else null

    // ---- gestures ----

    private fun onTouchState(window: TriggerWindow, down: Boolean) {
        if (down) {
            touching = window
        } else if (touching === window) {
            touching = null
            if (refreshWaiting) scheduleRefresh(0)
        }
    }

    /**
     * Passes a tap on a strip on to the app under it: the strips let touches through for a moment and the tap is
     * made again by the accessibility service.
     */
    private fun replayTap(x: Float, y: Float) {
        if (replaying) return
        replaying = true
        windows.values.forEach { it.setTouchable(false) }
        val restore = Runnable {
            if (replaying) {
                replaying = false
                handler.removeCallbacks(replayGuard)
                scheduleRefresh(0)
            }
        }
        replayGuard = restore
        val stroke = GestureDescription.StrokeDescription(Path().apply { moveTo(x, y) }, 0, 40)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        val callback = object : GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) = restore.run()
            override fun onCancelled(gestureDescription: GestureDescription?) = restore.run()
        }
        // A moment for the window manager to take the strips out of the way.
        handler.postDelayed({
            val ok = runCatching { dispatchGesture(gesture, callback, handler) }.getOrDefault(false)
            if (!ok) restore.run()
        }, 40)
        handler.postDelayed(restore, 700)
    }

    private inner class Output(private val triggerEdge: Edge) : GestureRecognizer.Output {
        private val window: TriggerWindow? get() = windows[triggerEdge]
        private val tick = Runnable { window?.recognizer?.tick() }

        override fun onTouch(frame: Frame) {
            handler.removeCallbacks(tick)
            val r = window?.recognizer ?: return
            r.needsConfirm = config.confirmInFullscreen && runCatching { Screen.read(this@GestureService, wm).fullscreen }.getOrDefault(false)
        }

        override fun onStart(edge: Edge, anchorX: Int, anchorY: Int, x: Float, y: Float) {
            anim.start(screen ?: return, triggerEdge, edge, anchorX, anchorY, x, y)
        }

        override fun onMove(anchorX: Int?, anchorY: Int?, x: Float, y: Float) = anim.move(anchorX, anchorY, x, y)

        override fun onPick(action: ActionRef?, feedback: Boolean) {
            anim.setIcon(action?.let(::iconFor))
            if (feedback) this@GestureService.feedback.tick(config, window)
        }

        override fun onAction(action: ActionRef, x: Int, y: Int) {
            Journal.add("${triggerEdge.name.lowercase()}: action ${action.type}")
            runner.run(action, x, screen?.width ?: 0)
        }

        override fun onFeedback() = feedback.tick(config, window)

        override fun onRelease() {
            handler.removeCallbacks(tick)
            anim.dismiss()
        }

        override fun onTap(x: Float, y: Float) {
            if (config.tapReplay) replayTap(x, y)
        }

        override fun schedule(ms: Long) {
            handler.removeCallbacks(tick)
            handler.postDelayed(tick, ms)
        }
    }

    companion object {
        private const val SYSTEM_UI = "com.android.systemui"
        private const val WATCH_MS = 3000L

        /** A navigation bar this high or higher has buttons; the gesture handle's is lower. */
        private const val BUTTON_BAR_DP = 40
        private const val STUCK_MS = 15_000L
        private const val SETTLE_MS = 500L

        private val runningFlow = MutableStateFlow(false)
        private val statusFlow = MutableStateFlow<ServiceStatus?>(null)

        /** The system has the service bound right now. */
        val running: StateFlow<Boolean> get() = runningFlow
        val status: StateFlow<ServiceStatus?> get() = statusFlow

        fun component(context: Context) = ComponentName(context, GestureService::class.java)

        /** The switch in the system's Accessibility settings is on. */
        fun enabledInSettings(context: Context): Boolean {
            val on = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
            val me = component(context)
            return on.split(':').any { ComponentName.unflattenFromString(it) == me }
        }
    }
}
