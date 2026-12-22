package com.suhasofficially.vault.widget

import android.content.Context
import android.graphics.*
import android.view.View
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.VectorGroup
import androidx.compose.ui.graphics.vector.VectorPath
import com.suhasofficially.vault.ui.theme.IconMapper
import java.text.NumberFormat
import kotlin.math.roundToInt

// Only charts and vector icons are rasterized. All account amounts, names and
// actions remain native launcher views, including when the widget is resized.
internal class WidgetArt(val context: Context, private val palette: WidgetPalette) {
    private val scale = context.resources.displayMetrics.density.coerceIn(1f, 3f)
    private val rtl = context.resources.configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL
    private val locale = context.resources.configuration.locales[0]
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG)
    private val gray = palette.track

    private fun draw(w: Int, h: Int, render: Canvas.() -> Unit): Bitmap {
        val image = Bitmap.createBitmap((w * scale).roundToInt(), (h * scale).roundToInt(), Bitmap.Config.ARGB_8888)
        Canvas(image).apply {
            scale(scale, scale)
            ink.reset()
            ink.isAntiAlias = true
            render()
        }
        return image
    }

    private fun Canvas.glyph(vector: ImageVector, color: Int, left: Float, top: Float, size: Float) {
        save()
        translate(left, top)
        scale(size / vector.viewportWidth, size / vector.viewportHeight)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
        fun paths(group: VectorGroup) {
            for (part in group) when (part) {
                is VectorPath -> drawPath(PathParser().addPathNodes(part.pathData).toPath().asAndroidPath(), fill)
                is VectorGroup -> paths(part)
            }
        }
        paths(vector.root)
        restore()
    }

    fun symbol(vector: ImageVector, tint: Int) = draw(18, 18) { glyph(vector, tint, 0f, 0f, 18f) }

    fun category(id: String, color: Int) = draw(26, 26) {
        ink.color = color
        ink.alpha = 42
        drawRoundRect(0f, 0f, 26f, 26f, 8f, 8f, ink)
        if (!IconMapper.has(id) && id.any { it.code > 127 }) {
            ink.textSize = 14f
            ink.color = Color.WHITE
            ink.textAlign = Paint.Align.CENTER
            drawText(id.take(8), 13f, 18f, ink)
        } else glyph(IconMapper.getIconById(id), color, 5f, 5f, 16f)
    }

    fun bar(fraction: Double, color: Int) = draw(128, 6) {
        if (rtl) scale(-1f, 1f, 64f, 3f)
        ink.color = gray
        drawRoundRect(0f, 0f, 128f, 6f, 3f, 3f, ink)
        ink.color = color
        drawRoundRect(0f, 0f, 128f * fraction.toFloat(), 6f, 3f, 3f, ink)
    }

    fun ring(fraction: Double, tint: Int, remaining: String) = draw(48, 48) {
        ink.style = Paint.Style.STROKE
        ink.strokeWidth = 4.4f
        ink.color = gray
        drawCircle(24f, 24f, 21f, ink)
        ink.strokeCap = Paint.Cap.ROUND
        ink.color = tint
        if (fraction > 0) drawArc(3f, 3f, 45f, 45f, -90f, fraction.toFloat() * 360f, false, ink)
        ink.style = Paint.Style.FILL
        ink.textAlign = Paint.Align.CENTER
        ink.typeface = Typeface.DEFAULT_BOLD
        ink.textSize = 12f
        val text = NumberFormat.getPercentInstance(locale).format(fraction)
        if (ink.measureText(text) > 34f) ink.textSize *= 34f / ink.measureText(text)
        drawText(text, 24f, 24f, ink)
        ink.typeface = Typeface.DEFAULT
        ink.color = palette.secondary
        ink.textSize = 9.5f
        if (ink.measureText(remaining) > 32f) ink.textSize *= 32f / ink.measureText(remaining)
        drawText(remaining, 24f, 34f, ink)
    }

    fun trend(data: Trend, width: Int, height: Int): Bitmap {
        // Preserve round endpoints on wide cards while bounding bitmap memory.
        val w = width.coerceIn(80, 440)
        val h = height.coerceIn(20, minOf(200, 24000 / w))
        return draw(w, h) {
            if (rtl) scale(-1f, 1f, w / 2f, h / 2f)
            val all = data.income + data.expenses
            val low = minOf(0.0, all.min())
            val high = maxOf(0.0, all.max())
            fun y(value: Double) = if (high == low) h - 6f else h - 5f - ((value - low) / (high - low) * (h - 12f)).toFloat()
            ink.color = gray
            ink.strokeWidth = .7f
            drawLine(0f, y(0.0), w.toFloat(), y(0.0), ink)
            fun series(points: List<Double>, color: Int) {
                val path = Path().apply { moveTo(3f, y(points.first())) }
                val dx = (w - 6f) / points.lastIndex
                for (i in 1..points.lastIndex) {
                    val mid = 3f + (i - .5f) * dx
                    path.cubicTo(mid, y(points[i - 1]), mid, y(points[i]), 3f + i * dx, y(points[i]))
                }
                ink.shader = LinearGradient(0f, 0f, 0f, h.toFloat(), Color.argb(65, Color.red(color), Color.green(color), Color.blue(color)),
                    color and 0xffffff, Shader.TileMode.CLAMP)
                ink.style = Paint.Style.FILL
                drawPath(Path(path).apply { lineTo(w - 3f, y(0.0)); lineTo(3f, y(0.0)); close() }, ink)
                ink.shader = null
                ink.style = Paint.Style.STROKE
                ink.strokeWidth = 2.6f
                ink.strokeCap = Paint.Cap.ROUND
                ink.color = color
                drawPath(path, ink)
                ink.style = Paint.Style.FILL
                drawCircle(w - 3f, y(points.last()), 3f, ink)
            }
            series(data.income, palette.income)
            series(data.expenses, palette.expense)
        }
    }
}
