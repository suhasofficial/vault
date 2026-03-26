package com.suhasofficially.vault

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.*
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.viewmodel.compose.viewModel
import com.suhasofficially.vault.ui.MainScreen
import com.suhasofficially.vault.ui.SplashScreen
import com.suhasofficially.vault.ui.theme.VaultTheme
import com.suhasofficially.vault.viewmodel.MainViewModel
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)

        setContent {
            val vm: MainViewModel = viewModel()
            val isDarkMode by vm.isDarkMode.collectAsState()
            val accentColor by vm.accentColor.collectAsState()
            
            var showSplash by remember { mutableStateOf(true) }

            LaunchedEffect(Unit) {
                delay(2000) // Show animated splash for 2 seconds
                showSplash = false
            }

            VaultTheme(darkTheme = isDarkMode, accentColor = accentColor) {
                if (showSplash) {
                    SplashScreen()
                } else {
                    MainScreen(vm)
                }
            }
        }
    }
}