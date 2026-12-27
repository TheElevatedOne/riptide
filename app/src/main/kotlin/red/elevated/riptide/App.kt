package red.elevated.riptide

import android.app.Application
import android.content.res.Configuration
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import red.elevated.riptide.data.Prefs
import red.elevated.riptide.log.Journal

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        Prefs.init(this)
        Journal.init(this)
        // Whatever changes the choice (the setting, a loaded backup, a reset), the launcher entry follows.
        MainScope().launch { Prefs.config.map { it.icon }.distinctUntilChanged().collect { AppIcon.apply(this@App, it) } }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        // The dark theme went on or off, which the automatic icon follows.
        AppIcon.apply(this)
    }
}
