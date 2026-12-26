package com.suhasofficially.vault.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Shader
import androidx.core.graphics.PathParser
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.view.animation.PathInterpolator
import androidx.core.view.doOnDetach
import com.suhasofficially.vault.R
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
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

internal const val VAULT_REVEAL_MS = 2000L
private const val TURN_MS = 960L
private const val HOLD = .70f
private const val LOAD_TIMEOUT_MS = 8_000L

// The swirl can continue during slow reads. Only the entrance and
// the flight to the toolbar have fixed durations, independent of load time.
internal class LaunchTimeline {
    private val introMs = (VAULT_REVEAL_MS * HOLD).toLong()
    private val flightMs = VAULT_REVEAL_MS - introMs
    private var flightStart: Long? = null

    fun frame(elapsed: Long, ready: Boolean): Float {
        if (ready && flightStart == null) flightStart = maxOf(elapsed, introMs)
        if (elapsed < introMs) return HOLD * elapsed / introMs
        val start = flightStart ?: return HOLD
        return HOLD + (1f - HOLD) * ((elapsed - start).toFloat() / flightMs).coerceIn(0f, 1f)
    }

    // Continue the native rotation, then let the folds drift under the wallet.
    fun rotation(elapsed: Long, systemLead: Long): Float {
        val spin = minOf(elapsed, 340L) + (elapsed - 340L).coerceAtLeast(0L) * .14f
        return (systemLead % TURN_MS + spin) * 360f / TURN_MS
    }
}

// Owned by the launching activity only. The overlay and header share window coordinates.
internal class LaunchTarget {
    var centerX = 0f
    var centerY = 0f
    var size = 0f
    var homeExpected = false
    var dataReadyAt = 0L
        private set
    var dataReady = false
        set(value) {
            if (value && !field) dataReadyAt = SystemClock.elapsedRealtime()
            field = value
        }
    var afterReveal: (() -> Unit)? = null
    var overlayAt = 0L
    var revealedAt = 0L
    // Used by the launch view only. Release references when the overlay is installed.
    var prepared: LaunchArt? = null
    val finished = mutableStateOf(false)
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
    // Some launchers bypass the starting window. They must not leave permission
    // prompts and update checks waiting for a callback that will never arrive.
    val skipped = Runnable {
        target.prepared = null
        target.finished.value = true
        target.afterReveal?.invoke()
    }
    decor.postDelayed(skipped, LOAD_TIMEOUT_MS)
    setOnExitAnimationListener { splash ->
        decor.removeCallbacks(skipped)
        // Never cover the authentication screen, onboarding or external intents.
        if (target.finished.value || !target.homeExpected || decor !is ViewGroup || !decor.isAttachedToWindow ||
            decor.width == 0 || decor.height == 0 || !ValueAnimator.areAnimatorsEnabled()) {
            skipped.run()
            splash.remove()
            return@setOnExitAnimationListener
        }
        val started = splash.iconAnimationStartMillis
        val elapsed = if (started > 0) (System.currentTimeMillis() - started).coerceAtLeast(0L) else 0L
        target.overlayAt = SystemClock.elapsedRealtime()
        val mark = VaultLaunchMark(decor.context, target, target.prepared).apply {
            // The platform can omit the icon for a launcher or system transition.
            initialRadius = ((splash.view as? android.window.SplashScreenView)?.iconView?.width ?: 0) * (76f / 240f)
            // Consume touches while the account actions underneath are hidden.
            isClickable = true
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            layout(0, 0, decor.width, decor.height)
        }
        target.prepared = null
        val timeline = LaunchTimeline()
        var readySince: Long? = null
        target.inFlight.value = true
        decor.addView(mark, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        splash.remove()

        val motion = ValueAnimator.ofFloat(0f, 1f)
        // A failed read or missing destination must never trap someone at launch.
        val timeout = Runnable { motion.cancel() }
        motion.duration = LOAD_TIMEOUT_MS
        motion.addUpdateListener {
            val ms = it.currentPlayTime
            mark.spinDegrees = timeline.rotation(ms, elapsed)
            if (target.dataReady && readySince == null) readySince = ms
            // Allow a layout pass for the header. Fall back to the centre if it never appears.
            val ready = readySince?.let { target.size > 0f || ms - it >= 200L } ?: false
            // The launcher may have already shown most of the swirl while Room initialized.
            // Count that visible time once, preserving the final motion to the Home logo.
            mark.progress = timeline.frame(ms + elapsed.coerceAtMost(900L), ready)
            if (mark.progress >= 1f) it.cancel()
        }
        var detached = false
        motion.doOnEnd {
            decor.removeCallbacks(timeout)
            target.revealedAt = SystemClock.elapsedRealtime()
            target.inFlight.value = false
            target.finished.value = true
            target.afterReveal?.invoke()
            // Detach during Activity teardown must not modify the child array mid-iteration.
            if (!detached) decor.removeView(mark)
        }
        mark.doOnDetach {
            detached = true
            if (motion.isStarted) motion.cancel()
        }
        decor.postDelayed(timeout, LOAD_TIMEOUT_MS)
        motion.start()
    }
}

// A single eight-bit coverage mask is shared by the four colour passes.
// Upload it once instead of asking the renderer to tessellate curves several
// times the size of the display on every frame of the launch animation.
internal class LaunchArt(context: Context) {
    private val metrics = context.resources.displayMetrics
    private val edge = minOf(metrics.widthPixels, metrics.heightPixels).coerceIn(512, 1024)
    val mask = Bitmap.createBitmap(edge, edge, Bitmap.Config.ALPHA_8).apply {
        val curl = requireNotNull(PathParser.createPathFromPathData(
            context.getString(R.string.vault_launch_curl)
        ))
        val canvas = Canvas(this)
        canvas.translate(edge / 2f, edge / 2f)
        canvas.scale(edge / 160f, edge / 160f)
        canvas.drawPath(curl, Paint(Paint.ANTI_ALIAS_FLAG))
        prepareToDraw()
    }

