package com.suhasofficially.vault.ui.theme

import com.suhasofficially.vault.ui.elasticScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.suhasofficially.vault.R
import com.suhasofficially.vault.ui.LocalListBottomPadding

/** The heading and filter scroll with the rows on short displays and at large font scales. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SchedulePage(
    title: Int, label: Int, subtitle: Int, addLabel: Int, dark: Boolean,
    tabs: List<Int>, filter: Int, select: (Int) -> Unit,
    emptyIcon: ImageVector, emptyMessage: Int?, back: () -> Unit, add: () -> Unit,
    extra: @Composable () -> Unit = {},
    rows: LazyListScope.() -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(stringResource(title), style = ScreenTitle) },
                navigationIcon = {
                    IconButton(onClick = back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.ui_back)) }
                },
                actions = {
                    IconButton(onClick = add) { Icon(Icons.Default.Add, stringResource(addLabel), tint = colors.primary) }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = colors.background),
                windowInsets = WindowInsets(top = 0.dp)
            )
        }
    ) { insets ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(insets).padding(horizontal = 16.dp).elasticScroll(),
            contentPadding = PaddingValues(top = 8.dp, bottom = LocalListBottomPadding.current),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column {
                    PlanningPageHeader(stringResource(label), stringResource(subtitle), dark, colors.primary)
                    Spacer(Modifier.height(8.dp))
                    VaultSegments(tabs.map { stringResource(it) }, filter, onSelect = select)
                    extra()
                }
            }
            if (emptyMessage != null) {
                item {
                    Column(Modifier.fillMaxWidth().padding(vertical = 42.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Icon(emptyIcon, null, Modifier.size(54.dp), tint = colors.onSurfaceVariant)
                        Text(stringResource(emptyMessage), color = colors.onSurfaceVariant)
                    }
                }
            } else rows()
        }
    }
}
