package red.elevated.riptide.action

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.os.Parcel
import android.os.SystemClock
import android.service.voice.VoiceInteractionSession
import red.elevated.riptide.log.Journal
import red.elevated.riptide.nav.Device

/**
 * Opens Circle to Search the way a long press on the navigation handle does: it asks the voice interaction service
 * for an assistant session with the entry point the Google app reads. No permission is needed.
 *
 * After HyperGesture (Henrique Almeida, Victor Eduardo), CTSLauncher (chenxiaolong) and MiCTS (parallelcc), all GPL-3.0.
 */
object CircleToSearch {
    private const val DESCRIPTOR = "com.android.internal.app.IVoiceInteractionManagerService"

    // showSessionFromSession is the third method of the interface.
    private const val SHOW_SESSION_FROM_SESSION = IBinder.FIRST_CALL_TRANSACTION + 2

    fun launch(context: Context): Boolean {
        val service = runCatching { voiceInteractionService() }.getOrElse {
            Journal.add("Circle to Search: no voice interaction service", it)
            return false
        }
        // The HyperOS launcher's own tag is let through where the app's is not.
        val tags = listOfNotNull(if (Device.isXiaomi) "hyperOS_home" else null, if (Build.VERSION.SDK_INT >= 30) context.attributionTag else null).distinct().ifEmpty { listOf(null) }
        for (tag in tags) {
            val shown = runCatching { show(service, tag) }.getOrElse {
                Journal.add("Circle to Search: refused (tag $tag)", it)
                false
            }
            if (shown) return true
        }
        Journal.add("Circle to Search: the assistant did not open. Is Google the default assistant?")
        return false
    }

    @SuppressLint("PrivateApi", "DiscouragedPrivateApi")
    private fun voiceInteractionService(): IBinder {
        val get = Class.forName("android.os.ServiceManager").getDeclaredMethod("getService", String::class.java)
        return get.invoke(null, "voiceinteraction") as? IBinder ?: error("no voiceinteraction service")
    }

    private fun show(service: IBinder, tag: String?): Boolean {
        val args = Bundle().apply {
            putLong("invocation_time_ms", SystemClock.elapsedRealtime())
            // OMNIENT_ENTRYPOINT_LONG_PRESS_NAV_HANDLE
            putInt("omni.entry_point", 1)
        }
        val data = Parcel.obtain()
        val reply = Parcel.obtain()
        try {
            data.writeInterfaceToken(DESCRIPTOR)
            data.writeStrongBinder(null)
            data.writeInt(1)
            args.writeToParcel(data, 0)
            data.writeInt(
                VoiceInteractionSession.SHOW_WITH_ASSIST or
                    VoiceInteractionSession.SHOW_WITH_SCREENSHOT or
                    VoiceInteractionSession.SHOW_SOURCE_ASSIST_GESTURE,
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) data.writeString(tag)
            service.transact(SHOW_SESSION_FROM_SESSION, data, reply, 0)
            reply.readException()
            return reply.readInt() != 0
        } finally {
            reply.recycle()
            data.recycle()
        }
    }
}
