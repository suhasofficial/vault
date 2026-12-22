package com.suhasofficially.vault.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

// DecimalFormat is mutable, so keep a separate formatter per calling thread.
private class AmountFormat(val locale: Locale) {
    private val symbols = DecimalFormatSymbols.getInstance(locale)
    val separator = symbols.decimalSeparator
    val numbers = DecimalFormat("#,##,##0.00", symbols)
}
private val formats = ThreadLocal<AmountFormat>()
private fun amountFormatter(): AmountFormat {
    val locale = Locale.getDefault()
    formats.get()?.let { if (it.locale == locale) return it }
    return AmountFormat(locale).also { formats.set(it) }
}

fun formatCurrency(
    amount: Double,
    currencySymbol: String = "",
    prefix: String = "",
    isVisible: Boolean = true,
    decimalAlpha: Float = 0.82f,
    decimalColor: Color? = null
): AnnotatedString {
    val effectivePrefix = prefix.ifEmpty { if (amount < 0.0) "−" else "" }
    if (!isVisible) {
        return buildAnnotatedString {
            append(prefix)
            append(currencySymbol)
            append("••••")
        }
    }

    val format = amountFormatter()
    val formatted = format.numbers.format(kotlin.math.abs(amount))
    val separator = formatted.lastIndexOf(format.separator)
    
    return buildAnnotatedString {
        append(effectivePrefix)
        append(currencySymbol)
        append(formatted, 0, if (separator < 0) formatted.length else separator)
        if (separator >= 0) {
            val style = SpanStyle(
                color = decimalColor?.copy(alpha = decimalAlpha) ?: Color.Unspecified,
                fontSize = 0.65.em
            )
            withStyle(style = style) {
                append(formatted, separator, formatted.length)
            }
        }
    }
}

fun formatAmountAnnotated(
    amount: Double,
    currencySymbol: String = "₹",
    isVisible: Boolean = true,
    integerFontSize: TextUnit = 52.sp,
    integerFontWeight: FontWeight = FontWeight.ExtraBold,
    integerColor: Color = Color.White,
    decimalFontSize: TextUnit = 26.sp,
    decimalFontWeight: FontWeight = FontWeight.SemiBold,
    decimalAlpha: Float = 0.82f
): AnnotatedString {
    if (!isVisible) {
        return buildAnnotatedString {
            append("$currencySymbol ••••••")
        }
    }

    val format = amountFormatter()
    val formatted = format.numbers.format(kotlin.math.abs(amount))
    val separator = formatted.lastIndexOf(format.separator)

    return buildAnnotatedString {
        if (amount < 0) append("−")
        append(currencySymbol)
        append(formatted, 0, if (separator < 0) formatted.length else separator)
        withStyle(
            style = SpanStyle(
                fontSize = decimalFontSize,
                fontWeight = decimalFontWeight,
                color = integerColor.copy(alpha = decimalAlpha)
            )
        ) {
            if (separator >= 0) append(formatted, separator, formatted.length)
        }
    }
}
