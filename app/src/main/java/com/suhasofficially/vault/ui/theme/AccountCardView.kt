package com.suhasofficially.vault.ui.theme

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suhasofficially.vault.data.model.Account
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs

/** HSV-based adjust so colors stay saturated instead of turning pastel */
private fun Color.adjust(satMul: Float = 1f, valMul: Float = 1f): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(this.toArgb(), hsv)
    hsv[1] = (hsv[1] * satMul).coerceIn(0f, 1f)
    hsv[2] = (hsv[2] * valMul).coerceIn(0f, 1f)
    return Color(android.graphics.Color.HSVToColor(hsv))
}

const val CARD_ASPECT_RATIO = 1.586f

private val indianNumberFormat: NumberFormat =
    NumberFormat.getNumberInstance(Locale("en", "IN")).apply {
        minimumFractionDigits = 2
        maximumFractionDigits = 2
    }

/** 💳 Glassmorphic Fintech Account Card */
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
            isBalanceVisible = isBalanceVisible,
            onClick = onClick
        )
        return
    }

    // Auto-shrink: reduce font size until the balance fits on one line
    var balanceSizeSp by remember(account.balance, isBalanceVisible) { mutableFloatStateOf(30f) }

    val balanceAnnotated = remember(account.balance, isBalanceVisible, currencySymbol, balanceSizeSp) {
        if (isBalanceVisible) {
            val formatted = indianNumberFormat.format(abs(account.balance))
            val dot = formatted.lastIndexOf('.')
            val intPart = if (dot >= 0) formatted.substring(0, dot) else formatted
            val decPart = if (dot >= 0) formatted.substring(dot) else ".00"
            val sign = if (account.balance < 0) "-" else ""

            buildAnnotatedString {
                append("$sign$currencySymbol$intPart")
                withStyle(
                    SpanStyle(
                        fontSize = (balanceSizeSp / 2f).sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White.copy(alpha = 0.50f)
                    )
                ) { append(decPart) }
            }
        } else {
            buildAnnotatedString { append("$currencySymbol ••••••") }
        }
    }

    Box(
        modifier = modifier
            .aspectRatio(CARD_ASPECT_RATIO)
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
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // 1. Base: pure account color -> deeper, still-saturated shade
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        baseColor.adjust(satMul = 1.05f, valMul = 1.05f),
                        baseColor.adjust(satMul = 1.10f, valMul = 0.72f)
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(w, h)
                )
            )

            // 2. Soft top-left glow (subtle)
            val r1 = 130.dp.toPx()
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = 0.12f), Color.Transparent),
                    center = Offset(0f, 0f),
                    radius = r1
                ),
                center = Offset(0f, 0f),
                radius = r1
            )

            // 3. Bottom-right color orb (same hue, brighter, keeps saturation)
            val r2 = 140.dp.toPx()
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        baseColor.adjust(satMul = 1.0f, valMul = 1.15f).copy(alpha = 0.45f),
                        Color.Transparent
                    ),
                    center = Offset(w, h),
                    radius = r2
                ),
                center = Offset(w, h),
                radius = r2
            )

            // 4. Very light frost (top only)
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.White.copy(alpha = 0.06f), Color.Transparent),
                    endY = h * 0.6f
                )
            )

            // 5. Faint sheen
            val sheen = Path().apply {
                moveTo(w * 0.35f, 0f)
                lineTo(w, h * 0.65f)
                lineTo(w, h * 0.40f)
                lineTo(w * 0.60f, 0f)
                close()
            }
            drawPath(
                path = sheen,
                brush = Brush.linearGradient(
                    colors = listOf(Color.White.copy(alpha = 0.07f), Color.Transparent),
                    start = Offset(w * 0.35f, 0f),
                    end = Offset(w, h * 0.65f)
                )
            )

            // 6. Glass edge
            val strokeW = 1.2.dp.toPx()
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.40f),
                        Color.White.copy(alpha = 0.05f)
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(w, h)
                ),
                topLeft = Offset(strokeW / 2f, strokeW / 2f),
                size = Size(w - strokeW, h - strokeW),
                cornerRadius = CornerRadius(28.dp.toPx() - strokeW / 2f),
                style = Stroke(width = strokeW)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(18.dp),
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
                    color = Color.White.copy(alpha = 0.90f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                )

                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f))
                        .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    AccountIcon(
                        iconId = account.icon,
                        size = 22.dp,
                        backgroundColor = Color.Transparent,
                        tint = Color.White
                    )
                }
            }

            Column {
                Text(
                    text = balanceAnnotated,
                    style = TextStyle(
                        fontFamily = FontFamily.Default,
                        fontSize = balanceSizeSp.sp,
                        lineHeight = balanceSizeSp.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        letterSpacing = (-0.5).sp,
                        fontFeatureSettings = "tnum",
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip,
                    onTextLayout = { result ->
                        if (result.hasVisualOverflow && balanceSizeSp > 16f) {
                            balanceSizeSp -= 2f
                        }
                    }
                )

                Spacer(modifier = Modifier.height(8.dp))

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.14f))
                        .border(1.dp, Color.White.copy(alpha = 0.40f), RoundedCornerShape(50))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = typeTag,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        color = Color.White,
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
    isBalanceVisible: Boolean,
    onClick: () -> Unit
) {
    val foreground = if (baseColor.luminance() > 0.62f) Color(0xFF101010) else Color.White
    val muted = foreground.copy(alpha = 0.68f)
    val digits = account.cardNumber.orEmpty().filter(Char::isDigit).takeLast(4)
    val masked = "**** **** **** " + digits.ifEmpty { "••••" }
    val type = account.type.uppercase().let {
        when {
            it.contains("CURRENT") -> "CURRENT"
            it.contains("SAVING") -> "SAVINGS"
            it.contains("CREDIT") -> "CREDIT"
            else -> "BANK"
        }
    }
    Box(
        modifier = modifier.aspectRatio(CARD_ASPECT_RATIO)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .shadow(12.dp, RoundedCornerShape(22.dp), clip = false)
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.linearGradient(listOf(baseColor.adjust(valMul = 1.08f), baseColor.adjust(valMul = 0.78f))))
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text(account.name, color = foreground, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(5.dp))
                    Text(type, color = muted, fontSize = 9.sp, letterSpacing = 1.sp)
                }
                Text(account.cardNetwork?.takeIf { it != "NONE" }?.uppercase() ?: "▣",
                    color = foreground, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
            Text(masked, color = foreground, fontSize = 15.sp, fontFamily = FontFamily.Monospace, letterSpacing = 1.2.sp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f)) {
                    Text("Balance", color = muted, fontSize = 10.sp)
                    MoneyText(account.balance, 22.sp, color = foreground, isVisible = isBalanceVisible)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Valid Thru", color = muted, fontSize = 9.sp)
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