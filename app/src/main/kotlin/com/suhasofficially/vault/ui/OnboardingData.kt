package com.suhasofficially.vault.ui

import com.suhasofficially.vault.R as VaultRes
import androidx.compose.ui.res.stringResource as vaultText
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

@androidx.compose.runtime.Composable
internal fun localizedSlides() = listOf(
    OnboardingSlide(
        stepNumber = 1,
        icon = Icons.Default.AccountBalanceWallet,
        iconBackgroundColor = Color(0xFF1A2E00),
        title = vaultText(VaultRes.string.ui_welcome_to_vault),
        subtitle = vaultText(VaultRes.string.ui_your_personal_finance_tracker_simple_private_and),
        highlightWord = "Vault"
    ),
    OnboardingSlide(
        stepNumber = 2,
        icon = Icons.Default.AccountBalance,
        iconBackgroundColor = Color(0xFF0A1F3D),
        title = vaultText(VaultRes.string.ui_track_all_accounts),
        subtitle = vaultText(VaultRes.string.ui_add_your_bank_accounts_wallets_and_credit),
        highlightWord = "Accounts"
    ),
    OnboardingSlide(
        stepNumber = 3,
        icon = Icons.Default.ReceiptLong,
        iconBackgroundColor = Color(0xFF1A2E00),
        title = vaultText(VaultRes.string.ui_log_transactions),
        subtitle = vaultText(VaultRes.string.ui_add_expenses_income_and_transfers_in_seconds),
        highlightWord = "Transactions"
    ),
    OnboardingSlide(
        stepNumber = 4,
        icon = Icons.Default.PieChart,
        iconBackgroundColor = Color(0xFF1F1A00),
        title = vaultText(VaultRes.string.ui_set_budgets),
        subtitle = vaultText(VaultRes.string.ui_create_monthly_budgets_per_category_get_alerted),
        highlightWord = "Budgets"
    ),
    OnboardingSlide(
        stepNumber = 5,
        icon = Icons.Default.CalendarMonth,
        iconBackgroundColor = Color(0xFF1A0A2E),
        title = vaultText(VaultRes.string.ui_plan_your_finances),
        subtitle = vaultText(VaultRes.string.ui_bills_reminders_recurring_transactions_savings_goals_debt),
        highlightWord = "Plan"
    ),
    OnboardingSlide(
        stepNumber = 6,
        icon = Icons.Default.Lock,
        iconBackgroundColor = Color(0xFF1A1A1A),
        title = vaultText(VaultRes.string.ui_your_data_is_private),
        subtitle = vaultText(VaultRes.string.ui_your_ledger_lives_on_your_device_android),
        highlightWord = "Private"
    ),
    OnboardingSlide(
        stepNumber = 7,
        icon = Icons.Default.Backup,
        iconBackgroundColor = Color(0xFF0A1F1F),
        title = vaultText(VaultRes.string.ui_backup_your_data),
        subtitle = vaultText(VaultRes.string.ui_create_local_backups_anytime_enable_scheduled_automatic),
        highlightWord = "Backup"
    ),
    OnboardingSlide(
        stepNumber = 8,
        icon = Icons.Default.Fingerprint,
        iconBackgroundColor = Color(0xFF1A0A0A),
        title = vaultText(VaultRes.string.ui_secure_with_biometrics),
        subtitle = vaultText(VaultRes.string.ui_lock_vault_with_your_fingerprint_or_face),
        highlightWord = "Secure"
    ),
    OnboardingSlide(
        stepNumber = 9,
        icon = Icons.Default.Notifications,
        iconBackgroundColor = Color(0xFF1F1A00),
        title = vaultText(VaultRes.string.ui_stay_on_track),
        subtitle = vaultText(VaultRes.string.ui_get_notified_about_upcoming_bills_budget_limits),
        highlightWord = "Track"
    )
)
