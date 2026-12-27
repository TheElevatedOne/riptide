package red.elevated.riptide.data

import android.content.Context
import android.net.Uri
import org.json.JSONObject
import red.elevated.riptide.anim.AnimStyle
import java.util.zip.ZipInputStream

/** Settings as a file, and what can be taken over from a backup of the original app. */
object Backup {
    const val FILE_NAME = "riptide-settings.json"
    const val MIME = "application/json"

    enum class Result { OK, OLD_APP, FAILED }

    fun export(context: Context, uri: Uri): Boolean = runCatching {
        context.contentResolver.openOutputStream(uri, "wt")!!.use {
            it.write(Prefs.config.value.toJson().put("format", "riptide").put("version", 1).toString(2).toByteArray())
        }
    }.isSuccess

    /** Reads this app's JSON, or the zip the original app wrote (its look and feel only). */
    fun import(context: Context, uri: Uri): Result = runCatching {
        val bytes = context.contentResolver.openInputStream(uri)!!.use { it.readBytes() }
        if (bytes.size > 2 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte()) {
            val shared = readZipEntry(bytes, "shared.json") ?: return Result.FAILED
            Prefs.replace(fromOriginal(JSONObject(shared), Prefs.config.value))
            return Result.OLD_APP
        }
        val json = JSONObject(String(bytes))
        if (json.has("anim_sides") || json.has("fluid_version_2")) {
            Prefs.replace(fromOriginal(json, Prefs.config.value))
            return Result.OLD_APP
        }
        if (!json.has("triggers")) return Result.FAILED
        // Whether gestures are on stays as it is: a file should not switch them.
        Prefs.replace(Config.of(json).copy(enabled = Prefs.config.value.enabled))
        Result.OK
    }.getOrDefault(Result.FAILED)

    private fun readZipEntry(bytes: ByteArray, name: String): String? {
        ZipInputStream(bytes.inputStream()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: return null
                if (entry.name == name) return String(zip.readBytes().also { if (it.size > 1 shl 20) return null })
            }
        }
    }

    /**
     * The original kept its triggers in an ObjectBox database, which is not read. Its preferences map on to these
     * settings one to one.
     */
    fun fromOriginal(o: JSONObject, base: Config): Config {
        fun style(key: String, fallback: AnimStyle) = if (o.has(key)) AnimStyle.of(o.optInt(key, fallback.id)) else fallback
        val paused = o.optString("pause_selected_apps", "").split(',', ';', ' ', '|', '\n').filter { it.contains('.') }.toSet()
        return base.copy(
            animSides = style("anim_sides", base.animSides),
            animBottom = style("anim_bottom", base.animBottom),
            scaleSides = o.optInt("scale_vert", base.scaleSides).coerceIn(50, 120),
            scaleBottom = o.optInt("scale_hoz", base.scaleBottom).coerceIn(50, 120),
            color = if (o.has("primary_color")) o.optInt("primary_color") or 0xFF000000.toInt() else base.color,
            iconColor = if (o.has("accent_color")) o.optInt("accent_color") or 0xFF000000.toInt() else base.iconColor,
            systemColors = if (o.has("primary_color") || o.has("accent_color")) false else base.systemColors,
            outline = o.optBoolean("show_outline", base.outline),
            systemHaptics = o.optBoolean("system_haptic_feedback", base.systemHaptics),
            hapticLevel = o.optInt("haptic_feedback_level", base.hapticLevel).coerceIn(0, 16),
            sound = if (o.has("sound_feedback_level")) o.optInt("sound_feedback_level") > 0 else base.sound,
            rotateTriggers = o.optBoolean("rotate_actions", base.rotateTriggers),
            sidesAvoidKeyboard = o.optBoolean("side_triggers_away_from_keyboard", base.sidesAvoidKeyboard),
            pausedApps = if (paused.isEmpty()) base.pausedApps else base.pausedApps + paused,
        )
    }
}
