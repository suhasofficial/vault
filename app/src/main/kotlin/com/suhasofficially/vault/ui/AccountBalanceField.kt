package com.suhasofficially.vault.ui

import com.suhasofficially.vault.R as VaultRes
import androidx.compose.ui.res.stringResource as vaultText
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType

private val signedDecimal = Regex("""-?[0-9]*[.]?[0-9]*""")

internal fun balanceInput(value: String): String? =
    value.replace('−', '-').replace(',', '.').takeIf { signedDecimal.matches(it) }

internal fun validBalance(value: String) = value.isEmpty() || value.toDoubleOrNull()?.isFinite() == true

internal fun toggleBalanceSign(value: String) =
    if (value.startsWith("-")) value.drop(1) else "-$value"

@Composable
internal fun AccountBalanceField(value: String, credit: Boolean, onChange: (String) -> Unit) {
    val changeSign = vaultText(VaultRes.string.ui_change_balance_sign)
    OutlinedTextField(
        value = value,
        onValueChange = { balanceInput(it)?.let(onChange) },
        label = { Text(if (credit) vaultText(VaultRes.string.choice_outstanding_balance) else vaultText(VaultRes.string.choice_current_balance)) },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        isError = !validBalance(value),
        supportingText = {
            Text(if (validBalance(value)) vaultText(VaultRes.string.choice_use_to_change_the_sign) else vaultText(VaultRes.string.choice_enter_a_complete_amount))
        },
        trailingIcon = {
            IconButton(
                onClick = { onChange(toggleBalanceSign(value)) },
                modifier = Modifier.semantics { contentDescription = changeSign }
            ) { Text("±", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary) }
        }
    )
}
