package com.suhasofficially.vault.ui

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.suhasofficially.vault.R
import com.suhasofficially.vault.data.model.*
import com.suhasofficially.vault.ui.theme.*
import com.suhasofficially.vault.viewmodel.MainViewModel

internal fun Double?.draftAmount(): String =
    this?.toBigDecimal()?.stripTrailingZeros()?.toPlainString().orEmpty()

@Composable
private fun TemplateIcon(item: TransactionTemplate, categories: List<Category>) {
    val category = categories.firstOrNull { it.id == item.categoryId }
    val icon = if (item.type == "transfer") "transfer" else category?.icon ?: Services.match(item.name)
    Icon(icon?.let { IconMapper.getIconById(it) } ?: Icons.Default.Bookmark, null,
        Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
}

@Composable
internal fun PinnedTemplates(
    templates: List<TransactionTemplate>, categories: List<Category>, choose: (TransactionTemplate) -> Unit
) {
    val pinned = remember(templates) { templates.filter { it.pinned } }
    if (pinned.isEmpty()) return
    LazyRow(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(pinned, key = { it.id }) { item ->
            AssistChip(onClick = { choose(item) },
                leadingIcon = { TemplateIcon(item, categories) }, shape = MaterialTheme.shapes.extraLarge,
                label = { Text(item.name, Modifier.widthIn(max = 180.dp), maxLines = 1, overflow = TextOverflow.Ellipsis) })
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TemplatePicker(
    viewModel: MainViewModel,
    templates: List<TransactionTemplate>,
    draft: () -> TransactionTemplate,
    onUse: (TransactionTemplate) -> Unit,
    onDismiss: () -> Unit
) {
    val accounts by viewModel.activeAccounts.collectAsState()
    val categories by viewModel.categories.collectAsState()
    val symbol by viewModel.currencySymbol.collectAsState()
    val types = stringArrayResource(R.array.rule_types)
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    ModalBottomSheet(onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp).padding(bottom = 32.dp)) {
            Text(stringResource(R.string.draft_templates), style = MaterialTheme.typography.titleLarge)
            FilledTonalButton(onClick = { editingId = "" },
                modifier = Modifier.padding(vertical = 12.dp).fillMaxWidth().heightIn(min = 50.dp)) {
                Icon(Icons.Default.BookmarkAdd, null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.draft_save_template))
            }
            if (templates.isEmpty()) {
                Text(stringResource(R.string.draft_empty_templates), style = MaterialTheme.typography.bodyMedium)
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(templates, key = { it.id }) { item ->
                    val kind = types[when (item.type) { "income" -> 1; "transfer" -> 2; else -> 0 }]
                    val source = accounts.find { it.id == item.accountId }?.name
                    val dest = accounts.find { it.id == item.destinationId }?.name
                    val details = listOfNotNull(kind, item.amount?.let { formatCurrency(it, symbol).text },
                        source, dest?.let { "→ $it" }).joinToString(" · ")
                    Surface(onClick = { onUse(item) }, shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surfaceVariant) {
                        Row(Modifier.fillMaxWidth().padding(start = 14.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            TemplateIcon(item, categories)
                            Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                                Text(item.name, style = MaterialTheme.typography.titleMedium)
                                Text(details, style = MaterialTheme.typography.bodySmall)
                            }
                            IconButton({ editingId = item.id }) {
                                Icon(Icons.Default.Edit, stringResource(R.string.draft_edit_template))
                            }
                        }
                    }
                }
            }
        }
    }
    editingId?.let { id ->
        val template = remember(id) { if (id.isBlank()) draft() else templates.find { it.id == id } }
        if (template != null) TemplateEditor(viewModel, template, id.isNotBlank(),
            onDismiss = { editingId = null }, onSaved = { editingId = null; onDismiss() })
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TemplateEditor(
    viewModel: MainViewModel,
    template: TransactionTemplate,
    editing: Boolean,
    onDismiss: () -> Unit,
    onSaved: () -> Unit
) {
    val context = LocalContext.current
    val writer = rememberFormWriter()
    val accounts by viewModel.activeAccounts.collectAsState()
    val categories by viewModel.categories.collectAsState()
    var name by rememberSaveable { mutableStateOf(template.name) }
    var amount by rememberSaveable { mutableStateOf(template.amount.draftAmount()) }
    var note by rememberSaveable { mutableStateOf(template.note) }
    var type by rememberSaveable { mutableStateOf(template.type) }
    var source by rememberSaveable { mutableStateOf(template.accountId) }
    var destination by rememberSaveable { mutableStateOf(template.destinationId) }
    var category by rememberSaveable { mutableStateOf(template.categoryId) }
    var pinned by rememberSaveable { mutableStateOf(template.pinned) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    val value = amount.toDoubleOrNull()
    val valid = (source.isBlank() || accounts.any { it.id == source }) &&
        (type != "transfer" || destination.isBlank() || accounts.any { it.id == destination }) &&
        name.isNotBlank() && (amount.isBlank() || value != null && value.isFinite() && value > 0)
    val visibleCategories = categories.filter { it.type == type && it.name.trim().lowercase() !in listOf("debt", "loan") }
    VaultEntryEditor(
        title = stringResource(if (editing) R.string.draft_edit_template else R.string.draft_save_template),
        action = stringResource(R.string.ui_save), enabled = valid && !writer.busy,
        onDismiss = { if (!writer.busy) onDismiss() },
        onDelete = if (editing) ({ deleting = true }) else null,
        onSave = {
            val saved = template.copy(name = name, amount = value, type = type, note = note,
                accountId = source, categoryId = category, destinationId = destination, pinned = pinned)
            writer.submit({ viewModel.saveTemplate(saved) }) {
                Toast.makeText(context, R.string.draft_template_saved, Toast.LENGTH_SHORT).show()
                onSaved()
            }
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(stringResource(R.string.draft_template_note), style = MaterialTheme.typography.bodySmall)
            TransactionTabs(type) {
                if (it != type) {
                    type = it
                    category = ""
                    destination = ""
                }
            }
            EntryBlock(stringResource(R.string.draft_templates)) {
                PlanField(stringResource(R.string.ui_name), name) { name = it }
                PlanField(stringResource(R.string.draft_template_amount), amount, number = true) { amount = it }
                PlanField(stringResource(R.string.draft_note_optional), note) { note = it }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.draft_pin_template), Modifier.weight(1f))
                    Switch(pinned, { pinned = it })
                }
            }
            EntryBlock(stringResource(if (type == "transfer") R.string.rule_from else R.string.recurring_account_label)) {
                PlanAccounts(accounts, source) {
                    source = if (source == it) "" else it
                    if (destination == source) destination = ""
                }
                if (type == "transfer") {
                    Text(stringResource(R.string.ui_to_account))
                    PlanAccounts(accounts.filter { it.id != source }, destination) {
                        destination = if (destination == it) "" else it
                    }
                } else {
                    Text(stringResource(R.string.screen_category))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        visibleCategories.forEach { option ->
                            CategoryChip(option, category == option.id) { category = if (category == option.id) "" else option.id }
                        }
                    }
                }
                Text(stringResource(R.string.draft_select_missing), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
    if (deleting) AlertDialog(onDismissRequest = { deleting = false },
        text = { Text(stringResource(R.string.draft_delete_template)) },
        confirmButton = {
            TextButton(onClick = { writer.submit({ viewModel.deleteTemplate(template) }) { onDismiss() } }) {
                Text(stringResource(R.string.ui_delete), color = MaterialTheme.colorScheme.error)
            }
        }, dismissButton = { TextButton({ deleting = false }) { Text(stringResource(R.string.ui_cancel)) } })
}
