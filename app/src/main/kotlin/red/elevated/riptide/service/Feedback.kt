package red.elevated.riptide.service

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import red.elevated.riptide.data.Config
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/** The buzz and the optional pop when a gesture picks something. */
class Feedback(context: Context) {
    private val vibrator: Vibrator? =
        if (android.os.Build.VERSION.SDK_INT >= 31) context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        else @Suppress("DEPRECATION") context.getSystemService(Vibrator::class.java)
    private var track: AudioTrack? = null

    fun tick(config: Config, window: TriggerWindow?) {
        if (config.systemHaptics) {
            window?.haptic(HapticFeedbackConstants.KEYBOARD_TAP)
        } else if (config.hapticLevel > 0) {
            // The original's own strength: level / 16 of 80 ms.
            val ms = (config.hapticLevel / 16f * 80).toLong().coerceAtLeast(1)
            runCatching { vibrator?.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE)) }
        }
        if (config.sound) pop()
    }

    private fun pop() {
        runCatching {
            val t = track ?: build().also { track = it }
            if (t.playState == AudioTrack.PLAYSTATE_PLAYING) t.stop()
            t.reloadStaticData()
            t.play()
        }
    }

    /** A soft falling blip, made here so that no sound file is needed. */
    private fun build(): AudioTrack {
        val rate = 44100
        val n = rate * 70 / 1000
        val pcm = ShortArray(n)
        var phase = 0.0
        for (i in 0 until n) {
            val t = i / n.toDouble()
            val freq = 720.0 - 420.0 * t
            phase += 2 * PI * freq / rate
            val env = exp(-5.0 * t) * minOf(1.0, i / 60.0)
            pcm[i] = (sin(phase) * env * 0.5 * Short.MAX_VALUE).toInt().toShort()
        }
        val t = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(rate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(n * 2)
            .build()
        t.write(pcm, 0, n)
        return t
    }

    fun release() {
        runCatching { track?.release() }
        track = null
    }
}
