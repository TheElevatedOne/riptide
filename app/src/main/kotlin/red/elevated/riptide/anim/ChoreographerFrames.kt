package red.elevated.riptide.anim

import android.os.SystemClock
import android.view.Choreographer

/** Drives the springs once per display frame, and only while one of them moves. */
class ChoreographerFrames : SpringSystem.FrameSource, Choreographer.FrameCallback {
    private var tick: ((Double) -> Unit)? = null
    private var last = 0L

    override fun start(onFrame: (Double) -> Unit) {
        tick = onFrame
        last = SystemClock.uptimeMillis()
        Choreographer.getInstance().removeFrameCallback(this)
        Choreographer.getInstance().postFrameCallback(this)
    }

    override fun stop() {
        tick = null
        Choreographer.getInstance().removeFrameCallback(this)
    }

    override fun doFrame(frameTimeNanos: Long) {
        val t = tick ?: return
        val now = SystemClock.uptimeMillis()
        val elapsed = (now - last).toDouble()
        last = now
        Choreographer.getInstance().postFrameCallback(this)
        t(elapsed)
    }
}
