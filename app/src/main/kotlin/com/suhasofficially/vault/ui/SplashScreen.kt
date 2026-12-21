package com.suhasofficially.vault.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.View
import android.view.ViewGroup
import android.view.animation.LinearInterpolator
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.core.animation.doOnEnd
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.core.splashscreen.SplashScreen

internal const val VAULT_REVEAL_MS = 1000L

/** Hand off the system icon to the same vector above the first real frame. The
 * dashboard renders immediately and no second activity or keep-on-screen timer is needed.
 */
internal fun SplashScreen.animateVaultExit(decor: View) {
    setOnExitAnimationListener { splash ->
        if (decor !is ViewGroup || !decor.isAttachedToWindow || decor.width == 0 || decor.height == 0 ||
            !ValueAnimator.areAnimatorsEnabled()) {
            splash.remove()
            return@setOnExitAnimationListener
        }
        val mark = VaultLaunchMark(decor.context)
        mark.layout(0, 0, decor.width, decor.height)
        decor.overlay.add(mark)
        splash.remove()
        val motion = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = VAULT_REVEAL_MS
            interpolator = LinearInterpolator()
            addUpdateListener { mark.progress = it.animatedFraction }
            doOnEnd { decor.overlay.remove(mark) }
        }
        mark.doOnDetach { if (motion.isRunning) motion.cancel() }
        // Start the reveal clock on a frame boundary after the system handoff.
        mark.postOnAnimation {
            if (mark.isAttachedToWindow) motion.start()
        }
    }
}

/** One draw pass per frame. Reuse the vector and stroke, even during the reveal. */
internal class VaultLaunchMark(context: Context) : View(context) {
    private val logo = requireNotNull(context.getDrawable(R.drawable.vault_)).mutate()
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
        val turn = smooth(t / .87f)
        val exit = smooth((t - .58f) / .42f)
        val accent = smooth(t / .20f) * (1f - exit)
        canvas.drawColor(Color.argb(((1f - exit) * 255).toInt(), 0, 0, 0))
        val save = canvas.save()
        canvas.translate(width / 2f, height / 2f - exit * radius * .38f)
        val r = radius * (.91f + .12f * turn + .5f * exit)
        stroke.strokeWidth = 3f * density
        stroke.color = 0xFFC6FF00.toInt()
        stroke.alpha = (accent * 255).toInt()
        canvas.drawArc(-r, -r, r, r, -110f + 220f * turn, 212f * accent, false, stroke)
        stroke.strokeWidth = 1.6f * density
        stroke.color = Color.WHITE
        stroke.alpha = (accent * 230).toInt()
        canvas.drawArc(-r, -r, r, r, 132f + 220f * turn, 78f * accent, false, stroke)
        val scale = 1f + .12f * smooth(t / .54f) - .38f * exit
        canvas.scale(scale, scale)
        logo.alpha = ((1f - exit) * 255).toInt()
        logo.draw(canvas)
        canvas.restoreToCount(save)
    }
}

/** One clock for the whole dashboard. Returning from the background also runs it,
 * while recomposition, a new balance or a tab switch never restarts it. */
@Composable
internal fun rememberHomeEntrance(visible: Boolean): State<Float> {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val onHome = rememberUpdatedState(visible)
    val progress = remember { Animatable(if (visible && ValueAnimator.areAnimatorsEnabled()) 0f else 1f) }
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            if (onHome.value && ValueAnimator.areAnimatorsEnabled()) {
                progress.snapTo(0f)
                progress.animateTo(1f, tween(900, easing = LinearEasing))
            } else progress.snapTo(1f)
        }
    }
    return progress.asState()
}

private val enterEase = CubicBezierEasing(.18f, .78f, .22f, 1f)

internal enum class HomePart(val start: Float, val end: Float, val rise: Int) {
    HEADER(0f, .48f, 16),
    BALANCE(.08f, .68f, 28),
    CARD(.21f, .88f, 25),
    ACTIONS(.34f, .92f, 20),
    DETAILS(.43f, 1f, 14)
}

// Only the graphics layers read the clock. The chart and ledger are never rebuilt per frame.
internal fun Modifier.homeEntrance(clock: State<Float>, part: HomePart): Modifier = graphicsLayer {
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
