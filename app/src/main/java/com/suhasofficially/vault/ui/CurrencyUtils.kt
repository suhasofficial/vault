package com.suhasofficially.vault.ui

import java.util.*

fun formatCurrency(amount: Double): String {
    return String.format(Locale.getDefault(), "%,.0f", amount)
}
