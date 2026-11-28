package com.suhasofficially.vault.ui

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.graphics.createBitmap
import coil.compose.AsyncImage
import com.suhasofficially.vault.data.model.*
import com.suhasofficially.vault.data.model.Category
import com.suhasofficially.vault.ui.theme.AccountIcon
import com.suhasofficially.vault.ui.theme.CategoryIcon
import com.suhasofficially.vault.ui.theme.LimeGreen
import com.suhasofficially.vault.ui.theme.RedBalance
import java.io.File
import java.util.*

@Composable
fun TransactionDetailBottomSheet(
    transaction: VaultTransaction,
    category: Category?,
    account: Account?,
    debt: Debt? = null,
    loan: Loan? = null,
    goal: SavingsGoal? = null,
    currencySymbol: String,
    accentColor: Color = LimeGreen,
    onDismiss: () -> Unit,
    onEdit: (VaultTransaction) -> Unit,
    onDelete: (VaultTransaction) -> Unit
) {
    val dateStr = VaultDateUtils.formatDate(transaction.date)
    val isDarkMode = !MaterialTheme.colorScheme.surface.luminance().let { it > 0.5f }

    val textColor = MaterialTheme.colorScheme.onSurface
    val secondaryTextColor = MaterialTheme.colorScheme.onSurfaceVariant

    var showDeleteDialog by remember { mutableStateOf(false) }
    var showFullScreenReceipt by remember { mutableStateOf(false) }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            icon = { Icon(Icons.Default.Delete, contentDescription = null, tint = RedBalance) },
            title = { Text("Delete Transaction?", textAlign = TextAlign.Center, color = textColor) },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    val amountStr = String.format(Locale.getDefault(), "%,.2f", transaction.amount)
                    Text(
                        "${transaction.name} — $currencySymbol$amountStr",
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        color = textColor
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        "This will also update your ${account?.name ?: "account"} balance.\nThis action cannot be undone.",
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodyMedium,
                        color = secondaryTextColor
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteDialog = false
                        onDelete(transaction)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RedBalance)
                ) {
                    Text("Delete", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("Cancel", color = secondaryTextColor)
                }
            },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(28.dp)
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .heightIn(max = (LocalConfiguration.current.screenHeightDp * 0.85f).dp)
                .clip(RoundedCornerShape(28.dp)),
            color = if (isDarkMode) MaterialTheme.colorScheme.surface else Color.White,
            tonalElevation = 0.dp
        ) {
            Column(
                modifier = Modifier
                    .padding(horizontal = 24.dp)
                    .padding(top = 24.dp, bottom = 20.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // ICON SECTION
                    val iconId = when {
                        goal != null -> goal.emoji
                        loan != null -> "bank"
                        debt != null -> if (debt.isBank) "bank" else "person"
                        transaction.category == "Transfer" -> "transfer"
                        else -> category?.icon ?: "miscellaneous"
                    }

                    val categoryColor = when {
                        transaction.category == "Transfer" -> "#18FFFF"
                        else -> category?.color
                    }

                    CategoryIcon(
                        iconId = iconId,
                        categoryColor = categoryColor,
                        size = 80.dp,
                        backgroundColors = if (isDarkMode) Color(0xFF1A1A1A) else Color(0xFFF5F5F5)
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    // AMOUNT
                    val amountPrefix = when (transaction.type) {
                        "expense" -> "-"
                        "income" -> "+"
                        else -> ""
                    }
                    val amountColor = when (transaction.type) {
                        "expense" -> RedBalance
                        "income" -> accentColor
                        else -> Color(0xFF18FFFF)
                    }

                    val displayAmount = if (transaction.amount % 1.0 == 0.0)
                        String.format(Locale.getDefault(), "%,.0f", transaction.amount)
                    else String.format(Locale.getDefault(), "%,.2f", transaction.amount)

                    Text(
                        text = "$amountPrefix$currencySymbol$displayAmount",
                        style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = amountColor
                    )

                    // TRANSACTION NAME
                    Text(
                        text = transaction.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = textColor,
                        modifier = Modifier.padding(top = 4.dp),
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(32.dp))

                    // DETAILS CARD
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isDarkMode) Color(0xFF161616) else Color(0xFFF8F8F8)
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            TransactionDetailRow("Category", category?.name ?: transaction.category)

                            // Account Detail Row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Account", color = secondaryTextColor, style = MaterialTheme.typography.bodyMedium)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (account != null) {
                                        AccountIcon(
                                            iconId = account.icon,
                                            size = 24.dp,
                                            backgroundColor = if (isDarkMode) Color.White.copy(alpha = 0.1f) else Color.Black.copy(alpha = 0.05f),
                                            tint = textColor
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                    }
                                    Text(account?.name ?: "Unknown", color = textColor, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                }
                            }

                            TransactionDetailRow("Date", dateStr)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Type", color = secondaryTextColor, style = MaterialTheme.typography.bodyMedium)
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = amountColor.copy(alpha = 0.15f)
                                ) {
                                    Text(
                                        text = transaction.type.uppercase(),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        color = amountColor,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.sp
                                    )
                                }
                            }

                            if (debt != null) {
                                TransactionDetailRow("Debt", "👤 ${debt.personName}")
                            }

                            if (loan != null) {
                                TransactionDetailRow("Loan", "🏠 ${loan.name}")
                            }

                            if (goal != null) {
                                TransactionDetailRow("Goal", "🎯 ${goal.name}")
                            }
                        }
                    }

                    // RECEIPT SECTION
                    transaction.receiptImagePath?.let { path ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 24.dp)
                        ) {
                            Text(
                                "RECEIPT",
                                style = MaterialTheme.typography.labelSmall,
                                color = accentColor,
                                letterSpacing = 1.sp,
                                modifier = Modifier.padding(start = 4.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Surface(
                                onClick = { showFullScreenReceipt = true },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 300.dp),
                                color = if (isDarkMode) Color(0xFF161616) else Color(0xFFF8F8F8)
                            ) {
                                ReceiptPreview(path)
                            }
                        }

                        if (showFullScreenReceipt) {
                            FullScreenReceiptViewer(
                                imagePath = path,
                                onDismiss = { showFullScreenReceipt = false }
                            )
                        }
                    }

                    // NOTES SECTION
                    if (transaction.description.isNotEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 24.dp, start = 4.dp, end = 4.dp)
                        ) {
                            Text(
                                "Notes",
                                style = MaterialTheme.typography.labelSmall,
                                color = secondaryTextColor,
                                letterSpacing = 1.sp
                            )
                            Text(
                                text = transaction.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = textColor.copy(alpha = 0.7f),
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // ACTION BUTTONS
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onEdit(transaction)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = if (isDarkMode) Color.White else Color.Black),
                        border = BorderStroke(1.dp, (if (isDarkMode) Color.White else Color.Black).copy(alpha = 0.2f))
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Edit", fontWeight = FontWeight.SemiBold)
                    }

                    OutlinedButton(
                        onClick = { showDeleteDialog = true },
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = RedBalance),
                        border = BorderStroke(1.dp, RedBalance.copy(alpha = 0.5f))
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Delete", fontWeight = FontWeight.SemiBold)
                    }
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
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        Text(value, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun ReceiptPreview(path: String) {
    val lowerPath = path.lowercase()
    if (lowerPath.endsWith(".pdf")) {
        val bitmap = remember(path) {
            try {
                val file = File(path)
                val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                val renderer = PdfRenderer(pfd)
                val page = renderer.openPage(0)
                val bitmap = createBitmap(page.width, page.height, Bitmap.Config.ARGB_8888)
                val canvas = android.graphics.Canvas(bitmap)
                canvas.drawColor(android.graphics.Color.WHITE)
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                page.close()
                renderer.close()
                pfd.close()
                bitmap
            } catch (e: Exception) {
                null
            }
        }
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "PDF Preview",
                modifier = Modifier.fillMaxWidth(),
                contentScale = ContentScale.Fit
            )
        } else {
            Box(modifier = Modifier.fillMaxWidth().height(150.dp).padding(32.dp), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(48.dp))
            }
        }
    } else if (lowerPath.endsWith(".doc") || lowerPath.endsWith(".docx")) {
        Box(modifier = Modifier.fillMaxWidth().height(150.dp).padding(32.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.AutoMirrored.Filled.InsertDriveFile, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(48.dp))
                Spacer(modifier = Modifier.height(8.dp))
                Text("Document File", color = Color.Gray, style = MaterialTheme.typography.bodySmall)
            }
        }
    } else {
        AsyncImage(
            model = path,
            contentDescription = "Receipt photo",
            modifier = Modifier.fillMaxWidth(),
            contentScale = ContentScale.Fit
        )
    }
}
