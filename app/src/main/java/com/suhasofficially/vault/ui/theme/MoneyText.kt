package com.suhasofficially.vault.ui.theme

import android.content.Context
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs

@Composable
fun MoneyText(
    amount: Double,
    fontSize: TextUnit,
    modifier: Modifier = Modifier,
    color: Color = Color.White,
    showSign: Boolean = false,
    isVisible: Boolean = true
) {
    val context = LocalContext.current
    val currencySymbol = rememberCurrencySymbol(context)
    val symbols = DecimalFormatSymbols.getInstance(Locale("en", "IN"))
    val formatted = DecimalFormat("#,##,##0.00", symbols).format(abs(amount))
    val parts = formatted.split(symbols.decimalSeparator)
    val sign = if (showSign) when {
        amount < 0 -> "−"
        amount > 0 -> "+"
        else -> ""
    } else ""

    val text = buildAnnotatedString {
        append(sign)
        append(currencySymbol)
        if (isVisible) {
            append(parts.firstOrNull() ?: "0")
            withStyle(
                SpanStyle(
                    fontSize = fontSize * 0.5f,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White.copy(alpha = 0.5f)
                )
            ) {
                append(symbols.decimalSeparator)
                append(parts.getOrNull(1) ?: "00")
            }
        } else {
            append("••••")
        }
    }

    Text(
        text = text,
        modifier = modifier,
        style = TextStyle(
            fontFamily = FontFamily.Default,
            fontWeight = FontWeight.ExtraBold,
            fontSize = fontSize,
            lineHeight = fontSize,
            fontFeatureSettings = "tnum",
            platformStyle = PlatformTextStyle(includeFontPadding = false)
        ),
        color = color,
        maxLines = 1
    )
}

@Composable
private fun rememberCurrencySymbol(context: Context): String {
    val prefs = context.getSharedPreferences("vault_prefs", Context.MODE_PRIVATE)
    val savedCurrency = prefs.getString("selected_currency", null)
    return runCatching {
        savedCurrency?.let { JSONObject(it).optString("symbol").takeIf(String::isNotBlank) }
            ?: prefs.getString("currency_symbol", "₹")
    }.getOrNull()?.takeIf(String::isNotBlank) ?: "₹"
}

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun MoneyTextPreview() {
    MoneyText(40897.0, 36.sp, modifier = Modifier.padding(16.dp))
}
