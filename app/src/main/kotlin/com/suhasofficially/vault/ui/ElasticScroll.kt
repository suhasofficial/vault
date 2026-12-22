package com.suhasofficially.vault.ui

import android.animation.ValueAnimator
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs

/** Consume only vertical motion left over after the list reaches an edge. */
internal class EdgeSpring(private val limit: Float, private val scope: CoroutineScope) : NestedScrollConnection {
    private var pull by mutableFloatStateOf(0f)
    private var rebound: Job? = null

    // One half of the finger movement at first, progressively less near the limit.
    val displacement: Float get() = limit * pull / (2f * limit + abs(pull))

    private fun drag(delta: Float) {
        rebound?.cancel()
        rebound = null
        pull = (pull + delta).coerceIn(-4f * limit, 4f * limit)
    }

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (source != NestedScrollSource.UserInput || pull * available.y >= 0f) return Offset.Zero
        // Hand the rest back to the list immediately when the finger crosses zero.
        val dy = if (abs(available.y) >= abs(pull)) -pull else available.y
        drag(dy)
        return Offset(0f, dy)
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (source != NestedScrollSource.UserInput || available.y == 0f) return Offset.Zero
        drag(available.y)
        return Offset(0f, available.y)
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        if (pull == 0f) return Velocity.Zero
        release()
        return Velocity(0f, available.y)
    }

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
        if (available.y == 0f || rebound?.isActive == true) return Velocity.Zero
        release(available.y)
        return Velocity(0f, available.y)
    }

    fun release(velocity: Float = 0f) {
        if ((pull == 0f && velocity == 0f) || rebound?.isActive == true) return
        rebound = scope.launch {
            animate(
                initialValue = pull, targetValue = 0f,
                initialVelocity = velocity.coerceIn(-32f * limit, 32f * limit),
                animationSpec = spring(dampingRatio = .78f, stiffness = 380f)
            ) { value, _ -> pull = value }
            pull = 0f
        }
    }
}

@Composable
internal fun Modifier.elasticScroll(): Modifier {
    if (!ValueAnimator.areAnimatorsEnabled()) return this
    val scope = rememberCoroutineScope()
    val limit = with(LocalDensity.current) { 84.dp.toPx() }
    val edge = remember(limit, scope) { EdgeSpring(limit, scope) }
    return nestedScroll(edge).pointerInput(edge) {
        // A cancelled drag can end without a fling. Observe it without taking taps
        // or swipes from the children, including the account carousel.
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Final)
            try {
                do {
                    val event = awaitPointerEvent(PointerEventPass.Final)
                } while (event.changes.any { it.pressed })
            } finally {
                edge.release()
            }
        }
    }.drawWithContent {
        // Read the changing offset only during drawing. Keep the list state and
        // the surrounding header, navigation and floating actions stationary.
        val y = edge.displacement
        if (y == 0f) drawContent()
        else clipRect { translate(top = y) { this@drawWithContent.drawContent() } }
    }
}
