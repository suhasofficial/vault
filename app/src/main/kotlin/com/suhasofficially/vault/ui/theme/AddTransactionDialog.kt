package com.suhasofficially.vault.ui

import com.suhasofficially.vault.R as VaultRes
import androidx.compose.ui.res.stringResource as vaultText
import com.suhasofficially.vault.ui.theme.*

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import coil.compose.rememberAsyncImagePainter
import com.suhasofficially.vault.data.model.*
import com.suhasofficially.vault.utils.ReceiptImageManager
import com.suhasofficially.vault.receipt.ReceiptDraft
import com.suhasofficially.vault.receipt.ReceiptInbox
import com.suhasofficially.vault.viewmodel.MainViewModel
import com.suhasofficially.vault.viewmodel.canTransfer
import java.io.File
import java.text.SimpleDateFormat
import java.util.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException

internal typealias AddEntry = (String, String, String, Double, String, String, String, String, String?, String?, String?, String?, Double?, SplitDraft?) -> Unit

@Composable
internal fun AddTransactionDialog(
    viewModel: MainViewModel,
    accounts: List<Account>,
    initialType: String = "expense",
    transaction: VaultTransaction? = null,
    initialDateMillis: Long? = null,
    receiptDraft: ReceiptDraft? = null,
    receiptInbox: ReceiptInbox? = null,
    saving: Boolean = false,
    onDismiss: () -> Unit,
    onAdd: AddEntry
) = TransactionForm(viewModel, accounts, initialType, transaction, initialDateMillis, receiptDraft, receiptInbox,
    saving, onDismiss, onAdd)

