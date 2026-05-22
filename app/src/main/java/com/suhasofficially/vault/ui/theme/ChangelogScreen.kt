package com.suhasofficially.vault.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suhasofficially.vault.viewmodel.MainViewModel

enum class ChangelogType {
    NEW, IMPROVED, FIXED, REMOVED, SECURITY
}

data class ChangelogItem(
    val type: ChangelogType,
    val description: String
)

data class ChangelogVersion(
    val version: String,
    val buildNumber: String,
    val date: String,
    val isLatest: Boolean = false,
    val changes: List<ChangelogItem>
)

val changelogData = listOf(
    ChangelogVersion(
        version = "v2026.04.20",
        buildNumber = "20260420",
        date = "May 11, 2026",
        isLatest = true,
        changes = listOf(
            ChangelogItem(ChangelogType.NEW, "State Persistence: Search screen now remembers your preferred view (List or Calendar) even after closing the app"),
            ChangelogItem(ChangelogType.IMPROVED, "Data Management: Migrated view states to SharedPreferences for consistent user experience"),
            ChangelogItem(ChangelogType.IMPROVED, "Navigation Logic: Prevented UI reset when returning from transaction details or external screens"),
            ChangelogItem(ChangelogType.IMPROVED, "ViewModel Architecture: Centralized search preferences in MainViewModel for better state flow"),
            ChangelogItem(ChangelogType.FIXED, "Search Screen: Resolved issue where view mode would default to 'List' every time the screen was reopened"),
        )
    ),
    ChangelogVersion(
        version = "v2026.04.161",
        buildNumber = "202604161",
        date = "April 2026",
        changes = listOf(
            ChangelogItem(ChangelogType.NEW, "Complete Planning tab with Bills, Recurring, Goals, Debt and Loans"),
            ChangelogItem(ChangelogType.NEW, "Transaction detail popup with edit and delete"),
            ChangelogItem(ChangelogType.NEW, "PDF export with bank passbook style"),
            ChangelogItem(ChangelogType.NEW, "Biometric authentication with device PIN fallback"),
            ChangelogItem(ChangelogType.NEW, "Pro membership UI with coming soon"),
            ChangelogItem(ChangelogType.NEW, "Savings Goals with confetti celebration"),
            ChangelogItem(ChangelogType.NEW, "Debt Tracker with WhatsApp reminder"),
            ChangelogItem(ChangelogType.NEW, "Loan tracking with EMI management"),
            ChangelogItem(ChangelogType.NEW, "Scheduled backup with folder picker"),
            ChangelogItem(ChangelogType.NEW, "Complete currency list with search"),
            ChangelogItem(ChangelogType.NEW, "Material Design icon system replacing emojis"),
            ChangelogItem(ChangelogType.NEW, "Individual accent colors per category"),
            ChangelogItem(ChangelogType.NEW, "Account card gradient colors"),
            ChangelogItem(ChangelogType.NEW, "Notification inbox screen"),
            ChangelogItem(ChangelogType.NEW, "Privacy Policy screen inside app"),
            ChangelogItem(ChangelogType.IMPROVED, "Home screen with Upcoming Bills and Recurring sections"),
            ChangelogItem(ChangelogType.IMPROVED, "Budget moved inside Planning tab"),
            ChangelogItem(ChangelogType.IMPROVED, "Navigation restructured to HOME STATS SEARCH ACCOUNTS PLANNING"),
            ChangelogItem(ChangelogType.IMPROVED, "Light mode completely redesigned with proper contrast"),
            ChangelogItem(ChangelogType.IMPROVED, "Planning screen tiles consistent design"),
            ChangelogItem(ChangelogType.IMPROVED, "Transaction list with date group headers"),
            ChangelogItem(ChangelogType.IMPROVED, "Search screen with filter chips and date separators"),
            ChangelogItem(ChangelogType.IMPROVED, "Account cards look like real debit credit cards"),
            ChangelogItem(ChangelogType.IMPROVED, "Budget status card redesigned with mini ring"),
            ChangelogItem(ChangelogType.FIXED, "Chart labels incorrect in Month and Year view"),
            ChangelogItem(ChangelogType.FIXED, "White flash on app startup fixed"),
            ChangelogItem(ChangelogType.FIXED, "Duplicate transaction when loan selected"),
            ChangelogItem(ChangelogType.FIXED, "Account icon showing ID text instead of icon"),
            ChangelogItem(ChangelogType.FIXED, "Balance hidden on fresh app open"),
        )
    ),
    ChangelogVersion(
        version = "v2026.03.161",
        buildNumber = "202603161",
        date = "March 2026",
        changes = listOf(
            ChangelogItem(ChangelogType.NEW, "Initial release of VAULT"),
            ChangelogItem(ChangelogType.NEW, "Home screen with net worth and overview chart"),
            ChangelogItem(ChangelogType.NEW, "Multiple accounts support"),
            ChangelogItem(ChangelogType.NEW, "Expense, Income and Transfer transactions"),
            ChangelogItem(ChangelogType.NEW, "Budget tracking with progress bars"),
            ChangelogItem(ChangelogType.NEW, "Search and filter transactions"),
            ChangelogItem(ChangelogType.NEW, "Categories with custom icons"),
            ChangelogItem(ChangelogType.NEW, "Dark mode with lime green accent"),
            ChangelogItem(ChangelogType.NEW, "Local backup and restore"),
            ChangelogItem(ChangelogType.NEW, "CSV export"),
            ChangelogItem(ChangelogType.NEW, "Profile with photo"),
            ChangelogItem(ChangelogType.NEW, "Currency symbol setting"),
            ChangelogItem(ChangelogType.NEW, "Accent color customization"),
            ChangelogItem(ChangelogType.NEW, "Balance visibility toggle"),
            ChangelogItem(ChangelogType.NEW, "SplashScreen with VAULT logo"),
        )
    ),
    ChangelogVersion(
        version = "v2026.03.001",
        buildNumber = "202603001",
        date = "March 2026",
        changes = listOf(
            ChangelogItem(ChangelogType.NEW, "Beta release — internal testing"),
            ChangelogItem(ChangelogType.NEW, "Core transaction tracking"),
            ChangelogItem(ChangelogType.NEW, "Room database setup"),
            ChangelogItem(ChangelogType.NEW, "Basic account management"),
            ChangelogItem(ChangelogType.NEW, "MVVM architecture with ViewModel"),
            ChangelogItem(ChangelogType.NEW, "Kotlin Coroutines and Flow"),
        )
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChangelogScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val isDarkMode by viewModel.isDarkMode.collectAsState()
    val baseAccentColor by viewModel.accentColor.collectAsState()
    
    val accentColor = if (isDarkMode) LimeGreen else Color(0xFF4A7C00)
    val backgroundColor = if (isDarkMode) Color.Black else Color(0xFFF5F5F5)
    val textColor = if (isDarkMode) Color.White else Color.Black

    Scaffold(
        containerColor = backgroundColor,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Changelog", style = MaterialTheme.typography.titleLarge, color = textColor)
                        Text("What's New", style = MaterialTheme.typography.labelMedium, color = accentColor)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = textColor)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentPadding = PaddingValues(bottom = 32.dp)
        ) {
            itemsIndexed(changelogData) { index, version ->
                VersionBlock(
                    version = version,
                    accentColor = accentColor,
                    isDarkMode = isDarkMode,
                    isFirst = index == 0,
                    isLast = index == changelogData.size - 1
                )
            }
        }
    }
}

