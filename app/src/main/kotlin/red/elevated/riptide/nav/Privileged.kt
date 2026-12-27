package red.elevated.riptide.nav

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import red.elevated.riptide.log.Journal
import rikka.shizuku.Shizuku
import java.util.concurrent.Executors

/**
 * Shell commands with ADB's rights, run through Shizuku when the user has it. Riptide uses it to give itself
 * WRITE_SECURE_SETTINGS without a computer, to be allowed to run in the background, to open an app where the system
 * does not let it, to stop the app in front, and to send key codes.
 */
object Privileged {
    private const val REQUEST = 7411
    private val worker = Executors.newSingleThreadExecutor()

    /** Shizuku is installed and running. */
    fun available(): Boolean = runCatching { Shizuku.pingBinder() }.getOrDefault(false)

    fun granted(): Boolean =
        available() && runCatching { Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED }.getOrDefault(false)

    @Suppress("UNUSED_PARAMETER")
    fun ready(context: Context): Boolean = granted()

    /** Shows Shizuku's own permission dialog. [done] hears the answer. */
    fun request(done: (Boolean) -> Unit) {
        if (!available()) return done(false)
        if (granted()) return done(true)
        val listener = object : Shizuku.OnRequestPermissionResultListener {
            override fun onRequestPermissionResult(requestCode: Int, grantResult: Int) {
                if (requestCode != REQUEST) return
                Shizuku.removeRequestPermissionResultListener(this)
                done(grantResult == PackageManager.PERMISSION_GRANTED)
            }
        }
        runCatching {
            Shizuku.addRequestPermissionResultListener(listener)
            Shizuku.requestPermission(REQUEST)
        }.onFailure {
            Journal.add("Shizuku: could not ask for permission", it)
            done(false)
        }
    }

    /** Runs [command] with `sh -c` and tells [done] on the main thread whether it ended with 0. */
    fun shell(context: Context, command: String, done: (Boolean) -> Unit) {
        val main = context.mainExecutor
        worker.execute {
            val ok = runCatching {
                // Shizuku keeps this method out of its public API but it is the plain way to run one command.
                val m = Shizuku::class.java.getDeclaredMethod(
                    "newProcess", Array<String>::class.java, Array<String>::class.java, String::class.java,
                )
                m.isAccessible = true
                val process = m.invoke(null, arrayOf("sh", "-c", command), null, null) as Process
                process.inputStream.readBytes()
                val err = process.errorStream.bufferedReader().readText().trim()
                val code = process.waitFor()
                if (code != 0) Journal.add("Shizuku: '$command' ended with $code $err")
                code == 0
            }.getOrElse {
                Journal.add("Shizuku: '$command' failed", it)
                false
            }
            main.execute { done(ok) }
        }
    }

    /** Gives this app the right to write secure settings. */
    fun grantSecureSettings(context: Context, done: (Boolean) -> Unit) {
        val app = context.applicationContext
        shell(app, "pm grant ${app.packageName} ${Manifest.permission.WRITE_SECURE_SETTINGS}") { ok ->
            done(ok && NavBarKeeper.canWrite(app))
        }
    }

    fun adbCommand(context: Context): String =
        "adb shell pm grant ${context.packageName} ${Manifest.permission.WRITE_SECURE_SETTINGS}"
}
