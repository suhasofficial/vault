package com.suhasofficially.vault.ui.theme

import com.suhasofficially.vault.ui.formatCurrency
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun MoneyText(
    amount: Double,
    fontSize: TextUnit,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurface,
    showSign: Boolean = false,
    isVisible: Boolean = true,
    currencySymbol: String = "₹"
) {
    val text = remember(amount, currencySymbol, showSign, isVisible, color, java.util.Locale.getDefault()) {
        formatCurrency(
            amount, currencySymbol,
            prefix = if (isVisible && showSign && amount > 0) "+" else "",
            isVisible = isVisible, decimalColor = color
        )
    }
    FittedAmount(text, fontSize, color, modifier)
}

// Measure the whole amount, including the currency and fractional part, as a single
// accessibility node. Allow wrapping at the minimum size instead of losing digits.
@Composable
internal fun FittedAmount(
    text: AnnotatedString,
    fontSize: TextUnit,
    color: Color,
    modifier: Modifier = Modifier,
    motion: CounterMotion? = null
) {
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(modifier) {
        val style = TextStyle(
            color = color,
            fontSize = fontSize,
            fontWeight = FontWeight.Bold,
            fontFeatureSettings = "tnum",
            platformStyle = PlatformTextStyle(includeFontPadding = false)
        )
        val width = measurer.measure(text, style, softWrap = false).size.width.coerceAtLeast(1)
        val scale = (constraints.maxWidth.toFloat() / width).coerceIn(0f, 1f)
        val minSize = minOf(12f, fontSize.value)
        val fitted = style.copy(fontSize = (fontSize.value * scale).coerceAtLeast(minSize).sp)
        Text(text, style = fitted, modifier = if (motion == null) Modifier
            else Modifier.rollAmount(text, fitted, measurer, motion))
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun MoneyTextPreview() {
    MoneyText(40897.0, 36.sp, modifier = Modifier.padding(16.dp))
}
