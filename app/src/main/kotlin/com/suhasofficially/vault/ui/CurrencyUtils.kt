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

fun formatCurrency(
    amount: Double,
    currencySymbol: String = "",
    prefix: String = "",
    isVisible: Boolean = true,
    decimalAlpha: Float = 0.5f,
    decimalColor: Color? = null
): AnnotatedString {
    val effectivePrefix = prefix.ifEmpty { if (amount < 0.0) "−" else "" }
    if (!isVisible) {
        return buildAnnotatedString {
            append(effectivePrefix)
            append(currencySymbol)
            append("••••")
        }
    }

    val symbols = DecimalFormatSymbols.getInstance(Locale("en", "IN"))
    val decimalSeparator = symbols.decimalSeparator
    val formatted = DecimalFormat("#,##,##0.00", symbols).format(kotlin.math.abs(amount))
    val parts = formatted.split(decimalSeparator)
    
    return buildAnnotatedString {
        append(effectivePrefix)
        append(currencySymbol)
        append(parts[0])
        if (parts.size > 1) {
            val style = if (decimalColor != null) {
                SpanStyle(color = decimalColor.copy(alpha = 0.5f), fontSize = 0.5.em)
            } else {
                SpanStyle(color = Color.White.copy(alpha = decimalAlpha), fontSize = 0.5.em)
            }
            withStyle(style = style) {
                append(decimalSeparator)
                append(parts[1])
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
    decimalAlpha: Float = 0.5f
): AnnotatedString {
    if (!isVisible) {
        return buildAnnotatedString {
            append("$currencySymbol ••••••")
        }
    }

    val symbols = DecimalFormatSymbols.getInstance(Locale("en", "IN"))
    val formatted = DecimalFormat("#,##,##0.00", symbols).format(kotlin.math.abs(amount))
    val parts = formatted.split(symbols.decimalSeparator)
    val intPart = parts.getOrNull(0) ?: "0"
    val decPart = parts.getOrNull(1) ?: "00"

    return buildAnnotatedString {
        append("$currencySymbol$intPart")
        withStyle(
            style = SpanStyle(
                fontSize = decimalFontSize,
                fontWeight = decimalFontWeight,
                color = integerColor.copy(alpha = decimalAlpha)
            )
        ) {
            append(".${decPart}")
        }
    }
}
