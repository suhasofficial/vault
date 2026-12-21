package com.suhasofficially.vault

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.*
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.viewmodel.compose.viewModel
import com.suhasofficially.vault.ui.*
import com.suhasofficially.vault.receipt.ReceiptInbox
import com.suhasofficially.vault.ui.theme.LimeGreen
import com.suhasofficially.vault.ui.theme.VaultTheme
import com.suhasofficially.vault.utils.BiometricHelper
import com.suhasofficially.vault.utils.OnboardingManager
import com.suhasofficially.vault.viewmodel.MainViewModel
import com.suhasofficially.vault.viewmodel.ThemeMode
import com.suhasofficially.vault.widget.WidgetLaunchRequest

class MainActivity : AppCompatActivity() {
    private val receiptInbox by viewModels<ReceiptInbox>()
    private var widgetLaunchRequest by mutableStateOf<WidgetLaunchRequest?>(null)

    companion object {
        const val EXTRA_WIDGET_TRANSACTION_TYPE = "widget_transaction_type"
        const val EXTRA_WIDGET_SHOW_STREAKS = "widget_show_streaks"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        widgetLaunchRequest = requestFromIntent(intent)
        val launch = installSplashScreen()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null && widgetLaunchRequest == null && intent.action == Intent.ACTION_MAIN) {
            launch.animateVaultExit(window.decorView)
        }
        if (savedInstanceState == null) receiptInbox.receive(intent)

        // Read initial theme values synchronously to prevent white flash
        val prefs = getSharedPreferences("vault_prefs", Context.MODE_PRIVATE)
        val initialModeName = prefs.getString("theme_mode", ThemeMode.SYSTEM.name) ?: ThemeMode.SYSTEM.name
        val initialThemeMode = ThemeMode.valueOf(initialModeName)
        val initialAccentColorInt = prefs.getInt("accent_color", LimeGreen.toArgb())
        val initialAccentColor = Color(initialAccentColorInt)

        setContent {
            val vm: MainViewModel = viewModel()
            val themeMode by vm.themeMode.collectAsState(initial = initialThemeMode)
            val accentColor by vm.accentColor.collectAsState(initial = initialAccentColor)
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
            
            // Onboarding State
            var isOnboardingDone by remember {
                mutableStateOf(OnboardingManager.isOnboardingCompleted(this@MainActivity))
            }
            var showSetup by rememberSaveable { mutableStateOf(false) }
            var askedForNotifications by rememberSaveable { mutableStateOf(false) }

            // Permission handling for Android 13+
            val permissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) { isGranted ->
                if (!isGranted) {
                    Toast.makeText(this, getString(R.string.tour_alerts), Toast.LENGTH_SHORT).show()
                }
            }

            LaunchedEffect(isOnboardingDone, isAuthenticated) {
                if (!isOnboardingDone || !isAuthenticated || askedForNotifications) return@LaunchedEffect
                askedForNotifications = true
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    if (ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            }

            LaunchedEffect(isBiometricEnabled, isOnboardingDone) {
                if (isOnboardingDone && isBiometricEnabled && !isAuthenticated) {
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
                when {
                    !isOnboardingDone -> {
                        val screens = rememberSaveableStateHolder()
                        AnimatedContent(showSetup, transitionSpec = {
                            (fadeIn() + slideInHorizontally { if (targetState) it / 6 else -it / 6 })
                                .togetherWith(fadeOut())
                        }, label = "Vault setup") { setup ->
                            screens.SaveableStateProvider(setup) {
                                if (!setup) {
                                    OnboardingScreen(onSkip = { showSetup = true }, onFinish = { showSetup = true })
                                } else {
                                    OnboardingSetupScreen(
                                        viewModel = vm,
                                        onFinish = {
                                            isOnboardingDone = true
                                            isAuthenticated = true
                                        },
                                        onBackToSlides = { showSetup = false }
                                    )
                                }
                            }
                        }
                    }
                    !isAuthenticated -> {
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
                    else -> {
                        com.suhasofficially.vault.ui.UpdateDialog()
                        com.suhasofficially.vault.ui.LanguageRevertDialog()
                        MainScreen(
                            viewModel = vm,
                            widgetLaunchRequest = widgetLaunchRequest,
                            onWidgetRequestHandled = { widgetLaunchRequest = null }
                        )
                        ReceiptReview(receiptInbox, vm)
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        receiptInbox.receive(intent)
        widgetLaunchRequest = requestFromIntent(intent)
    }

    private fun requestFromIntent(intent: Intent): WidgetLaunchRequest? {
        if (intent.action == Intent.ACTION_SEND) return null
        val transactionType = intent.getStringExtra(EXTRA_WIDGET_TRANSACTION_TYPE)
        val showStreaks = intent.getBooleanExtra(EXTRA_WIDGET_SHOW_STREAKS, false)
        val openBills = intent.hasExtra("OPEN_BILL_ID")
        return if (transactionType != null || showStreaks || openBills) {
            WidgetLaunchRequest(transactionType = transactionType, showStreaks = showStreaks, openBills = openBills)
        } else {
            null
        }
    }
}
