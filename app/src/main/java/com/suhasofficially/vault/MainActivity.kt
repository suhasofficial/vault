package com.suhasofficially.vault

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.*
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.viewmodel.compose.viewModel
import com.suhasofficially.vault.ui.LockScreen
import com.suhasofficially.vault.ui.MainScreen
import com.suhasofficially.vault.ui.theme.VaultTheme
import com.suhasofficially.vault.utils.BiometricHelper
import com.suhasofficially.vault.viewmodel.MainViewModel
import com.suhasofficially.vault.viewmodel.ThemeMode

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)

        setContent {
            val vm: MainViewModel = viewModel()
            val themeMode by vm.themeMode.collectAsState()
            val accentColor by vm.accentColor.collectAsState()
            val isBiometricEnabled by vm.isBiometricEnabled.collectAsState()
            
            val isSystemDark = isSystemInDarkTheme()
            val isDarkMode = when (themeMode) {
                ThemeMode.SYSTEM -> isSystemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            
            // Sync effective dark mode to ViewModel so components can observe it
            LaunchedEffect(isDarkMode) {
                vm.updateEffectiveDarkMode(isDarkMode)
            }

            var isAuthenticated by remember { mutableStateOf(!isBiometricEnabled) }

            // Permission handling for Android 13+
            val permissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) { isGranted ->
                if (!isGranted) {
                    Toast.makeText(this, "Notification permission is required for reminders", Toast.LENGTH_SHORT).show()
                }
            }

            LaunchedEffect(Unit) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    if (ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            }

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
