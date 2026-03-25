package com.suhasofficially.vault.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suhasofficially.vault.data.model.Account
import com.suhasofficially.vault.ui.theme.BorderGrey
import com.suhasofficially.vault.ui.theme.LimeGreen
import com.suhasofficially.vault.ui.theme.RedBalance

@Composable
fun AddAccountDialog(
    account: Account? = null,
    onDismiss: () -> Unit,
    onAdd: (String, String, Double, String) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    var name by remember { mutableStateOf(account?.name ?: "") }
    var type by remember { mutableStateOf(account?.type ?: "Savings") }
    var balance by remember { mutableStateOf(account?.balance?.toString() ?: "") }
    var selectedIcon by remember { mutableStateOf(account?.icon ?: "🏦") }

    val icons = listOf("🏦", "💳", "👛", "💰", "💵", "📈", "📉", "🏠", "🚗", "💼")

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank() && balance.isNotBlank()) {
                        val bal = balance.toDoubleOrNull() ?: 0.0
                        onAdd(name, type, bal, selectedIcon)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = LimeGreen)
            ) {
                Text(if (account == null) "Add" else "Update", color = Color.Black)
            }
        },
        dismissButton = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (account != null && onDelete != null) {
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = RedBalance)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel", color = LimeGreen)
                }
            }
        },
        title = {
            Text(if (account == null) "New Account" else "Edit Account", color = Color.White)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Account Name") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = LimeGreen,
                        focusedLabelColor = LimeGreen
                    )
                )

                OutlinedTextField(
                    value = type,
                    onValueChange = { type = it },
                    label = { Text("Type (Savings, Credit, etc)") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = LimeGreen,
                        focusedLabelColor = LimeGreen
                    )
                )

                OutlinedTextField(
                    value = balance,
                    onValueChange = { balance = it },
                    label = { Text("Balance") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = LimeGreen,
                        focusedLabelColor = LimeGreen
                    )
                )

                Text("Select Icon", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.6f))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    icons.take(5).forEach { icon ->
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .background(
                                    if (selectedIcon == icon) LimeGreen.copy(alpha = 0.2f) else BorderGrey.copy(alpha = 0.3f),
                                    RoundedCornerShape(12.dp)
                                )
                                .clickable { selectedIcon = icon },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(icon, fontSize = 24.sp)
                        }
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    icons.drop(5).forEach { icon ->
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .background(
                                    if (selectedIcon == icon) LimeGreen.copy(alpha = 0.2f) else BorderGrey.copy(alpha = 0.3f),
                                    RoundedCornerShape(12.dp)
                                )
                                .clickable { selectedIcon = icon },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(icon, fontSize = 24.sp)
                        }
                    }
                }
            }
        }
    )
}
