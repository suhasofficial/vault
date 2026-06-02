package com.suhasofficially.vault.ui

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
            "BACKUP & SECURITY",
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary
        )
        Spacer(modifier = Modifier.height(24.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = CardGrey)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Google Drive Backup", color = White)
                Text("Last backup: Never", color = TextSecondary, fontSize = 12.sp)
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = { /* TODO */ },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accentColor, 
                        contentColor = if (accentColor.luminance() > 0.5f) Black else White
                    )
                ) {
                    Text("Backup Now")
                }
            }
        }
    }
}