    // vault_ has transparent margins. Keep only its central half in memory.
    val wallet = makeWallet(context, walletSide(metrics.widthPixels, metrics.heightPixels, metrics.density))

    companion object {
        fun walletSide(w: Int, h: Int, density: Float) =
            minOf(minOf(w, h) * .48f, density * 205f).toInt().coerceAtLeast(2)

        fun makeWallet(context: Context, side: Int): Bitmap {
            val image = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
            val start = -side / 2
            requireNotNull(context.getDrawable(R.drawable.vault_)).mutate().apply {
                setBounds(start, start, start + side * 2, start + side * 2)
                draw(Canvas(image))
            }
            image.prepareToDraw()
            return image
        }
    }
}

internal class VaultLaunchMark(
    context: Context,
    private val target: LaunchTarget? = null,
    prepared: LaunchArt? = null
) : View(context) {
    private val art = prepared ?: LaunchArt(context)
    private val curlBounds = RectF(-80f, -80f, 80f, 80f)
    private val paper = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { color = Color.WHITE }
    private val lime = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { color = 0xFFC6FF00.toInt() }
    private val fold = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        shader = LinearGradient(-45f, -55f, 62f, 55f, 0xFFE9FF96.toInt(), 0xFF99CA00.toInt(), Shader.TileMode.CLAMP)
    }
    private val shine = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { color = 0xFFE4FF76.toInt() }
    private val walletPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val flightEasing = PathInterpolator(.25f, .1f, .25f, 1f)
    private val density = resources.displayMetrics.density
    private var wallet = art.wallet
    private var logoSide = 0f
    private var coverScale = 0f
    var initialRadius = 0f
    var spinDegrees = 0f
    var progress = 0f
        set(value) {
            field = value.coerceIn(0f, 1f)
            invalidate()
        }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        if (w == 0 || h == 0) return
        // The inner edge of the curl stays at least 24 viewport units from its centre.
        coverScale = kotlin.math.hypot(w / 2f, h / 2f) / 24f
        val side = LaunchArt.walletSide(w, h, density)
        logoSide = side * 2f
        if (wallet.width != side) wallet = LaunchArt.makeWallet(context, side)
    }

    private fun ease(value: Float): Float {
        val x = value.coerceIn(0f, 1f)
        return x * x * (3f - 2f * x)
    }

    private fun sweep(canvas: Canvas, scale: Float, degrees: Float, paint: Paint) {
        val save = canvas.save()
        canvas.rotate(degrees)
        canvas.scale(scale, scale)
        canvas.drawBitmap(art.mask, null, curlBounds, paint)
        canvas.restoreToCount(save)
    }

    override fun onDraw(canvas: Canvas) {
        val t = progress
        if (t >= 1f || logoSide == 0f) return
        val exit = ((t - HOLD) / (1f - HOLD)).coerceIn(0f, 1f)
        val travel = flightEasing.getInterpolation(exit)
        val destination = target?.takeIf { it.size > 0f }
        val midX = width / 2f
        val midY = height / 2f
        val x = midX + ((destination?.centerX ?: midX) - midX) * travel
        val y = midY + ((destination?.centerY ?: midY) - midY) * travel -
            midY * .32f * travel * (1f - travel)
        val save = canvas.save()
        canvas.translate(x, y)

        // Grow slowly out of the Android icon, then sweep right across the display.
        val open = ease(t / .39f)
        val close = ease(exit / .83f)
        val seed = if (initialRadius > 0f) initialRadius / 76f else minOf(density, minOf(midX, midY) / 110f)
        val radius = (seed + (coverScale - seed) * open * open) * (1f - close)
        val spin = spinDegrees + 101f * open + 106f * close
        if (radius > .001f) {
            // Once covered, bypass the oversized paths until the reverse wipe starts.
            if (open == 1f && exit == 0f) {
                canvas.drawColor(lime.color)
            } else {
                // The white curl belongs to the opening. On exit the exposed
                // area shows the real dashboard immediately, without a white tint.
                if (exit == 0f) {
                    canvas.drawColor(Color.BLACK)
                    sweep(canvas, radius, spin + 180f, paper)
                }
                sweep(canvas, radius, spin, lime)
            }
            // Low-contrast folds keep moving if a longer Room read holds the centre pose.
            val depth = ease((t - .16f) / .23f) * (1f - ease(exit / .58f))
            if (depth > 0f) {
                fold.alpha = (185 * depth).toInt()
                shine.alpha = (85 * depth).toInt()
                sweep(canvas, radius * .42f, spin + 122f, fold)
                sweep(canvas, radius * .30f, spin - 48f, shine)
            }
        }

        val rise = ease((t - .235f) / .24f)
        if (rise > 0f) {
            val pop = rise * (1.055f - .055f * ease((t - .475f) / .12f))
            val finalScale = destination?.let { it.size / logoSide } ?: .8f
            val scale = pop + (finalScale - pop) * travel
            canvas.rotate(-18f * (1f - rise))
            canvas.scale(scale, scale)
            walletPaint.alpha = if (destination != null) 255 else (255 * (1f - ease((exit - .7f) / .3f))).toInt()
            canvas.drawBitmap(wallet, -wallet.width / 2f, -wallet.height / 2f, walletPaint)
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
        if (progress.value < 1f) progress.animateTo(1f, tween(700, easing = FastOutSlowInEasing))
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
