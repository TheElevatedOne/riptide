package red.elevated.riptide.nav

import android.annotation.SuppressLint
import android.os.Build

/** What kind of phone this is, as far as Riptide treats phones differently. */
object Device {
    val isXiaomi: Boolean by lazy {
        val maker = Build.MANUFACTURER.lowercase()
        (maker == "xiaomi" || maker == "redmi" || maker == "poco") && (hyperOs != null || miui != null)
    }

    /** "OS4.0.7.0..." style name on HyperOS, null elsewhere. */
    val hyperOs: String? by lazy { property("ro.mi.os.version.name") }
    val miui: String? by lazy { property("ro.miui.ui.version.name") }

    val systemName: String
        get() = hyperOs?.let { "HyperOS $it" } ?: miui?.let { "MIUI $it" } ?: "Android"

    @SuppressLint("PrivateApi")
    private fun property(key: String): String? = runCatching {
        val get = Class.forName("android.os.SystemProperties").getMethod("get", String::class.java)
        (get.invoke(null, key) as? String)?.takeIf { it.isNotBlank() }
    }.getOrNull()
}
