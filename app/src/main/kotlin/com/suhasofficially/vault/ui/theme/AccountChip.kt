package com.suhasofficially.vault.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.testTag
import com.suhasofficially.vault.R
import com.suhasofficially.vault.ui.SetupField
import androidx.compose.foundation.border
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suhasofficially.vault.data.model.Account

@Composable
fun AccountChip(
    account: Account,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val color = remember(account.color) { account.color.savedColorOr(LimeGreen) }
    SelectionChip(account.name, account.icon, color, isSelected, onClick)
}

@Composable
internal fun SelectionChip(
    label: String,
    icon: String,
    color: Color,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val onColor = color.contrastingText()
    Row(
        modifier = Modifier
            .chipShape()
            .background(if (isSelected) color else Color.Transparent)
            .border(
                1.dp, if (isSelected) onColor.copy(alpha = 0.25f) else colors.outline,
                CircleShape
            )
            .selectable(isSelected, role = Role.RadioButton, onClick = onClick)
            .padding(chipPadding),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(22.dp)
                .background(if (isSelected) onColor.copy(alpha = 0.12f) else color, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = IconMapper.getIconById(icon),
                contentDescription = null,
                tint = onColor,
                modifier = Modifier.size(13.dp)
            )
        }
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            color = if (isSelected) onColor else colors.onSurface,
            fontSize = 12.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AccountPicker(
    accounts: List<Account>,
    selectedAccountId: String,
    onAccountSelected: (String) -> Unit,
    currencySymbol: String = "",
    isDarkMode: Boolean = false
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        accounts.forEach { account ->
            AccountChip(
                account = account,
                isSelected = account.id == selectedAccountId,
                onClick = { onAccountSelected(account.id) }
            )
        }
    }
}

// Use the same layout for + Add as for the option chips. A clickable Surface would
// insert a separate minimum touch height and shift its visible border down.
private val chipPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp)
private fun Modifier.chipShape() = heightIn(min = 36.dp).clip(CircleShape)

@Composable
internal fun AddChip(field: SetupField, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val label = stringResource(if (field == SetupField.Category) R.string.ui_add_category else R.string.ui_add_account)
    Row(Modifier.testTag("add${field.name}").chipShape()
        .border(1.dp, colors.outline, CircleShape)
        .clickable(role = Role.Button, onClickLabel = label, onClick = onClick)
        .padding(chipPadding), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Default.Add, null, Modifier.size(22.dp).padding(2.dp), tint = colors.onSurface)
        Spacer(Modifier.width(4.dp))
        Text(stringResource(R.string.ui_add_alt), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.onSurface)
    }
}
