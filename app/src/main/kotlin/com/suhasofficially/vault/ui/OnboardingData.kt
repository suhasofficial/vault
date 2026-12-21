package com.suhasofficially.vault.ui

import com.suhasofficially.vault.R as VaultRes
import androidx.compose.ui.res.stringResource as vaultText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.graphics.vector.ImageVector

data class OnboardingSlide(
    val stepNumber: Int,
    val icon: ImageVector,
    val title: String,
    val subtitle: String
)

@androidx.compose.runtime.Composable
internal fun localizedSlides() = listOf(
    OnboardingSlide(
        stepNumber = 1,
        icon = Icons.Default.AccountBalanceWallet,
        title = vaultText(VaultRes.string.ui_welcome_to_vault),
        subtitle = vaultText(VaultRes.string.ui_your_personal_finance_tracker_simple_private_and)
    ),
    OnboardingSlide(
        stepNumber = 2,
        icon = Icons.Default.AccountBalance,
        title = vaultText(VaultRes.string.ui_track_all_accounts),
        subtitle = vaultText(VaultRes.string.ui_add_your_bank_accounts_wallets_and_credit)
    ),
    OnboardingSlide(
        stepNumber = 3,
        icon = Icons.Default.ReceiptLong,
        title = vaultText(VaultRes.string.ui_log_transactions),
        subtitle = vaultText(VaultRes.string.ui_add_expenses_income_and_transfers_in_seconds)
    ),
    OnboardingSlide(
        stepNumber = 4,
        icon = Icons.Default.PieChart,
        title = vaultText(VaultRes.string.ui_set_budgets),
        subtitle = vaultText(VaultRes.string.ui_create_monthly_budgets_per_category_get_alerted)
    ),
    OnboardingSlide(
        stepNumber = 5,
        icon = Icons.Default.CalendarMonth,
        title = vaultText(VaultRes.string.ui_plan_your_finances),
        subtitle = vaultText(VaultRes.string.ui_bills_reminders_recurring_transactions_savings_goals_debt)
    ),
    OnboardingSlide(
        stepNumber = 6,
        icon = Icons.Default.Lock,
        title = vaultText(VaultRes.string.ui_your_data_is_private),
        subtitle = vaultText(VaultRes.string.ui_your_ledger_lives_on_your_device_android)
    ),
    OnboardingSlide(
        stepNumber = 7,
        icon = Icons.Default.Backup,
        title = vaultText(VaultRes.string.ui_backup_your_data),
        subtitle = vaultText(VaultRes.string.ui_create_local_backups_anytime_enable_scheduled_automatic)
    ),
    OnboardingSlide(
        stepNumber = 8,
        icon = Icons.Default.Fingerprint,
        title = vaultText(VaultRes.string.ui_secure_with_biometrics),
        subtitle = vaultText(VaultRes.string.ui_lock_vault_with_your_fingerprint_or_face)
    ),
    OnboardingSlide(
        stepNumber = 9,
        icon = Icons.Default.Notifications,
        title = vaultText(VaultRes.string.ui_stay_on_track),
        subtitle = vaultText(VaultRes.string.ui_get_notified_about_upcoming_bills_budget_limits)
    )
)
