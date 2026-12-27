package red.elevated.riptide.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONObject

/** The settings, kept as one JSON text. The service and the screens live in one process and share [config]. */
object Prefs {
    private const val FILE = "riptide"
    private const val KEY = "config"
    private val state = MutableStateFlow(Config())
    private var app: Context? = null

    val config: StateFlow<Config> get() = state

    fun init(context: Context) {
        if (app != null) return
        val c = context.applicationContext
        app = c
        val text = c.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY, null)
        if (text != null) state.value = runCatching { Config.of(JSONObject(text)) }.getOrDefault(Config())
    }

    fun update(change: (Config) -> Config) {
        val next = change(state.value)
        if (next == state.value) return
        state.value = next
        app?.getSharedPreferences(FILE, Context.MODE_PRIVATE)?.edit()?.putString(KEY, next.toJson().toString())?.apply()
    }

    fun replace(config: Config) = update { config }
}
