package com.suhasofficially.vault.ui.theme

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
    val iconGroups = remember { IconMapper.getAllIconGroups() }
    val textColor = MaterialTheme.colorScheme.onSurface

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = textColor,
        dragHandle = { BottomSheetDefaults.DragHandle(color = textColor.copy(alpha = 0.3f)) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.8f)
                .padding(horizontal = 20.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Choose icon",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = textColor
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Icon Groups List
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(24.dp),
                contentPadding = PaddingValues(bottom = 20.dp)
            ) {
                iconGroups.forEach { (groupName, icons) ->
                    item {
                        Column {
                            Text(
                                text = groupName,
                                fontSize = 14.sp,
                                color = textColor.copy(alpha = 0.6f),
                                modifier = Modifier.padding(bottom = 12.dp)
                            )

                            val chunkedIcons = icons.chunked(5)
                            chunkedIcons.forEach { rowIcons ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    rowIcons.forEach { iconOption ->
                                        val isSelected = selectedIcon == iconOption.id
                                        val scale by animateFloatAsState(if (isSelected) 1.1f else 1f, label = "iconScale")

                                        Box(
                                            modifier = Modifier
                                                .size(56.dp)
                                                .scale(scale)
                                                .clip(CircleShape)
                                                .background(if (isSelected) accentColor else textColor.copy(alpha = 0.05f))
                                                .clickable { selectedIcon = iconOption.id },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = iconOption.icon,
                                                contentDescription = iconOption.name,
                                                modifier = Modifier.size(24.dp),
                                                tint = if (isSelected) {
                                                    if (accentColor.luminance() > 0.5f) Color.Black else Color.White
                                                } else {
                                                    textColor
                                                }
                                            )
                                        }
                                    }
                                    repeat(5 - rowIcons.size) {
                                        Spacer(modifier = Modifier.size(56.dp))
                                    }
                                }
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
                Text("Done", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
            
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
