package com.suhasofficially.vault.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun CategoryIcon(
    iconId: String,
    modifier: Modifier = Modifier,
    categoryColor: String? = null,
    tint: Color? = null,
    backgroundColors: Color? = null,
    size: Dp = 40.dp
) {
    val vector = IconMapper.getIconById(iconId)
    val isKnownId = iconId.isNotEmpty() && IconMapper.has(iconId)
    val isEmoji = !isKnownId && iconId.isNotEmpty() && iconId.any { it.code > 127 || it.isSurrogate() }

    val isDarkTheme = MaterialTheme.colorScheme.surface.luminance() < 0.5f

    val finalTint: Color
    val finalBg: Color
    var borderModifier: Modifier = Modifier

    if (categoryColor != null) {
        val parsedColor = try {
            Color(android.graphics.Color.parseColor(categoryColor))
        } catch (e: Exception) {
            if (isDarkTheme) LimeGreen else DarkLimeGreen
        }
        
        // If color is too light in Light Theme, darken it for the icon and add a border
        finalTint = if (!isDarkTheme && parsedColor.luminance() > 0.8f) {
            Color.DarkGray
        } else {
            parsedColor
        }
        
        finalBg = backgroundColors ?: parsedColor.copy(alpha = 0.2f)
        
        if (!isDarkTheme && parsedColor.luminance() > 0.9f) {
            borderModifier = Modifier.border(1.dp, Color.LightGray, CircleShape)
        }
    } else {
        finalTint = tint ?: (if (isDarkTheme) Color.White else Color.Black)
        finalBg = backgroundColors ?: (if (isDarkTheme) VaultSurfaceElevated else Color(0xFFF0F0F0))
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(finalBg)
            .then(borderModifier),
        contentAlignment = Alignment.Center
    ) {
        if (isEmoji) {
            Text(
                text = iconId,
                fontSize = (size.value * 0.5f).sp
            )
        } else {
            Icon(
                imageVector = vector,
                contentDescription = null,
                modifier = Modifier.size(size * 0.55f),
                tint = finalTint
            )
        }
    }
}

// Resolve explicit links before fallbacks. An old category can be renamed or missing.
internal fun com.suhasofficially.vault.data.model.VaultTransaction.ledgerIcon(
    categoryIcon: String?, goalIcon: String? = null
): String = when {
    debtId != null -> "handshake"
    loanId != null -> "bank"
    id.startsWith("bill:") -> "receipt"
    linkedGoalId != null -> sourceIcon ?: goalIcon ?: "savings"
    recurringId != null -> sourceIcon?.takeUnless { it.isBlank() || it == "wallet" }
        ?: Services.match(name) ?: sourceIcon ?: categoryIcon ?: "recurring_plan"
    pairId != null || type == "transfer" || category.equals("Transfer", true) -> "transfer"
    category.equals("Debt", true) -> "handshake"
    category.equals("Loan", true) -> "bank"
    category.equals("Savings", true) -> sourceIcon ?: goalIcon ?: "savings"
    else -> sourceIcon ?: categoryIcon ?: "receipt"
}

internal fun com.suhasofficially.vault.data.model.RecurringTransaction.displayIcon(): String =
    iconId?.takeUnless { it == "wallet" || it.isBlank() } ?: Services.match(name) ?: iconId ?: "recurring_plan"
