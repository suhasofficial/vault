package com.suhasofficially.vault.ui.theme

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.suhasofficially.vault.ui.formatCurrency
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suhasofficially.vault.data.model.Account

const val CARD_ASPECT_RATIO = 1.586f

// Move the gradient away from the foreground color to keep both ends legible.
private fun cardGradient(base: Color, foreground: Color): Brush {
    val target = if (foreground == Color.Black) Color.White else Color.Black
    return Brush.linearGradient(listOf(lerp(base, target, 0.08f), lerp(base, target, 0.28f)))
}

@Composable
fun AccountCard(
    account: Account,
    isBalanceVisible: Boolean,
    currencySymbol: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {},
    compact: Boolean = false
) {
    val cardShape = RoundedCornerShape(24.dp)

    val baseColor = remember(account.color) {
        try {
            Color(android.graphics.Color.parseColor(account.color))
        } catch (e: Exception) {
            LimeGreen
        }
    }

    val foreground = baseColor.contrastingText()
    val balance = formatCurrency(
        account.balance, currencySymbol, isVisible = isBalanceVisible, decimalColor = foreground
    )
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.97f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "glassCardScale"
    )

    val isWallet = account.category.equals("Wallet", true) ||
        account.category.equals("Cash", true) || account.type.equals("Wallet", true) ||
        account.type.equals("Cash", true)

    val typeTag = remember(account.type) {
        val t = account.type.lowercase()
        when {
            t.contains("bank") -> "BANK"
            t.contains("cash") -> "CASH"
            t.contains("wallet") -> "WALLET"
            t.contains("card") -> "CARD"
            else -> account.type.uppercase().ifEmpty { "SAVINGS" }
        }
    }

    if (!isWallet && !compact) {
        BankCardLayout(
            account = account,
            modifier = modifier,
            baseColor = baseColor,
            scale = scale,
            interactionSource = interactionSource,
            balance = balance,
            onClick = onClick
        )
        return
    }

    BoxWithConstraints(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(
                elevation = 16.dp,
                shape = cardShape,
                clip = false,
                spotColor = baseColor.copy(alpha = 0.35f),
                ambientColor = baseColor.copy(alpha = 0.35f)
            )
            .clip(cardShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
    ) {
        Spacer(modifier = Modifier.matchParentSize().drawWithCache {
            val w = size.width
            val h = size.height
            val backgroundBrush = cardGradient(baseColor, foreground)
            val sheen = Path().apply {
                moveTo(w * 0.35f, 0f); lineTo(w, h * 0.65f); lineTo(w, h * 0.40f)
                lineTo(w * 0.60f, 0f); close()
            }
            val sheenBrush = Brush.linearGradient(
                listOf(foreground.copy(alpha = 0.04f), Color.Transparent),
                Offset(w * 0.35f, 0f), Offset(w, h * 0.65f)
            )
            val strokeW = 1.2.dp.toPx()
            val edgeBrush = Brush.linearGradient(
                listOf(Color.White.copy(alpha = 0.40f), Color.White.copy(alpha = 0.05f)),
                Offset.Zero, Offset(w, h)
            )
            onDrawBehind {
                drawRect(backgroundBrush)
                drawPath(sheen, sheenBrush)
                drawRoundRect(
                    brush = edgeBrush,
                    topLeft = Offset(strokeW / 2f, strokeW / 2f),
                    size = Size(w - strokeW, h - strokeW),
                    cornerRadius = CornerRadius(28.dp.toPx() - strokeW / 2f),
                    style = Stroke(width = strokeW)
                )
            }
        })

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = maxWidth / CARD_ASPECT_RATIO)
                .padding(if (compact) 14.dp else 18.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = account.name,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = foreground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                )

                Box(
                    modifier = Modifier
                        .size(if (compact) 30.dp else 40.dp)
                        .clip(CircleShape)
                        .background(foreground.copy(alpha = 0.08f))
                        .border(1.dp, foreground.copy(alpha = 0.35f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    AccountIcon(
                        iconId = account.icon,
                        size = if (compact) 18.dp else 22.dp,
                        backgroundColor = Color.Transparent,
                        tint = foreground
                    )
                }
            }

            Column {
                Spacer(Modifier.height(8.dp))
                FittedAmount(balance, if (compact) 22.sp else 30.sp, foreground)
                Spacer(modifier = Modifier.height(8.dp))

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(foreground.copy(alpha = 0.08f))
                        .border(1.dp, foreground.copy(alpha = 0.40f), RoundedCornerShape(50))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = typeTag,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        color = foreground,
                        letterSpacing = 1.2.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun BankCardLayout(
    account: Account,
    modifier: Modifier,
    baseColor: Color,
    scale: Float,
    interactionSource: MutableInteractionSource,
    balance: androidx.compose.ui.text.AnnotatedString,
    onClick: () -> Unit
) {
    val foreground = baseColor.contrastingText()
    val muted = foreground.copy(alpha = 0.90f)
    val digits = account.cardNumber.orEmpty().filter(Char::isDigit).takeLast(4)
    val type = account.type.uppercase().let {
        when {
            it.contains("CURRENT") -> "CURRENT"
            it.contains("SAVING") -> "SAVINGS"
            it.contains("CREDIT") -> "CREDIT"
            else -> "BANK"
        }
    }
    BoxWithConstraints(
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .shadow(12.dp, RoundedCornerShape(22.dp), clip = false)
            .clip(RoundedCornerShape(22.dp))
            .background(cardGradient(baseColor, foreground))
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
    ) {
        // Drop mask groups before truncating the identifying digits at larger font scales.
        val mask = if (maxWidth < 250.dp * LocalDensity.current.fontScale) "••••  " else "••••  ••••  ••••  "
        Column(
            Modifier.fillMaxWidth().heightIn(min = maxOf(176.dp, maxWidth / CARD_ASPECT_RATIO))
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text(account.name, color = foreground, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(5.dp))
                    Text(type, color = muted, fontSize = 11.sp, letterSpacing = 1.sp)
                }
                val network = account.cardNetwork?.takeIf { it.isNotBlank() && it != "NONE" }
                if (network != null) {
                    Text(network.uppercase(), color = foreground, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                } else {
                    AccountIcon(iconId = account.icon, size = 22.dp, backgroundColor = Color.Transparent, tint = foreground)
                }
            }
            Text(
                mask + digits.ifEmpty { "••••" }, Modifier.padding(vertical = 8.dp), color = foreground,
                fontSize = 14.sp, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f)) {
                    Text("Balance", color = muted, fontSize = 12.sp)
                    FittedAmount(balance, 24.sp, foreground, Modifier.padding(end = 8.dp))
                }
                if (!account.validThru.isNullOrBlank()) Column(horizontalAlignment = Alignment.End) {
                    Text("Valid thru", color = muted, fontSize = 11.sp)
                    Text(account.validThru?.ifBlank { "--/--" } ?: "--/--", color = foreground, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                }
            }
        }
    }
}

/** Compatibility wrapper so existing call sites keep working */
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
    onClick: () -> Unit = {},
    compact: Boolean = false
) {
    AccountCard(
        account = account,
        isBalanceVisible = isBalanceVisible,
        currencySymbol = currencySymbol,
        modifier = modifier,
        onClick = onClick,
        compact = compact
    )
}