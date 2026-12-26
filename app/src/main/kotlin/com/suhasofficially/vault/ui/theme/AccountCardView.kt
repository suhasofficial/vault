package com.suhasofficially.vault.ui.theme

import com.suhasofficially.vault.R as VaultRes
import androidx.compose.ui.res.stringResource as vaultText
import android.annotation.SuppressLint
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
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suhasofficially.vault.data.model.Account
import com.suhasofficially.vault.ui.formatCurrency

const val CARD_ASPECT_RATIO = 1.586f

// Keep the chosen hue while leaving contrast for the white type and foil pattern.
// Only the rendered card is shaded. The stored account color is unchanged.
internal fun Color.cardBackground(): Color {
    val opaque = copy(alpha = 1f)
    val luminance = opaque.luminance()
    if (luminance <= 0.15f) return opaque
    val linear = opaque.convert(ColorSpaces.LinearSrgb)
    val scale = 0.15f / luminance
    return linear.copy(
        red = linear.red * scale, green = linear.green * scale, blue = linear.blue * scale
    ).convert(ColorSpaces.Srgb)
}

@SuppressLint("UnusedBoxWithConstraintsScope")
@Composable
fun AccountCard(
    account: Account,
    isBalanceVisible: Boolean,
    currencySymbol: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {},
    compact: Boolean = false
) {
    val baseColor = remember(account.color) {
        val chosen = runCatching { Color(android.graphics.Color.parseColor(account.color)) }
            .getOrDefault(LimeGreen)
        chosen.cardBackground()
    }

    val foreground = Color.White
    val balance = remember(account.balance, currencySymbol, isBalanceVisible) {
        formatCurrency(account.balance, currencySymbol, isVisible = isBalanceVisible, decimalColor = foreground, decimalAlpha = 1f)
    }
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale = animateFloatAsState(
        targetValue = if (isPressed) 0.97f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = vaultText(VaultRes.string.ui_accountcardscale)
    )

    val isWallet = account.category.equals("Wallet", true) ||
        account.category.equals("Cash", true) || account.type.equals("Wallet", true) ||
        account.type.equals("Cash", true)

    if (!isWallet && !compact) {
        BankCardLayout(
            account = account,
            modifier = modifier,
            baseColor = baseColor,
            ink = foreground,
            scale = scale,
            interactionSource = interactionSource,
            balance = balance,
            showDetails = isBalanceVisible,
            onClick = onClick
        )
        return
    }

    val cardShape = RoundedCornerShape(22.dp)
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

    BoxWithConstraints(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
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
            val backgroundBrush = Brush.linearGradient(
                listOf(lerp(baseColor, Color.Black, 0.08f), lerp(baseColor, Color.Black, 0.28f))
            )
            val sheen = Path().apply {
                moveTo(w * 0.35f, 0f); lineTo(w, h * 0.65f); lineTo(w, h * 0.40f)
                lineTo(w * 0.60f, 0f); close()
            }
            val sheenBrush = Brush.linearGradient(
                listOf(foreground.copy(alpha = 0.04f), Color.Transparent),
                Offset(w * 0.35f, 0f), Offset(w, h * 0.65f)
            )
            val strokeW = 1.dp.toPx()
            val edgeBrush = Brush.linearGradient(
                listOf(Color.White.copy(alpha = 0.20f), Color.White.copy(alpha = 0.05f)),
                Offset.Zero, Offset(w, h)
            )
            onDrawBehind {
                drawRect(backgroundBrush)
                drawPath(sheen, sheenBrush)
                drawRoundRect(
                    brush = edgeBrush,
                    topLeft = Offset(strokeW / 2f, strokeW / 2f),
                    size = Size(w - strokeW, h - strokeW),
                    cornerRadius = CornerRadius(22.dp.toPx() - strokeW / 2f),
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
                BalanceChange(balance, isBalanceVisible) { FittedAmount(it, if (compact) 22.sp else 30.sp, foreground) }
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

// Older accounts only have the four-digit account field. Never show a partial
// entry from the editor, or more than the last four digits from a stored card.
internal fun Account.displayEnding(): String? {
    fun suffix(source: String?) = source?.filter(Char::isDigit)?.takeLast(4)?.takeIf { it.length == 4 }
    return suffix(cardNumber) ?: suffix(accountNumber)
}

@SuppressLint("UnusedBoxWithConstraintsScope")
@Composable
private fun BankCardLayout(
    account: Account,
    modifier: Modifier,
    baseColor: Color,
    ink: Color,
    scale: State<Float>,
    interactionSource: MutableInteractionSource,
    balance: AnnotatedString,
    showDetails: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(22.dp)
    val ending = if (showDetails) account.displayEnding() else null
    val expiry = account.validThru?.takeIf { showDetails && it.isNotBlank() }
    val network = account.cardNetwork?.uppercase()?.takeUnless { it.isBlank() || it == "NONE" }
    val type = when {
        account.category.equals("Credit Card", true) -> "CREDIT"
        account.category.equals("Debit Card", true) -> "DEBIT"
        account.type.contains("current", true) -> "CURRENT"
        account.type.contains("saving", true) -> "SAVINGS"
        account.type.contains("credit", true) -> "CREDIT"
        account.type.contains("debit", true) -> "DEBIT"
        account.type.equals("bank account", true) -> "BANK"
        else -> account.type.uppercase().ifBlank { "BANK" }
    }
    BoxWithConstraints(
        modifier = modifier
            .graphicsLayer { scaleX = scale.value; scaleY = scale.value }
            .clip(shape)
            .bankCardFinish(baseColor)
            .border(1.dp, Color.White.copy(alpha = 0.20f), shape)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
    ) {
        // Keep physical card proportions at normal sizes, allowing more room for large text.
        val narrow = maxWidth < 300.dp
        val side = if (narrow) 16.dp else 22.dp
        val largeText = maxWidth < 260.dp * LocalDensity.current.fontScale
        val detailsWidth = (maxWidth - side * 2) * 0.44f
        Column(
            Modifier.fillMaxWidth().heightIn(min = maxWidth / CARD_ASPECT_RATIO)
                .padding(horizontal = side, vertical = if (narrow) 14.dp else 18.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    account.name, Modifier.weight(1f).padding(end = 10.dp), color = ink,
                    fontSize = 20.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                Text(
                    type, Modifier.widthIn(max = 116.dp), color = ink, fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold, letterSpacing = 1.4.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
            Box(Modifier.padding(top = 8.dp)) { CardChip(ink) }
            CardNumberLine(ending, ink, largeText)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f).padding(end = 10.dp)) {
                    Text(vaultText(VaultRes.string.ui_balance), color = ink, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(2.dp))
                    BalanceChange(balance, showDetails) { FittedAmount(it, 25.sp, ink) }
                }
                Column(Modifier.widthIn(max = detailsWidth), horizontalAlignment = Alignment.End) {
                    if (expiry != null) {
                        Text(
                            vaultText(VaultRes.string.extra_valid_through_1_s, expiry), color = ink,
                            fontSize = 11.sp, fontWeight = FontWeight.Medium
                        )
                        Spacer(Modifier.height(3.dp))
                    }
                    Text(
                        network ?: "VAULT", color = ink,
                        fontSize = if (network == "MASTERCARD") 13.sp else 19.sp,
                        fontStyle = FontStyle.Italic, fontWeight = FontWeight.Black,
                        letterSpacing = if (network == null) 1.sp else 0.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun CardNumberLine(ending: String?, ink: Color, largeText: Boolean) {
    val endingLabel = vaultText(VaultRes.string.extra_ending_in_1_s, ending.orEmpty().toList().joinToString(" "))
    val groups = if (largeText) 2 else 4
    Row(
        Modifier.padding(vertical = 10.dp).widthIn(max = if (largeText) 156.dp else 268.dp)
            .fillMaxWidth().clearAndSetSemantics {
                if (ending != null) contentDescription = endingLabel
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        repeat(groups) { group ->
            if (group == groups - 1 && ending != null) {
                Text(
                    ending, color = ink, fontSize = 18.sp, letterSpacing = 2.sp,
                    fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Medium
                )
            } else {
                Row(
                    Modifier.height(22.dp), horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(4) { Spacer(Modifier.size(5.dp).background(ink, CircleShape)) }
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
