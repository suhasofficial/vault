package com.suhasofficially.vault.widget

data class WidgetLaunchRequest(
    val transactionType: String? = null,
    val showStreaks: Boolean = false,
    val openBills: Boolean = false,
    val requestId: Long = System.currentTimeMillis(),
    val page: WidgetPage? = null
)
