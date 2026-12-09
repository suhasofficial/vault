package com.suhasofficially.vault.ui

import android.media.AudioManager
import android.media.ToneGenerator
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suhasofficially.vault.data.model.VaultTransaction
import com.suhasofficially.vault.ui.theme.LimeGreen
import kotlinx.coroutines.delay

@Composable
fun TransactionSuccessScreen(
    transaction: VaultTransaction,
    accountName: String,
    currencySymbol: String,
    amountLeftToday: Double,
    amountLeftThisMonth: Double,
    onContinue: () -> Unit
) {
    var showContent by remember { mutableStateOf(false) }
    val successTone = remember(transaction.id) {
        runCatching { ToneGenerator(AudioManager.STREAM_NOTIFICATION, 80) }.getOrNull()
    }
    DisposableEffect(successTone) {
        onDispose { successTone?.release() }
    }
    LaunchedEffect(transaction.id, successTone) {
        successTone?.startTone(ToneGenerator.TONE_PROP_ACK, 260)
        showContent = false
        delay(80)
        showContent = true
    }
    val checkScale by animateFloatAsState(
        targetValue = if (showContent) 1f else .72f,
        animationSpec = spring(dampingRatio = .58f, stiffness = 260f),
        label = "successCheck"
    )
    val isIncome = transaction.type.equals("income", true)
    val successGreen = Color(0xFF20C66B)

    Box(
        Modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(Color(0xFF04180C), MaterialTheme.colorScheme.background.copy(alpha = .98f), MaterialTheme.colorScheme.background))
        )
    ) {
        Column(
            Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(54.dp))
            AnimatedVisibility(visible = showContent, enter = fadeIn() + scaleIn(initialScale = .72f)) {
                Box(
                    Modifier.size(142.dp).shadow(26.dp, CircleShape, ambientColor = successGreen.copy(alpha = .4f), spotColor = successGreen.copy(alpha = .35f))
                        .clip(CircleShape).background(successGreen).border(1.dp, Color.White.copy(alpha = .18f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Check, contentDescription = "Saved", tint = Color.White, modifier = Modifier.size((78 * checkScale).dp))
                }
            }
            Spacer(Modifier.height(34.dp))
            Text(
                if (isIncome) "Income saved!" else "Transaction saved!",
                color = Color.White,
                fontSize = 30.sp,
                lineHeight = 36.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(14.dp))
            Text(
                formatCurrency(transaction.amount, currencySymbol, isVisible = true),
                color = Color.White,
                fontSize = 48.sp,
                lineHeight = 54.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "${transaction.category} · $accountName",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(48.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = Color(0xFF10151C),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF222B36))
            ) {
                Column {
                    Row(Modifier.fillMaxWidth()) {
                        ConfirmationMetric("LEFT TODAY", currencySymbol, amountLeftToday, Modifier.weight(1f))
                        Box(Modifier.padding(vertical = 0.dp).size(width = 1.dp, height = 112.dp).background(Color(0xFF222B36)))
                        ConfirmationMetric("LEFT THIS MONTH", currencySymbol, amountLeftThisMonth, Modifier.weight(1f))
                    }
                    HorizontalDivider(color = Color(0xFF222B36))
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.size(42.dp).clip(CircleShape).background(LimeGreen.copy(alpha = .16f)), contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Check, null, tint = LimeGreen, modifier = Modifier.size(22.dp))
                        }
                        Column(Modifier.weight(1f)) {
                            Text(if (isIncome) "Income recorded" else "Expense recorded", color = Color.White, fontWeight = FontWeight.Bold)
                            Text("Your balance has been updated", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                        }
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            Button(
                onClick = onContinue,
                modifier = Modifier.fillMaxWidth().height(62.dp),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = LimeGreen, contentColor = Color.Black)
            ) {
                Text("Continue", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun ConfirmationMetric(label: String, currency: String, amount: Double, modifier: Modifier = Modifier) {
    Column(modifier.padding(horizontal = 20.dp, vertical = 20.dp)) {
        Text(label, color = Color(0xFF9AA4B4), fontSize = 12.sp, letterSpacing = 1.2.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        Text(formatCurrency(amount, currency, isVisible = true), color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
    }
}
