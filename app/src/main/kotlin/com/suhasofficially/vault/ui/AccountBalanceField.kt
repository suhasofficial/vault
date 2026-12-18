package com.suhasofficially.vault.ui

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
    OutlinedTextField(
        value = value,
        onValueChange = { balanceInput(it)?.let(onChange) },
        label = { Text(if (credit) "Outstanding balance" else "Current balance") },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        isError = !validBalance(value),
        supportingText = {
            Text(if (validBalance(value)) "Use ± to change the sign." else "Enter a complete amount.")
        },
        trailingIcon = {
            IconButton(
                onClick = { onChange(toggleBalanceSign(value)) },
                modifier = Modifier.semantics { contentDescription = "Change balance sign" }
            ) { Text("±", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary) }
        }
    )
}
