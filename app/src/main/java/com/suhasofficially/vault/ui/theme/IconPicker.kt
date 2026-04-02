package com.suhasofficially.vault.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun AccountIcon(
    iconId: String,
    size: Dp = 24.dp,
    backgroundColor: Color = Color.Transparent,
    tint: Color = Color.White
) {
    val vector = when (iconId) {
        "bank" -> Icons.Default.AccountBalance
        "creditcard" -> Icons.Default.CreditCard
        "basket" -> Icons.Default.ShoppingBasket
        "money" -> Icons.Default.AttachMoney
        "coins" -> Icons.Default.MonetizationOn
        "chart" -> Icons.Default.ShowChart
        "trending_down" -> Icons.Default.TrendingDown
        "home" -> Icons.Default.Home
        "car" -> Icons.Default.DirectionsCar
        "salary" -> Icons.Default.Work
        else -> null
    }

    Box(
        modifier = Modifier
            .size(size)
            .background(backgroundColor, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (vector != null) {
            Icon(
                imageVector = vector,
                contentDescription = null,
                modifier = Modifier.size(size * 0.6f),
                tint = tint
            )
        } else {
            Text(text = iconId, fontSize = (size.value * 0.6).sp)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IconPickerBottomSheet(
    currentIconId: String,
    onIconSelected: (String) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1A1A1A),
        contentColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            Text(
                "Select Icon",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(bottom = 20.dp)
            )

            val icons = listOf(
                "🍔","🚗","🛍️","🏠","🎮","📚","💊","✈️",
                "💻","💰","📦","🎵","🍕","🏋️","🎬","📱",
                "🏦", "💳", "👛", "💰", "💵", "📈", "📉", "🏠", "🚗", "💼",
                "🚲", "🚢", "⛽", "🏥", "🍱", "☕", "🍺", "🎬"
            ).distinct()

            LazyVerticalGrid(
                columns = GridCells.Fixed(5),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth().heightIn(max = 400.dp)
            ) {
                items(icons) { icon ->
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .background(
                                if (currentIconId == icon) LimeGreen.copy(alpha = 0.2f) else Color.White.copy(alpha = 0.05f),
                                RoundedCornerShape(16.dp)
                            )
                            .clickable {
                                onIconSelected(icon)
                                onDismiss()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(icon, fontSize = 24.sp)
                    }
                }
            }
            Spacer(modifier = Modifier.height(40.dp))
        }
    }
}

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
        items(icons) { icon ->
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
