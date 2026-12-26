package com.suhasofficially.vault.ui.theme

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

// Evaluate digits and the four arithmetic operators only. Keep partial input editable.
internal fun calculateAmount(input: String): BigDecimal? {
    if (input.length !in 1..96) return null
    val text = input.trim().replace(',', '.').replace('×', '*').replace('÷', '/')
    var i = 0
    fun skip() { while (i < text.length && text[i] == ' ') i++ }
    fun number(): BigDecimal {
        skip()
        val start = i
        while (i < text.length && text[i] in "0123456789.") i++
        return text.substring(start, i).toBigDecimal()
    }
    fun product(): BigDecimal {
        var value = number()
        skip()
        while (i < text.length && text[i] in "*/") {
            value = if (text[i++] == '*') value * number() else value.divide(number(), MathContext.DECIMAL128)
            skip()
        }
        return value
    }
    return try {
        var total = product()
        while (i < text.length) {
            total = when (text[i++]) {
                '+' -> total + product()
                '-' -> total - product()
                else -> return null
            }
        }
        // Plain entries must not silently lose digits. Round only arithmetic results.
        if (text.none { it in "+-*/" } && total.stripTrailingZeros().scale() > 2) return null
        val rounded = total.setScale(2, RoundingMode.HALF_UP)
        rounded.takeIf { it.signum() >= 0 && it.toDouble().toBigDecimal().compareTo(it) == 0 }
    } catch (_: NumberFormatException) { null }
    catch (_: ArithmeticException) { null }
}
