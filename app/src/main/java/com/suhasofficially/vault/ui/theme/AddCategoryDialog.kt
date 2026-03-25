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

    val accentColor = MaterialTheme.colorScheme.primary
    val textColor = MaterialTheme.colorScheme.onSurface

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
                colors = ButtonDefaults.buttonColors(
                    containerColor = accentColor,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text(if (category == null) "Add" else "Update")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = accentColor)
            }
        },
        title = {
            Text(if (category == null) "Add Category" else "Edit Category", color = textColor)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Category Name") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accentColor,
                        focusedLabelColor = accentColor,
                        unfocusedTextColor = textColor,
                        focusedTextColor = textColor
                    )
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { type = "expense" },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (type == "expense") accentColor else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (type == "expense") MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Expense")
                    }
                    Button(
                        onClick = { type = "income" },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (type == "income") accentColor else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (type == "income") MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Income")
                    }
                }

                Text("Pick Icon", style = MaterialTheme.typography.labelSmall, color = textColor.copy(alpha = 0.6f))
                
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
                                    if (selectedIcon == icon) accentColor.copy(alpha = 0.2f) else textColor.copy(alpha = 0.05f),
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
