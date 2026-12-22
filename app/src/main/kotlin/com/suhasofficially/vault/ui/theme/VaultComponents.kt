package com.suhasofficially.vault.ui.theme

import com.suhasofficially.vault.R as VaultRes
import androidx.compose.ui.res.stringResource as vaultText
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suhasofficially.vault.R
import com.suhasofficially.vault.ui.LocalLaunchTarget
import com.suhasofficially.vault.ui.launchDestination

internal val ColorScheme.incomeColor: Color
    get() = if (surface.luminance() < 0.5f) Color(0xFF81E9B6) else LightIncome

internal val ColorScheme.transferColor: Color
    get() = if (surface.luminance() < 0.5f) VaultTransferCyan else LightTransfer

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun VaultPageHeader(
    title: String,
    showLogo: Boolean = false,
    titleColor: Color? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val colors = MaterialTheme.colorScheme
    if (showLogo) {
        CenterAlignedTopAppBar(
            title = {
                if (title.isNotEmpty()) {
                    Text(
                        title, Modifier.semantics { heading() }, maxLines = 1,
                        style = MaterialTheme.typography.labelLarge, letterSpacing = 1.8.sp,
                        color = titleColor ?: colors.primary
                    )
                }
            },
            navigationIcon = {
                // The shared adaptive icon has a transparent safe area on every side.
                Image(
                    painter = painterResource(R.drawable.vault_),
                    contentDescription = vaultText(VaultRes.string.ui_vault_logo),
                    modifier = Modifier.size(42.dp).requiredSize(90.dp).launchDestination(LocalLaunchTarget.current)
                )
            },
            actions = actions,
            colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = colors.background)
        )
        return
    }
    Row(
        Modifier.fillMaxWidth().padding(vertical = 8.dp).heightIn(min = 44.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            title, Modifier.weight(1f).semantics { heading() },
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = titleColor ?: colors.onBackground
        )
        actions()
    }
}

@Composable
internal fun VaultPanel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shape = PlanningCardStyle.cardShape,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(content = content)
    }
}

@Composable
internal fun VaultIconTile(icon: ImageVector, tint: Color) {
    Box(
        Modifier.size(40.dp).background(tint.copy(alpha = 0.12f), RoundedCornerShape(13.dp)),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(21.dp))
    }
}

@Composable
internal fun VaultChevron() {
    Icon(
        Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp)
    )
}

@Composable
internal fun VaultSegments(
    labels: List<String>,
    selected: Int,
    tint: Color = MaterialTheme.colorScheme.primary,
    onSelect: (Int) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(18.dp), color = colors.surface,
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Row(Modifier.fillMaxWidth().selectableGroup().padding(4.dp).height(IntrinsicSize.Min)) {
            labels.forEachIndexed { index, label ->
                val active = selected == index
                Box(
                    Modifier.weight(1f).fillMaxHeight().heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (active) tint.copy(alpha = 0.13f) else Color.Transparent)
                        .selectable(active, role = Role.Tab) { if (!active) onSelect(index) }
                        .padding(horizontal = 4.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        label, style = MaterialTheme.typography.labelLarge,
                        textAlign = TextAlign.Center,
                        color = if (active) tint else colors.onSurfaceVariant
                    )
                }
            }
        }
    }
}
