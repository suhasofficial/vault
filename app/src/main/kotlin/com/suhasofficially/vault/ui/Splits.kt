package com.suhasofficially.vault.ui

import android.app.Activity
import android.content.Intent
import android.provider.ContactsContract.CommonDataKinds.Phone
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource as label
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.suhasofficially.vault.R
import com.suhasofficially.vault.data.model.*
import com.suhasofficially.vault.viewmodel.MainViewModel
import kotlinx.coroutines.*
import java.io.Serializable
import java.text.NumberFormat

private data class Friend(val name: String = "", val percent: String = "", val amount: String = "",
                          val paid: Long = 0L, val phone: String = "") : Serializable

private fun percentage(points: Long) = NumberFormat.getPercentInstance().apply {
    maximumFractionDigits = 2
}.format(points / 10000.0)

private fun decimal(value: Long) = value.toBigDecimal().movePointLeft(2).stripTrailingZeros().toPlainString()

@Composable
internal fun MoneyLine(title: String, value: String, highlighted: Boolean = false) {
    Row(Modifier.fillMaxWidth(),horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(title,Modifier.weight(1f),style = MaterialTheme.typography.bodyMedium)
        Text(value,style = MaterialTheme.typography.titleMedium,fontWeight = FontWeight.SemiBold,
            color = if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
internal fun SplitSummary(tx: VaultTransaction, shares: List<Debt>, symbol: String) {
    Surface(Modifier.fillMaxWidth().padding(top = 16.dp), shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = .055f),
        contentColor = MaterialTheme.colorScheme.onSurface) {
        Column(Modifier.padding(16.dp),verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(label(R.string.split_breakdown),style = MaterialTheme.typography.titleMedium,fontWeight = FontWeight.Bold)
            MoneyLine(label(R.string.split_me),displayMoney(money(tx.amount - requireNotNull(tx.sharedAmount)),symbol),true)
            if (shares.isNotEmpty()) {
                MoneyLine(label(R.string.split_outstanding),displayMoney(shares.sumOf { it.remainingAmount },symbol))
                HorizontalDivider()
                shares.forEach { debt ->
                    MoneyLine(debt.personName, displayMoney(debt.amount,symbol))
                    if (debt.paidAmount > 0) Text(label(R.string.split_progress,
                        displayMoney(debt.paidAmount,symbol),displayMoney(debt.remainingAmount,symbol)),
                        style = MaterialTheme.typography.bodySmall,color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(label(R.string.split_tracker),style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
internal fun SplitExpense(vm: MainViewModel, tx: VaultTransaction, symbol: String, close: () -> Unit,
                          initial: SplitDraft? = null, previous: List<Debt> = emptyList(),
                          draft: ((SplitDraft) -> Unit)? = null) {
    var show by rememberSaveable { mutableStateOf(false) }
    FilterChip(initial != null,{ show = true },leadingIcon = {
        Icon(Icons.Default.Group,null,Modifier.size(18.dp))
    }, label = { Text(label(if (initial != null) R.string.split_edit else R.string.split_title)) })
    if (!show) return
    val debts by vm.debts.collectAsState()
    val groups = remember(debts) {
        debts.filter { it.id.startsWith("split:") && it.linkedTransactionId != null }
            .sortedByDescending { it.date.toLongOrNull() }.groupBy { it.linkedTransactionId }
            .values.map { group -> group.map { it.personName }.sorted() }.distinct().take(5)
    }
    var mode by rememberSaveable { mutableStateOf(initial?.mode?.let(ShareMode::valueOf) ?: ShareMode.EQUAL) }
    var people by rememberSaveable {
        mutableStateOf(initial?.shares?.entries?.mapIndexed { index, (name, part) ->
            val paid = previous.find { it.personName.equals(name,true) }?.paidAmount ?: 0.0
            Friend(name,if (mode == ShareMode.PERCENT) initial.inputs.getOrNull(index).orEmpty() else "",
                decimal(part),cents(paid),initial.phones[name].orEmpty())
        } ?: listOf(Friend()))
    }
    var due by rememberSaveable { mutableStateOf(initial?.due?.toLongOrNull()) }
    var picker by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val names = people.map { it.name.trim() }
    val duplicate = names.filter { it.isNotEmpty() }.groupBy { it.lowercase() }.any { it.value.size > 1 }
    val total = runCatching { cents(tx.amount) }.getOrNull()
    val inputs = people.map { if (mode == ShareMode.PERCENT) it.percent else it.amount }
    val result = runCatching {
        allocation(requireNotNull(total),mode,inputs.map {
            if (mode == ShareMode.EQUAL || it.isBlank()) 0L else it.toBigDecimal().movePointRight(2).longValueExact()
        })
    }.getOrNull()
    val parts = result?.parts.orEmpty()
    val ready = parts.size == names.size + 1
    val belowPaid = ready && people.indices.any { parts[it + 1] < people[it].paid }
    val valid = ready && !duplicate && !belowPaid && names.all { it.isNotEmpty() } && parts.drop(1).all { it > 0L }
    fun update(i: Int, person: Friend) { people = people.toMutableList().apply { set(i,person) } }
    // ACTION_PICK grants access to the selected number only. Never enumerate the address book.
    val context = LocalContext.current
    var contactRow by rememberSaveable { mutableIntStateOf(-1) }
    var contactError by rememberSaveable { mutableIntStateOf(-1) }
    val pickPhone = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val index = contactRow
        contactRow = -1
        if (result.resultCode == Activity.RESULT_OK && index in people.indices) {
            val friend = people[index]
            scope.launch {
                val entry = withContext(Dispatchers.IO) {
                    runCatching {
                        val uri = requireNotNull(result.data?.data)
                        require(uri.scheme == "content" && uri.authority == android.provider.ContactsContract.AUTHORITY)
                        context.contentResolver.query(uri,arrayOf(Phone.DISPLAY_NAME,Phone.NUMBER),null,null,null)?.use {
                            check(it.moveToFirst())
                            val name = it.getString(0).orEmpty().trim()
                            val number = it.getString(1).orEmpty().trim()
                            require(name.isNotEmpty() && number.any(Char::isDigit))
                            name to number
                        }
                    }.getOrNull()
                }
                if (people.getOrNull(index) == friend && !busy) {
                    if (entry == null || (friend.paid > 0 && !entry.first.equals(friend.name,true))) {
                        contactError = index
                    } else update(index,friend.copy(name = entry.first, phone = entry.second))
                }
            }
        }
    }
    fun dismiss() { if (!busy) show = false }
    ProfilePage(label(if (initial == null) R.string.split_title else R.string.split_edit),::dismiss,fitActions = true) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val short = maxHeight < 380.dp || androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.4f
            val footer: @Composable () -> Unit = {
                Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp).padding(top = 8.dp,bottom = 20.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite }, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    if (ready) {
                        val me = parts.first()
                        MoneyLine(label(R.string.split_me) + (result?.percentLeft?.let { " · " + percentage(it) } ?: ""),
                            displayMoney(me / 100.0,symbol),true)
                        MoneyLine(label(R.string.split_collect),displayMoney(parts.drop(1).sum() / 100.0,symbol))
                    }
                    val error = when {
                        failed -> label(R.string.post_failed)
                        duplicate -> label(R.string.split_duplicate_name)
                        result == null -> label(R.string.split_precision)
                        result.excess > 0 -> label(R.string.split_over, if (mode == ShareMode.PERCENT)
                            percentage(result.excess) else displayMoney(result.excess / 100.0,symbol))
                        belowPaid -> label(R.string.split_below_paid)
                        names.any { it.isBlank() } -> label(R.string.split_missing_name)
                        !valid -> label(R.string.split_missing_share)
                        else -> null
                    }
                    if (error != null) Text(error,style = MaterialTheme.typography.bodySmall,
                        color = if (duplicate || belowPaid || result == null || result.excess > 0 || failed)
                            MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                    Button(enabled = !busy && valid,onClick = {
                        if (!busy && valid) {
                            val plan = SplitDraft(tx.amount,names.zip(parts.drop(1)).toMap(),due?.toString().orEmpty(),
                                mode.name,inputs,names.zip(people.map { it.phone }).toMap())
                            busy = true
                            scope.launch {
                                try {
                                    if (draft == null) vm.split(tx,plan) else draft(plan)
                                    show = false
                                    close()
                                } catch (e: CancellationException) { throw e }
                                catch (_: Exception) { failed = true }
                                finally { busy = false }
                            }
                        }
                    }, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("splitConfirm")) {
                        Text(label(if (draft == null) R.string.split_save else R.string.split_apply))
                    }
                }
            }
            Column(Modifier.fillMaxSize()) {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    MoneyLine(tx.name.ifBlank { label(R.string.split_paid) },displayMoney(tx.amount,symbol))
                    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(ShareMode.EQUAL to R.string.split_equal, ShareMode.PERCENT to R.string.split_percent,
                            ShareMode.AMOUNT to R.string.split_custom).forEach { (value, text) ->
                            FilterChip(mode == value,{ mode = value },label = { Text(label(text)) })
                        }
                    }
                    Text(label(when (mode) {
                        ShareMode.EQUAL -> R.string.split_hint_equal
                        ShareMode.PERCENT -> R.string.split_hint_percent
                        ShareMode.AMOUNT -> R.string.split_hint_amount
                    }),style = MaterialTheme.typography.bodyMedium)
                    if (groups.isNotEmpty() && people.size == 1 && names.single().isBlank()) {
                        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            groups.forEach { group ->
                                AssistChip(onClick = { people = group.map { Friend(it) } },label = { Text(group.joinToString()) })
                            }
                        }
                    }
                    people.forEachIndexed { i, friend ->
                        Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface) {
                            Column(Modifier.padding(12.dp),verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedTextField(friend.name,{ value ->
                                    update(i,friend.copy(name = value, phone = if (value.trim().equals(friend.name.trim(),true))
                                        friend.phone else ""))
                                },
                                    leadingIcon = {
                                        IconButton(onClick = {
                                            contactRow = i
                                            contactError = -1
                                            try { pickPhone.launch(Intent(Intent.ACTION_PICK,Phone.CONTENT_URI)) }
                                            catch (_: Exception) { contactRow = -1; contactError = i }
                                        },modifier = Modifier.testTag("splitContact$i")) {
                                            Icon(Icons.Default.Contacts,label(R.string.extra_select_contact),
                                                tint = MaterialTheme.colorScheme.primary)
                                        }
                                    },
                                    readOnly = friend.paid > 0, singleLine = true, label = { Text(label(R.string.split_person,i+1)) },
                                    modifier = Modifier.fillMaxWidth().testTag("friend$i"),
                                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                                    trailingIcon = {
                                        if (people.size > 1 && friend.paid == 0L) IconButton(onClick = {
                                            people = people.filterIndexed { n,_ -> n != i }
                                        }) { Icon(Icons.Default.Close,label(R.string.split_remove_name,i+1)) }
                                    })
                                if (contactError == i) Text(label(if (friend.paid > 0)
                                    R.string.split_paid_contact else R.string.split_contact_error),
                                    style = MaterialTheme.typography.bodySmall,color = MaterialTheme.colorScheme.error)
                                if (friend.phone.isNotBlank()) Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(friend.phone,Modifier.weight(1f),style = MaterialTheme.typography.bodyMedium)
                                    IconButton(onClick = { update(i,friend.copy(phone = "")) }) {
                                        Icon(Icons.Default.LinkOff,label(R.string.split_detach))
                                    }
                                }
                                if (mode != ShareMode.EQUAL) OutlinedTextField(inputs[i], {
                                    val raw = it.replace(',','.').replace('٫','.')
                                    if (raw.matches(Regex("[0-9]{0,13}([.][0-9]{0,2})?"))) {
                                        update(i, if (mode == ShareMode.PERCENT) friend.copy(percent = raw) else friend.copy(amount = raw))
                                    }
                                }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("share$i"),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    label = { Text(if (mode == ShareMode.PERCENT) label(R.string.split_percentage)
                                        else label(R.string.split_amount,symbol)) })
                                if (ready) MoneyLine(names[i].ifBlank { label(R.string.split_person,i+1) },
                                    displayMoney(parts[i+1] / 100.0,symbol))
                                if (friend.paid > 0) Text(label(R.string.split_paid_min,displayMoney(friend.paid/100.0,symbol)),
                                    style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    OutlinedButton(onClick = { people = people + Friend() },enabled = people.size < 50,
                        modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.PersonAdd,null,Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(label(R.string.split_add_friend))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { picker = true }) {
                            Text(storedDate(due?.toString())?.displayDate() ?: label(R.string.split_due))
                        }
                        if (due != null) IconButton(onClick = { due = null }) {
                            Icon(Icons.Default.Close,label(R.string.split_no_date))
                        }
                    }
                    Text(label(R.string.split_explain),style = MaterialTheme.typography.bodySmall)
                    if (short) footer()
                }
                if (!short) footer()
            }
        }
        if (picker) TransactionDatePickerBottomSheet(due ?: System.currentTimeMillis(),isSystemInDarkTheme(),
            MaterialTheme.colorScheme.primary,{ picker = false }) { due = it; picker = false }
    }
}
