package com.suhasofficially.vault.ui.theme

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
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
    content: @Composable ColumnScope.() -> Unit
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(
        usePlatformDefaultWidth = false, decorFitsSystemWindows = false
    )) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            val safeInsets = WindowInsets.safeDrawing.union(WindowInsets.navigationBarsIgnoringVisibility)
            BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(safeInsets).testTag("entryViewport")) {
                val compact = maxHeight < 280.dp
                val scroll = rememberScrollState()
                Column(if (compact) Modifier.fillMaxWidth().verticalScroll(scroll) else Modifier.fillMaxSize()) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.common_back))
                        }
                        Text(title, Modifier.weight(1f).padding(horizontal = 6.dp),
                            style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                        if (onDelete != null) IconButton(onClick = onDelete) {
                            Icon(Icons.Default.Delete, stringResource(R.string.common_delete))
                        }
                    }
                    Column(
                        (if (compact) Modifier else Modifier.weight(1f).verticalScroll(scroll))
                            .fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp),
                        content = content
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Surface(
                        color = MaterialTheme.colorScheme.background,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp)
                                .padding(top = 10.dp, bottom = 56.dp)
                                .navigationBarsPadding()
                                .imePadding()
                        ) {
                            Button(
                                enabled = enabled,
                                onClick = onSave,
                                shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .testTag("entrySave")
                            ) {
                                Icon(Icons.Default.Save, null, Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(action, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}
