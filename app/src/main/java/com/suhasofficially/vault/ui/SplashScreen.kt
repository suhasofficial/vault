package com.suhasofficially.vault.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.suhasofficially.vault.R
import kotlinx.coroutines.delay

@Composable
fun SplashScreen() {
    val alpha = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        // Simple fade in
        alpha.animateTo(1f, tween(500))
        delay(500) // Keep it visible for a moment
        // Quick fade out
        alpha.animateTo(0f, tween(300))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0B0A0F))
            .alpha(alpha.value),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.vault_),
            contentDescription = "App Logo",
            modifier = Modifier.size(240.dp)
        )
    }
}
