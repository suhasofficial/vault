package com.suhasofficially.vault.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.View
import android.view.ViewGroup
import androidx.core.view.doOnDetach
import com.suhasofficially.vault.R
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.core.animation.doOnEnd
import androidx.core.splashscreen.SplashScreen

internal const val VAULT_REVEAL_MS = 1400L

// Owned by the launching activity only. The overlay and header share window coordinates.
internal class LaunchTarget {
    var centerX = 0f
    var centerY = 0f
    var size = 0f
    val inFlight = mutableStateOf(false)
}
internal val LocalLaunchTarget = staticCompositionLocalOf<LaunchTarget?> { null }

internal fun Modifier.launchDestination(target: LaunchTarget?): Modifier {
    if (target == null) return this
    return onGloballyPositioned { coordinates ->
        val origin = coordinates.positionInWindow()
        target.centerX = origin.x + coordinates.size.width / 2f
        target.centerY = origin.y + coordinates.size.height / 2f
        target.size = coordinates.size.width.toFloat()
    }.graphicsLayer { alpha = if (target.inFlight.value) 0f else 1f }
}

internal fun SplashScreen.animateVaultExit(decor: View, target: LaunchTarget) {
    setOnExitAnimationListener { splash ->
        // First run, app lock and non-Home routes have no destination.
        if (decor !is ViewGroup || !decor.isAttachedToWindow || decor.width == 0 || decor.height == 0 ||
            !ValueAnimator.areAnimatorsEnabled()) {
            splash.remove()
            return@setOnExitAnimationListener
        }
        val mark = VaultLaunchMark(decor.context, target)
        mark.layout(0, 0, decor.width, decor.height)
        target.inFlight.value = true
        decor.overlay.add(mark)
        splash.remove()
        val motion = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = VAULT_REVEAL_MS
            interpolator = android.view.animation.PathInterpolator(0.25f, 0.1f, 0.25f, 1.0f)
            addUpdateListener { mark.progress = it.animatedFraction }
            doOnEnd {
                target.inFlight.value = false
                decor.overlay.remove(mark)
            }
        }
        mark.doOnDetach { if (motion.isRunning) motion.cancel() }
        motion.start()
    }
}

/** One draw pass per frame. Reuse the vector and stroke, even during the reveal. */
internal class VaultLaunchMark(context: Context, private val target: LaunchTarget? = null) : View(context) {
    private val logo = requireNotNull(context.getDrawable(R.drawable.vault_)).mutate()
    private val orb = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFC6FF00.toInt() }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val density = resources.displayMetrics.density
    private var radius = 0f
    var progress = 0f
        set(value) {
            field = value.coerceIn(0f, 1f)
            invalidate()
        }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        // The splash theme places a padded 240dp vector in the middle of the display.
        val half = minOf(120f * density, minOf(w, h) * .34f).toInt()
        logo.setBounds(-half, -half, half, half)
        radius = half * .81f
    }

    private fun smooth(value: Float): Float {
        val t = value.coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    override fun onDraw(canvas: Canvas) {
        val t = progress
        if (t >= 1f) return
        val turn = smooth(t / .55f)
        val dissolve = smooth((t - .40f) / .125f)
        val travel = smooth((t - .48f) / .40f)
        val reveal = smooth((t - .78f) / .21f)
        val accent = smooth(t / .18f) * (1f - dissolve)
        val background = 1f - smooth((t - .40f) / .34f)
        if (background > 0f) canvas.drawColor(Color.argb((background * 255).toInt(), 0, 0, 0))

        val x = width / 2f
        val y = height / 2f
        val tTarget = target
        val hasTarget = tTarget != null && tTarget.size > 0f
        val endX = if (hasTarget) tTarget.centerX else x
        val endY = if (hasTarget) tTarget.centerY else y
        val endScale = if (hasTarget) tTarget.size / logo.bounds.width().coerceAtLeast(1) else 0.8f
        val save = canvas.save()
        // Bend the path towards the actual header, including RTL and status bar insets.
        canvas.translate(x + (endX - x) * travel,
            y + (endY - y) * travel - radius * .9f * travel * (1f - travel))
        if (accent > 0f) {
            val r = radius * (.91f + .10f * turn - .75f * dissolve)
            stroke.strokeWidth = 3f * density
            stroke.color = 0xFFC6FF00.toInt()
            stroke.alpha = (accent * 255).toInt()
            canvas.drawArc(-r, -r, r, r, -110f + 310f * turn, 220f * accent, false, stroke)
            stroke.strokeWidth = 1.7f * density
            stroke.color = Color.WHITE
            stroke.alpha = (accent * 230).toInt()
            canvas.drawArc(-r, -r, r, r, 136f + 310f * turn, 82f * accent, false, stroke)
        }
        if (dissolve > 0f && reveal < 1f) {
            orb.alpha = (255 * dissolve * (1f - reveal)).toInt()
            canvas.drawCircle(0f, 0f, radius * (.49f - .29f * dissolve - .10f * travel + .10f * reveal), orb)
        }
        val opacity = 1f - dissolve + reveal
        if (opacity > 0f) {
            val scale = if (dissolve < 1f) 1f + .13f * turn - .78f * dissolve
                else endScale * (.45f + .55f * reveal)
            canvas.scale(scale, scale)
            logo.alpha = (opacity * 255).toInt()
            logo.draw(canvas)
        }
        canvas.restoreToCount(save)
    }
}

private val settled: State<Float> = mutableStateOf(1f)

// Run once per dashboard composition. Returning from a file picker must not replay it.
@Composable
internal fun rememberHomeEntrance(visible: Boolean): State<Float> {
    // Avoid animating a second dashboard underneath the launch overlay.
    val launching = LocalLaunchTarget.current != null
    if (remember { launching || !visible || !ValueAnimator.areAnimatorsEnabled() }) return settled
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        if (progress.value < 1f) progress.animateTo(1f, tween(900, easing = androidx.compose.animation.core.FastOutSlowInEasing))
    }
    return progress.asState()
}

private val enterEase = CubicBezierEasing(.18f, .78f, .22f, 1f)

internal enum class HomePart(val start: Float, val end: Float, val rise: Int) {
    BALANCE(.08f, .68f, 28),
    CARD(.21f, .88f, 25),
    ACTIONS(.34f, .92f, 20),
    DETAILS(.43f, 1f, 14)
}

// Only the graphics layers read the clock. The chart and ledger are never rebuilt per frame.
internal fun Modifier.homeEntrance(clock: State<Float>, part: HomePart): Modifier = if (clock === settled) this else graphicsLayer {
    val phase = ((clock.value - part.start) / (part.end - part.start)).coerceIn(0f, 1f)
    val remaining = 1f - enterEase.transform(phase)
    alpha = (phase * 2.8f).coerceAtMost(1f)
    translationY = part.rise.dp.toPx() * remaining
    if (part == HomePart.CARD) {
        scaleX = 1f - .15f * remaining
        scaleY = scaleX
        rotationZ = -2.5f * remaining
        rotationX = -12f * remaining
        cameraDistance = 16f * density
    }
}
