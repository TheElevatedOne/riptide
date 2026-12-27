package red.elevated.riptide.action

import android.accessibilityservice.AccessibilityService
import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.KeyEvent
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import red.elevated.riptide.R
import red.elevated.riptide.data.ActionRef
import red.elevated.riptide.log.Journal
import red.elevated.riptide.nav.Background
import red.elevated.riptide.nav.Device
import red.elevated.riptide.nav.NavBarKeeper
import red.elevated.riptide.nav.Privileged
import red.elevated.riptide.service.AppHistory

/** Runs what a gesture asked for. Every failure is written to the journal, so it does not look like a missed swipe. */
class ActionRunner(private val service: AccessibilityService, private val history: AppHistory) {
    private val handler = Handler(Looper.getMainLooper())
    private val camera by lazy { service.getSystemService(CameraManager::class.java) }
    private var torchOn = false
    private var torchWatched = false

    /** [x] is where on the display the swipe ended, which one-handed mode takes its side from. */
    fun run(action: ActionRef, x: Int, displayWidth: Int) {
        val type = Action.migrate(action.type)
        try {
            when (type) {
                Action.HOME -> global(AccessibilityService.GLOBAL_ACTION_HOME, "home")
                Action.BACK -> global(AccessibilityService.GLOBAL_ACTION_BACK, "back")
                Action.RECENTS -> global(AccessibilityService.GLOBAL_ACTION_RECENTS, "recents")
                Action.POWER_DIALOG -> global(AccessibilityService.GLOBAL_ACTION_POWER_DIALOG, "power dialog")
                Action.NOTIFICATIONS -> global(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS, "notifications")
                Action.QUICK_SETTINGS -> global(AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS, "quick settings")
                Action.SPLIT_SCREEN -> global(AccessibilityService.GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN, "split screen")
                Action.LOCK_SCREEN -> global(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN, "lock screen")
                Action.SCREENSHOT -> global(AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT, "screenshot")
                Action.LAST_APP -> {
                    // Recents twice is the system's own "last app" on three-button navigation.
                    if (global(AccessibilityService.GLOBAL_ACTION_RECENTS, "recents")) {
                        handler.postDelayed({ global(AccessibilityService.GLOBAL_ACTION_RECENTS, "recents again") }, 350)
                    }
                }
                // With no app known yet, right after the installation, the system's own list is the next best.
                Action.PREVIOUS_APP -> history.previous()?.let { switchTo(it, back = true) }
                    ?: global(AccessibilityService.GLOBAL_ACTION_RECENTS, "recents")
                Action.NEXT_APP -> history.next()?.let { switchTo(it, back = false) } ?: toast(R.string.toast_no_other_app)
                Action.ASSISTANT -> assistant()
                Action.VOICE_ASSISTANT -> start(Intent(Intent.ACTION_VOICE_COMMAND), "voice assistant")
                Action.CIRCLE_TO_SEARCH -> if (!CircleToSearch.launch(service)) toast(R.string.toast_not_supported)
                Action.APP -> launchApp(action.data)
                Action.SHORTCUT -> launchShortcut(action.data)
                Action.KEYBOARD_PICKER -> service.getSystemService(InputMethodManager::class.java).showInputMethodPicker()
                Action.VOLUME_PANEL -> service.getSystemService(AudioManager::class.java)
                    .adjustVolume(AudioManager.ADJUST_SAME, AudioManager.FLAG_SHOW_UI)
                Action.MEDIA_PLAY_PAUSE -> mediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
                Action.MEDIA_NEXT -> mediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
                Action.MEDIA_PREVIOUS -> mediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
                Action.FLASHLIGHT -> flashlight()
                Action.ROTATION_TOGGLE -> rotationToggle()
                Action.ONE_HANDED -> oneHanded(x < displayWidth / 2)
                Action.TOGGLE_NAVBAR -> if (!NavBarKeeper.toggle(service)) toast(R.string.toast_needs_secure_settings)
                Action.KILL_APP -> killApp()
                Action.KEYCODE -> keyCode(action.data)
            }
        } catch (e: Exception) {
            Journal.add("action ${action.type} failed", e)
        }
    }

    private fun global(id: Int, name: String): Boolean {
        // Once the service is unbound this throws instead of answering false.
        val ok = runCatching { service.performGlobalAction(id) }.getOrElse {
            Journal.add("global action $name threw", it)
            return false
        }
        if (!ok) Journal.add("global action $name was refused")
        return ok
    }

    private fun start(intent: Intent, name: String, options: ActivityOptions? = null): Boolean {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { service.startActivity(intent, options?.toBundle()) }
            .onFailure { Journal.add("could not open $name", it) }
            .isSuccess
    }

    private fun assistant() {
        if (start(Intent(Intent.ACTION_ASSIST), "assistant")) return
        if (!start(Intent(Intent.ACTION_VOICE_COMMAND), "voice assistant")) toast(R.string.toast_no_assistant)
    }

