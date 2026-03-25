package com.suhasofficially.vault.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun IconPicker(
    selected: String,
    onSelect: (String) -> Unit
) {

    val icons = listOf(
        "🍔","🚗","🛍️","🏠","🎮","📚","💊","✈️",
        "💻","💰","📦","🎵","🍕","🏋️","🎬","📱"
    )

    LazyVerticalGrid(
        columns = GridCells.Fixed(4),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.height(200.dp)
    ) {
        items(icons.size) { i ->
            val icon = icons[i]

            Button(
                onClick = { onSelect(icon) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (icon == selected)
                        MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.surface
                )
            ) {
                Text(icon)
            }
        }
    }
}