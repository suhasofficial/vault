package com.suhasofficially.vault.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.suhasofficially.vault.data.model.Account
import com.suhasofficially.vault.ui.theme.VaultBackground
import com.suhasofficially.vault.ui.theme.VaultNavigationSurface
import com.suhasofficially.vault.ui.theme.VaultSurface
import com.suhasofficially.vault.ui.theme.VaultSurfaceElevated
import com.suhasofficially.vault.ui.theme.cardBackground
import com.suhasofficially.vault.ui.theme.displayEnding
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeCardTest {
    private val bank = Account("1", "Bank", "Savings", 0.0, "bank", "#3949AB")

    @Test fun cardSuffixTakesPriorityAndPreservesLeadingZeros() {
        val account = bank.copy(cardNumber = "1234 5678 9012 0034", accountNumber = "9876")
        assertEquals("0034", account.displayEnding())
    }

    @Test fun olderAccountsCanUseTheirLastFourDigits() {
        assertEquals("1234", bank.copy(accountNumber = "1234").displayEnding())
        assertEquals("6789", bank.copy(cardNumber = "", accountNumber = "987656789").displayEnding())
    }

    @Test fun missingOrPartialNumbersStayMasked() {
        assertNull(bank.displayEnding())
        assertNull(bank.copy(cardNumber = "••••", accountNumber = "12").displayEnding())
        assertNull(bank.copy(cardNumber = "123").displayEnding())
    }

    @Test fun brightCardColorsSupportWhiteTextInEitherTheme() {
        for (color in listOf(Color.White, Color.Yellow, Color(0xFF2196F3), Color(0xFFC6FF00), Color(0x55FF7744))) {
            val background = color.cardBackground()
            assertEquals(1f, background.alpha, 0f)
            assertTrue(1.05f / (background.luminance() + 0.05f) >= 4.5f)
        }
    }

    @Test fun darkCardKeepsItsOriginalColor() {
        val indigo = Color(0xFF3949AB)
        assertEquals(indigo, indigo.cardBackground())
        assertEquals(Color.Black, Color.Black.cardBackground())
    }

    @Test fun darkModeUsesBlackAndCharcoal() {
        assertEquals(Color.Black, VaultBackground)
        assertEquals(Color(0xFF2A292F), VaultSurface)
        assertEquals(VaultSurface, VaultNavigationSurface)
        assertEquals(VaultSurface, VaultSurfaceElevated)
    }
}
