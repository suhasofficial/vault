package com.suhasofficially.vault.ui

import com.suhasofficially.vault.R as VaultRes
import androidx.compose.ui.res.stringResource as vaultText
import com.suhasofficially.vault.ui.theme.*

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suhasofficially.vault.R
import com.suhasofficially.vault.data.model.Debt
import com.suhasofficially.vault.viewmodel.MainViewModel
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddDebtScreen(
    viewModel: MainViewModel,
    debtId: String? = null,
    onBack: () -> Unit
) {
    val debts by viewModel.debts.collectAsState(initial = emptyList())
    val accounts by viewModel.accounts.collectAsState(initial = emptyList())
    val currencySymbol by viewModel.currencySymbol.collectAsState()
    val isDarkMode by viewModel.isDarkMode.collectAsState()
    val accentColorState by viewModel.accentColor.collectAsState()
    val currentAccent = if (isDarkMode) accentColorState else {
        if (accentColorState == LimeGreen) Color(0xFF7AB800) else accentColorState
    }
    val context = LocalContext.current

    val editingDebt = remember(debtId, debts) {
        debts.find { it.id == debtId }
    }

    var record by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(true) }
    var confirmDelete by remember { mutableStateOf(false) }
    val rows by viewModel.transactions.collectAsState()
    val posted = editingDebt != null && rows.any { it.id == "opening:debt:${editingDebt.id}" }
    if (confirmDelete && editingDebt != null) AlertDialog(onDismissRequest = { confirmDelete = false },
        title = { Text(stringResource(R.string.ui_delete_debt)) }, text = { Text(reviewText(R.string.plan_delete)) },
        confirmButton = { TextButton({ viewModel.deleteDebt(editingDebt); onBack() }) { Text(stringResource(R.string.ui_delete)) } },
        dismissButton = { TextButton({ confirmDelete = false }) { Text(stringResource(R.string.ui_cancel)) } })
    var type by remember(editingDebt?.id) { mutableStateOf(editingDebt?.type ?: "lent") }
    var personName by remember(editingDebt?.id) { mutableStateOf(editingDebt?.personName ?: "") }
    var phoneNumber by remember(editingDebt?.id) { mutableStateOf(editingDebt?.phoneNumber ?: "") }
    var amount by remember(editingDebt?.id) { mutableStateOf(editingDebt?.amount?.let { if (it == 0.0) "" else it.toString() } ?: "") }
    var startDate by remember(editingDebt?.id) { mutableLongStateOf(editingDebt?.date?.toLongOrNull() ?: System.currentTimeMillis()) }
    var dueDate by remember(editingDebt?.id) { mutableStateOf(editingDebt?.dueDate ?: "") }
    var selectedAccountId by remember(editingDebt?.id, accounts.isNotEmpty()) { mutableStateOf(editingDebt?.accountId ?: accounts.firstOrNull()?.id ?: "") }
    var description by remember(editingDebt?.id) { mutableStateOf(editingDebt?.description ?: "") }
    var notes by remember(editingDebt?.id) { mutableStateOf(editingDebt?.notes ?: "") }

    val contactPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val contactUri = result.data?.data ?: return@rememberLauncherForActivityResult
            val cursor = context.contentResolver.query(
                contactUri,
                null, null, null, null
            )
            cursor?.use {
                if (it.moveToFirst()) {
                    val id = it.getString(it.getColumnIndexOrThrow(ContactsContract.Contacts._ID))
                    val name = it.getString(it.getColumnIndexOrThrow(ContactsContract.Contacts.DISPLAY_NAME))
                    personName = name

                    // Get phone number
                    val hasPhoneNumber = it.getInt(it.getColumnIndexOrThrow(ContactsContract.Contacts.HAS_PHONE_NUMBER))
                    if (hasPhoneNumber > 0) {
                        val pCursor = context.contentResolver.query(
                            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                            null,
                            ContactsContract.CommonDataKinds.Phone.CONTACT_ID + " = ?",
                            arrayOf(id),
                            null
                        )
                        pCursor?.use { pc ->
                            if (pc.moveToFirst()) {
                                phoneNumber = pc.getString(pc.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER))
                            }
                        }
                    }
                }
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            val intent = Intent(Intent.ACTION_PICK, ContactsContract.Contacts.CONTENT_URI)
            contactPickerLauncher.launch(intent)
        } else {
            Toast.makeText(context, context.getString(VaultRes.string.ui_contact_permission_denied_you_can_type_the), Toast.LENGTH_SHORT).show()
        }
    }

    val backgroundColor = if (isDarkMode) VaultBackground else Color.White
    val textColor = if (isDarkMode) Color.White else Color.Black

    Scaffold(
        containerColor = backgroundColor
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
        ) {
            // Top Handle Area
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 40.dp, height = 4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (isDarkMode) Color.White.copy(alpha = 0.2f) else Color.Black.copy(alpha = 0.1f))
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (editingDebt != null) stringResource(R.string.debt_edit_title) else stringResource(R.string.debt_add_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = textColor
                )
                if (editingDebt != null) {
                    IconButton(onClick = {
                        confirmDelete = true
                    }) {
                        Icon(Icons.Default.Delete, contentDescription = vaultText(VaultRes.string.ui_delete), tint = Color.Red)
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // 1. TYPE TOGGLE
            Text(stringResource(R.string.debt_type_label), style = MaterialTheme.typography.labelSmall, color = if (isDarkMode) Color.Gray else Color.DarkGray)
            FlowRow(
                modifier = Modifier.padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("lent", "borrowed").forEach { lType ->
                    FilterChip(
                        selected = type == lType,
                        onClick = { type = lType },
                        label = { Text(if(lType == "lent") stringResource(R.string.debt_tab_lent) else stringResource(R.string.debt_tab_borrowed)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = currentAccent,
                            selectedLabelColor = if (currentAccent.luminance() > 0.5f) Color.Black else Color.White,
                            containerColor = if (isDarkMode) textColor.copy(alpha = 0.05f) else Color(0xFFF3F4F6),
                            labelColor = if (isDarkMode) textColor.copy(alpha = 0.6f) else Color.DarkGray
                        ),
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 2. CONTACT SECTION (Icon Removed)
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        if (context.checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED) {
                            val intent = Intent(Intent.ACTION_PICK, ContactsContract.Contacts.CONTENT_URI)
                            contactPickerLauncher.launch(intent)
                        } else {
                            permissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                        }
                    },
                colors = CardDefaults.cardColors(containerColor = if (isDarkMode) VaultSurfaceElevated else Color(0xFFF3F4F6)),
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (personName.isEmpty()) vaultText(VaultRes.string.extra_select_contact) else personName,
                            color = textColor,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (personName.isEmpty()) vaultText(VaultRes.string.extra_tap_to_pick_from_contacts) else if (phoneNumber.isNotEmpty()) phoneNumber else vaultText(VaultRes.string.extra_no_phone_number_saved),
                            color = Color.Gray,
                            fontSize = 12.sp
                        )
                    }
                    if (personName.isNotEmpty()) {
                        IconButton(onClick = {
                            personName = ""
                            phoneNumber = ""
                        }) {
                            Icon(Icons.Default.Close, contentDescription = vaultText(VaultRes.string.ui_clear), tint = Color.Gray)
                        }
                    } else {
                        Icon(Icons.Default.KeyboardArrowRight, contentDescription = null, tint = Color.Gray)
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = personName,
                onValueChange = { personName = it },
                label = { Text(stringResource(R.string.debt_person_name_label)) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = currentAccent,
                    focusedLabelColor = currentAccent,
                    unfocusedTextColor = textColor,
                    focusedTextColor = textColor
                )
            )

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = phoneNumber,
                onValueChange = { phoneNumber = it },
                label = { Text(stringResource(R.string.debt_phone_label)) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = currentAccent,
                    focusedLabelColor = currentAccent,
                    unfocusedTextColor = textColor,
                    focusedTextColor = textColor
                )
            )

            Spacer(modifier = Modifier.height(24.dp))

            // 3. AMOUNT FIELD
            Text(stringResource(R.string.debt_amount_label), style = MaterialTheme.typography.labelSmall, color = if (isDarkMode) Color.Gray else Color.DarkGray)
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(currencySymbol, fontSize = 32.sp, fontWeight = FontWeight.Bold, color = currentAccent)
                Spacer(modifier = Modifier.width(8.dp))
                BasicTextField(
                    value = amount,
                    onValueChange = { if (it.isEmpty() || it.toDoubleOrNull() != null) amount = it },
                    textStyle = MaterialTheme.typography.headlineLarge.copy(
                        color = textColor,
                        fontWeight = FontWeight.Bold,
                        fontSize = 48.sp
                    ),
                    modifier = Modifier.width(IntrinsicSize.Min),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    cursorBrush = SolidColor(currentAccent),
                    decorationBox = { innerTextField ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (amount.isEmpty()) {
                                Text("0.00", color = Color.Gray.copy(alpha = 0.5f), fontSize = 48.sp, fontWeight = FontWeight.Bold)
                            }
                            innerTextField()
                        }
                    }
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // 4. DATE FIELDS
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                var showStartDatePicker by remember { mutableStateOf(false) }
                var showDueDatePicker by remember { mutableStateOf(false) }

                Box(modifier = Modifier.weight(1f)) {
                    OutlinedTextField(
                        value = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(startDate)),
                        onValueChange = {},
                        label = { Text(stringResource(R.string.debt_start_date_label)) },
                        readOnly = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        trailingIcon = { Icon(Icons.Default.CalendarToday, contentDescription = null, tint = currentAccent) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = currentAccent,
                            focusedLabelColor = currentAccent,
                            unfocusedTextColor = textColor,
                            focusedTextColor = textColor
                        )
                    )
                    Box(modifier = Modifier.matchParentSize().clickable { showStartDatePicker = true })
                }

                Box(modifier = Modifier.weight(1f)) {
                    OutlinedTextField(
                        value = if (dueDate.isEmpty()) "" else SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(dueDate.toLong())),
                        onValueChange = {},
                        label = { Text(stringResource(R.string.debt_due_date_label)) },
                        readOnly = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        trailingIcon = { Icon(Icons.Default.CalendarToday, contentDescription = null, tint = currentAccent) },
                        placeholder = { Text(vaultText(VaultRes.string.ui_none), color = Color.Gray) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = currentAccent,
                            focusedLabelColor = currentAccent,
                            unfocusedTextColor = textColor,
                            focusedTextColor = textColor
                        )
                    )
                    Box(modifier = Modifier.matchParentSize().clickable { showDueDatePicker = true })
                }

                if (showStartDatePicker) {
                    DatePickerModal(
                        onDateSelected = { it?.let { startDate = java.time.LocalDate.ofEpochDay(it / 86400000L).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli() } },
                        onDismiss = { showStartDatePicker = false }
                    )
                }
                if (showDueDatePicker) {
                    DatePickerModal(
                        onDateSelected = { it?.let { dueDate = java.time.LocalDate.ofEpochDay(it / 86400000L).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli().toString() } },
                        onDismiss = { showDueDatePicker = false }
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // 5. ACCOUNT PICKER
            Text(stringResource(R.string.debt_linked_account_label), style = MaterialTheme.typography.labelSmall, color = if (isDarkMode) Color.Gray else Color.DarkGray)
            LazyRow(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(end = 16.dp)
            ) {
                items(accounts) { account ->
                    AccountChip(
                        account = account,
                        isSelected = account.id == selectedAccountId,
                        onClick = { selectedAccountId = account.id }
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            if (editingDebt == null) {
                OpeningChoice(accounts, selectedAccountId, type == "lent", amount.toDoubleOrNull() ?: 0.0, currencySymbol, record) { record = it }
                if (record && startDate > System.currentTimeMillis() && java.time.Instant.ofEpochMilli(startDate)
                    .atZone(java.time.ZoneId.systemDefault()).toLocalDate() > java.time.LocalDate.now())
                    Text(stringResource(R.string.invalid_terms), color = MaterialTheme.colorScheme.error)
            } else Text(stringResource(if (posted) R.string.plan_opening_edit else R.string.plan_existing))
            Spacer(Modifier.height(16.dp))
            // 6. DESCRIPTION FIELD
            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text(stringResource(R.string.debt_description_label)) },
                placeholder = { Text(stringResource(R.string.debt_description_placeholder)) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = currentAccent,
                    focusedLabelColor = currentAccent,
                    unfocusedTextColor = textColor,
                    focusedTextColor = textColor
                )
            )

            Spacer(modifier = Modifier.height(16.dp))

            // 7. NOTES FIELD
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text(stringResource(R.string.debt_notes_label)) },
                modifier = Modifier.fillMaxWidth(),
                minLines = 3,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = currentAccent,
                    focusedLabelColor = currentAccent,
                    unfocusedTextColor = textColor,
                    focusedTextColor = textColor
                )
            )

            Spacer(modifier = Modifier.height(32.dp))

            // 8. SAVE BUTTON
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding().imePadding().padding(bottom = 32.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    enabled = (debtId == null || editingDebt != null) &&
                        (!(posted || (editingDebt == null && record)) || accounts.any { it.id == selectedAccountId }) &&
                        (!(posted || (editingDebt == null && record)) || java.time.Instant.ofEpochMilli(startDate)
                            .atZone(java.time.ZoneId.systemDefault()).toLocalDate() <= java.time.LocalDate.now()) &&
                        personName.isNotBlank() && amount.toDoubleOrNull()?.let {
                        it.isFinite() && it > 0 && it >= (editingDebt?.paidAmount ?: 0.0)
                    } == true && (editingDebt == null || editingDebt.paidAmount == 0.0 || type == editingDebt.type),
                    onClick = {
                        if (personName.isNotEmpty() && amount.isNotEmpty()) {
                            val amt = amount.toDoubleOrNull() ?: 0.0
                            val d = (editingDebt ?: Debt(
                                id = UUID.randomUUID().toString(),
                                personName = personName,
                                amount = amt,
                                type = type,
                                date = startDate.toString(),
                                dueDate = dueDate,
                                description = description,
                                accountId = selectedAccountId,
                                isSettled = false,
                                settledDate = "",
                                isBank = false,
                                phoneNumber = phoneNumber,
                                principalAmount = amt,
                                remainingAmount = amt,
                                notes = notes
                            )).copy(
                                personName = personName,
                                amount = amt,
                                type = type,
                                date = startDate.toString(),
                                dueDate = dueDate,
                                description = description,
                                accountId = selectedAccountId,
                                phoneNumber = phoneNumber,
                                principalAmount = amt,
                                notes = notes
                            )
                            
                            if (editingDebt != null) {
                                viewModel.updateDebt(d)
                            } else {
                                viewModel.insertDebt(d, record)
                            }
                            onBack()
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = currentAccent, contentColor = if (currentAccent.luminance() > 0.5f) Color.Black else Color.White)
                ) {
                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (editingDebt != null) stringResource(R.string.debt_action_update) else stringResource(R.string.debt_action_save), fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }

                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isDarkMode) Color.White.copy(alpha = 0.05f) else Color(0xFFF3F4F6))
                ) {
                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = vaultText(VaultRes.string.ui_back), tint = textColor)
                }
            }
        }
    }
}
