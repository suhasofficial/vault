package com.suhasofficially.vault.ui.theme

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.suhasofficially.vault.R

@Composable
internal fun TransactionTabs(type: String, onChange: (String) -> Unit) {
    val types = listOf("expense", "income", "transfer")
    val colors = MaterialTheme.colorScheme
    VaultSegments(
        stringArrayResource(R.array.rule_types).toList(), types.indexOf(type),
        tint = when (type) {
            "expense" -> colors.error
            "income" -> colors.incomeColor
            else -> colors.transferColor
        }
    ) { onChange(types[it]) }
}

/** Own the dialog window's insets once. Keep Save reachable even in a short split-screen window. */
@Composable
@OptIn(ExperimentalLayoutApi::class)
internal fun VaultEntryEditor(
    title: String,
    action: String,
    enabled: Boolean,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
    onDelete: (() -> Unit)? = null,
    headerAction: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(
        usePlatformDefaultWidth = false, decorFitsSystemWindows = false
    )) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            val safeInsets = WindowInsets.safeDrawing.union(WindowInsets.navigationBarsIgnoringVisibility)
            BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(safeInsets).testTag("entryViewport")) {
                Column(Modifier.fillMaxSize()) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.common_back))
                        }
                        Text(title, Modifier.weight(1f).padding(horizontal = 6.dp),
                            style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                        headerAction?.invoke()
                        if (onDelete != null) IconButton(onClick = onDelete) {
                            Icon(Icons.Default.Delete, stringResource(R.string.common_delete))
                        }
                    }
                    FloatingForm(Modifier.weight(1f), action = {
                        Button(
                            enabled = enabled, onClick = onSave,
                            shape = RoundedCornerShape(18.dp),
                            elevation = ButtonDefaults.buttonElevation(defaultElevation = 6.dp),
                            colors = ButtonDefaults.buttonColors(
                                disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                                disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("entrySave")
                        ) {
                            Icon(Icons.Default.Save, null, Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(action, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                    }, content = content)
                }
            }
        }
    }
}

/** The button floats over the form. Reserve its measured height so the final field can scroll clear. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FloatingForm(
    modifier: Modifier = Modifier,
    horizontal: Dp = 18.dp,
    spacing: Dp = 0.dp,
    alignment: Alignment.Horizontal = Alignment.Start,
    action: @Composable () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val density = LocalDensity.current
    val safe = WindowInsets.safeDrawing.union(WindowInsets.navigationBarsIgnoringVisibility)
    val scroll = rememberScrollState()
    var actionHeight by remember { mutableIntStateOf(0) }
    val clearance = if (actionHeight == 0) 100.dp else with(density) { actionHeight.toDp() } + 16.dp
    BoxWithConstraints(modifier.fillMaxSize().windowInsetsPadding(safe)) {
        // In short windows allow the whole form, including the action, to scroll.
        val inline = maxHeight < clearance + 80.dp
        // Keep every scroll target (including TalkBack and IME focus) above the action.
        val reserve = if (inline) 0.dp else clearance
        Column(
            Modifier.fillMaxSize().padding(bottom = reserve).verticalScroll(scroll)
                .padding(horizontal = horizontal).padding(top = 8.dp),
            horizontalAlignment = alignment,
            verticalArrangement = Arrangement.spacedBy(spacing)
        ) {
            content()
            if (inline) Box(Modifier.padding(top = 16.dp, bottom = 32.dp)) { action() }
            else Spacer(Modifier.height(4.dp))
        }
        if (!inline) {
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .onSizeChanged { actionHeight = it.height }
                .padding(horizontal = horizontal).padding(bottom = 32.dp)) {
                action()
            }
        }
    }
}
