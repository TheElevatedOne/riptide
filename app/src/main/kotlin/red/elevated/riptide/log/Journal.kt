package red.elevated.riptide.log

import android.content.Context
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * What the service did and what went wrong, kept in memory and in a small file, so a report can be sent from a
 * phone that has no computer near it. Nothing from other apps is written here except package names.
 */
object Journal {
    private const val TAG = "Riptide"
    private const val KEEP = 400
    private const val FILE = "journal.txt"
    private val lines = ArrayDeque<String>()
    private val state = MutableStateFlow<List<String>>(emptyList())
    private val stamp = SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.US)
    private var file: File? = null
    private var sinceSave = 0

    val entries: StateFlow<List<String>> get() = state

    @Synchronized
    fun init(context: Context) {
        if (file != null) return
        val f = File(context.applicationContext.filesDir, FILE)
        file = f
        runCatching { if (f.isFile) f.readLines().takeLast(KEEP).forEach(lines::addLast) }
        state.value = lines.toList()
    }

    @Synchronized
    fun add(text: String, error: Throwable? = null) {
        val line = stamp.format(Date()) + "  " + text + (error?.let { "  [${it.javaClass.simpleName}: ${it.message}]" } ?: "")
        if (error != null) Log.w(TAG, text, error) else Log.i(TAG, text)
        lines.addLast(line)
        while (lines.size > KEEP) lines.removeFirst()
        state.value = lines.toList()
        if (++sinceSave >= 20 || error != null) save()
    }

    @Synchronized
    fun save() {
        sinceSave = 0
        val f = file ?: return
        runCatching { f.writeText(lines.joinToString("\n")) }
    }

    @Synchronized
    fun clear() {
        lines.clear()
        state.value = emptyList()
        save()
    }

    @Synchronized
    fun text(): String = lines.joinToString("\n")
}
