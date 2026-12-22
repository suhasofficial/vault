package com.suhasofficially.vault.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.os.Bundle
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews

// Launchers can give several sizes per placement (for example, on rotation).
// Work in the available dp, independent of cell counts, density and host padding.
internal data class WidgetSize(val width: Int, val height: Int) {
    val narrow get() = width < 156
    val short get() = height < 120
    val stacked get() = height >= 218 && (width < 258 || height > width)
    val strip get() = height < 94
}

internal fun RemoteViews.visible(id: Int, show: Boolean) =
    setViewVisibility(id, if (show) View.VISIBLE else View.GONE)

internal fun Context.dp(value: Int) = (value * resources.displayMetrics.density + .5f).toInt()

internal fun widgetViews(context: Context, id: Int, fallback: WidgetSize,
                         render: (WidgetSize) -> RemoteViews): RemoteViews =
    widgetViews(AppWidgetManager.getInstance(context).getAppWidgetOptions(id), fallback, render)

internal fun widgetViews(options: Bundle, fallback: WidgetSize,
                         render: (WidgetSize) -> RemoteViews): RemoteViews {
    val sizes = options.getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES, SizeF::class.java)
        .orEmpty().filter { it.width > 0 && it.height > 0 }.distinct()
    // Android limits a multi-size RemoteViews to 16 variants.
    if (sizes.size in 1..16) {
        fun view(s: SizeF) = render(WidgetSize(s.width.toInt(), s.height.toInt()))
        return if (sizes.size == 1) view(sizes.single()) else RemoteViews(sizes.associateWith(::view))
    }
    fun dimension(key: String, default: Int) = options.getInt(key).takeIf { it > 0 } ?: default
    val portrait = WidgetSize(dimension(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, fallback.width),
        dimension(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, fallback.height))
    val landscape = WidgetSize(dimension(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, portrait.width),
        dimension(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, portrait.height))
    return if (portrait == landscape) render(portrait) else RemoteViews(render(landscape), render(portrait))
}

// AppWidgetHostView selects these variants at layout time. Launcher options
// can describe a much shorter rectangle than the one actually on screen.
internal fun measuredViews(widths: IntArray, heights: IntArray,
                           render: (WidgetSize) -> RemoteViews): RemoteViews {
    require(widths.size * heights.size in 1..16)
    return RemoteViews(buildMap<SizeF, RemoteViews> {
        for (w in widths) for (h in heights) {
            put(SizeF(w.toFloat(), h.toFloat()), render(WidgetSize(w, h)))
        }
    })
}
