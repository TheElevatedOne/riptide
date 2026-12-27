package red.elevated.riptide

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import red.elevated.riptide.data.IconChoice
import red.elevated.riptide.data.Prefs
import red.elevated.riptide.log.Journal

/**
 * The launcher icon is chosen by which of the two entries in the manifest is enabled: both open the same screen
 * and differ in the icon alone.
 */
object AppIcon {
    private const val LIGHT = "red.elevated.riptide.IconLight"
    private const val TEAL = "red.elevated.riptide.IconTeal"

    fun apply(context: Context, choice: IconChoice = Prefs.config.value.icon) {
        val app = context.applicationContext
        val night = app.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
        val teal = when (choice) {
            IconChoice.LIGHT -> false
            IconChoice.TEAL -> true
            IconChoice.AUTO -> night
        }
        // The new one on before the old one off, so the app is never without an entry.
        set(app, if (teal) TEAL else LIGHT, true)
        set(app, if (teal) LIGHT else TEAL, false)
    }

    private fun set(context: Context, name: String, on: Boolean) {
        val pm = context.packageManager
        val component = ComponentName(context, name)
        val isOn = when (pm.getComponentEnabledSetting(component)) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED -> false
            // Never set: as the manifest says.
            else -> name == LIGHT
        }
        if (isOn == on) return
        val state = if (on) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        runCatching { pm.setComponentEnabledSetting(component, state, PackageManager.DONT_KILL_APP) }
            .onFailure { Journal.add("app icon: could not switch", it) }
    }
}
