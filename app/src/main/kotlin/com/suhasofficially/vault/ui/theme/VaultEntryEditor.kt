package com.suhasofficially.vault.ui.theme

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import android.graphics.Rect
import android.view.WindowInsets.Type
import android.view.WindowManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalView
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import android.view.accessibility.AccessibilityManager
import androidx.compose.ui.text.style.TextAlign
import kotlin.math.ceil
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.suhasofficially.vault.R

@Composable
internal fun TransactionTabs(type: String, allowTransfer: Boolean = true, onChange: (String) -> Unit) {
    val types = if (allowTransfer) listOf("expense", "income", "transfer") else listOf("expense", "income")
    val colors = MaterialTheme.colorScheme
    VaultSegments(
        stringArrayResource(R.array.rule_types).take(types.size), types.indexOf(type),
        tint = when (type) {
            "expense" -> colors.error
            "income" -> colors.incomeColor
            else -> colors.transferColor
        }
    ) { onChange(types[it]) }
}

/** Own the dialog window's insets once. Keep Save reachable even in a short split-screen window. */
@Composable
@OptIn(ExperimentalLayoutApi::class)
internal fun VaultEntryEditor(
    title: String,
    action: String,
    enabled: Boolean,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
    onDelete: (() -> Unit)? = null,
    headerAction: (@Composable () -> Unit)? = null,
    extraBottom: Dp = 0.dp,
    keepFieldsAboveAction: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(
        usePlatformDefaultWidth = false, decorFitsSystemWindows = false
    )) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            val safeInsets = WindowInsets.safeDrawing.union(WindowInsets.navigationBarsIgnoringVisibility)
            BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(safeInsets).testTag("entryViewport")) {
                Column(Modifier.fillMaxSize()) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.common_back))
                        }
                        Text(title, Modifier.weight(1f).padding(horizontal = 6.dp),
                            style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                        headerAction?.invoke()
                        if (onDelete != null) IconButton(onClick = onDelete) {
                            Icon(Icons.Default.Delete, stringResource(R.string.common_delete))
                        }
                    }
                    FloatingForm(
                        modifier = Modifier.weight(1f).padding(bottom = extraBottom),
                        overlayAction = true,
                        keepFieldsAboveAction = keepFieldsAboveAction,
                        action = { FilledSaveAction(action, enabled, onSave) },
                        content = content
                    )
                }
            }
        }
    }
}

@Composable
private fun SaveLabel(label: String) {
    Icon(Icons.Default.Save, null, Modifier.size(20.dp))
    Spacer(Modifier.width(8.dp))
    Text(label, textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
}

@Composable
internal fun FilledSaveAction(label: String, enabled: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Button(
        enabled = enabled,
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("entrySave"),
        shape = RoundedCornerShape(18.dp),
        // The disabled fill can be the same colour as the card scrolling behind it.
        border = if (enabled) null else BorderStroke(1.dp, colors.onSurface.copy(alpha = .25f)),
        colors = ButtonDefaults.buttonColors(
            containerColor = colors.primary,
            contentColor = colors.onPrimary,
            disabledContainerColor = colors.surfaceVariant,
            disabledContentColor = colors.onSurfaceVariant
        )
    ) { SaveLabel(label) }
}

/** No tray or opaque disabled state. Leave a full-size, outlined touch target. */
@Composable
internal fun FloatingAction(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    secondary: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    content: @Composable RowScope.() -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val tint = if (secondary) colors.onSurface else colors.primary
    OutlinedButton(
        onClick = onClick, enabled = enabled, modifier = modifier.heightIn(min = 56.dp),
        shape = CircleShape, contentPadding = contentPadding,
        border = BorderStroke(if (enabled && !secondary) 1.5.dp else 1.dp,
            if (enabled && !secondary) tint else colors.onSurfaceVariant.copy(alpha = .5f)),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = Color.Transparent, disabledContainerColor = Color.Transparent,
            contentColor = tint, disabledContentColor = colors.onSurfaceVariant
        ), content = content
    )
}

