package io.github.vidwathnkaranth.songnotes.core.render

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import androidx.compose.ui.graphics.toArgb
import io.github.vidwathnkaranth.songnotes.core.design.Stage
import io.github.vidwathnkaranth.songnotes.core.model.PenColor
import io.github.vidwathnkaranth.songnotes.core.model.PenStroke
import kotlin.math.hypot
import kotlin.math.max

/** The writing on a page that is [w] wide and [h] high, ready to be drawn over it. */
class Ink(strokes: List<PenStroke>, w: Float, h: Float) {
    private val points = strokes.map { s -> s.xy().also { xy -> for (i in xy.indices) xy[i] *= if (i % 2 == 0) w else h } }
    private val lines = strokes.mapIndexed { n, s -> Line(s.color, s.width * max(w, h)).also { line ->
        for (i in points[n].indices step 2) line.add(points[n][i], points[n][i + 1])
        line.end()
    } }

    /** The lowest place with writing. */
    val bottom = points.maxOfOrNull { p -> (1 until p.size step 2).maxOfOrNull { p[it] } ?: 0f } ?: 0f

    fun draw(canvas: Canvas) = lines.forEach { it.draw(canvas) }

    /** Which strokes come closer than [reach] to a place. */
    fun touching(x: Float, y: Float, reach: Float): Set<Int> = points.indices.filter { n -> distance(points[n], x, y) <= reach }.toSet()

    /** One stroke. It bends through the middle between two points, so a quick finger leaves a round line. */
    class Line(color: PenColor, width: Float) {
        private val path = Path()
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND; strokeWidth = width; this.color = Stage.inkOf(color).toArgb()
        }
        private var x = Float.NaN
        private var y = 0f

        fun add(nx: Float, ny: Float) {
            // The tiny step makes a single touch a dot.
            if (x.isNaN()) { path.moveTo(nx, ny); path.lineTo(nx + .1f, ny) } else path.quadTo(x, y, (x + nx) / 2, (y + ny) / 2)
            x = nx; y = ny
        }

        fun end() { if (!x.isNaN()) path.lineTo(x, y) }
        fun draw(canvas: Canvas) = canvas.drawPath(path, paint)
    }
}

/** How far a place is from a line of x, y pairs. */
fun distance(xy: FloatArray, x: Float, y: Float): Float {
    var best = if (xy.size >= 2) hypot(xy[0] - x, xy[1] - y) else Float.MAX_VALUE
    for (i in 0..xy.size - 4 step 2) {
        val dx = xy[i + 2] - xy[i]; val dy = xy[i + 3] - xy[i + 1]
        val long = dx * dx + dy * dy
        val t = if (long == 0f) 0f else (((x - xy[i]) * dx + (y - xy[i + 1]) * dy) / long).coerceIn(0f, 1f)
        best = minOf(best, hypot(xy[i] + t * dx - x, xy[i + 1] + t * dy - y))
    }
    return best
}
