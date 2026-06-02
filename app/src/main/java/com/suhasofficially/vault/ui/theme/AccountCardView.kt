package com.suhasofficially.vault.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(cardGradient)
            .clickable { onClick() }
    ) {
        // Shine Effect Overlay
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

        if (isSmall) {
            // Home Screen Small Card Design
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
            
            // Small status dot for Home screen cards
            Box(
                modifier = Modifier
                    .padding(12.dp)
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (account.balance < 0) RedBalance else accentColor)
                    .align(Alignment.TopEnd)
            )
        } else {
            // Full Width Card Design (Accounts Screen)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column {
                        Text(
                            text = account.category.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.7f),
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = account.name,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        
                        Spacer(modifier = Modifier.height(8.dp))
                        
                        // Chip Indicator for Debit/Credit Cards
                        if (account.category.contains("Card", ignoreCase = true)) {
                            Box(
                                modifier = Modifier
                                    .width(40.dp)
                                    .height(28.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(
                                        brush = Brush.linearGradient(
                                            colors = listOf(
                                                Color(0xFFFFD700).copy(alpha = 0.8f),
                                                Color(0xFFFFA500).copy(alpha = 0.8f)
                                            )
                                        )
                                    )
                            )
                        }
                    }
                    
                    AccountIcon(
                        iconId = account.icon,
                        size = 48.dp,
                        backgroundColor = Color.White.copy(alpha = 0.2f),
                        tint = Color.White
                    )
                }

                // Middle: Masked Account Number
                val lastFour = account.accountNumber?.takeLast(4) ?: ""
                val maskedNumber = if (lastFour.isNotEmpty()) {
                    if (account.accountNumber!!.length >= 4) "•••• •••• $lastFour" else account.accountNumber
                } else ""
                
                if (maskedNumber.isNotEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = maskedNumber,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = FontFamily.Monospace,
                                letterSpacing = 2.sp
                            ),
                            color = Color.White.copy(alpha = 0.9f),
                            fontSize = 20.sp
                        )
                        
                        if (account.category.contains("Card", ignoreCase = true)) {
                            Icon(
                                imageVector = Icons.Default.Wifi,
                                contentDescription = null,
                                modifier = Modifier
                                    .size(20.dp)
                                    .rotate(90f),
                                tint = Color.White.copy(alpha = 0.6f)
                            )
                        }
                    }
                } else {
                    Spacer(modifier = Modifier.height(24.dp))
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column {
                        Text(
                            text = "Total Balance",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.6f)
                        )
                        Text(
                            text = formatCurrency(account.balance, currencySymbol, isVisible = isBalanceVisible),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }

                    if (showIncome) {
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "Income " + formatCurrency(income, currencySymbol, "+", isVisible = isBalanceVisible),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.9f),
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "Expense " + formatCurrency(expense, currencySymbol, "-", isVisible = isBalanceVisible),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.9f),
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
    }
}
