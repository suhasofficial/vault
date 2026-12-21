package com.suhasofficially.vault.ui.theme

import com.suhasofficially.vault.R as VaultRes
import androidx.compose.ui.res.stringResource as vaultText
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
        "Hey ${debt.personName}! 👋 Just a friendly reminder about the $currencySymbol${debt.amount} I lent you on $startDate. No rush! 😊\n— Sent via Vault"
    } else {
        "Hey ${debt.personName}! 👋 Just a reminder that I owe you $currencySymbol${debt.amount} from $startDate. Will settle soon! 🙏\n— Sent via Vault"
    }

    var message by remember { mutableStateOf(initialMessage) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = if (isDarkMode) VaultSurfaceElevated else Color.White,
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .imePadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(bottom = 40.dp)
                .fillMaxWidth()
        ) {
            Text(
                text = if (debt.phoneNumber.isEmpty()) "No phone number saved for ${debt.personName}" else "Send Reminder",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = if (isDarkMode) Color.White else Color.Black
            )
            
            if (debt.phoneNumber.isEmpty()) {
                Text(
                    text = vaultText(VaultRes.string.ui_send_reminder_via),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.Gray,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
            
            Spacer(modifier = Modifier.height(24.dp))

            OutlinedTextField(
                value = message,
                onValueChange = { message = it },
                modifier = Modifier.fillMaxWidth().height(160.dp),
                shape = RoundedCornerShape(12.dp),
                label = { Text(vaultText(VaultRes.string.ui_message_preview)) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accentColor,
                    unfocusedBorderColor = if (isDarkMode) Color.DarkGray else Color.LightGray,
                    focusedTextColor = if (isDarkMode) Color.White else Color.Black,
                    unfocusedTextColor = if (isDarkMode) Color.White else Color.Black
                )
            )

            Spacer(modifier = Modifier.height(32.dp))

            Button(
                onClick = {
                    val encodedMsg = Uri.encode(message)
                    val phone = debt.phoneNumber.replace("+", "").replace(" ", "")
                    val uri = if (phone.isNotEmpty()) {
                        "https://wa.me/$phone?text=$encodedMsg"
                    } else {
                        "https://wa.me/?text=$encodedMsg"
                    }
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uri))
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
                Text(vaultText(VaultRes.string.ui_whatsapp), fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedButton(
                onClick = {
                    val phone = debt.phoneNumber.replace("+", "").replace(" ", "")
                    val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$phone"))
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
                Text(vaultText(VaultRes.string.ui_sms), fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
        }
    }
}
