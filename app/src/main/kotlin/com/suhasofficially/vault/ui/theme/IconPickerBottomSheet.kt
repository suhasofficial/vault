package com.suhasofficially.vault.ui.theme

import com.suhasofficially.vault.R as VaultRes
import androidx.compose.ui.res.stringResource as vaultText
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IconPickerBottomSheet(
    currentIconId: String,
    onIconSelected: (String) -> Unit,
    onDismiss: () -> Unit,
    accentColor: Color = LimeGreen
) {
    var selectedIcon by remember { mutableStateOf(currentIconId) }
    var searchQuery by remember { mutableStateOf("") }
    
    val resources = androidx.compose.ui.platform.LocalContext.current.resources
    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    val iconGroups = remember(searchQuery, configuration) {
        val allIcons = Services.featured + IconMapper.icons.filterNot { it.id in Services.art }
        val filtered = if (searchQuery.isEmpty()) {
            allIcons
        } else {
            allIcons.filter { 
                Services.art[it.id]?.title?.contains(searchQuery.trim(), true) == true || it.id.contains(searchQuery.trim(), ignoreCase = true) || resources.getString(it.name).contains(searchQuery.trim(), ignoreCase = true) ||
                resources.getString(it.group).contains(searchQuery.trim(), ignoreCase = true)
            }
        }
        filtered.groupBy { resources.getString(if (it.id in Services.art) VaultRes.string.plan_services else it.group) }
    }
    
    val textColor = MaterialTheme.colorScheme.onSurface
    
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = textColor,
        dragHandle = { BottomSheetDefaults.DragHandle(color = textColor.copy(alpha = 0.3f)) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.91f).navigationBarsPadding().imePadding()
                .padding(horizontal = 20.dp)
        ) {
            // Header
            Text(
                text = vaultText(VaultRes.string.ui_choose_icon_alt),
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = textColor
            )

            Spacer(modifier = Modifier.height(16.dp))
            
            // Local Search Bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(vaultText(VaultRes.string.ui_search_icons), fontSize = 14.sp) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(24.dp)) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accentColor,
                    unfocusedBorderColor = textColor.copy(alpha = 0.1f)
                )
            )
            
            Spacer(modifier = Modifier.height(16.dp))

            // Icon Groups List
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(24.dp),
                contentPadding = PaddingValues(bottom = 20.dp)
            ) {
                if (iconGroups.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 40.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = vaultText(VaultRes.string.ui_no_icons_found),
                                color = textColor.copy(alpha = 0.5f),
                                fontSize = 14.sp
                            )
                        }
                    }
                }

                iconGroups.forEach { (groupName, icons) ->
                    item {
                        Text(
                                text = groupName,
                                fontSize = 14.sp,
                                color = textColor.copy(alpha = 0.6f),
                                modifier = Modifier.padding(bottom = 12.dp)
                            )

                    }
                    val rows = icons.chunked(4)
                    items(rows.size) { index ->
                        val rowIcons = rows[index]
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowIcons.forEach { iconOption ->
                                val isSelected = selectedIcon == iconOption.id
                                val scale by animateFloatAsState(if (isSelected) 1.03f else 1f, label = vaultText(VaultRes.string.ui_iconscale))

                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 78.dp)
                                        .scale(scale)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(
                                            if (isSelected) accentColor.copy(alpha = 0.14f)
                                            else textColor.copy(alpha = 0.05f)
                                        )
                                        .border(
                                            width = if (isSelected) 1.5.dp else 1.dp,
                                            color = if (isSelected) accentColor else textColor.copy(alpha = 0.08f),
                                            shape = RoundedCornerShape(14.dp)
                                        )
                                        .clickable { selectedIcon = iconOption.id }
                                        .padding(horizontal = 4.dp, vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = iconOption.icon,
                                        contentDescription = vaultText(iconOption.name),
                                        modifier = Modifier.size(32.dp),
                                        tint = Services.tint(iconOption.id, if (isSelected) accentColor else textColor)
                                    )
                                    Spacer(modifier = Modifier.height(5.dp))
                                    Text(
                                        text = if (iconOption.id == "extra_youtube_premium") vaultText(iconOption.name) else Services.art[iconOption.id]?.title ?: vaultText(iconOption.name),
                                        fontSize = 11.sp,
                                        color = if (isSelected) accentColor else textColor.copy(alpha = 0.65f),
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                        maxLines = 2,
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                        lineHeight = 13.sp,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                    )
                                }
                            }
                            repeat(4 - rowIcons.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            // Bottom Done Button
            Button(
                onClick = {
                    onIconSelected(selectedIcon)
                    onDismiss()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .padding(vertical = 4.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accentColor,
                    contentColor = if (accentColor.luminance() > 0.5f) Color.Black else Color.White
                ),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(vaultText(VaultRes.string.ui_done), fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
            
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
