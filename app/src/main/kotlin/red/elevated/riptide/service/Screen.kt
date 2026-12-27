package red.elevated.riptide.service

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Point
import android.os.Build
import android.hardware.display.DisplayManager
import android.view.Display
import android.view.WindowInsets
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager

/**
 * The display as the gesture code needs it: full size, turn, and the parts the system keeps for itself.
 * Read from the window metrics, not from resources.displayMetrics, which can leave the system bars out while touch
 * coordinates count the whole display.
 */
data class Screen(
    val width: Int,
    val height: Int,
    val rotation: Int,
    val density: Float,
    val navLeft: Int = 0,
    val navRight: Int = 0,
    val navBottom: Int = 0,
    /** Rows at the bottom the system takes swipes from itself, which can reach above the navigation bar. */
    val gestureBottom: Int = 0,
    val statusBarVisible: Boolean = true,
    val navBarVisible: Boolean = true,
    /** The display row the keyboard starts at, or [height] while none shows. */
    val keyboardTop: Int = height,
    /**
     * The display pixel windows are placed from: always the corner, but on Android 10 the end of a navigation bar on
     * the left.
     */
    val originX: Int = 0,
    val originY: Int = 0,
) {
    val landscape: Boolean get() = width > height

    /** The row below which there are no keys of a keyboard: the top of the display while none is up. */
    val keysEnd: Int get() = if (keyboardTop < height) height - navBottom else 0

    /** No status bar: a game, a video, a photo. */
    val fullscreen: Boolean get() = !statusBarVisible

    companion object {
        /** Android 10 only: whether an app has hidden the status bar, which the service is told by a listener there. */
        @Volatile
        var legacyFullscreen = false

        /** Android 10 only: [originX] and [originY], which the service reads off a window it placed at 0, 0. */
        @Volatile
        var legacyOrigin = Point()

        /** The display's full size in pixels, as it is turned now. */
        fun size(wm: WindowManager): Point {
            if (Build.VERSION.SDK_INT >= 30) return wm.currentWindowMetrics.bounds.let { Point(it.width(), it.height()) }
            @Suppress("DEPRECATION")
            return Point().also { wm.defaultDisplay.getRealSize(it) }
        }

        /**
         * Android 10 has no window metrics. The size is the display's, the bar height the system's resource, and the
         * keyboard's height comes from a method apps are not meant to call, so it may be missing.
         */
        @SuppressLint("DiscouragedApi", "InternalInsetResource")
        private fun readLegacy(context: Context, wm: WindowManager): Screen {
            val size = size(wm)
            @Suppress("DEPRECATION")
            val rotation = wm.defaultDisplay.rotation
            val res = context.resources
            val id = res.getIdentifier("navigation_bar_height", "dimen", "android")
            val nav = if (id != 0 && size.y > size.x) res.getDimensionPixelSize(id) else 0
            val keyboard = runCatching {
                val imm = context.getSystemService(InputMethodManager::class.java)
                InputMethodManager::class.java.getMethod("getInputMethodWindowVisibleHeight").invoke(imm) as Int
            }.getOrDefault(0)
            return Screen(
                width = size.x,
                height = size.y,
                rotation = rotation,
                density = res.displayMetrics.density,
                navBottom = nav,
                statusBarVisible = !legacyFullscreen,
                keyboardTop = if (keyboard > 0) (size.y - keyboard).coerceAtLeast(0) else size.y,
                originX = legacyOrigin.x,
                originY = legacyOrigin.y,
            )
        }

        fun read(context: Context, wm: WindowManager): Screen {
            if (Build.VERSION.SDK_INT < 30) return readLegacy(context, wm)
            val metrics = wm.currentWindowMetrics
            val insets = metrics.windowInsets
            val nav = insets.getInsetsIgnoringVisibility(WindowInsets.Type.navigationBars())
            val gestures = insets.getInsetsIgnoringVisibility(WindowInsets.Type.mandatorySystemGestures())
            val ime = WindowInsets.Type.ime()
            var w = metrics.bounds.width()
            var h = metrics.bounds.height()
            val display = context.getSystemService(DisplayManager::class.java)?.getDisplay(Display.DEFAULT_DISPLAY)
            val rotation = display?.rotation ?: 0
            var stale = false
            if (display != null && w != h) {
                // The metrics can still be those from before a turn the display has already made.
                val mode = display.mode
                val naturalLandscape = mode.physicalWidth > mode.physicalHeight
                val wantLandscape = (rotation % 2 == 1) != naturalLandscape
                if (wantLandscape != (w > h)) {
                    val t = w
                    w = h
                    h = t
                    stale = true
                }
            }
            val imeBottom = if (!stale && insets.isVisible(ime)) insets.getInsets(ime).bottom else 0
            return Screen(
                width = w,
                height = h,
                rotation = rotation,
                density = context.resources.displayMetrics.density,
                navLeft = if (stale) 0 else nav.left,
                navRight = if (stale) 0 else nav.right,
                navBottom = if (stale) 0 else nav.bottom,
                gestureBottom = if (stale) 0 else gestures.bottom,
                statusBarVisible = insets.isVisible(WindowInsets.Type.statusBars()),
                navBarVisible = insets.isVisible(WindowInsets.Type.navigationBars()),
                keyboardTop = if (imeBottom > 0) (h - imeBottom).coerceAtLeast(0) else h,
            )
        }
    }
}
