package com.suhasofficially.vault.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suhasofficially.vault.data.model.Account
import com.suhasofficially.vault.ui.CardGradientUtils
import com.suhasofficially.vault.ui.formatCurrency

@Composable
fun AccountCardView(
    account: Account,
    isBalanceVisible: Boolean,
    currencySymbol: String,
    modifier: Modifier = Modifier,
    showIncome: Boolean = false,
    income: Double = 0.0,
    expense: Double = 0.0,
    isSmall: Boolean = false,
    accentColor: Color = LimeGreen,
    onClick: () -> Unit = {}
) {
    val cardGradient = CardGradientUtils.getCardGradient(account.color)

    if (isSmall) {
        // Home Screen Small Card Design (Kept compact for grid/row)
        Box(
            modifier = modifier
                .clip(RoundedCornerShape(20.dp))
                .background(cardGradient)
                .clickable { onClick() }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.15f),
                                Color.Transparent,
                                Color.Transparent
                            ),
                            start = Offset(0f, 0f),
                            end = Offset(200f, 200f)
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = account.category.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.7f),
                            fontSize = 10.sp
                        )
                        Text(
                            text = account.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1
                        )
                    }
                    AccountIcon(
                        iconId = account.icon,
                        size = 36.dp,
                        backgroundColor = Color.White.copy(alpha = 0.2f),
                        tint = Color.White
                    )
                }

                Column {
                    Text(
                        text = formatCurrency(account.balance, currencySymbol, isVisible = isBalanceVisible),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = account.type,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.5f)
                    )
                }
            }
            
            Box(
                modifier = Modifier
                    .padding(12.dp)
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (account.balance < 0) RedBalance else accentColor)
                    .align(Alignment.TopEnd)
            )
        }
    } else {
        // Full Width Card Design (Accounts Screen) - High Realism
        Surface(
            modifier = modifier,
            shape = RoundedCornerShape(24.dp),
            color = Color.Transparent,
            shadowElevation = 12.dp
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(cardGradient)
                    .border(
                        width = 1.dp,
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.4f),
                                Color.Transparent,
                                Color.White.copy(alpha = 0.15f)
                            )
                        ),
                        shape = RoundedCornerShape(24.dp)
                    )
                    .clickable { onClick() }
            ) {
                // Background Pattern (Subtle circular gradients)
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color.White.copy(alpha = 0.08f), Color.Transparent),
                            center = Offset(size.width * 0.9f, size.height * 0.1f),
                            radius = size.width * 0.4f
                        )
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(26.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // Top Row: Bank Info & Branding
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column {
                            Text(
                                text = account.category.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.85f),
                                letterSpacing = 2.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = account.name,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                fontSize = 22.sp
                            )
                        }
                        
                        AccountIcon(
                            iconId = account.icon,
                            size = 46.dp,
                            backgroundColor = Color.White.copy(alpha = 0.25f),
                            tint = Color.White
                        )
                    }

                    // Middle Row: Chip, Contactless Icon, and Account Number
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            if (account.category.contains("Card", ignoreCase = true) || account.type.contains("Card", ignoreCase = true)) {
                                // Realistic Metallic Chip
                                Box(
                                    modifier = Modifier
                                        .width(46.dp)
                                        .height(34.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(
                                            brush = Brush.linearGradient(
                                                colors = listOf(
                                                    Color(0xFFFFD700),
                                                    Color(0xFFE6BE00),
                                                    Color(0xFFCC9900)
                                                )
                                            )
                                        )
                                ) {
                                    Canvas(modifier = Modifier.fillMaxSize()) {
                                        val strokeWidth = 0.8.dp.toPx()
                                        val color = Color.Black.copy(alpha = 0.3f)
                                        
                                        drawLine(color, Offset(size.width * 0.3f, 0f), Offset(size.width * 0.3f, size.height), strokeWidth)
                                        drawLine(color, Offset(size.width * 0.7f, 0f), Offset(size.width * 0.7f, size.height), strokeWidth)
                                        drawLine(color, Offset(0f, size.height * 0.5f), Offset(size.width, size.height * 0.5f), strokeWidth)
                                        
                                        drawRoundRect(
                                            color = color,
                                            topLeft = Offset(size.width * 0.25f, size.height * 0.25f),
                                            size = androidx.compose.ui.geometry.Size(size.width * 0.5f, size.height * 0.5f),
                                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx()),
                                            style = Stroke(width = strokeWidth)
                                        )
                                    }
                                }
                                
                                Icon(
                                    imageVector = Icons.Default.Wifi,
                                    contentDescription = null,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .rotate(90f),
                                    tint = Color.White.copy(alpha = 0.7f)
                                )
                            }
                        }

                        // Abstract Card Brand Logo (Two overlapping circles like Mastercard)
                        if (account.category.contains("Card", ignoreCase = true)) {
                            Row(modifier = Modifier.offset(x = 4.dp)) {
                                Box(modifier = Modifier.size(28.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.15f)))
                                Box(modifier = Modifier.size(28.dp).offset(x = (-12).dp).clip(CircleShape).background(Color.White.copy(alpha = 0.25f)))
                            }
                        }
                    }

                    // Account Number Section
                    val accNumber = account.accountNumber ?: ""
                    if (accNumber.isNotEmpty()) {
                        val lastFour = accNumber.takeLast(4)
                        val maskedNumber = if (accNumber.length >= 12) {
                            "••••  ••••  ••••  $lastFour"
                        } else if (accNumber.length >= 8) {
                            "••••  ••••  $lastFour"
                        } else {
                            "••••  $lastFour"
                        }
                        
                        Text(
                            text = maskedNumber,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = FontFamily.Monospace,
                                letterSpacing = 3.sp
                            ),
                            color = Color.White.copy(alpha = 0.95f),
                            fontSize = 20.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    // Bottom Row: Balance & Activity
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Column {
                            Text(
                                text = "TOTAL BALANCE",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.75f),
                                letterSpacing = 1.2.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = formatCurrency(account.balance, currencySymbol, isVisible = isBalanceVisible),
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Black,
                                color = Color.White,
                                fontSize = 26.sp
                            )
                        }

                        if (showIncome) {
                            Column(
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                RealisticStatPill(
                                    amount = income,
                                    symbol = currencySymbol,
                                    isVisible = isBalanceVisible,
                                    icon = Icons.Default.ArrowDownward,
                                    iconColor = Color(0xFF4CAF50)
                                )
                                RealisticStatPill(
                                    amount = expense,
                                    symbol = currencySymbol,
                                    isVisible = isBalanceVisible,
                                    icon = Icons.Default.ArrowUpward,
                                    iconColor = Color(0xFFFF5252)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RealisticStatPill(
    amount: Double,
    symbol: String,
    isVisible: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconColor: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.End,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color.Black.copy(alpha = 0.2f))
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconColor,
            modifier = Modifier.size(12.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = formatCurrency(amount, symbol, isVisible = isVisible),
            style = MaterialTheme.typography.labelMedium,
            color = Color.White,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 12.sp
        )
    }
}
