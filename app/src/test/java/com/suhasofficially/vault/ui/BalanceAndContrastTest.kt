package com.suhasofficially.vault.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.suhasofficially.vault.ui.theme.*
import com.suhasofficially.vault.viewmodel.canTransfer
import org.junit.Assert.*
import org.junit.Test

class BalanceAndContrastTest {
    @Test fun negativeBalanceKeepsItsSignBeforeTheCurrency() {
        assertEquals("−₹1,250.50", formatCurrency(-1250.5, "₹").text)
        assertEquals("−€0.01", formatCurrency(-0.01, "€").text)
        assertEquals("₹25.00", formatCurrency(25.0, "₹").text)
        assertEquals("₹0.00", formatCurrency(-0.0, "₹").text)
        assertEquals("−₹2.50", formatCurrency(-2.5, "₹", prefix = "−").text)
        assertEquals("−₹2.50", formatAmountAnnotated(-2.5).text)
    }

    @Test fun hiddenBalancesDoNotDiscloseTheSign() {
        assertEquals("₹••••", formatCurrency(-56.50, "₹", isVisible = false).text)
        assertEquals("₹••••", formatCurrency(56.50, "₹", isVisible = false).text)
    }

    @Test fun accountEditorSupportsSignedInputAndDecimalKeyboards() {
        assertEquals("-", balanceInput("-"))
        assertFalse(validBalance("-"))
        assertEquals("-3.25", balanceInput("−3,25"))
        assertTrue(validBalance("-0.50"))
        assertTrue(validBalance(""))
        assertNull(balanceInput("--20"))
        assertNull(balanceInput("5.0.0"))
        assertNull(balanceInput("NaN"))
        assertFalse(validBalance("9".repeat(400)))
        assertEquals("-25", toggleBalanceSign("25"))
        assertEquals("25", toggleBalanceSign("-25"))
    }

    @Test fun transferNeedsTwoDifferentAccounts() {
        assertFalse(canTransfer("bank", "bank"))
        assertFalse(canTransfer("bank", ""))
        assertFalse(canTransfer(" ", "cash"))
        assertTrue(canTransfer("bank", "cash"))
    }

    @Test fun accentsAndTextMeetNormalTextContrast() {
        for (dark in listOf(false, true)) {
            val background = if (dark) VaultSurfaceElevated else LightSurfaceElevated
            for (raw in listOf(LimeGreen, Color.White, Color.Black, ElectricViolet, GoldenYellow, SkyBlue)) {
                val accent = readableAccent(raw, dark)
                checkContrast(accent, background)
                checkContrast(accent.contrastingText(), accent)
            }
        }
        for (color in listOf(LightTextPrimary, LightTextSecondary, LightIncome, LightExpense, LightTransfer)) {
            checkContrast(color, LightBg)
            checkContrast(color, LightSurface)
        }
    }

    private fun checkContrast(text: Color, surface: Color) {
        val a = text.luminance() + 0.05f
        val b = surface.luminance() + 0.05f
        val ratio = maxOf(a, b) / minOf(a, b)
        assertTrue("$text on $surface has contrast $ratio", ratio >= 4.5f)
    }
}
