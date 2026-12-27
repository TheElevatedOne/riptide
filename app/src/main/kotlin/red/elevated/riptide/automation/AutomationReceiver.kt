package red.elevated.riptide.automation

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import red.elevated.riptide.data.Prefs
import red.elevated.riptide.log.Journal

/**
 * Lets MacroDroid, Tasker or `adb shell am broadcast` switch the gestures. Any app may send these, which is why
 * it is off until the user allows it under Advanced.
 *
 * `am broadcast -n red.elevated.riptide/.automation.AutomationReceiver -a red.elevated.riptide.TOGGLE`
 */
class AutomationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Prefs.init(context)
        if (!Prefs.config.value.automation) return
        val on = when (intent.action) {
            PAUSE -> false
            RESUME -> true
            TOGGLE -> !Prefs.config.value.enabled
            else -> return
        }
        Journal.init(context)
        Journal.add("automation: gestures ${if (on) "on" else "off"}")
        Prefs.update { it.copy(enabled = on) }
    }

    companion object {
        const val PAUSE = "red.elevated.riptide.PAUSE"
        const val RESUME = "red.elevated.riptide.RESUME"
        const val TOGGLE = "red.elevated.riptide.TOGGLE"
    }
}
