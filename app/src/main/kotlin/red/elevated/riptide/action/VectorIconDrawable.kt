package red.elevated.riptide.action

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.VectorGroup
import androidx.compose.ui.graphics.vector.VectorPath

/**
 * Draws a Material icon outside Compose, in one colour. The gesture overlay is a plain view, and this lets it use
 * the same icons as the settings screens.
 */
class VectorIconDrawable(vector: ImageVector, color: Int) : Drawable() {
    private val viewportW = vector.viewportWidth
    private val viewportH = vector.viewportHeight
    private val paths = ArrayList<Path>()

    /** A two-tone icon draws some of its paths fainter. */
    private val alphas = ArrayList<Float>()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        style = Paint.Style.FILL
    }
    private val baseAlpha = paint.alpha
    private var alphaNow = baseAlpha

    init {
        collect(vector.root)
    }

    private fun collect(group: VectorGroup) {
        for (node in group) {
            when (node) {
                is VectorPath -> {
                    paths += PathParser().addPathNodes(node.pathData).toPath().asAndroidPath().apply {
                        fillType = if (node.pathFillType == androidx.compose.ui.graphics.PathFillType.EvenOdd) Path.FillType.EVEN_ODD else Path.FillType.WINDING
                    }
                    alphas += node.fillAlpha
                }
                is VectorGroup -> collect(node)
            }
        }
    }

    override fun draw(canvas: Canvas) {
        val b = bounds
        if (b.isEmpty) return
        canvas.save()
        canvas.translate(b.left.toFloat(), b.top.toFloat())
        canvas.scale(b.width() / viewportW, b.height() / viewportH)
        for (i in paths.indices) {
            paint.alpha = (alphaNow * alphas[i]).toInt()
            canvas.drawPath(paths[i], paint)
        }
        canvas.restore()
    }

    override fun setAlpha(alpha: Int) {
        alphaNow = baseAlpha * alpha / 255
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        paint.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    override fun getIntrinsicWidth(): Int = viewportW.toInt()
    override fun getIntrinsicHeight(): Int = viewportH.toInt()
}