@Composable
fun VersionBlock(
    version: ChangelogVersion,
    accentColor: Color,
    isDarkMode: Boolean,
    isFirst: Boolean,
    isLast: Boolean
) {
    val textColor = if (isDarkMode) Color.White else Color.Black
    val secondaryTextColor = if (isDarkMode) Color.Gray else Color.DarkGray

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        // Timeline Column
        Column(
            modifier = Modifier.width(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top line
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .height(24.dp)
                    .background(if (isFirst) Color.Transparent else accentColor.copy(alpha = 0.2f))
            )
            
            // Dot
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .then(
                        if (version.isLatest) Modifier.background(accentColor)
                        else Modifier.border(2.dp, accentColor, CircleShape)
                    )
            )
            
            // Bottom line
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .weight(1f)
                    .background(if (isLast) Color.Transparent else accentColor.copy(alpha = 0.2f))
            )
        }

        // Content Column
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(bottom = 32.dp, start = 8.dp)
        ) {
            // Version Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(version.version, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = textColor)
                    Text(version.date, fontSize = 12.sp, color = secondaryTextColor)
                }
                
                if (version.isLatest) {
                    Surface(
                        color = accentColor.copy(alpha = 0.15f),
                        shape = RoundedCornerShape(99.dp)
                    ) {
                        Text(
                            "LATEST",
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = accentColor
                        )
                    }
                } else {
                    Text(version.buildNumber, fontSize = 10.sp, color = secondaryTextColor)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Change Items
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                version.changes.forEach { item ->
                    ChangeItemRow(item, isDarkMode)
                }
            }
            
            if (!isLast) {
                Spacer(modifier = Modifier.height(24.dp))
                HorizontalDivider(color = (if (isDarkMode) Color.White else Color.Black).copy(alpha = 0.06f))
            }
        }
    }
}

@Composable
fun ChangeItemRow(item: ChangelogItem, isDarkMode: Boolean) {
    val (badgeColor, badgeText) = when (item.type) {
        ChangelogType.NEW -> (if (isDarkMode) Color(0xFFC6FF00) else Color(0xFF4A7C00)) to "NEW"
        ChangelogType.IMPROVED -> Color(0xFF60A5FA) to "IMPROVED"
        ChangelogType.FIXED -> Color(0xFF4ADE80) to "FIXED"
        ChangelogType.REMOVED -> Color(0xFFF87171) to "REMOVED"
        ChangelogType.SECURITY -> Color(0xFFFB923C) to "SECURITY"
    }
    
    val itemTextColor = if (isDarkMode) Color.White else Color(0xFF374151)

    Row(verticalAlignment = Alignment.Top) {
        Surface(
            color = badgeColor.copy(alpha = 0.15f),
            shape = RoundedCornerShape(4.dp),
            modifier = Modifier.padding(top = 2.dp)
        ) {
            Text(
                badgeText,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = badgeColor
            )
        }
        Text(
            text = item.description,
            modifier = Modifier.padding(start = 8.dp),
            fontSize = 13.sp,
            color = itemTextColor,
            lineHeight = 18.sp
        )
    }
}
