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
    SelectionChip(localCategoryName(category), category.icon, color, isSelected, onClick)
}

@Composable
internal fun localCategoryName(category: com.suhasofficially.vault.data.model.Category): String {
    val names = listOf("Food", "Travel", "Shopping", "Bills", "Salary", "Freelance", "Debt")
    val index = (category.id.toIntOrNull() ?: 0) - 1
    return if (names.getOrNull(index) == category.name) androidx.compose.ui.res.stringArrayResource(
        com.suhasofficially.vault.R.array.standard_categories)[index] else category.name
}
