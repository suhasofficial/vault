package com.suhasofficially.vault

import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.*
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.viewmodel.compose.viewModel
import com.suhasofficially.vault.ui.LockScreen
import com.suhasofficially.vault.ui.MainScreen
import com.suhasofficially.vault.ui.theme.VaultTheme
import com.suhasofficially.vault.utils.BiometricHelper
import com.suhasofficially.vault.viewmodel.MainViewModel

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)

        setContent {
            val vm: MainViewModel = viewModel()
            val isDarkMode by vm.isDarkMode.collectAsState()
            val accentColor by vm.accentColor.collectAsState()
            val isBiometricEnabled by vm.isBiometricEnabled.collectAsState()
            
            var isAuthenticated by remember { mutableStateOf(!isBiometricEnabled) }

            LaunchedEffect(isBiometricEnabled) {
                if (isBiometricEnabled && !isAuthenticated) {
                    if (BiometricHelper.isBiometricAvailable(this@MainActivity)) {
                        BiometricHelper.showBiometricPrompt(
                            activity = this@MainActivity,
                            onSuccess = { isAuthenticated = true },
                            onError = { error ->
                                Toast.makeText(this@MainActivity, "Auth failed: $error", Toast.LENGTH_SHORT).show()
                            }
                        )
                    } else {
                        Toast.makeText(this@MainActivity, "Set up screen lock for security", Toast.LENGTH_LONG).show()
                        isAuthenticated = true
                    }
                }
            }

            VaultTheme(darkTheme = isDarkMode, accentColor = accentColor) {
                if (isAuthenticated) {
                    MainScreen(vm)
                } else {
                    LockScreen(
                        accentColor = accentColor,
                        onRetry = {
                            BiometricHelper.showBiometricPrompt(
                                activity = this@MainActivity,
                                onSuccess = { isAuthenticated = true },
                                onError = { error ->
                                    Toast.makeText(this@MainActivity, "Auth failed: $error", Toast.LENGTH_SHORT).show()
                                }
                            )
                        }
                    )
                }
            }
        }
    }
}