    /** Opens an app by its start screen, which brings back the one that is still open. */
    private fun open(launch: Intent, pkg: String, options: ActivityOptions? = null): Boolean {
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        val may = Background.mayOpenApps(service)
        val name = launch.component?.flattenToShortString()?.takeIf { it.matches(Regex("[A-Za-z0-9_.$/]+")) }
        if (may == false && name != null && Privileged.ready(service)) {
            Privileged.shell(service, "am start -a ${Intent.ACTION_MAIN} -c ${Intent.CATEGORY_LAUNCHER} -f ${launch.flags} -n '$name'") { ok ->
                if (!ok) toast(R.string.toast_may_not_open_apps)
            }
            return true
        }
        val before = history.current
        val ok = start(launch, pkg, options)
        // HyperOS lets the call succeed and does nothing: then the same app is still in front a while later.
        if (ok && may != true && before != pkg) handler.postDelayed({
            if (history.current == before) {
                Journal.add("$pkg did not come to the front, the system may not let Riptide open apps")
                toast(R.string.toast_may_not_open_apps)
            }
        }, OPEN_MS)
        return ok
    }

    private fun switchTo(pkg: String, back: Boolean) {
        val launch = service.packageManager.getLaunchIntentForPackage(pkg)
        if (launch == null) {
            history.forget(pkg)
            return
        }
        Journal.add("${if (back) "previous" else "next"} app: $pkg")
        // Since Android 13 the system plays its own animation between two apps instead, whatever an app asks for.
        val options = ActivityOptions.makeCustomAnimation(
            service,
            if (back) android.R.anim.slide_in_left else R.anim.slide_in_right,
            if (back) android.R.anim.slide_out_right else R.anim.slide_out_left,
        )
        open(launch, pkg, options)
    }

    private fun launchApp(data: String) {
        val pkg = data.substringBefore('/')
        val intent = service.packageManager.getLaunchIntentForPackage(pkg)
        if (intent == null || !open(intent, pkg)) toast(R.string.toast_app_missing)
    }

    private fun launchShortcut(data: String) {
        val intent = runCatching { Intent.parseUri(ShortcutData.uri(data), Intent.URI_INTENT_SCHEME) }.getOrNull()
        if (intent == null || !start(intent, "shortcut")) toast(R.string.toast_shortcut_failed)
    }

    private fun mediaKey(code: Int) {
        val audio = service.getSystemService(AudioManager::class.java)
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
    }

    private fun flashlight() {
        val cm = camera ?: return
        val id = cm.cameraIdList.firstOrNull {
            val c = cm.getCameraCharacteristics(it)
            c.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true &&
                c.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
        } ?: return toast(R.string.toast_not_supported)
        if (!torchWatched) {
            torchWatched = true
            cm.registerTorchCallback(object : CameraManager.TorchCallback() {
                override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                    if (cameraId == id) torchOn = enabled
                }
            }, handler)
            // The callback answers with the present state first; switch once it has.
            handler.post { runCatching { cm.setTorchMode(id, !torchOn) }.onFailure { Journal.add("torch", it) } }
            return
        }
        cm.setTorchMode(id, !torchOn)
    }

    private fun rotationToggle() {
        if (!Settings.System.canWrite(service)) {
            toast(R.string.toast_needs_write_settings)
            start(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, android.net.Uri.parse("package:" + service.packageName)), "write settings")
            return
        }
        val on = Settings.System.getInt(service.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0) == 1
        Settings.System.putInt(service.contentResolver, Settings.System.ACCELEROMETER_ROTATION, if (on) 0 else 1)
        toast(if (on) R.string.toast_rotation_locked else R.string.toast_rotation_auto)
    }

    private fun oneHanded(left: Boolean) {
        if (Device.isXiaomi) {
            // HyperOS and MIUI: 1 shrinks the picture to the left, 2 to the right.
            val intent = Intent("miui.action.handymode.changemode")
                .putExtra("mode", if (left) 1 else 2)
                .setFlags(Intent.FLAG_RECEIVER_REGISTERED_ONLY)
            service.sendBroadcast(intent)
            return
        }
        if (!NavBarKeeper.canWrite(service)) return toast(R.string.toast_needs_secure_settings)
        val cr = service.contentResolver
        val on = Settings.Secure.getInt(cr, "one_handed_mode_activated", 0) == 1
        Settings.Secure.putInt(cr, "one_handed_mode_enabled", 1)
        Settings.Secure.putInt(cr, "one_handed_mode_activated", if (on) 0 else 1)
    }

    private fun killApp() {
        val pkg = history.current
        if (pkg == null || pkg == service.packageName) return
        if (!Privileged.ready(service)) return toast(R.string.toast_needs_shizuku)
        global(AccessibilityService.GLOBAL_ACTION_HOME, "home")
        Privileged.shell(service, "am force-stop $pkg") { ok -> if (!ok) toast(R.string.toast_kill_failed) }
    }

    private fun keyCode(data: String) {
        val code = data.toIntOrNull() ?: return
        if (!Privileged.ready(service)) return toast(R.string.toast_needs_shizuku)
        Privileged.shell(service, "input keyevent $code") {}
    }

    private fun toast(text: Int) {
        handler.post { Toast.makeText(service, text, Toast.LENGTH_SHORT).show() }
    }

    private companion object {
        /** An app that is not in front after this long was not opened. */
        const val OPEN_MS = 3000L
    }
}

/** A shortcut is kept as "label|intent uri"; the label is only for showing. */
object ShortcutData {
    fun make(label: String, uri: String) = label.replace('|', ' ') + "|" + uri
    fun label(data: String) = data.substringBefore('|', "")
    fun uri(data: String) = data.substringAfter('|')
}

internal fun Context.appLabel(pkg: String): String =
    runCatching { packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString() }.getOrDefault(pkg)
