package com.suhasofficially.vault.ui

import android.content.ActivityNotFoundException
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.suhasofficially.vault.R
import com.suhasofficially.vault.ui.theme.RestoreConfirmation
import com.suhasofficially.vault.ui.theme.formViewport
import com.suhasofficially.vault.viewmodel.MainViewModel
import com.suhasofficially.vault.viewmodel.SetupRestore

internal fun setupTransition(forward: Boolean): ContentTransform {
    val direction = if (forward) 1 else -1
    return (fadeIn(tween(150)) + slideInHorizontally(tween(180)) { direction * it / 9 })
        .togetherWith(fadeOut(tween(105)))
}

@Composable
internal fun FirstRun(vm: MainViewModel, onFinished: () -> Unit) {
    val context = LocalContext.current
    val state by vm.setupRestore.collectAsState()
    var setup by rememberSaveable { mutableStateOf(false) }
    var selected by rememberSaveable { mutableStateOf<Uri?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { selected = it }
    val fallback = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { selected = it }
    val screens = rememberSaveableStateHolder()
    val colors = MaterialTheme.colorScheme

    LaunchedEffect(state) {
        if (state == SetupRestore.COMPLETE) onFinished()
    }
    Surface(Modifier.fillMaxSize(), color = colors.background) {
        val file = selected
        when {
            state == SetupRestore.WORKING || state == SetupRestore.COMPLETE -> {
                BackHandler { /* A Room restore is in progress. */ }
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.testTag("restoringProfile"))
                }
            }
            file != null -> {
                // Returning users keep the same privacy review without entering a new name or currency.
                var accepted by rememberSaveable { mutableStateOf(booleanArrayOf(false, false, false)) }
                var confirm by rememberSaveable { mutableStateOf(false) }
                BackHandler { selected = null }
                Column(Modifier.fillMaxSize().formViewport().padding(horizontal = 22.dp, vertical = 12.dp)) {
                    IconButton(onClick = { selected = null }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.common_back))
                    }
                    SetupStepPrivacy(accepted.toList(),
                        { index, value -> accepted = accepted.copyOf().also { it[index] = value } },
                        { confirm = true }, colors.background.luminance() < .5f, colors.primary,
                        colors.onBackground, colors.onSurfaceVariant)
                }
                if (confirm) RestoreConfirmation(file,
                    onCancel = { selected = null },
                    onConfirm = { stream ->
                        selected = null
                        vm.restoreData(file, context.applicationContext, duringSetup = true, preview = stream)
                    }
                )
            }
            else -> AnimatedContent(setup, transitionSpec = { setupTransition(targetState) },
                label = "Vault setup") { editing ->
                screens.SaveableStateProvider(editing) {
                    if (editing) OnboardingSetupScreen(vm, onFinished, { setup = false })
                    else OnboardingScreen(onSkip = { setup = true }, onFinish = { setup = true },
                        onRestore = {
                            try {
                                picker.launch(arrayOf("*/*"))
                            } catch (_: ActivityNotFoundException) {
                                try {
                                    fallback.launch("*/*")
                                } catch (_: ActivityNotFoundException) {
                                    Toast.makeText(context, R.string.backup_check, Toast.LENGTH_LONG).show()
                                }
                            }
                        })
                }
            }
        }
    }
}
