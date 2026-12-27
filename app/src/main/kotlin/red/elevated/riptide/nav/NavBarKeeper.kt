package red.elevated.riptide.nav

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.os.Handler
import android.os.SystemClock
import android.provider.Settings
import red.elevated.riptide.log.Journal

/**
 * Keeps the system's navigation bar out of the way on Xiaomi phones.
 *
 * HyperOS and MIUI only offer their own gestures with their own launcher. With another launcher the three buttons
 * come back, but the bar still obeys the setting `force_fsg_nav_bar`: 1 hides it. The system writes it back to 0
 * after a restart, a launcher change and some of its own dialogs, so this watches the setting and puts it right
 * again. Writing it needs WRITE_SECURE_SETTINGS, which only ADB or Shizuku can grant.
 *
 * The idea of a keeper is HyperGesture's (GPL-3.0); the setting is the one the original app wrote for MIUI.
 */
object NavBarKeeper {
    const val KEY = "force_fsg_nav_bar"
    private const val PREFS = "navbar"
    private const val HIDDEN_BY_US = "hidden_by_us"
    private var observer: ContentObserver? = null
    private val writes = ArrayDeque<Long>()

    /** Phones this can do anything on. */
    val supported: Boolean get() = Device.isXiaomi

    fun canWrite(context: Context): Boolean =
        context.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED

    fun isHidden(context: Context): Boolean =
        runCatching { Settings.Global.getInt(context.contentResolver, KEY, 0) == 1 }.getOrDefault(false)

    private fun write(context: Context, hidden: Boolean): Boolean {
        if (!canWrite(context)) return false
        val ok = runCatching { Settings.Global.putInt(context.contentResolver, KEY, if (hidden) 1 else 0) }.getOrDefault(false)
        if (ok) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(HIDDEN_BY_US, hidden).apply()
        } else {
            Journal.add("navigation bar: the system refused $KEY=${if (hidden) 1 else 0}")
        }
        return ok
    }

    fun hide(context: Context): Boolean = write(context, true)

    fun show(context: Context): Boolean = write(context, false)

    /** For the "show/hide navigation bar" action. False when the permission is missing. */
    fun toggle(context: Context): Boolean = write(context, !isHidden(context))

    /** While set the bar is shown: gestures are paused in the app in front, and without buttons nobody gets out of it. */
    private var yielded = false

    /** Starts holding the bar hidden. Safe to call again, which also hides it once the permission has come. */
    fun keep(context: Context, handler: Handler) {
        val app = context.applicationContext
        if (!yielded && !isHidden(app) && hide(app)) Journal.add("navigation bar: hidden")
        if (observer != null) return
        val o = object : ContentObserver(handler) {
            override fun onChange(selfChange: Boolean) {
                if (isHidden(app) || yielded) return
                val now = SystemClock.uptimeMillis()
                while (writes.isNotEmpty() && now - writes.first() > 10_000) writes.removeFirst()
                if (writes.size >= 5) {
                    // Something keeps writing it back. Fighting over it would only make the bar flicker.
                    Journal.add("navigation bar: the system insists on showing it, leaving it shown")
                    return
                }
                writes.addLast(now)
                // A moment later, so the writer of the 0 is done with whatever it was doing.
                handler.postDelayed({ if (observer != null && !yielded && !isHidden(app) && hide(app)) Journal.add("navigation bar: hidden again after the system showed it") }, 250)
            }
        }
        observer = o
        runCatching { app.contentResolver.registerContentObserver(Settings.Global.getUriFor(KEY), false, o) }
    }

    /** Gives the system's buttons back for as long as gestures are paused, and takes them away again after. */
    fun yieldBar(context: Context, yield: Boolean) {
        if (yielded == yield) return
        yielded = yield
        if (observer == null) return
        val app = context.applicationContext
        if (yield) {
            if (isHidden(app) && show(app)) Journal.add("navigation bar: shown while gestures are paused")
        } else if (!isHidden(app) && hide(app)) {
            Journal.add("navigation bar: hidden again")
        }
    }

    /** Stops holding it and brings the buttons back if it was Riptide that hid them. */
    fun release(context: Context, restore: Boolean) {
        val app = context.applicationContext
        observer?.let { runCatching { app.contentResolver.unregisterContentObserver(it) } }
        observer = null
        yielded = false
        writes.clear()
        if (!restore) return
        val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getBoolean(HIDDEN_BY_US, false) && show(app)) Journal.add("navigation bar: shown again")
    }

    val keeping: Boolean get() = observer != null
}
