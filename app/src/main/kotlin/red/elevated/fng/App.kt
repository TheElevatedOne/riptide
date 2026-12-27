package red.elevated.fng

import android.app.Application
import red.elevated.fng.data.Prefs
import red.elevated.fng.log.Journal

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        Prefs.init(this)
        Journal.init(this)
    }
}
