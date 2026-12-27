package red.elevated.riptide.nav

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import red.elevated.riptide.log.Journal

/**
 * What keeps a phone from stopping this app while it is not on screen. Each of these is a switch somewhere in the
 * system's settings; with Shizuku they are set in one go with ADB's rights, and stay set after a restart.
 */
object Background {
    class Step(val name: String, val command: String)

    /** Xiaomi's own app-ops, which exist only on MIUI and HyperOS: autostart, and starting from the background. */
    private const val MIUI_AUTO_START = 10008
    private const val MIUI_BACKGROUND_START = 10021

    fun steps(pkg: String): List<Step> = buildList {
        add(Step("battery optimisation off", "cmd deviceidle whitelist +$pkg"))
        add(Step("background activity", "cmd appops set $pkg RUN_ANY_IN_BACKGROUND allow && cmd appops set $pkg RUN_IN_BACKGROUND allow"))
        if (Device.isXiaomi) {
            add(Step("autostart", "cmd appops set $pkg $MIUI_AUTO_START allow"))
            add(Step("start in the background", "cmd appops set $pkg $MIUI_BACKGROUND_START allow"))
        }
    }

    /** The system no longer puts this app to sleep to save battery. */
    fun unrestricted(context: Context): Boolean =
        context.getSystemService(PowerManager::class.java)?.isIgnoringBatteryOptimizations(context.packageName) != false

    /** Runs the steps one after the other through Shizuku. [done] hears which went through and which did not. */
    fun allow(context: Context, done: (ok: List<String>, failed: List<String>) -> Unit) {
        val app = context.applicationContext
        val steps = steps(app.packageName)
        val ok = ArrayList<String>()
        val failed = ArrayList<String>()
        fun run(i: Int) {
            if (i == steps.size) {
                Journal.add("background: set ${ok.joinToString().ifEmpty { "nothing" }}" + if (failed.isEmpty()) "" else ", failed ${failed.joinToString()}")
                return done(ok, failed)
            }
            Privileged.shell(app, steps[i].command) { went ->
                (if (went) ok else failed) += steps[i].name
                run(i + 1)
            }
        }
        run(0)
    }

    /** Xiaomi's screen with "No restrictions" for one app, for doing it by hand. */
    fun batterySaverScreen(context: Context): Intent = Intent()
        .setComponent(ComponentName("com.miui.powerkeeper", "com.miui.powerkeeper.ui.HiddenAppsConfigActivity"))
        .putExtra("package_name", context.packageName)
        .putExtra("package_label", context.applicationInfo.loadLabel(context.packageManager).toString())

    /** Xiaomi's list of apps that may start by themselves. */
    fun autostartScreen(): Intent = Intent()
        .setComponent(ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"))
}
