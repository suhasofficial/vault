package com.suhasofficially.vault.ui.theme

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.util.Scanner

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
    
    var searchQuery by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }

    // Search logic for bank logos from internet
    LaunchedEffect(searchQuery) {
        if (searchQuery.length < 2) {
            searchResults = emptyList()
            return@LaunchedEffect
        }
        
        isSearching = true
        delay(600) // Debounce
        
        withContext(Dispatchers.IO) {
            try {
                val url = URL("https://autocomplete.clearbit.com/v1/companies/suggest?query=$searchQuery")
                val conn = url.openConnection() as HttpURLConnection
                conn.requestMethod = "GET"
                
                val scanner = Scanner(conn.inputStream).useDelimiter("\\A")
                val response = if (scanner.hasNext()) scanner.next() else ""
                val jsonArray = JSONArray(response)
                val results = mutableListOf<Pair<String, String>>()
                
                for (i in 0 until jsonArray.length()) {
                    val obj = jsonArray.getJSONObject(i)
                    val name = obj.getString("name")
                    val logo = obj.getString("logo")
                    results.add(name to logo)
                }
                
                withContext(Dispatchers.Main) {
                    searchResults = results
                    isSearching = false
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    isSearching = false
                }
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = textColor,
        dragHandle = { BottomSheetDefaults.DragHandle(color = textColor.copy(alpha = 0.3f)) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.85f)
                .padding(horizontal = 20.dp)
        ) {
            // Header
            Text(
                text = "Choose icon",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = textColor
            )

            Spacer(modifier = Modifier.height(16.dp))
            
            // Internet Search Bar (for Bank Logos)
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Search Bank Logos (e.g. Chase, HDFC)", fontSize = 14.sp) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(20.dp)) },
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
            
            // Search Results Section
            AnimatedVisibility(visible = searchQuery.isNotEmpty()) {
                Column(modifier = Modifier.padding(top = 12.dp)) {
                    Text(
                        text = if (isSearching) "Searching online..." else if (searchResults.isEmpty()) "No results found" else "Online Results",
                        fontSize = 12.sp,
                        color = accentColor,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(bottom = 16.dp)
                    ) {
                        items(searchResults) { (name, logoUrl) ->
                            val isSelected = selectedIcon == logoUrl
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.width(64.dp).clickable { selectedIcon = logoUrl }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(CircleShape)
                                        .background(if (isSelected) accentColor else textColor.copy(alpha = 0.05f))
                                        .border(if (isSelected) 2.dp else 0.dp, accentColor, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    AsyncImage(
                                        model = ImageRequest.Builder(LocalContext.current)
                                            .data(logoUrl)
                                            .crossfade(true)
                                            .build(),
                                        contentDescription = name,
                                        modifier = Modifier.size(32.dp),
                                        contentScale = ContentScale.Fit
                                    )
                                }
                                Text(
                                    text = name,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    color = textColor.copy(alpha = 0.7f),
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = textColor.copy(alpha = 0.05f))
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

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
