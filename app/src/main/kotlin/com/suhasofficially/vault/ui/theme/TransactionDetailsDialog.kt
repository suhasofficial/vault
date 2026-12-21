package com.suhasofficially.vault.ui.theme

import com.suhasofficially.vault.R as VaultRes
import androidx.compose.ui.res.stringResource as vaultText
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.suhasofficially.vault.data.model.Account
import com.suhasofficially.vault.data.model.Category
import com.suhasofficially.vault.data.model.VaultTransaction
import com.suhasofficially.vault.ui.formatCurrency
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun TransactionDetailsDialog(
    transaction: VaultTransaction,
    category: Category?,
    account: Account?,
    currencySymbol: String,
    accentColor: Color = LimeGreen,
    onDismiss: () -> Unit,
    onDelete: (VaultTransaction) -> Unit,
    onEdit: (VaultTransaction) -> Unit,
    onCopy: (VaultTransaction) -> Unit
) {
    val dateSdf = SimpleDateFormat("dd MMM, yyyy", Locale.getDefault())
    val date = try {
        dateSdf.format(Date(transaction.date.toLong()))
    } catch (e: Exception) {
        transaction.date
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .clip(RoundedCornerShape(28.dp)),
            color = VaultSurfaceElevated
        ) {
            Column(
                modifier = Modifier
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Drag handle placeholder
                Box(
                    modifier = Modifier
                        .size(width = 40.dp, height = 4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color.White.copy(alpha = 0.1f))
                )
                
                Spacer(modifier = Modifier.height(32.dp))
                
                // Icon
                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.05f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(category?.icon ?: "❓", fontSize = 40.sp)
                }
                
                Spacer(modifier = Modifier.height(16.dp))
                
                // Amount
                Text(
                    text = formatCurrency(
                        amount = transaction.amount,
                        currencySymbol = currencySymbol,
                        prefix = if (transaction.type == "expense") "-" else "+"
                    ).toString(),
                    style = MaterialTheme.typography.headlineLarge.copy(fontSize = 36.sp),
                    color = if (transaction.type == "expense") RedBalance else accentColor,
                    fontWeight = FontWeight.Bold
                )
                
                // Title
                Text(
                    text = transaction.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    fontWeight = FontWeight.Medium
                )
                
                if (transaction.description.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    // Notes / Description
                    Surface(
                        color = Color.White.copy(alpha = 0.05f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = transaction.description,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.7f),
                            textAlign = TextAlign.Center
                        )
                    }
                }
                
                Spacer(modifier = Modifier.height(32.dp))
                
                // Details Card
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(VaultSurfaceElevated)
                        .border(1.dp, Color.White.copy(alpha = 0.05f), RoundedCornerShape(20.dp))
                        .padding(20.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                        TransactionDetailRow(vaultText(VaultRes.string.screen_category_alt), "${category?.icon ?: ""} ${category?.name ?: "Other"}")
                        TransactionDetailRow(vaultText(VaultRes.string.screen_account), "${account?.icon ?: "🏦"} ${account?.name ?: "Unknown"}")
                        TransactionDetailRow(vaultText(VaultRes.string.screen_date), date)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(vaultText(VaultRes.string.ui_type), color = Color.White.copy(alpha = 0.4f), style = MaterialTheme.typography.bodyMedium)
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (transaction.type == "expense") RedBalance.copy(alpha = 0.15f) else accentColor.copy(alpha = 0.15f)
                            ) {
                                Text(
                                    text = transaction.type.uppercase(),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    color = if (transaction.type == "expense") RedBalance else accentColor,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                )
                            }
                        }
                    }
                }
                
                Spacer(modifier = Modifier.height(32.dp))

                // Action Buttons (Edit, Copy)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = { onEdit(transaction) },
                        modifier = Modifier.weight(1f).height(50.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.07f), contentColor = Color.White)
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(vaultText(VaultRes.string.ui_edit), fontWeight = FontWeight.SemiBold)
                    }
                    Button(
                        onClick = { onCopy(transaction) },
                        modifier = Modifier.weight(1f).height(50.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.07f), contentColor = Color.White)
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(vaultText(VaultRes.string.ui_copy), fontWeight = FontWeight.SemiBold)
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                
                // Delete Button
                Button(
                    onClick = { onDelete(transaction) },
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = RedBalance.copy(alpha = 0.1f), contentColor = RedBalance),
                    border = BorderStroke(1.5.dp, RedBalance.copy(alpha = 0.5f))
                ) {
                    Text(vaultText(VaultRes.string.ui_delete_transaction_alt), fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            }
        }
    }
}

@Composable
private fun TransactionDetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = Color.White.copy(alpha = 0.4f), style = MaterialTheme.typography.bodyMedium)
        Text(value, color = Color.White, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}
