package com.suhasofficially.vault.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suhasofficially.vault.data.model.Category
import com.suhasofficially.vault.ui.theme.BorderGrey
import com.suhasofficially.vault.ui.theme.LimeGreen

@Composable
fun AddCategoryDialog(
    category: Category? = null,
    onDismiss: () -> Unit,
    onSave: (Category) -> Unit
) {
    var name by remember { mutableStateOf(category?.name ?: "") }
    var type by remember { mutableStateOf(category?.type ?: "expense") }
    var selectedIcon by remember { mutableStateOf(category?.icon ?: "🍔") }

    val icons = listOf(
        "🍔", "🍕", "🍦", "☕", "🍺", 
        "🚗", "🚌", "✈️", "🚲", "⛽", 
        "🛍️", "👕", "👟", "💄", "🕶️",
        "🏠", "🛋️", "🔌", "📶", "🧹",
        "💰", "💳", "📈", "🏦", "💎",
        "🏥", "💊", "🦷", "🩹", "🧘",
        "🎬", "🎮", "🎧", "📖", "🎨",
        "🎓", "📝", "💻", "📱", "📷",
        "🏋️", "⚽", "🎾", "⛳", "🧗",
        "🎁", "🎈", "🎂", "🎄", "🎃",
        "🐶", "🐱", "🌱", "☀️", "🌙"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        onSave(
                            Category(
                                id = category?.id ?: System.currentTimeMillis().toString(),
                                name = name,
                                icon = selectedIcon,
                                type = type
                            )
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = LimeGreen)
            ) {
                Text(if (category == null) "Add" else "Update", color = MaterialTheme.colorScheme.onPrimary)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = LimeGreen)
            }
        },
        title = {
            Text(if (category == null) "Add Category" else "Edit Category")
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Category Name") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = LimeGreen,
                        focusedLabelColor = LimeGreen
                    )
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { type = "expense" },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (type == "expense") LimeGreen else MaterialTheme.colorScheme.surfaceVariant
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Expense", color = if (type == "expense") MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Button(
                        onClick = { type = "income" },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (type == "income") LimeGreen else MaterialTheme.colorScheme.surfaceVariant
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Income", color = if (type == "income") LimeGreen else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                Text("Pick Icon", style = MaterialTheme.typography.labelSmall)
                
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(44.dp),
                    modifier = Modifier.height(200.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(icons) { icon ->
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .background(
                                    if (selectedIcon == icon) LimeGreen.copy(alpha = 0.3f) else BorderGrey.copy(alpha = 0.5f),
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
