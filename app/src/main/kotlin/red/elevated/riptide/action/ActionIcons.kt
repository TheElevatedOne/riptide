package red.elevated.riptide.action

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.util.Base64
import org.json.JSONObject
import red.elevated.riptide.data.ActionRef
import red.elevated.riptide.data.Config
import red.elevated.riptide.data.CustomIcon
import java.io.File
import java.util.UUID
import kotlin.math.max

/** The picture an action is shown with, and the store of the pictures the user brought. */
object ActionIcons {
    private const val MAX_PX = 256
    private const val MAX_FILE = 1 shl 20
    private val NAME = Regex("[A-Za-z0-9_-]{1,64}\\.png")

    private fun dir(context: Context) = File(context.filesDir, "icons")

    /** The user's own image, else an app's icon, else the one from the chosen set, in [color]. */
    fun drawable(context: Context, config: Config, action: ActionRef, color: Int): Drawable? {
        val type = Action.migrate(action.type)
        if (type == Action.NONE) return null
        config.customIcons[action.iconKey]?.let { own -> load(context, own, color)?.let { return it } }
        if (type == Action.APP) {
            runCatching { context.packageManager.getApplicationIcon(action.data.substringBefore('/')).mutate() }.getOrNull()?.let { return it }
        }
        return VectorIconDrawable(IconSets.vector(type, config.iconSet), color)
    }

    private fun load(context: Context, own: CustomIcon, color: Int): Drawable? {
        val bitmap = runCatching { BitmapFactory.decodeFile(File(dir(context), own.file).path) }.getOrNull() ?: return null
        return BitmapDrawable(context.resources, bitmap).apply {
            if (own.tint) colorFilter = PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN)
        }
    }

    /** Copies the picture at [uri] into the app as a square of at most 256 px and returns its file name. */
    fun import(context: Context, uri: Uri): String? = runCatching {
        val picture = ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val k = MAX_PX.toFloat() / max(info.size.width, info.size.height)
            if (k < 1f) decoder.setTargetSize(max(1, (info.size.width * k).toInt()), max(1, (info.size.height * k).toInt()))
        }
        // Icons are drawn into a square, so a picture of another shape is centred on one.
        val side = max(picture.width, picture.height)
        val square = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
        Canvas(square).drawBitmap(picture, (side - picture.width) / 2f, (side - picture.height) / 2f, null)
        val name = UUID.randomUUID().toString().replace("-", "").take(16) + ".png"
        dir(context).mkdirs()
        File(dir(context), name).outputStream().use { square.compress(Bitmap.CompressFormat.PNG, 100, it) }
        name
    }.getOrNull()

    /** Deletes the pictures no action uses any more. */
    fun prune(context: Context, config: Config) {
        val used = config.customIcons.values.map { it.file }.toSet()
        dir(context).listFiles()?.forEach { if (it.name !in used) it.delete() }
    }

    /** The pictures [config] uses, by file name, for a backup file. */
    fun export(context: Context, config: Config): JSONObject = JSONObject().apply {
        for (own in config.customIcons.values) {
            val file = File(dir(context), own.file)
            if (file.isFile && file.length() <= MAX_FILE) put(own.file, Base64.encodeToString(file.readBytes(), Base64.NO_WRAP))
        }
    }

    /** Writes the pictures of a backup file; anything that is not a picture under a plain name is left out. */
    fun restore(context: Context, files: JSONObject?) {
        files ?: return
        dir(context).mkdirs()
        for (name in files.keys()) {
            if (!NAME.matches(name)) continue
            val bytes = runCatching { Base64.decode(files.optString(name), Base64.DEFAULT) }.getOrNull() ?: continue
            if (bytes.size > MAX_FILE || BitmapFactory.decodeByteArray(bytes, 0, bytes.size) == null) continue
            runCatching { File(dir(context), name).writeBytes(bytes) }
        }
    }
}
