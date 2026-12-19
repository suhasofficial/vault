package com.suhasofficially.vault.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

data class OnboardingSlide(
    val stepNumber: Int,
    val icon: ImageVector,
    val iconBackgroundColor: Color,
    val title: String,
    val subtitle: String,
    val highlightWord: String = ""
)

val onboardingSlides = listOf(
    OnboardingSlide(
        stepNumber = 1,
        icon = Icons.Default.AccountBalanceWallet,
        iconBackgroundColor = Color(0xFF1A2E00),
        title = "Welcome to Vault",
        subtitle = "Your personal finance tracker. Simple, private and powerful.",
        highlightWord = "Vault"
    ),
    OnboardingSlide(
        stepNumber = 2,
        icon = Icons.Default.AccountBalance,
        iconBackgroundColor = Color(0xFF0A1F3D),
        title = "Track All Accounts",
        subtitle = "Add your bank accounts, wallets and credit cards. See your net worth at a glance.",
        highlightWord = "Accounts"
    ),
    OnboardingSlide(
        stepNumber = 3,
        icon = Icons.Default.ReceiptLong,
        iconBackgroundColor = Color(0xFF1A2E00),
        title = "Log Transactions",
        subtitle = "Add expenses, income and transfers in seconds. Categorize everything your way.",
        highlightWord = "Transactions"
    ),
    OnboardingSlide(
        stepNumber = 4,
        icon = Icons.Default.PieChart,
        iconBackgroundColor = Color(0xFF1F1A00),
        title = "Set Budgets",
        subtitle = "Create monthly budgets per category. Get alerted before you overspend.",
        highlightWord = "Budgets"
    ),
    OnboardingSlide(
        stepNumber = 5,
        icon = Icons.Default.CalendarMonth,
        iconBackgroundColor = Color(0xFF1A0A2E),
        title = "Plan Your Finances",
        subtitle = "Bills reminders, recurring transactions, savings goals, debt and loan tracking all in one place.",
        highlightWord = "Plan"
    ),
    OnboardingSlide(
        stepNumber = 6,
        icon = Icons.Default.Lock,
        iconBackgroundColor = Color(0xFF1A1A1A),
        title = "Your Data is Private",
        subtitle = "Your ledger lives on your device. Android backups and files you share can create copies elsewhere.",
        highlightWord = "Private"
    ),
    OnboardingSlide(
        stepNumber = 7,
        icon = Icons.Default.Backup,
        iconBackgroundColor = Color(0xFF0A1F1F),
        title = "Backup Your Data",
        subtitle = "Create local backups anytime. Enable scheduled automatic backups to keep your data safe.",
        highlightWord = "Backup"
    ),
    OnboardingSlide(
        stepNumber = 8,
        icon = Icons.Default.Fingerprint,
        iconBackgroundColor = Color(0xFF1A0A0A),
        title = "Secure with Biometrics",
        subtitle = "Lock Vault with your fingerprint or face. Your finances stay protected.",
        highlightWord = "Secure"
    ),
    OnboardingSlide(
        stepNumber = 9,
        icon = Icons.Default.Notifications,
        iconBackgroundColor = Color(0xFF1F1A00),
        title = "Stay on Track",
        subtitle = "Get notified about upcoming bills, budget limits and recurring transactions automatically.",
        highlightWord = "Track"
    )
)
