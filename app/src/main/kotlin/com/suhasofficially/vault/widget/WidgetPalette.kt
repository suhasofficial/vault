package com.suhasofficially.vault.widget

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.widget.RemoteViews
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import com.suhasofficially.vault.R
import com.suhasofficially.vault.ui.theme.*
import com.suhasofficially.vault.viewmodel.ThemeMode

// The host can use a different theme from Vault. Resolve the app preference
// before building RemoteViews and explicitly bind both dark and light colours.
internal class WidgetPalette(context: Context) {
    private val prefs = context.getSharedPreferences("vault_prefs", Context.MODE_PRIVATE)
    val dark = when (prefs.getString("theme_mode", ThemeMode.SYSTEM.name)) {
        ThemeMode.LIGHT.name -> false
        ThemeMode.DARK.name -> true
        else -> (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
    }
    val surface = if (dark) 0xff111418.toInt() else LightSurface.toArgb()
    val primary = if (dark) 0xfff7f8fa.toInt() else LightTextPrimary.toArgb()
    val secondary = if (dark) 0xffb3b8c3.toInt() else LightTextSecondary.toArgb()
    val track = if (dark) 0xff30343c.toInt() else 0xffe2e6eb.toInt()
    val income = if (dark) 0xff70e29f.toInt() else LightIncome.toArgb()
    val expense = if (dark) 0xffff8588.toInt() else LightExpense.toArgb()
    val noSpend = if (dark) 0xffffa451.toInt() else 0xffd05a0c.toInt()
    val transfer = if (dark) 0xff79e2e3.toInt() else LightTransfer.toArgb()
    val chip = if (dark) R.drawable.widget_chip else R.drawable.widget_chip_light
    val accent = prefs.getInt("accent_color", LimeGreen.toArgb()).let {
        if (!dark && it == LimeGreen.toArgb()) LightAccent.toArgb() else readable(it)
    }

    fun readable(color: Int): Int {
        val opaque = ColorUtils.setAlphaComponent(color, 255)
        if (ColorUtils.calculateContrast(opaque, surface) >= 4.5) return opaque
        val end = if (dark) Color.WHITE else Color.BLACK
        for (step in 1..10) {
            val adjusted = ColorUtils.blendARGB(opaque, end, step / 10f)
            if (ColorUtils.calculateContrast(adjusted, surface) >= 4.5) return adjusted
        }
        return end
    }

    fun surface(views: RemoteViews) {
        views.setInt(android.R.id.background, "setBackgroundResource",
            if (dark) R.drawable.widget_background else R.drawable.widget_background_light)
    }
}
