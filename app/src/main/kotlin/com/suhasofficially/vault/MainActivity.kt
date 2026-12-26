package com.suhasofficially.vault

import android.Manifest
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
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.suhasofficially.vault.ui.*
import com.suhasofficially.vault.receipt.ReceiptInbox
import com.suhasofficially.vault.ui.theme.VaultTheme
import com.suhasofficially.vault.utils.BiometricHelper
import com.suhasofficially.vault.utils.OnboardingManager
import com.suhasofficially.vault.viewmodel.MainViewModel
import com.suhasofficially.vault.viewmodel.ThemeMode
import com.suhasofficially.vault.widget.WidgetLaunchRequest
import com.suhasofficially.vault.widget.WidgetPage
import com.suhasofficially.vault.worker.ReleaseAlerts

class MainActivity : AppCompatActivity() {
    private val vm by viewModels<MainViewModel>()
    private val receiptInbox by viewModels<ReceiptInbox>()
    private var openUpdate by mutableStateOf(false)
    private var widgetLaunchRequest by mutableStateOf<WidgetLaunchRequest?>(null)

    companion object {
        const val EXTRA_WIDGET_TRANSACTION_TYPE = "widget_transaction_type"
        const val EXTRA_WIDGET_SHOW_STREAKS = "widget_show_streaks"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val started = android.os.SystemClock.elapsedRealtime()
        openUpdate = savedInstanceState?.getBoolean(ReleaseAlerts.OPEN) ?: (intent.action == ReleaseAlerts.OPEN)
        if (savedInstanceState == null || savedInstanceState.getBoolean("widgetPending")) {
            widgetLaunchRequest = requestFromIntent(intent)
        }
        val launch = installSplashScreen()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null && intent.action == DesktopService.OPEN) vm.showDesktop.value = true
        val target = if (savedInstanceState == null && widgetLaunchRequest == null && intent.action == Intent.ACTION_MAIN) {
            LaunchTarget().also { launch.animateVaultExit(window.decorView, it) }
        } else null
        if (savedInstanceState == null && intent.action == Intent.ACTION_SEND) receiptInbox.receive(intent)
        val onboardingComplete = OnboardingManager.isOnboardingCompleted(this)
        if (target != null && onboardingComplete && !vm.isBiometricEnabled.value) {
            if (BuildConfig.DEBUG) window.observeHomeLaunch(target, started)
            lifecycleScope.launch(Dispatchers.Default) { vm.primeHome() }
            if (android.animation.ValueAnimator.areAnimatorsEnabled()) lifecycleScope.launch {
                val art = withContext(Dispatchers.Default) { LaunchArt(applicationContext) }
                if (!target.finished.value && !target.inFlight.value) target.prepared = art
            }
        }

        setContent {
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
            
            // Onboarding State
            var isOnboardingDone by remember {
                mutableStateOf(onboardingComplete)
            }
            var askedForNotifications by rememberSaveable { mutableStateOf(false) }

            val homeLaunch = remember { target?.takeIf { isOnboardingDone && isAuthenticated } }
            SideEffect { homeLaunch?.homeExpected = widgetLaunchRequest == null }
            val launchFinished = homeLaunch?.finished?.value ?: true

            // Permission handling for Android 13+
            val permissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) { isGranted ->
                if (!isGranted) {
                    Toast.makeText(this, getString(R.string.tour_alerts), Toast.LENGTH_SHORT).show()
                }
            }

            LaunchedEffect(isOnboardingDone, isAuthenticated, launchFinished) {
                if (!launchFinished || !isOnboardingDone || !isAuthenticated || askedForNotifications) return@LaunchedEffect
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
                    !isOnboardingDone -> FirstRun(vm) {
                        isAuthenticated = !vm.isBiometricEnabled.value
                        isOnboardingDone = true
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
                        if (launchFinished) {
                            UpdateDialog(requested = openUpdate, consumed = { openUpdate = false })
                            LanguageRevertDialog()
                        }
                        CompositionLocalProvider(LocalLaunchTarget provides homeLaunch) {
                            MainScreen(
                                viewModel = vm,
                                widgetLaunchRequest = widgetLaunchRequest,
                                onWidgetRequestHandled = { widgetLaunchRequest = null }
                            )
                        }
                        ReceiptReview(receiptInbox, vm)
                        if (vm.showDesktop.value) DesktopDialog(vm) { vm.showDesktop.value = false }
                    }
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean(ReleaseAlerts.OPEN, openUpdate)
        outState.putBoolean("widgetPending", widgetLaunchRequest != null)
        super.onSaveInstanceState(outState)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.action == DesktopService.OPEN) vm.showDesktop.value = true
        openUpdate = intent.action == ReleaseAlerts.OPEN
        receiptInbox.receive(intent)
        widgetLaunchRequest = requestFromIntent(intent)
    }

    private fun requestFromIntent(intent: Intent): WidgetLaunchRequest? {
        if (intent.action == Intent.ACTION_SEND) return null
        WidgetPage.fromAction(intent.action)?.let { return WidgetLaunchRequest(page = it) }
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
