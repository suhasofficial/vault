package com.suhasofficially.vault.ui

import androidx.compose.runtime.Composable
import com.suhasofficially.vault.viewmodel.MainViewModel

/**
 * Renamed to [TransactionArchiveScreen] per redesign.
 * Wrapper preserved for backward compatibility.
 */
@Composable
fun SearchTransactionsScreen(viewModel: MainViewModel) {
    TransactionArchiveScreen(viewModel = viewModel)
}
