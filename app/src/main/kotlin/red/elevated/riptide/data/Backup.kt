package red.elevated.riptide.data

import android.content.Context
import android.net.Uri
import org.json.JSONObject
import red.elevated.riptide.action.ActionIcons
import red.elevated.riptide.anim.AnimStyle
import java.util.zip.ZipInputStream

/** Settings as a file, and what can be taken over from a backup of the original app. */
object Backup {
    const val FILE_NAME = "riptide-settings.json"
    const val MIME = "application/json"

    enum class Result { OK, OLD_APP, FAILED }

    fun export(context: Context, uri: Uri): Boolean = runCatching {
        context.contentResolver.openOutputStream(uri, "wt")!!.use {
            val config = Prefs.config.value
            val json = config.toJson().put("format", "riptide").put("version", 1).put("iconFiles", ActionIcons.export(context, config))
            it.write(json.toString(2).toByteArray())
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
        val config = Config.of(json).copy(enabled = Prefs.config.value.enabled)
        ActionIcons.restore(context, json.optJSONObject("iconFiles"))
        Prefs.replace(config)
        ActionIcons.prune(context, config)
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
        // The original's styles are 1 to 5 and its one size ran from 50 to 120.
        fun look(style: String, scale: String, fallback: Look): Look {
            val s = if (o.has(style)) AnimStyle.of(o.optInt(style, fallback.style.id).takeIf { it in 1..5 } ?: 3) else fallback.style
            return if (o.has(scale)) Look.ofScale(s, o.optInt(scale, 100).coerceIn(50, 120)) else fallback.copy(style = s)
        }
        val paused = o.optString("pause_selected_apps", "").split(',', ';', ' ', '|', '\n').filter { it.contains('.') }.toSet()
        return base.copy(
            sides = look("anim_sides", "scale_vert", base.sides),
            bottom = look("anim_bottom", "scale_hoz", base.bottom),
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
