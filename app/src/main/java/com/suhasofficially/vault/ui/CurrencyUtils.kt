package com.suhasofficially.vault.ui

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.em
import java.text.DecimalFormatSymbols
import java.util.*

fun formatCurrency(
    amount: Double,
    currencySymbol: String = "",
    prefix: String = "",
    isVisible: Boolean = true
): AnnotatedString {
    if (!isVisible) {
        return buildAnnotatedString {
            append(prefix)
            append(currencySymbol)
            append("••••")
        }
    }

    val symbols = DecimalFormatSymbols.getInstance(Locale.getDefault())
    val decimalSeparator = symbols.decimalSeparator
    
    // Pattern for grouping and decimals
    val pattern = if (amount % 1.0 == 0.0) "%,.0f" else "%,.2f"
    val formatted = String.format(Locale.getDefault(), pattern, amount)
    
    val parts = formatted.split(decimalSeparator)
    
    return buildAnnotatedString {
        append(prefix)
        append(currencySymbol)
        append(parts[0])
        if (parts.size > 1) {
            withStyle(style = SpanStyle(fontSize = 0.75.em)) {
                append(decimalSeparator)
                append(parts[1])
            }
        }
    }
}
