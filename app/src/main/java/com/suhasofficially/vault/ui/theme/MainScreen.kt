package com.suhasofficially.vault.ui.theme

import androidx.compose.runtime.Composable
import com.suhasofficially.vault.viewmodel.MainViewModel
import com.suhasofficially.vault.ui.MainScreen as RealMainScreen

@Composable
fun MainScreen(viewModel: MainViewModel) {
    RealMainScreen(viewModel)
}
