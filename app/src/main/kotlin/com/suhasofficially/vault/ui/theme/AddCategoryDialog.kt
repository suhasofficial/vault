package com.suhasofficially.vault.ui

import com.suhasofficially.vault.R as VaultRes
import androidx.compose.ui.res.stringResource as vaultText
import com.suhasofficially.vault.ui.theme.*

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suhasofficially.vault.data.model.Category

@Composable
fun AddCategoryDialog(
    category: Category? = null,
    onDismiss: () -> Unit,
    onSave: (Category) -> Unit,
    accentColor: Color? = null
) {
    var name by remember { mutableStateOf(category?.name ?: "") }
    var type by remember { mutableStateOf(category?.type ?: "expense") }
    var selectedIcon by remember { mutableStateOf(category?.icon ?: "miscellaneous") }
    var selectedColor by remember { mutableStateOf(category?.color ?: "#C6FF00") }
    var showIconPicker by remember { mutableStateOf(false) }

    val textColor = MaterialTheme.colorScheme.onSurface
    val currentAccent = accentColor ?: MaterialTheme.colorScheme.primary
    val isDarkTheme = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    
    val colorOptions = listOf(
        "#F44336", "#E91E63", "#9C27B0", "#673AB7",
        "#2196F3", "#03A9F4", "#00BCD4", "#009688",
        "#4CAF50", "#8BC34A", "#CDDC39", "#FFEB3B",
        "#FFC107", "#FF9800", "#FF5722", "#795548",
        "#9E9E9E", "#607D8B", "#C6FF00", "#E0E0E0"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        onSave(
                            Category(
                                id = category?.id ?: System.currentTimeMillis().toString(),
                                name = name,
                                icon = selectedIcon,
                                type = type,
                                color = selectedColor
                            )
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = currentAccent,
                    contentColor = if (currentAccent.luminance() > 0.5f) Color.Black else Color.White
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (category == null) vaultText(VaultRes.string.choice_add_category) else vaultText(VaultRes.string.choice_update_category), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(vaultText(VaultRes.string.ui_cancel), color = currentAccent)
            }
        },
        title = {
            Text(if (category == null) vaultText(VaultRes.string.choice_add_category) else vaultText(VaultRes.string.choice_edit_category), color = textColor, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Live Preview Chip
                Surface(
                    color = Color.Transparent,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, textColor.copy(alpha = 0.1f)),
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CategoryIcon(
                            iconId = selectedIcon,
                            categoryColor = selectedColor,
                            size = 24.dp
                        )
                        Text(name.ifBlank { vaultText(VaultRes.string.screen_category) }, color = textColor, fontWeight = FontWeight.Bold)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CategoryIcon(
                            iconId = selectedIcon,
                            categoryColor = selectedColor,
                            size = 64.dp
                        )
                        TextButton(onClick = { showIconPicker = true }) {
                            Text(vaultText(VaultRes.string.ui_choose_icon), color = currentAccent)
                        }
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(vaultText(VaultRes.string.ui_category_name)) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = currentAccent,
                        focusedLabelColor = currentAccent,
                        unfocusedTextColor = textColor,
                        focusedTextColor = textColor,
                        unfocusedBorderColor = textColor.copy(alpha = 0.2f)
                    ),
                    shape = RoundedCornerShape(12.dp)
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { type = "expense" },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (type == "expense") currentAccent else textColor.copy(alpha = 0.05f),
                            contentColor = if (type == "expense") (if (currentAccent.luminance() > 0.5f) Color.Black else Color.White) else textColor.copy(alpha = 0.6f)
                        ),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(vaultText(VaultRes.string.ui_expense))
                    }
                    Button(
                        onClick = { type = "income" },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (type == "income") currentAccent else textColor.copy(alpha = 0.05f),
                            contentColor = if (type == "income") (if (currentAccent.luminance() > 0.5f) Color.Black else Color.White) else textColor.copy(alpha = 0.6f)
                        ),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(vaultText(VaultRes.string.ui_income))
                    }
                }

                Text(vaultText(VaultRes.string.ui_accent_color), style = MaterialTheme.typography.labelMedium, color = textColor.copy(alpha = 0.6f))
                
                LazyVerticalGrid(
                    columns = GridCells.Fixed(5),
                    modifier = Modifier.height(130.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(colorOptions) { colorHex ->
                        val color = try { Color(android.graphics.Color.parseColor(colorHex)) } catch (e: Exception) { Color.Gray }
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(color)
                                .border(
                                    width = if (selectedColor == colorHex) 2.dp else 0.dp,
                                    color = if (selectedColor == colorHex) (if(isDarkTheme) Color.White else Color.Black) else Color.Transparent,
                                    shape = CircleShape
                                )
                                .clickable { selectedColor = colorHex },
                            contentAlignment = Alignment.Center
                        ) {}
                    }
                }
            }
        }
    )

    if (showIconPicker) {
        IconPickerBottomSheet(
            currentIconId = selectedIcon,
            onIconSelected = { selectedIcon = it },
            onDismiss = { showIconPicker = false },
            accentColor = currentAccent
        )
    }
}
