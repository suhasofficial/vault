package com.suhasofficially.vault.ui

import com.suhasofficially.vault.R as VaultRes
import androidx.compose.ui.res.stringResource as vaultText
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suhasofficially.vault.ui.theme.*
import com.suhasofficially.vault.viewmodel.MainViewModel

@Composable
fun CategoriesScreen(viewModel: MainViewModel) {
    val accentColor by viewModel.accentColor.collectAsState()
    
    // Repurposed as Backup Screen
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text(
            vaultText(VaultRes.string.ui_backup_security),
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary
        )
        Spacer(modifier = Modifier.height(24.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = CardGrey)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(vaultText(VaultRes.string.ui_google_drive_backup), color = White)
                Text(vaultText(VaultRes.string.ui_last_backup_never), color = TextSecondary, fontSize = 12.sp)
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = { /* TODO */ },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accentColor, 
                        contentColor = if (accentColor.luminance() > 0.5f) Black else White
                    )
                ) {
                    Text(vaultText(VaultRes.string.ui_backup_now))
                }
            }
        }
    }
}
