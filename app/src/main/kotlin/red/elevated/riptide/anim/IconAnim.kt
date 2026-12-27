package red.elevated.riptide.anim

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable

/** "Basic icon": the screen dims a little and the action's icon follows the finger, tilting with it. */
class IconAnim(springs: SpringSystem, density: Float) : TipAnim(
    springs, density,
    SpringConfig.fromBouncinessAndSpeed(7.0, 10.0),
    SpringConfig.fromBouncinessAndSpeed(0.0, 60.0),
) {
    override val stretch = 0.1f
    private val lagShare = 0.1f

    override fun reach() = sized(48f, 72f)
    private fun iconSize() = sized(24f, 64f)
    private fun span() = sized(100f, 148f)

    private fun tilt(lag: Float): Float {
        val half = span() / 2
        return mapRange(clamp(lag, (-half).toFloat(), half.toFloat()), 0f, half.toFloat(), 0f, 12f)
    }

    override fun showIcon(icon: Drawable?) {
        if (dismissing) return
        if (icon is GradientDrawable) icon.setTint(Color.WHITE)
        super.showIcon(icon)
    }

    override fun draw(canvas: Canvas) {
        val ax = rootX.value.toInt()
        val ay = rootY.value.toInt()
        val size = iconSize()
        val alpha = iconAlpha()
        val cx: Int
        val cy: Int
        val angle: Float
        when (edge) {
            Edge.LEFT -> {
                val lag = (tipY.value.toInt() - ay) * lagShare
                cx = tipX.value.toInt() - size / 2
                cy = ((ay + lag) - size).toInt()
                angle = tilt(lag)
            }
            Edge.RIGHT -> {
                val lag = (tipY.value.toInt() - ay) * lagShare
                cx = tipX.value.toInt() + size / 2
                cy = ((lag + ay) - size).toInt()
                angle = -tilt(lag)
            }
            Edge.TOP -> {
                val lag = (tipX.value.toInt() - ax) * lagShare
                cx = (lag + ax).toInt()
                cy = tipY.value.toInt() - size / 2
                angle = -tilt(lag)
            }
            Edge.BOTTOM -> {
                val lag = (tipX.value.toInt() - ax) * lagShare
                cx = (lag + ax).toInt()
                cy = tipY.value.toInt() + size / 2
                angle = tilt(lag)
            }
            null -> return
        }
        canvas.drawColor(withAlpha(Color.BLACK, 0.3f * alpha))
        canvas.save()
        canvas.rotate(angle, ax.toFloat(), ay.toFloat())
        drawIcon(canvas, icon, cx, cy, size, alpha)
        canvas.restore()
    }
}
