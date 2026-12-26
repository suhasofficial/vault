package com.suhasofficially.vault.ui.theme

import android.animation.ValueAnimator
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.sp
import com.suhasofficially.vault.ui.formatCurrency
import java.util.Locale
import kotlin.math.abs

// Match cents, units, tens etc. from the right, even across changes in grouping and sign.
internal data class Reel(val offset: Int, val first: Int, val travel: Int, val delay: Float) {
    fun digit(step: Int) = Math.floorMod(first + if (travel > 0) step else -step, 10)
}

internal fun netWorthReels(before: String?, after: String, rising: Boolean): List<Reel> {
    val old = before.orEmpty().mapNotNull { it.digitToIntOrNull() }.asReversed()
    val positions = after.indices.filter { after[it].isDigit() }
    return positions.mapIndexedNotNull { index, offset ->
        val target = after[offset].digitToInt()
        val start = old.getOrNull(positions.lastIndex - index)
        if (start == target) return@mapIndexedNotNull null
        val first = start ?: (target + 4 + index % 3) % 10
        val travel = if (rising) Math.floorMod(target - first, 10) else -Math.floorMod(first - target, 10)
        Reel(offset,first,travel,index.coerceAtMost(8) * .024f)
    }
}

private class LastAmount(var text: String?, var value: Double?, var balances: List<Double>)
internal class CounterMotion(val reels: List<Reel>) {
    val progress = Animatable(0f)
    var finished by mutableStateOf(false)
}

@Composable
internal fun NetWorthCounter(
    amount: Double, symbol: String, visible: Boolean, color: Color, accountBalances: List<Double> = emptyList()
) {
    val balances = if (visible) accountBalances else emptyList()
    val locale = Locale.getDefault()
    val formatted = remember(if (visible) amount else null, symbol, visible, color, locale) {
        formatCurrency(if (visible) amount else 0.0, symbol, isVisible = visible,
            decimalColor = color, decimalAlpha = .65f)
    }
    val target = formatted.text.takeIf { visible }
    val previous = remember(symbol, locale) { LastAmount(target, amount.takeIf { visible }, balances) }
    val animate = ValueAnimator.areAnimatorsEnabled()
    val motion = remember(previous, target, balances, animate) {
        when {
            !animate || (target == previous.text && balances == previous.balances) -> null
            target == null -> CounterMotion(emptyList())
            // A transfer can change both account balances while leaving net worth identical.
            target == previous.text -> CounterMotion(netWorthReels(null, target, true))
            else -> CounterMotion(netWorthReels(previous.text, target, amount >= (previous.value ?: amount)))
        }
    }
    SideEffect {
        previous.balances = balances
        previous.text = target
        previous.value = amount.takeIf { visible }
    }
    if (motion != null) LaunchedEffect(motion) {
        motion.progress.animateTo(1f, tween(if (visible) 540 else 180, easing = LinearEasing))
        motion.finished = true
    }
    // Mask immediately. Only the new bullets slide into view. Never compose an outgoing balance.
    val mask = if (visible || motion == null || motion.finished) Modifier else Modifier.graphicsLayer {
        translationY = (1f - motion.progress.value) * size.height * .16f
        alpha = .6f + .4f * motion.progress.value
    }
    key(formatted.text) {
        FittedAmount(formatted,44.sp,color,mask,motion?.takeIf { visible && !it.finished })
    }
}

// Keep a single real Text node for accessibility. Only drawing reads the frame clock.
// Use the same shaped, tabular text for all reels so currency, separators and cents stay put.
internal fun Modifier.rollAmount(text: AnnotatedString, style: TextStyle, measurer: TextMeasurer,
                                motion: CounterMotion): Modifier = drawWithCache {
    val base = measurer.measure(text,style,softWrap = false)
    val cells = motion.reels.map { it to base.getBoundingBox(it.offset) }.sortedBy { it.second.left }
    if (base.size.width > size.width + 1f || cells.isEmpty()) {
        onDrawWithContent { drawContent() }
    } else {
        val frames = List(10) { digit ->
            val chars = text.text.toCharArray()
            cells.forEach { (reel, _) ->
                val c = chars[reel.offset]
                chars[reel.offset] = c + (digit - c.digitToInt())
            }
            measurer.measure(AnnotatedString(chars.concatToString(), spanStyles = text.spanStyles), style,
                softWrap = false, skipCache = true)
        }
        onDrawWithContent {
            val progress = motion.progress.value
            if (progress >= 1f) {
                drawContent()
            } else {
                var edge = 0f
                for ((reel, bounds) in cells) {
                    if (bounds.left > edge) clipRect(left = edge, right = bounds.left) { this@onDrawWithContent.drawContent() }
                    edge = bounds.right
                    val phase = ((progress - reel.delay) / (1f - reel.delay)).coerceIn(0f,1f)
                    val distance = LinearOutSlowInEasing.transform(phase) * abs(reel.travel)
                    val step = distance.toInt()
                    val stride = if (reel.travel > 0) bounds.height else -bounds.height
                    val shift = -(distance - step) * stride
                    clipRect(bounds.left,bounds.top,bounds.right,bounds.bottom) {
                        drawText(frames[reel.digit(step)],topLeft = androidx.compose.ui.geometry.Offset(0f,shift))
                        if (shift != 0f) drawText(frames[reel.digit(step+1)],
                            topLeft = androidx.compose.ui.geometry.Offset(0f,shift + stride))
                    }
                }
                if (edge < size.width) clipRect(left = edge) { this@onDrawWithContent.drawContent() }
            }
        }
    }
}
