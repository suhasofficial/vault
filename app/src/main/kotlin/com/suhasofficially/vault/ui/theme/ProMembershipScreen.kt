package com.suhasofficially.vault.ui

import com.suhasofficially.vault.R as VaultRes
import androidx.compose.ui.res.stringResource as vaultText
import com.suhasofficially.vault.ui.theme.*

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProMembershipScreen(onBack: () -> Unit) {
    var selectedPlan by remember { mutableStateOf("Yearly") }
    var showSoonDialog by remember { mutableStateOf(false) }
    var showRestoreDialog by remember { mutableStateOf(false) }

    val proAccent = Color(0xFFC6FF00)
    val bgColor = VaultBackground
    val cardBg = VaultSurfaceElevated

    if (showSoonDialog) {
        AlertDialog(
            onDismissRequest = { showSoonDialog = false },
            title = { Text(vaultText(VaultRes.string.ui_coming_soon), color = Color.White) },
            text = { Text(vaultText(VaultRes.string.ui_pro_membership_will_be_available_soon_stay), color = Color.White.copy(alpha = 0.7f)) },
            confirmButton = {
                TextButton(
                    onClick = { showSoonDialog = false }
                ) {
                    Text(vaultText(VaultRes.string.ui_got_it), color = proAccent)
                }
            },
            containerColor = cardBg
        )
    }

    if (showRestoreDialog) {
        AlertDialog(
            onDismissRequest = { showRestoreDialog = false },
            title = { Text(vaultText(VaultRes.string.ui_restore_purchase), color = Color.White) },
            text = { Text(vaultText(VaultRes.string.ui_no_active_subscription_found), color = Color.White.copy(alpha = 0.7f)) },
            confirmButton = {
                TextButton(
                    onClick = { showRestoreDialog = false }
                ) {
                    Text(vaultText(VaultRes.string.ui_ok), color = proAccent)
                }
            },
            containerColor = cardBg
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(vaultText(VaultRes.string.ui_vault_pro), color = Color.White) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = vaultText(VaultRes.string.ui_back), tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = bgColor)
            )
        },
        containerColor = bgColor
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("👑", fontSize = 80.sp)
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                vaultText(VaultRes.string.ui_vault_pro),
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Text(
                vaultText(VaultRes.string.ui_everything_you_need),
                textAlign = TextAlign.Center,
                color = Color.Gray,
                modifier = Modifier.padding(top = 8.dp, bottom = 32.dp)
            )

            val features = listOf(
                "Google Drive Auto Backup",
                "Export to CSV",
                "Import from CSV",
                "PDF Export unlimited",
                "All future Pro features"
            )

            features.forEach { feature ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = proAccent, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(feature, color = Color.White, fontSize = 16.sp)
                }
            }

            Spacer(modifier = Modifier.height(40.dp))

            PricingCard(
                title = vaultText(VaultRes.string.ui_monthly),
                price = "₹49/month",
                selected = selectedPlan == "Monthly",
                onClick = { selectedPlan = "Monthly" }
            )

            PricingCard(
                title = vaultText(VaultRes.string.ui_yearly),
                price = "₹399/year",
                badge = "MOST POPULAR",
                selected = selectedPlan == "Yearly",
                onClick = { selectedPlan = "Yearly" }
            )

            PricingCard(
                title = vaultText(VaultRes.string.ui_lifetime),
                price = "₹999 once",
                badge = "BEST VALUE",
                selected = selectedPlan == "Lifetime",
                onClick = { selectedPlan = "Lifetime" }
            )

            Spacer(modifier = Modifier.height(32.dp))

            Button(
                onClick = { showSoonDialog = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                colors = ButtonDefaults.buttonColors(containerColor = proAccent, contentColor = Color.Black),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(vaultText(VaultRes.string.ui_subscribe_now), fontWeight = FontWeight.Bold, fontSize = 18.sp)
            }

            TextButton(onClick = { showRestoreDialog = true }) {
                Text(vaultText(VaultRes.string.ui_restore_purchase), color = proAccent)
            }
            
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
fun PricingCard(
    title: String,
    price: String,
    badge: String? = null,
    selected: Boolean,
    onClick: () -> Unit
) {
    val proAccent = Color(0xFFC6FF00)
    
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(if (selected) VaultSurfaceElevated else VaultBackground)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) proAccent else Color.White.copy(alpha = 0.1f),
                shape = RoundedCornerShape(20.dp)
            )
            .clickable { onClick() }
            .padding(20.dp)
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                if (badge != null) {
                    Surface(
                        color = proAccent,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            badge,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.Black
                        )
                    }
                }
            }
            Text(price, color = Color.White.copy(alpha = 0.7f), fontSize = 16.sp, modifier = Modifier.padding(top = 4.dp))
        }
    }
}
