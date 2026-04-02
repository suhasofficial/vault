package com.suhasofficially.vault.ui.theme

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suhasofficially.vault.data.model.Debt
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WhatsAppReminderBottomSheet(
    debt: Debt,
    currencySymbol: String,
    isDarkMode: Boolean,
    accentColor: Color,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val startDate = try {
        // Handle both "yyyy-MM-dd" string and millisecond string
        val dateObj = if (debt.date.contains("-")) {
            SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).parse(debt.date)
        } else {
            Date(debt.date.toLong())
        }
        SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(dateObj!!)
    } catch (e: Exception) {
        debt.date
    }

    val initialMessage = if (debt.type == "lent") {
        "Hey ${debt.personName}! 👋 Just a friendly reminder about the $currencySymbol${debt.amount} I lent you on $startDate. No rush, whenever you get a chance 😊\n— Sent from Vault App"
    } else {
        "Hey ${debt.personName}! 👋 Just wanted to let you know I haven't forgotten about the $currencySymbol${debt.amount} I owe you. Will settle soon! 🙏\n— Sent from Vault App"
    }

    var message by remember { mutableStateOf(initialMessage) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = if (isDarkMode) Color(0xFF1A1A1A) else Color.White,
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .padding(bottom = 40.dp)
                .fillMaxWidth()
        ) {
            Text(
                text = "Send Reminder",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = if (isDarkMode) Color.White else Color.Black
            )
            
            Spacer(modifier = Modifier.height(24.dp))

            OutlinedTextField(
                value = message,
                onValueChange = { message = it },
                modifier = Modifier.fillMaxWidth().height(160.dp),
                shape = RoundedCornerShape(12.dp),
                label = { Text("Message Preview") },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accentColor,
                    unfocusedBorderColor = if (isDarkMode) Color.DarkGray else Color.LightGray
                )
            )

            Spacer(modifier = Modifier.height(32.dp))

            Button(
                onClick = {
                    val encodedMsg = Uri.encode(message)
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/?text=$encodedMsg"))
                    context.startActivity(intent)
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF25D366),
                    contentColor = Color.White
                )
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null)
                Spacer(modifier = Modifier.width(12.dp))
                Text("Send via WhatsApp", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedButton(
                onClick = {
                    val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:"))
                    intent.putExtra("sms_body", message)
                    context.startActivity(intent)
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = if (isDarkMode) Color.White else Color.Black
                )
            ) {
                Icon(Icons.AutoMirrored.Filled.Message, contentDescription = null)
                Spacer(modifier = Modifier.width(12.dp))
                Text("Send via SMS", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
        }
    }
}
