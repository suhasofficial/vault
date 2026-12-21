package com.suhasofficially.vault.ui

import com.suhasofficially.vault.R as VaultRes
import androidx.compose.ui.res.stringResource as vaultText
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun AccountCardDetailsFields(
    network: String,
    onNetworkChange: (String) -> Unit,
    number: String,
    onNumberChange: (String) -> Unit,
    validThru: String,
    onValidThruChange: (String) -> Unit
) {
    Column {
        Text(vaultText(VaultRes.string.ui_card_network))
        FlowRow {
            listOf("NONE", "VISA", "MASTERCARD", "RUPAY", "AMEX").forEach { option ->
                FilterChip(
                    selected = network == option,
                    onClick = { onNetworkChange(option) },
                    label = { Text(option.lowercase().replaceFirstChar(Char::uppercase)) },
                    modifier = Modifier.padding(end = 6.dp)
                )
            }
        }
        OutlinedTextField(
            value = number,
            onValueChange = { onNumberChange(it.filter(Char::isDigit).take(16)) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(vaultText(VaultRes.string.ui_card_number)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            placeholder = { Text(vaultText(VaultRes.string.ui_up_to_16_digits)) },
            singleLine = true
        )
        OutlinedTextField(
            value = validThru,
            onValueChange = { input ->
                val digits = input.filter(Char::isDigit).take(4)
                onValidThruChange(if (digits.length > 2) digits.take(2) + "/" + digits.drop(2) else digits)
            },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(vaultText(VaultRes.string.ui_valid_thru_mm_yy)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            placeholder = { Text(vaultText(VaultRes.string.ui_mm_yy)) },
            singleLine = true
        )
    }
}
