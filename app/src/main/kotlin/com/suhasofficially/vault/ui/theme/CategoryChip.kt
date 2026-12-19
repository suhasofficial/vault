package com.suhasofficially.vault.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import com.suhasofficially.vault.data.model.Category

@Composable
fun CategoryChip(
    category: Category,
    isSelected: Boolean,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    onClick: () -> Unit
) {
    val color = remember(category.color, accentColor) { category.color.savedColorOr(accentColor) }
    SelectionChip(category.name, category.icon, color, isSelected, onClick)
}
