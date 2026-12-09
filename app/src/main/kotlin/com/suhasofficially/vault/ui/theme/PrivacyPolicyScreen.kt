package com.suhasofficially.vault.ui

import com.suhasofficially.vault.ui.theme.*

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suhasofficially.vault.viewmodel.MainViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacyPolicyScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val isDarkMode by viewModel.isDarkMode.collectAsState()
    
    val backgroundColor = if (isDarkMode) VaultBackground else Color(0xFFF5F5F5)
    val cardColor = if (isDarkMode) VaultSurfaceElevated else Color.White
    val textColor = if (isDarkMode) Color.White else Color(0xFF0A0A0A)
    val secondaryTextColor = if (isDarkMode) Color(0xFF757575) else Color(0xFF6B7280)
    val sectionTitleColor = if (isDarkMode) Color(0xFFC6FF00) else Color(0xFF6B9900)

    Scaffold(
        containerColor = backgroundColor,
        topBar = {
            TopAppBar(
                title = { Text("Privacy & Policy", style = MaterialTheme.typography.titleLarge, color = textColor) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = textColor)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Header Section
            Text(
                text = "VAULT",
                style = MaterialTheme.typography.displaySmall.copy(
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFFC6FF00),
                    letterSpacing = 4.sp
                ),
                textAlign = TextAlign.Center
            )
            Text(
                text = "Privacy Policy",
                style = MaterialTheme.typography.titleLarge,
                color = textColor,
                textAlign = TextAlign.Center,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Last updated: April 2026",
                style = MaterialTheme.typography.bodySmall,
                color = secondaryTextColor,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(24.dp))
            HorizontalDivider(color = textColor.copy(alpha = 0.1f))
            Spacer(modifier = Modifier.height(24.dp))

            // Section 1: Introduction
            PrivacySection(
                title = "Section 1: Introduction",
                content = "Welcome to Vault, a personal finance tracker app designed to help you manage your money privately and securely. This Privacy Policy explains how we handle your information.",
                cardColor = cardColor,
                textColor = textColor,
                sectionTitleColor = sectionTitleColor,
                isDarkMode = isDarkMode
            )

            // Section 2: Information We Collect
            PrivacySection(
                title = "Section 2: Information We Collect",
                content = "2.1 Information You Provide:\n" +
                        "• Financial data (accounts, transactions, budgets, bills, loans, debts)\n" +
                        "• Profile information (name, photo)\n" +
                        "• App preferences and settings\n\n" +
                        "2.2 Information We Do NOT Collect:\n" +
                        "• We do NOT collect any data on our servers\n" +
                        "• We do NOT have access to your financial data\n" +
                        "• We do NOT track your usage\n" +
                        "• We do NOT use analytics\n" +
                        "• We do NOT sell your data\n" +
                        "• We do NOT share your data with anyone",
                cardColor = cardColor,
                textColor = textColor,
                sectionTitleColor = sectionTitleColor,
                isDarkMode = isDarkMode
            )

            // Section 3: How Your Data Is Stored
            PrivacySection(
                title = "Section 3: How Your Data Is Stored",
                content = "• All data is stored locally on YOUR device\n" +
                        "• Data is stored in an encrypted Room database\n" +
                        "• Backup files are stored on your device or Google Drive (if you enable it)\n" +
                        "• We have zero access to your data\n" +
                        "• Uninstalling the app deletes all data",
                cardColor = cardColor,
                textColor = textColor,
                sectionTitleColor = sectionTitleColor,
                isDarkMode = isDarkMode
            )

            // Section 4: Biometric Data
            PrivacySection(
                title = "Section 4: Biometric Data",
                content = "• Biometric authentication (fingerprint/face) is used only to unlock the app\n" +
                        "• Biometric data is processed by your device's secure hardware\n" +
                        "• We never store or access biometric data\n" +
                        "• Biometric data never leaves your device",
                cardColor = cardColor,
                textColor = textColor,
                sectionTitleColor = sectionTitleColor,
                isDarkMode = isDarkMode
            )

            // Section 5: Camera and Storage Access
            PrivacySection(
                title = "Section 5: Camera and Storage Access",
                content = "• Camera: Used only for profile photo\n" +
                        "• Storage: Used only for backup files and profile photo\n" +
                        "• Contact access: Used only for Debt Tracker contact picker (optional)\n" +
                        "• All permissions are optional\n" +
                        "• App works without any permissions",
                cardColor = cardColor,
                textColor = textColor,
                sectionTitleColor = sectionTitleColor,
                isDarkMode = isDarkMode
            )

            // Section 6: Google Drive Backup (Pro)
            PrivacySection(
                title = "Section 6: Google Drive Backup (Pro)",
                content = "• Google Drive backup is optional\n" +
                        "• Only enabled if you choose to use it\n" +
                        "• Your data is backed up to YOUR personal Google Drive account\n" +
                        "• We do not have access to your Google Drive or backup files\n" +
                        "• You can disable this anytime in Settings",
                cardColor = cardColor,
                textColor = textColor,
                sectionTitleColor = sectionTitleColor,
                isDarkMode = isDarkMode
            )

            // Section 7: Third Party Services
            PrivacySection(
                title = "Section 7: Third Party Services",
                content = "• MPAndroidChart: Chart library for graphs (no data collection)\n" +
                        "• Coil: Image loading library (no data collection)\n" +
                        "• No advertising SDKs\n" +
                        "• No analytics SDKs\n" +
                        "• No tracking SDKs",
                cardColor = cardColor,
                textColor = textColor,
                sectionTitleColor = sectionTitleColor,
                isDarkMode = isDarkMode
            )

            // Section 8: Children's Privacy
            PrivacySection(
                title = "Section 8: Children's Privacy",
                content = "Vault does not knowingly collect information from children under 13. The app is intended for users 13 and older.",
                cardColor = cardColor,
                textColor = textColor,
                sectionTitleColor = sectionTitleColor,
                isDarkMode = isDarkMode
            )

            // Section 9: Changes to This Policy
            PrivacySection(
                title = "Section 9: Changes to This Policy",
                content = "We may update this policy occasionally. Changes will be reflected in the app update. Last updated date will be shown at the top.",
                cardColor = cardColor,
                textColor = textColor,
                sectionTitleColor = sectionTitleColor,
                isDarkMode = isDarkMode
            )

            // Section 10: Contact Us
            PrivacySection(
                title = "Section 10: Contact Us",
                content = "If you have questions about this policy:\n\n" +
                        "Developer: Suhas Kuthnikar\n" +
                        "Email: suhaskuthnikar0p@gmail.com\n" +
                        "App: Vault — Personal Finance Tracker",
                cardColor = cardColor,
                textColor = textColor,
                sectionTitleColor = sectionTitleColor,
                isDarkMode = isDarkMode
            )

            Spacer(modifier = Modifier.height(24.dp))
            HorizontalDivider(color = textColor.copy(alpha = 0.1f))
            Spacer(modifier = Modifier.height(24.dp))

            // Footer
            Text(
                text = "\"Your financial data belongs to you.\nAlways. We are just the app.\"",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                color = textColor,
                textAlign = TextAlign.Center
            )
            Text(
                text = "— Vault Team",
                style = MaterialTheme.typography.bodySmall,
                color = secondaryTextColor,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 4.dp)
            )

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

@Composable
fun PrivacySection(
    title: String,
    content: String,
    cardColor: Color,
    textColor: Color,
    sectionTitleColor: Color,
    isDarkMode: Boolean
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .then(if (!isDarkMode) Modifier.shadow(4.dp, RoundedCornerShape(16.dp)) else Modifier),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = cardColor)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = sectionTitleColor,
                letterSpacing = 1.sp
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = content,
                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 24.sp),
                color = textColor
            )
        }
    }
}
