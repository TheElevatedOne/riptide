package red.elevated.riptide

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import red.elevated.riptide.data.IconChoice
import red.elevated.riptide.data.Prefs
import red.elevated.riptide.log.Journal

/**
 * The launcher icon is chosen by which of the three entries in the manifest is enabled: all open the same screen
 * and differ in the icon alone.
 */
object AppIcon {
    private const val LIGHT = "red.elevated.riptide.IconLight"
    private const val TEAL = "red.elevated.riptide.IconTeal"
    private const val BEACH = "red.elevated.riptide.IconBeach"

    fun apply(context: Context, choice: IconChoice = Prefs.config.value.icon) {
        val app = context.applicationContext
        val night = app.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
        val wanted = when (choice) {
            IconChoice.LIGHT -> LIGHT
            IconChoice.TEAL -> TEAL
            IconChoice.BEACH -> BEACH
            IconChoice.AUTO -> if (night) TEAL else LIGHT
        }
        // The new one on before the old ones off, so the app is never without an entry.
        set(app, wanted, true)
        for (other in arrayOf(LIGHT, TEAL, BEACH)) if (other != wanted) set(app, other, false)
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
