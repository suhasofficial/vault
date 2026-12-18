package com.suhasofficially.vault.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp

// Cache the fine engraved curves at the card's actual size. No bitmap or per-frame path work.
internal fun Modifier.bankCardFinish(base: Color, ink: Color): Modifier = drawWithCache {
    val w = size.width
    val h = size.height
    val dark = ink == Color.White
    val shade = if (dark) Color(0xFF080F21) else Color.White
    val face = Brush.linearGradient(
        0f to lerp(base, shade, 0.19f),
        0.36f to base,
        0.78f to lerp(base, shade, 0.46f),
        1f to lerp(base, shade, 0.24f),
        start = Offset(0f, h), end = Offset(w, 0f)
    )
    val glow = Brush.radialGradient(
        colors = listOf(base, base.copy(alpha = 0f)),
        center = Offset(w * 0.96f, h * 0.48f), radius = w * 0.50f
    )
    val etching = Path().apply {
        repeat(42) { index ->
            val t = index / 41f
            moveTo(w * (0.36f + 0.58f * t), -h * 0.08f)
            cubicTo(
                w * (0.96f - 0.27f * t), h * (0.15f + 0.26f * t),
                w * (0.42f + 0.60f * t), h * (0.58f - 0.49f * t),
                w * 1.06f, h * (0.87f - 0.55f * t)
            )
        }
    }
    val waves = Path().apply {
        repeat(30) { index ->
            val t = index / 29f
            moveTo(w * (0.14f + t * 0.63f), h * 1.08f)
            cubicTo(
                w * (0.44f + t * 0.53f), h * (0.52f + t * 0.24f),
                w * (0.71f - t * 0.17f), h * (0.99f - t * 0.38f),
                w * 1.04f, h * (0.18f + t * 0.54f)
            )
        }
    }
    val foil = Brush.horizontalGradient(
        0.30f to ink.copy(alpha = 0f),
        0.78f to ink.copy(alpha = if (dark) 0.27f else 0.15f),
        1f to ink.copy(alpha = 0.06f)
    )
    val line = Stroke(width = 0.65.dp.toPx())
    onDrawBehind {
        drawRect(face)
        drawRect(glow)
        drawPath(etching, foil, style = line)
        drawPath(waves, foil, style = line)
    }
}

@Composable
internal fun CardChip(ink: Color) {
    Canvas(Modifier.size(width = 74.dp, height = 32.dp)) {
        val unit = size.height / 32f
        val chip = Size(42 * unit, 32 * unit)
        val corner = CornerRadius(6 * unit)
        val gold = Brush.linearGradient(
            listOf(Color(0xFFC99A50), Color(0xFFFFEBB3), Color(0xFFD4A556), Color(0xFFFFDA89)),
            Offset.Zero, Offset(chip.width, chip.height)
        )
        drawRoundRect(gold, size = chip, cornerRadius = corner)
        drawRoundRect(Color(0xFF906622), size = chip, cornerRadius = corner, style = Stroke(unit * 0.7f))
        val seams = Path().apply {
            moveTo(12 * unit, 0f)
            lineTo(12 * unit, 8 * unit)
            lineTo(16 * unit, 12 * unit)
            lineTo(16 * unit, 20 * unit)
            lineTo(12 * unit, 24 * unit)
            lineTo(12 * unit, chip.height)
            moveTo(30 * unit, 0f)
            lineTo(30 * unit, 8 * unit)
            lineTo(26 * unit, 12 * unit)
            lineTo(26 * unit, 20 * unit)
            lineTo(30 * unit, 24 * unit)
            lineTo(30 * unit, chip.height)
            for (y in listOf(8, 16, 24)) {
                val length = if (y == 16) 16 * unit else 12 * unit
                moveTo(0f, y * unit)
                lineTo(length, y * unit)
                moveTo(chip.width - length, y * unit)
                lineTo(chip.width, y * unit)
            }
            moveTo(16 * unit, 12 * unit)
            lineTo(26 * unit, 12 * unit)
            moveTo(16 * unit, 20 * unit)
            lineTo(26 * unit, 20 * unit)
        }
        drawPath(seams, Color(0xAA745125), style = Stroke(unit * 0.85f))
        // Four arcs on a common axis, separate from the metallic contacts.
        repeat(4) { i ->
            val radius = (6f + i * 4.6f) * unit
            drawArc(
                color = ink.copy(alpha = 0.9f), startAngle = -34f, sweepAngle = 68f,
                useCenter = false, topLeft = Offset(49 * unit - radius, 16 * unit - radius),
                size = Size(radius * 2, radius * 2), style = Stroke(2f * unit, cap = StrokeCap.Round)
            )
        }
    }
}
