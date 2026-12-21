package com.suhasofficially.vault.ui.theme

import com.suhasofficially.vault.R as VaultRes
import androidx.compose.ui.res.stringResource as vaultText
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.suhasofficially.vault.data.model.SavingsGoal
import com.suhasofficially.vault.ui.formatCurrency
import kotlinx.coroutines.delay
import java.io.File
import java.io.FileOutputStream
import java.util.*
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun GoalCelebrationScreen(
    goal: SavingsGoal,
    currencySymbol: String,
    accentColor: Color,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    
    // Calculate days taken (simplified)
    val createdDate = try { goal.createdDate.toLong() } catch (e: Exception) { System.currentTimeMillis() }
    val daysTaken = ((System.currentTimeMillis() - createdDate) / (1000 * 60 * 60 * 24)).coerceAtLeast(1)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.95f)),
        contentAlignment = Alignment.Center
    ) {
        ConfettiAnimation()

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(32.dp)
        ) {
            Text("🎉", fontSize = 100.sp)
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                vaultText(VaultRes.string.ui_goal_achieved),
                style = MaterialTheme.typography.headlineLarge,
                color = accentColor,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                goal.name,
                style = MaterialTheme.typography.headlineSmall,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                "You saved ${formatCurrency(goal.targetAmount, currencySymbol)} in $daysTaken days!",
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White.copy(alpha = 0.8f),
                textAlign = TextAlign.Center
            )
            
            Spacer(modifier = Modifier.height(64.dp))
            
            Button(
                onClick = { shareAchievement(context, goal, currencySymbol) },
                modifier = Modifier.fillMaxWidth().height(56.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accentColor, 
                    contentColor = if (accentColor.luminance() > 0.5f) Color.Black else Color.White
                ),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(vaultText(VaultRes.string.ui_share_achievement), fontWeight = FontWeight.Bold)
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            Button(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth().height(56.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.1f), contentColor = Color.White),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(vaultText(VaultRes.string.ui_done), fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun ConfettiAnimation() {
    val infiniteTransition = rememberInfiniteTransition(label = vaultText(VaultRes.string.ui_confetti))
    val particles = remember { List(50) { ConfettiParticle() } }
    
    val animValue by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(3000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = vaultText(VaultRes.string.ui_anim)
    )

    Canvas(modifier = Modifier.fillMaxSize()) {
        particles.forEach { particle ->
            val progress = (animValue + particle.delay) % 1f
            val y = progress * size.height
            val x = particle.x * size.width + sin(progress * 10f) * 20f
            
            drawCircle(
                color = particle.color,
                radius = 8f,
                center = Offset(x, y)
            )
        }
    }
}

class ConfettiParticle {
    val x = Random.nextFloat()
    val delay = Random.nextFloat()
    val color = listOf(
        Color(0xFFC6FF00),
        Color(0xFF4CAF50),
        Color(0xFF2196F3),
        Color(0xFFFFEB3B),
        Color(0xFFFF5722)
    ).random()
}

fun shareAchievement(context: Context, goal: SavingsGoal, currencySymbol: String) {
    val text = context.getString(VaultRes.string.screen_i_just_achieved_my_savings_goal_i, goal.name, formatCurrency(goal.targetAmount, currencySymbol))
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, "Share Achievement"))
}
