package com.suhasofficially.vault.ui

import androidx.compose.ui.graphics.Color
import com.suhasofficially.vault.data.model.Account
import com.suhasofficially.vault.ui.theme.VaultBackground
import com.suhasofficially.vault.ui.theme.VaultNavigationSurface
import com.suhasofficially.vault.ui.theme.VaultSurface
import com.suhasofficially.vault.ui.theme.VaultSurfaceElevated
import com.suhasofficially.vault.ui.theme.displayEnding
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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

    @Test fun darkModeUsesBlackAndCharcoal() {
        assertEquals(Color.Black, VaultBackground)
        assertEquals(Color(0xFF2A292F), VaultSurface)
        assertEquals(VaultSurface, VaultNavigationSurface)
        assertEquals(VaultSurface, VaultSurfaceElevated)
    }
}