/**
 * Some full-screen dialog windows extend below the visible activity. Compare in screen
 * pixels AFTER inset consumption so already-safe bars and the IME are never subtracted twice.
 * Measure outside the corrective padding: its own change must not feed back into this value.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun Modifier.formViewport(): Modifier {
    ClearDialogNavigation()
    val view = LocalView.current
    val frame = remember(view) { Rect() }
    val manager = remember(view) { view.context.getSystemService(WindowManager::class.java) }
    var clipped by remember(view) { mutableIntStateOf(0) }
    val safe = WindowInsets.safeDrawing.union(WindowInsets.navigationBarsIgnoringVisibility)
        .union(WindowInsets.mandatorySystemGestures)
    return windowInsetsPadding(safe).onGloballyPositioned { coordinates ->
        val origin = coordinates.localToScreen(Offset.Zero)
        if (!origin.isSpecified || !view.isAttachedToWindow) return@onGloballyPositioned
        view.getWindowVisibleDisplayFrame(frame)
        val metrics = manager?.currentWindowMetrics
        val bottom = metrics?.let {
            val bars = it.windowInsets.getInsetsIgnoringVisibility(
                Type.navigationBars() or Type.mandatorySystemGestures() or Type.displayCutout()
            ).bottom
            it.bounds.bottom - maxOf(bars, it.windowInsets.getInsets(Type.ime()).bottom)
        }
        val limit = listOfNotNull(bottom, frame.bottom.takeUnless { frame.isEmpty })
            .filter { it > origin.y }.minOrNull()
        clipped = if (limit == null) 0 else
            ceil(origin.y + coordinates.size.height - limit).toInt().coerceIn(0, coordinates.size.height)
    }.padding(bottom = with(LocalDensity.current) { clipped.toDp() })
}

@Composable
private fun touchExplorationEnabled(): Boolean {
    val manager = LocalView.current.context.getSystemService(AccessibilityManager::class.java)
    var enabled by remember(manager) { mutableStateOf(manager?.isTouchExplorationEnabled == true) }
    DisposableEffect(manager) {
        val listener = AccessibilityManager.TouchExplorationStateChangeListener { enabled = it }
        manager?.addTouchExplorationStateChangeListener(listener)
        onDispose { manager?.removeTouchExplorationStateChangeListener(listener) }
    }
    return enabled
}

@OptIn(ExperimentalFoundationApi::class)
internal class SaveButtonScrollSpec(
    private val original: BringIntoViewSpec,
    private val clearancePx: Float
) : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float =
        original.calculateScrollDistance(offset, size, (containerSize - clearancePx).coerceAtLeast(1f))
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
internal fun FloatingForm(
    modifier: Modifier = Modifier,
    horizontal: Dp = 18.dp,
    spacing: Dp = 0.dp,
    overlayAction: Boolean = false,
    keepFieldsAboveAction: Boolean = false,
    alignment: Alignment.Horizontal = Alignment.Start,
    action: @Composable () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val density = LocalDensity.current
    val scroll = rememberScrollState()
    var actionHeight by remember { mutableIntStateOf(0) }
    val bottomGap = if (overlayAction) 8.dp else 48.dp
    val buttonHeight = if (actionHeight == 0) 56.dp + bottomGap else with(density) { actionHeight.toDp() }
    val clearance = buttonHeight + if (overlayAction) 8.dp else 16.dp
    BoxWithConstraints(modifier.fillMaxSize().formViewport()) {
        // In short windows allow the whole form, including the action, to scroll.
        val inline = maxHeight < clearance + 80.dp
        // Reserve space for screen readers, but keep the touch viewport edge-to-edge
        // when the keyboard opens. Scroll focused fields above the measured button.
        // A bottom picker scrolled into view must never share its tap area with Save.
        val overlay = overlayAction && !keepFieldsAboveAction && !inline && !touchExplorationEnabled()
        val reserve = if (inline || overlay) 0.dp else clearance
        val original = LocalBringIntoViewSpec.current
        val clearancePx = with(density) { clearance.toPx() }
        val focusScroll = remember(overlay, original, clearancePx) {
            if (overlay) SaveButtonScrollSpec(original, clearancePx) else original
        }
        CompositionLocalProvider(LocalBringIntoViewSpec provides focusScroll) {
            Column(
                Modifier.fillMaxSize().padding(bottom = reserve).verticalScroll(scroll)
                    .padding(start = horizontal, end = horizontal, top = 8.dp, bottom = if (overlay) clearance else 0.dp),
                horizontalAlignment = alignment,
                verticalArrangement = Arrangement.spacedBy(spacing)
            ) {
                // Nested chip strips and text fields have independent scroll axes.
                CompositionLocalProvider(LocalBringIntoViewSpec provides original) { content() }
                if (inline) Box(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = bottomGap),
                    contentAlignment = Alignment.Center) { action() }
                else if (!overlayAction) Spacer(Modifier.height(4.dp))
            }
        }
        if (!inline) {
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .onSizeChanged { actionHeight = it.height }
                .padding(horizontal = horizontal).padding(bottom = bottomGap),
                contentAlignment = Alignment.Center) {
                action()
            }
        }
    }
}