@Composable
internal fun EditTransactionDialog(viewModel: MainViewModel, transaction: VaultTransaction, onDismiss: () -> Unit) {
    val accounts by viewModel.activeAccounts.collectAsState()
    key(transaction.id) {
        TransactionForm(viewModel, accounts, transaction = transaction, onDismiss = onDismiss, onAdd = null)
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun TransactionForm(
    viewModel: MainViewModel,
    accounts: List<Account>,
    initialType: String = "expense",
    transaction: VaultTransaction? = null,
    initialDateMillis: Long? = null,
    receiptDraft: ReceiptDraft? = null,
    receiptInbox: ReceiptInbox? = null,
    saving: Boolean = false,
    onDismiss: () -> Unit,
    onAdd: AddEntry?
) {
    // Duplicate passes a transaction AND an add callback. Only Edit can change the source row.
    val original = if (onAdd == null) requireNotNull(transaction) else null
    val editing = original != null
    val legacyMove = original != null && original.internalMove && original.pairId == null && original.historyOnly != true
    val fixedAmount = legacyMove || original?.loanId != null
    val fixedType = original != null && (original.internalMove || original.debtId != null ||
        original.loanId != null || original.linkedGoalId != null || original.refundOfTransactionId != null ||
        original.isPassThrough)
    val scope = rememberCoroutineScope()
    var updating by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val isDarkMode by viewModel.isDarkMode.collectAsState()
    val currentAccent = MaterialTheme.colorScheme.primary
    
    val textColor = if (isDarkMode) Color.White else LightTextPrimary
    val dividerColor = if (isDarkMode) Color.White.copy(alpha = 0.05f) else LightDivider

    // A duplicate gets a fresh ID. Stage replacement receipts separately during edits
    // so cancelling cannot overwrite the original file. Shared drafts keep their retry ID.
    val transactionId = rememberSaveable { receiptDraft?.id ?: UUID.randomUUID().toString() }
    val currencySymbol by viewModel.currencySymbol.collectAsState()
    val imported = receiptDraft?.fields

    var name by rememberSaveable { mutableStateOf(transaction?.name ?: imported?.name.orEmpty()) }
    var description by rememberSaveable { mutableStateOf(transaction?.description ?: imported?.note.orEmpty()) }
    var amount by rememberSaveable {
        val suggestedAmount = imported?.amount.orEmpty().let { value ->
            if ('.' in value) value.substringBefore('.') + "." + value.substringAfter('.').padEnd(2, '0') else value
        }
        mutableStateOf(transaction?.let { it.amount.draftAmount() } ?: suggestedAmount)
    }
    var type by rememberSaveable { mutableStateOf(transaction?.type ?: initialType) }
    
    var dateMillis by rememberSaveable { mutableStateOf(initialDateMillis ?: transaction?.date?.toLongOrNull() ?: System.currentTimeMillis()) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var showCalculator by remember { mutableStateOf(false) }

    var setup by rememberSaveable { mutableStateOf<SetupField?>(null) }

    val categories by viewModel.categories.collectAsState()
    val filteredCategories = remember(categories,type) {
        categories.filter { it.type == type && !it.name.trim().equals("Debt", true) && !it.name.trim().equals("Loan", true) }
    }
    var selectedCategoryId by rememberSaveable { mutableStateOf<String?>(null) }
    var explicitChoices by rememberSaveable { mutableStateOf(false) }
    var pickedCategory by rememberSaveable(type) { mutableStateOf(false) }
    val rules by viewModel.merchantRules.all.collectAsState()
    val suggestions by viewModel.suggest.collectAsState()
    val automatic = if (suggestions && !editing && !explicitChoices && !pickedCategory) {
        rules.firstOrNull { it.matches(name, type) }?.categoryId
    } else null
    val selectedCategory = filteredCategories.firstOrNull { it.id == automatic }
        ?: filteredCategories.firstOrNull { it.id == selectedCategoryId }
    
    val debts by viewModel.debts.collectAsState()
    val loans by viewModel.loans.collectAsState()
    var pendingBalance by rememberSaveable { mutableStateOf<BalanceDraft?>(null) }
    val openDebts = remember(debts) { debts.filter { !it.isSettled && it.remainingAmount > 0 } }
    val openLoans = remember(loans) { loans.filter { it.isActive && it.remainingAmount > 0 } }
    val activeDebts = remember(openDebts, type) { openDebts.filter { it.repaymentType == type } }
    val activeLoans = remember(openLoans, type) { openLoans.filter { it.repaymentType == type } }
    var debtId by rememberSaveable { mutableStateOf<String?>(null) }
    var loanId by rememberSaveable { mutableStateOf<String?>(null) }
    var interest by rememberSaveable { mutableStateOf("") }
    var debtExpanded by rememberSaveable { mutableStateOf(false) }
    var loanExpanded by rememberSaveable { mutableStateOf(false) }
    var selectedAccountId by rememberSaveable { mutableStateOf(transaction?.accountId ?: "") }
    val draft = pendingBalance?.takeIf { it.id == debtId || it.id == loanId }
    val selectedDebt = draft?.takeIf { it.id == debtId }?.debt(type, selectedAccountId, dateMillis)
        ?: activeDebts.firstOrNull { it.id == debtId }
    val selectedLoan = draft?.takeIf { it.id == loanId }?.loan(type, selectedAccountId, dateMillis)
        ?: activeLoans.firstOrNull { it.id == loanId }
    val linkName = selectedDebt?.personName ?: selectedLoan?.name
    val linked = debtId != null || loanId != null
    val choosingPayment = !editing && type != "transfer" && (loanExpanded || debtExpanded)

    // Receipt logic
    var receiptImagePath by rememberSaveable { mutableStateOf(transaction?.receiptImagePath ?: receiptDraft?.attachment?.absolutePath) }
    var tempCameraUri by remember { mutableStateOf<Uri?>(null) }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        if (success && tempCameraUri != null) {
            val path = ReceiptImageManager.saveImageFromUri(context, tempCameraUri!!, transactionId, receiptDraft?.folder)
            if (path != null) receiptImagePath = path
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
        if (isGranted) {
            val tempFile = File(context.cacheDir, "temp_receipt_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", tempFile)
            tempCameraUri = uri
            cameraLauncher.launch(uri)
        } else {
            Toast.makeText(context, context.getString(VaultRes.string.ui_camera_permission_is_required_to_take_receipt), Toast.LENGTH_LONG).show()
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let {
            val path = ReceiptImageManager.saveFileFromUri(context, it, transactionId, receiptDraft?.folder)
            if (path != null) receiptImagePath = path
        }
    }

    val fileLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            val path = ReceiptImageManager.saveFileFromUri(context, it, transactionId, receiptDraft?.folder)
            if (path != null) receiptImagePath = path
        }
    }

    LaunchedEffect(filteredCategories, transaction, type) {
        if (selectedCategory == null && selectedCategoryId == null && !explicitChoices) {
            selectedCategoryId = when {
                original?.type == type -> filteredCategories.firstOrNull { it.name == original.category }?.id
                imported != null -> filteredCategories.singleOrNull()?.id
                    ?: filteredCategories.firstOrNull { it.name.equals("Other", true) }?.id
                else -> filteredCategories.firstOrNull { it.name == transaction?.category }?.id
                    ?: filteredCategories.firstOrNull()?.id
            }
        }


    }

    var targetAccountId by rememberSaveable { mutableStateOf("") }

    val selectableAccounts = remember(accounts) { accounts.filterNot { it.isArchived } }
    val destinations = selectableAccounts.filter { it.id != selectedAccountId }
    LaunchedEffect(selectableAccounts, selectedAccountId) {
        if (!explicitChoices && transaction == null && selectedAccountId.isBlank()) {
            selectedAccountId = if (imported != null) imported.matchingAccount(selectableAccounts).orEmpty()
                else viewModel.preferredWallet(type, selectableAccounts)
        }
        if (targetAccountId == selectedAccountId || (targetAccountId.isBlank() && !explicitChoices)) {
            targetAccountId = destinations.firstOrNull()?.id.orEmpty()
        }
    }

    if (showDatePicker) {
        TransactionDatePickerBottomSheet(
            initialDateMillis = dateMillis,
            isDarkMode = isDarkMode,
            accentColor = currentAccent,
            onDismiss = { showDatePicker = false },
            onDateConfirm = { newMillis ->
                dateMillis = newMillis
            }
        )
    }

    if (showTimePicker) {
        TransactionTimePickerBottomSheet(
            initialDateMillis = dateMillis,
            isDarkMode = isDarkMode,
            accentColor = currentAccent,
            onDismiss = { showTimePicker = false },
            onTimeConfirm = { hour, minute ->
                val cal = Calendar.getInstance().apply { timeInMillis = dateMillis }
                cal.set(Calendar.HOUR_OF_DAY, hour)
                cal.set(Calendar.MINUTE, minute)
                dateMillis = cal.timeInMillis
            }
        )
    }

    if (showCalculator) {
        EntryCalculator(amount, dismiss = { showCalculator = false }) {
            amount = it
            showCalculator = false
        }
    }



    val templates by viewModel.templates.collectAsState()
    var showTemplates by rememberSaveable { mutableStateOf(false) }
    var replaceId by rememberSaveable { mutableStateOf<String?>(null) }

    var split by rememberSaveable { mutableStateOf<SplitDraft?>(null) }
    val editingSplit = original?.sharedAmount != null
    val existingShares = remember(debts, original?.id) {
        if (editingSplit) debts.filter { it.linkedTransactionId == original?.id && it.id.startsWith("split:") }
        else emptyList()
    }
    LaunchedEffect(editingSplit,existingShares) {
        if (editingSplit && split == null && existingShares.isNotEmpty()) {
            split = SplitDraft(requireNotNull(original).amount,
                existingShares.associate { it.personName to cents(it.amount) }, existingShares.first().dueDate,
                phones = existingShares.associate { it.personName to it.phoneNumber })
        }
    }
    fun applyTemplate(item: TransactionTemplate) {
        split = null
        type = item.type
        name = item.name
        amount = item.amount.draftAmount()
        description = item.note
        explicitChoices = true
        selectedAccountId = item.accountId
        targetAccountId = item.destinationId
        selectedCategoryId = item.categoryId.takeIf { it.isNotBlank() }
        pendingBalance = null
        loanId = null
        debtId = null
        loanExpanded = false
        debtExpanded = false
        interest = ""
        dateMillis = initialDateMillis ?: System.currentTimeMillis()
        replaceId = null
    }
    fun resetPayment() {
        if (name == linkName && imported == null) name = ""
        pendingBalance = null
        debtId = null
        loanId = null
        interest = ""
    }
    fun changeDirection(direction: String) {
        if (direction == type) return
        resetPayment()
        type = direction
        selectedCategoryId = null
        explicitChoices = false
    }
    fun chooseTemplate(item: TransactionTemplate) {
        showTemplates = false
        if (name.isNotBlank() || amount.isNotBlank() || description.isNotBlank() ||
            selectedLoan != null || selectedDebt != null) replaceId = item.id
        else applyTemplate(item)
    }
    // Never replace a receipt draft or attach its image to an unrelated payment.
    val allowTemplates = receiptDraft == null && receiptImagePath == null && transaction == null &&
        selectedLoan == null && selectedDebt == null
    val evaluated = remember(amount) { calculateAmount(amount) }
    val amountVal = if (original != null && amount == original.amount.draftAmount()) original.amount
        else evaluated?.toDouble() ?: 0.0
    val hasCategory = fixedType || (!explicitChoices && (imported == null || filteredCategories.isEmpty()) &&
        selectedCategoryId == null) || type == "transfer" ||
        selectedCategory != null || selectedDebt != null || selectedLoan != null
    val interestAmount = interest.replace(',', '.').toDoubleOrNull()?.takeIf {
        it.isFinite() && it >= 0 && money(it) == it
    }
    val principal = if (selectedLoan == null) null else interestAmount?.let { money(amountVal - it) }
    val validLoan = selectedLoan?.let { loan -> loan.repaymentType == type &&
        interestAmount != null && interestAmount in 0.0..amountVal &&
        money(amountVal - interestAmount) <= loan.remainingAmount } ?: true
    val validDebt = selectedDebt?.let { it.repaymentType == type && amountVal <= it.remainingAmount } ?: true
    val splitValid = split == null || (type == "expense" && debtId == null && loanId == null && split?.total == amountVal)
    val isSaveEnabled = (!editingSplit || (split != null && existingShares.isNotEmpty())) && splitValid && (debtId == null || selectedDebt != null) && (loanId == null || selectedLoan != null) &&
        (!choosingPayment || (if (debtExpanded) selectedDebt != null else selectedLoan != null)) &&
        validLoan && validDebt && !saving && !updating && name.isNotBlank() && amountVal.isFinite() && amountVal > 0 &&
        hasCategory && selectableAccounts.any { it.id == selectedAccountId } &&
        (editing || type != "transfer" || (canTransfer(selectedAccountId, targetAccountId) &&
            destinations.any { it.id == targetAccountId }))
    var pickedAccount by rememberSaveable { mutableStateOf(false) }
    var warning by remember { mutableStateOf<VaultTransaction?>(null) }
    var pending by remember { mutableStateOf<(() -> Unit)?>(null) }
    warning?.let { match ->
        AlertDialog(onDismissRequest = { warning = null; pending = null },
            title = { Text(vaultText(VaultRes.string.possible_duplicate)) },
            text = { Text(match.name + " · " + displayMoney(match.amount,currencySymbol) + "\n" +
                match.category + " · " + java.text.DateFormat.getDateTimeInstance().format(java.util.Date(match.date.toLong()))) },
            confirmButton = { TextButton(onClick = {
                val submit = pending
                pending = null
                warning = null
                submit?.invoke()
            }) { Text(vaultText(VaultRes.string.save_anyway)) } },
            dismissButton = { TextButton(onClick = { warning = null; pending = null }) { Text(vaultText(android.R.string.cancel)) } })
    }
    VaultEntryEditor(
        title = vaultText(if (!editing) VaultRes.string.ui_add_transaction else VaultRes.string.ui_edit_transaction),
        action = vaultText(if (linked) VaultRes.string.post_payment else if (!editing) VaultRes.string.choice_add_transaction else VaultRes.string.choice_update_transaction),
        // Reserve the action's hit area only while this form offers a plan payment.
        keepFieldsAboveAction = !editing && type != "transfer" && split == null &&
            (selectableAccounts.isNotEmpty() || linked || choosingPayment),
        extraBottom = if (editingSplit) 12.dp else 0.dp,
        enabled = isSaveEnabled, onDismiss = { if (!updating) onDismiss() },
        headerAction = {
            if (allowTemplates) IconButton(onClick = { showTemplates = true }) {
                Icon(Icons.Default.Bookmarks, contentDescription = vaultText(VaultRes.string.draft_templates))
            }
        },
        onSave = {
            if (onAdd == null) {
                val old = requireNotNull(original)
                if (!updating) {
                    val category = when {
                        fixedType -> old.category
                        selectedCategory != null -> selectedCategory.name
                        type == old.type -> old.category
                        else -> "Other"
                    }
                    val updated = old.copy(name = name, description = description, amount = amountVal,
                        type = type, category = category, accountId = selectedAccountId,
                        date = dateMillis.toString(), receiptImagePath = receiptImagePath)
                    updating = true
                    scope.launch(Dispatchers.Main.immediate) {
                        try {
                            if (editingSplit) viewModel.editSplit(old,updated,requireNotNull(split),existingShares)
                            else viewModel.saveTransactionEdit(old, updated)
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            Toast.makeText(context, VaultRes.string.post_failed, Toast.LENGTH_LONG).show()
                            return@launch
                        } finally {
                            updating = false
                        }
                        Toast.makeText(context, VaultRes.string.ui_transaction_updated, Toast.LENGTH_SHORT).show()
                        onDismiss()
                    }
                }
            } else if (type == "transfer") {
                onAdd(transactionId, name.ifEmpty { "Transfer" }, description, amountVal, "transfer", "Transfer", "$selectedAccountId->$targetAccountId", dateMillis.toString(), null, null, null, receiptImagePath, null, null)
            } else {
                val finalCategory = if (selectedDebt != null) "Debt" else if (selectedLoan != null) "Loan" else (selectedCategory?.name ?: "Other")
                if (linked) {
                    if (!updating && isSaveEnabled && linkName != null) {
                        val row = VaultTransaction(transactionId, name, description, amountVal, type, finalCategory,
                            selectedAccountId, dateMillis.toString(), loanId = selectedLoan?.id,
                            debtId = selectedDebt?.id, receiptImagePath = receiptImagePath, principalPaid = principal)
                        val createBalance = draft != null
                        if (receiptDraft != null) {
                            requireNotNull(receiptInbox).confirm(receiptDraft, row.receiptImagePath) { path ->
                                viewModel.postPlanPayment(row.copy(receiptImagePath = path), selectedDebt, selectedLoan, createBalance)
                            }
                        } else {
                            updating = true
                            scope.launch {
                                try {
                                    viewModel.postPlanPayment(row, selectedDebt, selectedLoan, createBalance)
                                } catch (cancelled: CancellationException) {
                                    throw cancelled
                                } catch (_: Exception) {
                                    Toast.makeText(context, VaultRes.string.post_failed, Toast.LENGTH_LONG).show()
                                    return@launch
                                } finally {
                                    updating = false
                                }
                                onDismiss()
                            }
                        }
                    }
                } else if (!updating && pending == null) {
                    val merchant = name
                    val memo = description
                    val wallet = selectedAccountId
                    val stamp = dateMillis
                    val direction = type
                    val allocation = split
                    val receipt = receiptImagePath
                    val submit: () -> Unit = {
                        onAdd(transactionId, merchant, memo, amountVal, direction, finalCategory, wallet, stamp.toString(), null, null, null, receipt, null, allocation)
                    }
                    updating = true
                    scope.launch {
                        try {
                            val match = viewModel.duplicate(wallet, amountVal, direction, merchant, stamp)
                            if (debtId == null && loanId == null && !debtExpanded && !loanExpanded &&
                                allocation == split && merchant == name && memo == description && wallet == selectedAccountId &&
                                stamp == dateMillis && direction == type && receipt == receiptImagePath &&
                                calculateAmount(amount)?.toDouble() == amountVal &&
                                (selectedCategory?.name ?: "Other") == finalCategory) {
                                if (match == null) submit() else { pending = submit; warning = match }
                            }
                        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                        catch (_: Exception) { Toast.makeText(context, VaultRes.string.post_failed, Toast.LENGTH_SHORT).show() }
                        finally { updating = false }
                    }
                }
            }
        }
    ) {
        val splitControls: @Composable () -> Unit = {
            if (editingSplit && split == null) LinearProgressIndicator(Modifier.fillMaxWidth())
            if ((!editing || (editingSplit && split != null)) && type == "expense" && debtId == null && loanId == null &&
                amountVal > 0 && amountVal.isFinite()) {
                SplitExpense(viewModel, VaultTransaction(transactionId,name,description,amountVal,type,
                    selectedCategory?.name.orEmpty(),selectedAccountId,dateMillis.toString()),
                    currencySymbol, {}, initial = split, previous = existingShares) { split = it }
            }
            split?.let { plan ->
                if (splitValid) {
                    MoneyLine(vaultText(VaultRes.string.split_me),displayMoney(
                        money(plan.total - plan.shares.values.sum() / 100.0),currencySymbol),true)
                    plan.shares.forEach { (friend, amount) -> MoneyLine(friend,displayMoney(amount / 100.0,currencySymbol)) }
                } else Text(vaultText(if (type == "expense" && debtId == null && loanId == null)
                    VaultRes.string.split_recheck else VaultRes.string.split_changed),
                    color = MaterialTheme.colorScheme.error)
            }
            if (!editing && split != null) TextButton(onClick = { split = null }) { Text(vaultText(VaultRes.string.split_remove)) }
        }
        if (editingSplit) {
            EntryBlock(vaultText(VaultRes.string.split_breakdown)) { splitControls() }
        } else if (fixedType) {
            TransactionSectionHeading(
                if (original.internalMove) Icons.Default.SwapHoriz else Icons.Default.Link,
                if (original.internalMove) vaultText(VaultRes.string.screen_transfer) else original.category
            )
        } else TransactionTabs(type, allowTransfer = !editing) {
            changeDirection(it)
            if (it == "transfer") {
                debtExpanded = false
                loanExpanded = false
            }
        }
        if (allowTemplates) {
            val shortcuts = remember(templates, accounts) {
                val hidden = accounts.filter { it.isArchived }.mapTo(mutableSetOf()) { it.id }
                templates.filterNot { it.accountId in hidden || it.destinationId in hidden }
            }
            PinnedTemplates(shortcuts, categories, ::chooseTemplate)
        }
        if (explicitChoices && (selectableAccounts.none { it.id == selectedAccountId } || !hasCategory ||
                type == "transfer" && destinations.none { it.id == targetAccountId })) {
            Text(vaultText(VaultRes.string.draft_select_missing), Modifier.padding(top = 8.dp),
                style = MaterialTheme.typography.bodySmall, color = currentAccent)
        }
        Spacer(Modifier.height(16.dp))
        if (receiptDraft != null) {
            val message = when {
                receiptDraft.fields.unconfirmed -> vaultText(VaultRes.string.draft_hint_0)
                receiptDraft.attachmentFailed -> vaultText(VaultRes.string.draft_hint_1)
                receiptDraft.fields.amount.isBlank() -> vaultText(VaultRes.string.draft_hint_2)
                else -> vaultText(VaultRes.string.draft_hint_3)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Receipt, null, tint = currentAccent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(message, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                receiptImagePath?.let { path ->
                    TextButton(onClick = { ReceiptImageManager.openFile(context, path) }) {
                        Text(vaultText(VaultRes.string.ui_view_receipt))
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }

        val sentences = KeyboardOptions(capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Sentences)
        EntryBlock(vaultText(VaultRes.string.recurring_name_label)) {
            OutlinedTextField(
                value = name, onValueChange = { name = it }, singleLine = true,
                modifier = Modifier.fillMaxWidth(), keyboardOptions = sentences,
                label = { Text(vaultText(VaultRes.string.ui_what_is_this_for)) }
            )
            if (!editing && !explicitChoices && type != "transfer" && loanId == null && debtId == null) {
                MerchantChoices(viewModel, name, type, selectableAccounts, currencySymbol, filteredCategories, !pickedCategory) { item ->
                    name = item.name
                    if (!pickedAccount && (imported == null || selectedAccountId.isBlank())) selectedAccountId = item.accountId
                    if (!pickedCategory) filteredCategories.firstOrNull { it.name == item.category }?.let { selectedCategoryId = it.id }
                }
            }
            val amountFocus = LocalFocusManager.current
            val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
            OutlinedTextField(
                value = amount, readOnly = fixedAmount, onValueChange = {
                    val value = it.replace(',', '.')
                    if (value.length <= 96 && value.all { c -> c in "0123456789.+-*/ ×÷" }) amount = value
                },
                modifier = Modifier.fillMaxWidth(), singleLine = true,
                label = { Text(vaultText(VaultRes.string.recurring_amount_label, currencySymbol)) },
                textStyle = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                trailingIcon = {
                    if (!fixedAmount) IconButton(onClick = {
                        amountFocus.clearFocus()
                        keyboard?.hide()
                        showCalculator = true
                    }) {
                        Icon(Icons.Default.Calculate, vaultText(VaultRes.string.ui_calculator), tint = currentAccent)
                    }
                }
            )
            if (!fixedAmount && (amount.any { it in "+-*/×÷" } || (amount.isNotBlank() && evaluated == null))) {
                Text(if (evaluated == null || amountVal <= 0) vaultText(VaultRes.string.v_calc_error)
                    else vaultText(VaultRes.string.v_calc_result, displayMoney(amountVal, currencySymbol)),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
            }
            OutlinedTextField(
                value = description, onValueChange = { description = it },
                modifier = Modifier.fillMaxWidth(), keyboardOptions = sentences,
                label = { Text(vaultText(VaultRes.string.ui_add_a_note_optional)) }
            )
            
            val pickerFocus = LocalFocusManager.current
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Date Field Card
                Surface(
                    enabled = !legacyMove,
                    onClick = { pickerFocus.clearFocus(); showDatePicker = true },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    color = if (isDarkMode) Color.White.copy(alpha = 0.05f) else Color(0xFFF3F4F6),
                    border = BorderStroke(1.dp, if (isDarkMode) Color.White.copy(alpha = 0.08f) else Color(0xFFE5E7EB))
                ) {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.CalendarToday,
                                contentDescription = null,
                                tint = if (isDarkMode) Color.White.copy(alpha = 0.6f) else Color.DarkGray,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = vaultText(VaultRes.string.screen_date),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isDarkMode) Color.White.copy(alpha = 0.6f) else Color.DarkGray,
                                fontSize = 11.sp
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = SimpleDateFormat("MM/dd/yyyy", Locale.getDefault()).format(Date(dateMillis)),
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp
                            ),
                            color = textColor
                        )
                    }
                }

                // Time Field Card
                Surface(
                    enabled = !legacyMove,
                    onClick = { pickerFocus.clearFocus(); showTimePicker = true },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    color = if (isDarkMode) Color.White.copy(alpha = 0.05f) else Color(0xFFF3F4F6),
                    border = BorderStroke(1.dp, if (isDarkMode) Color.White.copy(alpha = 0.08f) else Color(0xFFE5E7EB))
                ) {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.AccessTime,
                                contentDescription = null,
                                tint = if (isDarkMode) Color.White.copy(alpha = 0.6f) else Color.DarkGray,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = vaultText(VaultRes.string.draft_time),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isDarkMode) Color.White.copy(alpha = 0.6f) else Color.DarkGray,
                                fontSize = 11.sp
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(dateMillis)),
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp
                            ),
                            color = textColor
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // ACCOUNT CONTAINER CARD
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = if (isDarkMode) VaultSurfaceElevated else Color(0xFFF9FAFB),
            border = BorderStroke(1.dp, if (isDarkMode) Color.White.copy(alpha = 0.05f) else Color(0xFFE5E7EB)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                TransactionSectionHeading(
                    Icons.Default.AccountBalanceWallet,
                    vaultText(if (type == "transfer") VaultRes.string.rule_from else VaultRes.string.recurring_account_label)
                )

                if (selectableAccounts.isEmpty()) {
                    Text(vaultText(VaultRes.string.rule_need_wallet), color = textColor, fontSize = 13.sp)
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    selectableAccounts.forEach { acc ->
                        if (!legacyMove || selectedAccountId == acc.id) {
                            AccountChip(acc, selectedAccountId == acc.id) { pickedAccount = true; selectedAccountId = acc.id }
                        }
                    }
                    if (!legacyMove) AddChip(SetupField.Account) { setup = SetupField.Account }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // TRANSFER DESTINATION ACCOUNT (IF TYPE == TRANSFER) OR CATEGORY CONTAINER CARD
        if (!editing && type == "transfer") {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = if (isDarkMode) VaultSurfaceElevated else Color(0xFFF9FAFB),
                border = BorderStroke(1.dp, if (isDarkMode) Color.White.copy(alpha = 0.05f) else Color(0xFFE5E7EB)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    TransactionSectionHeading(
                        Icons.Default.SwapHoriz,
                        vaultText(VaultRes.string.rule_to)
                    )

                    if (destinations.isEmpty()) {
                        Text(vaultText(VaultRes.string.draft_add_destination), color = textColor, fontSize = 13.sp)
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        destinations.forEach { acc ->
                            AccountChip(acc, targetAccountId == acc.id) { targetAccountId = acc.id }
                        }
                        AddChip(SetupField.Destination) { setup = SetupField.Destination }
                    }
                }
            }
        } else if (linked) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(if (linkName != null) vaultText(VaultRes.string.plan_payment_heading, linkName)
                    else vaultText(VaultRes.string.plan_stale), Modifier.weight(1f), color = currentAccent)
                TextButton(onClick = {
                    resetPayment()
                    debtExpanded = false
                    loanExpanded = false
                }) { Text(vaultText(VaultRes.string.ui_clear)) }
            }
        } else if (!fixedType) {
            // CATEGORY CONTAINER CARD
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = if (isDarkMode) VaultSurfaceElevated else Color(0xFFF9FAFB),
                border = BorderStroke(1.dp, if (isDarkMode) Color.White.copy(alpha = 0.05f) else Color(0xFFE5E7EB)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    TransactionSectionHeading(
                        Icons.Default.Category,
                        vaultText(VaultRes.string.screen_category)
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (original?.type == type && selectedCategoryId == null &&
                            filteredCategories.none { it.name == original.category }) {
                            Text(original.category, color = currentAccent)
                        }
                        filteredCategories.forEach { category ->
                            CategoryChip(category, selectedCategory?.id == category.id) { pickedCategory = true; selectedCategoryId = category.id }
                        }
                        AddChip(SetupField.Category) { setup = SetupField.Category }
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        if (!editing && !linked && !choosingPayment) splitControls()

        if (!editing && type != "transfer" && split == null) {
            fun choosePlan(debt: Debt?, loan: Loan?, prepared: BalanceDraft? = null) {
                if (debt?.id == debtId && loan?.id == loanId) return
                pendingBalance = prepared
                val title = debt?.personName ?: requireNotNull(loan).name
                if (name.isBlank() || name == linkName) name = title
                val source = debt?.accountId ?: loan?.accountId
                if (!pickedAccount && imported == null && transaction == null && !explicitChoices &&
                    source != null && selectableAccounts.any { it.id == source }) selectedAccountId = source
                debtId = debt?.id
                loanId = loan?.id
                interest = if (loan?.interestRate == 0.0) "0" else ""
                // A typed amount (including a shared receipt or a partial payment) is authoritative.
                if (amount.isBlank()) {
                    if (loan != null && loan.emiAmount > 0) amount = loan.emiAmount.draftAmount()
                    if (debt != null) amount = debt.remainingAmount.draftAmount()
                }
            }
            ExpandableSection(
                icon = Icons.Default.Handshake, title = vaultText(VaultRes.string.ui_debt),
                subtitle = selectedDebt?.personName ?: vaultText(VaultRes.string.select_debt),
                isExpanded = debtExpanded, isDarkMode = isDarkMode, accentColor = currentAccent,
                onToggle = { debtExpanded = !debtExpanded; loanExpanded = false }
            ) {
                PaymentPicker(loan = false, type,
                    openDebts.count { it.repaymentType == "expense" },
                    openDebts.count { it.repaymentType == "income" },
                    ::changeDirection, ::resetPayment, { prepared -> choosePlan(prepared.debt(type, selectedAccountId, dateMillis), null, prepared) }) {
                    if (draft != null && selectedDebt != null) {
                        PaymentChoice(draft.name, draft.balance, true, currencySymbol, "preparedDebt", ::resetPayment)
                    }
                    activeDebts.forEach { debt ->
                        PaymentChoice(debt.personName, debt.remainingAmount, debt.id == debtId,
                            currencySymbol, "payDebt-" + debt.id) { choosePlan(debt, null) }
                    }
                }
            }
            ExpandableSection(
                icon = Icons.Default.AccountBalance, title = vaultText(VaultRes.string.ui_loan),
                subtitle = selectedLoan?.name ?: vaultText(VaultRes.string.select_loan),
                isExpanded = loanExpanded, isDarkMode = isDarkMode, accentColor = currentAccent,
                onToggle = { loanExpanded = !loanExpanded; debtExpanded = false }
            ) {
                PaymentPicker(loan = true, type,
                    openLoans.count { it.repaymentType == "expense" },
                    openLoans.count { it.repaymentType == "income" },
                    ::changeDirection, ::resetPayment, { prepared -> choosePlan(null, prepared.loan(type, selectedAccountId, dateMillis), prepared) }) {
                    if (draft != null && selectedLoan != null) {
                        PaymentChoice(draft.name, draft.balance, true, currencySymbol, "preparedLoan", ::resetPayment)
                    }
                    activeLoans.forEach { loan ->
                        PaymentChoice(loan.name, loan.remainingAmount, loan.id == loanId,
                            currencySymbol, "payLoan-" + loan.id) { choosePlan(null, loan) }
                    }
                }
            }
            if (draft != null) {
                Text(vaultText(VaultRes.string.plan_pending), style = MaterialTheme.typography.bodySmall)
            }
            if (selectedLoan != null) {
                OutlinedTextField(value = interest, onValueChange = { interest = it.replace(',', '.') },
                    modifier = Modifier.fillMaxWidth().testTag("paymentInterest"), singleLine = true,
                    label = { Text(vaultText(VaultRes.string.payment_interest)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = !validLoan && interest.isNotBlank(),
                    supportingText = {
                        Text(when {
                            !validLoan || principal == null -> vaultText(VaultRes.string.check_split)
                            principal == 0.0 && amountVal > 0 -> vaultText(VaultRes.string.plan_only_interest)
                            else -> ""
                        })
                    })
            }
            val remaining = selectedDebt?.remainingAmount ?: selectedLoan?.remainingAmount
            if (remaining != null) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (selectedLoan != null) {
                        AssistChip(onClick = { interest = "0" }, label = { Text(vaultText(VaultRes.string.plan_no_interest)) })
                    }
                    AssistChip(onClick = { amount = money(remaining + (interestAmount ?: 0.0)).draftAmount() },
                        enabled = selectedLoan == null || interestAmount != null,
                        label = { Text(vaultText(VaultRes.string.plan_full)) })
                }
            }
            if (!validDebt) Text(vaultText(VaultRes.string.plan_too_much), color = MaterialTheme.colorScheme.error)
            else if (remaining != null && validLoan && amountVal > 0) {
                val visible by viewModel.isBalanceVisible.collectAsState()
                val wallet = selectableAccounts.firstOrNull { it.id == selectedAccountId }
                if (visible && wallet != null && amountVal.isFinite()) {
                    val delta = if (type == "income") amountVal else -amountVal
                    val after = (wallet.balance.toBigDecimal() + delta.toBigDecimal()).toDouble()
                    Text(vaultText(VaultRes.string.payment_wallet_change, wallet.name,
                        formatCurrency(wallet.balance, currencySymbol).text, formatCurrency(after, currencySymbol).text),
                        modifier = Modifier.testTag("paymentWallet"), style = MaterialTheme.typography.bodyMedium)
                    if (principal != null) Text(vaultText(VaultRes.string.split_amounts,
                        formatCurrency(principal, currencySymbol).text,
                        formatCurrency(money(amountVal - principal), currencySymbol).text),
                        style = MaterialTheme.typography.bodySmall)
                }
                val next = money(remaining - (principal ?: amountVal))
                Text(vaultText(VaultRes.string.plan_after, formatCurrency(next, currencySymbol).text),
                    modifier = Modifier.padding(vertical = 10.dp).testTag("paymentRemaining"),
                    color = currentAccent, style = MaterialTheme.typography.titleSmall)
            }
        }
        if (!editing) Spacer(modifier = Modifier.height(24.dp))

        if (legacyMove) return@VaultEntryEditor
        // RECEIPT SECTION
        SectionHeader(vaultText(VaultRes.string.ui_receipt), isDarkMode, color = currentAccent)
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ReceiptOptionButton(
                icon = Icons.Default.PhotoCamera,
                label = vaultText(VaultRes.string.ui_camera),
                accentColor = currentAccent,
                modifier = Modifier.weight(1f),
                onClick = {
                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                        val tempFile = File(context.cacheDir, "temp_receipt_${System.currentTimeMillis()}.jpg")
                        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", tempFile)
                        tempCameraUri = uri
                        cameraLauncher.launch(uri)
                    } else {
                        permissionLauncher.launch(Manifest.permission.CAMERA)
                    }
                }
            )
            ReceiptOptionButton(
                icon = Icons.Default.Image,
                label = vaultText(VaultRes.string.ui_gallery),
                accentColor = currentAccent,
                modifier = Modifier.weight(1f),
                onClick = { galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
            )
            ReceiptOptionButton(
                icon = Icons.Default.Description,
                label = vaultText(VaultRes.string.ui_file),
                accentColor = currentAccent,
                modifier = Modifier.weight(1f),
                onClick = { fileLauncher.launch(arrayOf("image/*", "application/pdf")) }
            )
        }

        if (receiptImagePath != null) {
            Spacer(modifier = Modifier.height(16.dp))
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .border(1.dp, dividerColor, RoundedCornerShape(12.dp))
            ) {
                if (ReceiptImageManager.isPdf(receiptImagePath)) {
                    Box(
                        modifier = Modifier.fillMaxSize().background(Color.DarkGray),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = vaultText(VaultRes.string.ui_pdf_receipt), tint = Color.White)
                    }
                } else {
                    Image(
                        painter = rememberAsyncImagePainter(receiptImagePath),
                        contentDescription = vaultText(VaultRes.string.ui_receipt_preview),
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }
                IconButton(
                    onClick = { receiptImagePath = null },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .size(20.dp)
                        .background(Color.Black.copy(alpha = 0.6f), CircleShape)
                ) {
                    Icon(Icons.Default.Close, contentDescription = vaultText(VaultRes.string.ui_remove), tint = Color.White, modifier = Modifier.size(12.dp))
                }
            }
            Text(
                text = (if (ReceiptImageManager.isPdf(receiptImagePath)) "PDF · " else "") + vaultText(VaultRes.string.ui_receipt_attached),
                color = currentAccent,
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

    }
    if (allowTemplates && showTemplates) {
        TemplatePicker(viewModel, templates, draft = {
            TransactionTemplate(name = name, type = type, amount = amountVal.takeIf { it.isFinite() && it > 0 },
                accountId = selectedAccountId, categoryId = selectedCategory?.id.orEmpty(),
                destinationId = if (type == "transfer") targetAccountId else "", note = description)
        }, onUse = ::chooseTemplate, onDismiss = { showTemplates = false })
    }
    templates.firstOrNull { it.id == replaceId }?.let { item ->
        AlertDialog(onDismissRequest = { replaceId = null },
            title = { Text(vaultText(VaultRes.string.draft_replace)) },
            text = { Text(vaultText(VaultRes.string.draft_replace_body)) },
            confirmButton = { TextButton({ applyTemplate(item) }) {
                Text(vaultText(VaultRes.string.draft_use_template))
            } }, dismissButton = { TextButton({ replaceId = null }) { Text(vaultText(VaultRes.string.ui_cancel)) } })
    }
    setup?.let { field ->
        TransactionSetup(field, type, viewModel, onCancel = { setup = null }) { id ->
            when (field) {
                SetupField.Account -> { selectedAccountId = id; pickedAccount = true }
                SetupField.Destination -> targetAccountId = id
                SetupField.Category -> { selectedCategoryId = id; pickedCategory = true }
            }
            setup = null
        }
    }
}

@Composable
private fun TransactionSectionHeading(icon: ImageVector, title: String) {
    val accent = MaterialTheme.colorScheme.primary
    Row(
        Modifier.fillMaxWidth().padding(bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            Modifier.size(32.dp).background(accent.copy(alpha = 0.15f), RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
        }
        Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold,
            fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurface)
    }
}

// A picker should measure its content, unlike a full-screen entry form. On short
// screens only the picker scrolls, leaving both actions reachable.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TransactionPickerSheet(
    isDarkMode: Boolean,
    title: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    content: @Composable () -> Unit
) {
    ModalBottomSheet(
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        onDismissRequest = onDismiss,
        containerColor = if (isDarkMode) VaultSurfaceElevated else Color.White,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            Column(
                Modifier.fillMaxWidth().heightIn(max = maxHeight * 0.84f)
                    .testTag("transactionPicker").padding(bottom = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(title, Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    content()
                }
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 18.dp).padding(top = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)
                        .heightIn(min = 48.dp).testTag("pickerCancel")) {
                        Text(vaultText(VaultRes.string.ui_cancel), color = MaterialTheme.colorScheme.onSurface)
                    }
                    Button(onClick = { onConfirm(); onDismiss() }, modifier = Modifier.weight(1f)
                        .heightIn(min = 48.dp).testTag("pickerDone")) {
                        Text(vaultText(VaultRes.string.ui_done), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionDatePickerBottomSheet(
    initialDateMillis: Long,
    isDarkMode: Boolean,
    accentColor: Color,
    onDismiss: () -> Unit,
    onDateConfirm: (Long) -> Unit
) {
    val zone = java.time.ZoneId.systemDefault()
    val initialLocalDate = java.time.Instant.ofEpochMilli(initialDateMillis).atZone(zone).toLocalDate()
    val initialUtcMillis = initialLocalDate.atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli()
    val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialUtcMillis)

    val pickedUtcMillis = datePickerState.selectedDateMillis ?: initialUtcMillis
    val pickedDate = java.time.Instant.ofEpochMilli(pickedUtcMillis).atZone(java.time.ZoneOffset.UTC).toLocalDate()
    val dateLabel = pickedDate.format(java.time.format.DateTimeFormatter.ofLocalizedDate(
        java.time.format.FormatStyle.MEDIUM
    ).withLocale(androidx.compose.ui.platform.LocalConfiguration.current.locales[0]))
    TransactionPickerSheet(
        isDarkMode, vaultText(VaultRes.string.screen_date) + " · " + dateLabel, onDismiss,
        onConfirm = {
            val time = java.time.Instant.ofEpochMilli(initialDateMillis).atZone(zone).toLocalTime()
            onDateConfirm(pickedDate.atTime(time).atZone(zone).toInstant().toEpochMilli())
        }
    ) {
        DatePicker(
            state = datePickerState,
            title = null, headline = null, showModeToggle = false,
            colors = DatePickerDefaults.colors(
                containerColor = Color.Transparent,
                selectedDayContainerColor = accentColor,
                selectedDayContentColor = MaterialTheme.colorScheme.onPrimary,
                todayDateBorderColor = accentColor,
                todayContentColor = accentColor
            )
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionTimePickerBottomSheet(
    initialDateMillis: Long,
    isDarkMode: Boolean,
    accentColor: Color,
    onDismiss: () -> Unit,
    onTimeConfirm: (Int, Int) -> Unit
) {
    val calendar = Calendar.getInstance().apply { timeInMillis = initialDateMillis }
    val timePickerState = rememberTimePickerState(
        initialHour = calendar.get(Calendar.HOUR_OF_DAY),
        initialMinute = calendar.get(Calendar.MINUTE),
        is24Hour = true
    )

    TransactionPickerSheet(
        isDarkMode, vaultText(VaultRes.string.draft_time), onDismiss,
        onConfirm = { onTimeConfirm(timePickerState.hour, timePickerState.minute) }
    ) {
        TimePicker(
            state = timePickerState,
            colors = TimePickerDefaults.colors(
                clockDialColor = if (isDarkMode) Color(0xFF26262B) else Color(0xFFF3F4F6),
                clockDialSelectedContentColor = if (isDarkMode) Color.Black else Color.White,
                clockDialUnselectedContentColor = if (isDarkMode) Color.White else Color.Black,
                selectorColor = if (isDarkMode) Color.White else Color.Black,
                containerColor = if (isDarkMode) Color(0xFF1E1E22) else Color(0xFFF9FAFB),
                periodSelectorBorderColor = accentColor,
                periodSelectorSelectedContainerColor = accentColor.copy(alpha = 0.2f),
                periodSelectorSelectedContentColor = accentColor,
                timeSelectorSelectedContainerColor = if (isDarkMode) Color.White.copy(alpha = 0.15f) else Color(0xFFE5E7EB),
                timeSelectorSelectedContentColor = if (isDarkMode) Color.White else Color.Black,
                timeSelectorUnselectedContainerColor = if (isDarkMode) Color(0xFF26262B) else Color(0xFFF3F4F6),
                timeSelectorUnselectedContentColor = if (isDarkMode) Color.White.copy(alpha = 0.7f) else Color.DarkGray
            )
        )
    }
}

@Composable
fun ReceiptOptionButton(
    icon: ImageVector,
    label: String,
    accentColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(64.dp),
        shape = RoundedCornerShape(12.dp),
        color = VaultSurfaceElevated,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.3f))
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.height(4.dp))
            Text(label, color = Color.White.copy(alpha = 0.6f), fontSize = 11.sp)
        }
    }
}

@Composable
fun SectionHeader(text: String, isDarkMode: Boolean, color: Color? = null) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = color ?: (if (isDarkMode) MaterialTheme.colorScheme.onSurfaceVariant else LightTextSecondary),
        letterSpacing = 1.sp,
        modifier = Modifier.padding(bottom = 8.dp)
    )
}

@Composable
fun ExpandableSection(
    icon: ImageVector,
    title: String,
    subtitle: String,
    isExpanded: Boolean,
    isDarkMode: Boolean,
    accentColor: Color,
    onToggle: () -> Unit,
    content: @Composable () -> Unit
) {
    val rotation by animateFloatAsState(if (isExpanded) 180f else 0f, label = vaultText(VaultRes.string.ui_rotation))
    val textColor = if (isDarkMode) Color.White else LightTextPrimary
    val secondaryTextColor = if (isDarkMode) Color.White.copy(alpha = 0.4f) else LightTextSecondary
    
    Column(modifier = Modifier.fillMaxWidth()) {
        HorizontalDivider(color = if (isDarkMode) Color.White.copy(alpha = 0.05f) else LightDivider, thickness = 1.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onToggle() }
                .padding(vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = textColor, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                Text(subtitle, color = secondaryTextColor, fontSize = 13.sp)
            }
            Icon(
                Icons.Default.KeyboardArrowDown,
                contentDescription = null,
                tint = secondaryTextColor.copy(alpha = 0.5f),
                modifier = Modifier.rotate(rotation)
            )
        }
        
        AnimatedVisibility(visible = isExpanded) {
            Box(modifier = Modifier.padding(bottom = 16.dp)) {
                content()
            }
        }
    }
}

@Composable
private fun PaymentChoice(name: String, remaining: Double, selected: Boolean, currency: String,
                          tag: String, choose: () -> Unit) {
    FilterChip(selected, choose, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag(tag),
        label = {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(name, Modifier.weight(1f))
                Text(formatCurrency(remaining, currency).text, style = MaterialTheme.typography.labelLarge)
            }
        },
        leadingIcon = if (selected) ({ Icon(Icons.Default.Check, null, Modifier.size(18.dp)) }) else null)
}
