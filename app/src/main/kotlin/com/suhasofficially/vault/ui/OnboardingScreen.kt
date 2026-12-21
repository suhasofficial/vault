package com.suhasofficially.vault.ui

import com.suhasofficially.vault.R as VaultRes
import androidx.compose.ui.res.stringResource as vaultText
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suhasofficially.vault.ui.theme.DarkLimeGreen
import com.suhasofficially.vault.ui.theme.LimeGreen
import com.suhasofficially.vault.ui.theme.VaultBackground
import com.suhasofficially.vault.ui.theme.VaultSurfaceElevated
import kotlinx.coroutines.launch

@Composable
fun OnboardingScreen(
    onSkip: () -> Unit,
    onFinish: () -> Unit
) {
    val isDarkMode = isSystemInDarkTheme()
    val onboardingSlides = localizedSlides()
    val pagerState = rememberPagerState(pageCount = { onboardingSlides.size })
    val scope = rememberCoroutineScope()

    val backgroundColor = if (isDarkMode) VaultBackground else Color(0xFFF5F5F5)
    val cardColor = if (isDarkMode) VaultSurfaceElevated else Color.White
    val titleColor = if (isDarkMode) Color.White else Color(0xFF1A1A1A)
    val subtitleColor = if (isDarkMode) Color(0xFF9CA3AF) else Color(0xFF4B5563)
    
    // During onboarding, we haven't picked a color yet, so we use a safe default
    val accentColor = if (isDarkMode) LimeGreen else Color(0xFF7AB800)
    val indicatorInactiveColor = if (isDarkMode) Color.White.copy(alpha = 0.2f) else Color.Black.copy(alpha = 0.1f)

    // Animation state for bottom card entrance
    var cardOffset by remember { mutableStateOf(100.dp) }
    LaunchedEffect(Unit) {
        animate(
            initialValue = 100f,
            targetValue = 0f,
            animationSpec = tween(500)
        ) { value, _ -> cardOffset = value.dp }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundColor).safeDrawingPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Section (Pager for Illustrations)
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.45f)
            ) { page ->
                val slide = onboardingSlides[page]
                
                // Icon scale animation
                val isSelected = pagerState.currentPage == page
                val iconScale by animateFloatAsState(
                    targetValue = if (isSelected) 1f else 0.8f,
                    animationSpec = spring(
                        dampingRatio = 0.6f,
                        stiffness = Spring.StiffnessLow
                    ),
                    label = vaultText(VaultRes.string.ui_iconscale)
                )

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    // Decorative Rings
                    Box(
                        modifier = Modifier
                            .size(185.dp)
                            .border(1.dp, accentColor.copy(alpha = 0.04f), CircleShape)
                    )
                    Box(
                        modifier = Modifier
                            .size(150.dp)
                            .border(1.dp, accentColor.copy(alpha = 0.08f), CircleShape)
                    )
                    
                    // Main Icon Circle
                    Box(
                        modifier = Modifier
                            .size(120.dp)
                            .graphicsLayer(scaleX = iconScale, scaleY = iconScale)
                            .clip(CircleShape)
                            .background(if (isDarkMode) slide.iconBackgroundColor else slide.iconBackgroundColor.copy(alpha = 0.1f))
                            .border(1.dp, accentColor.copy(alpha = if (isDarkMode) 0.15f else 0.3f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = slide.icon,
                            contentDescription = null,
                            modifier = Modifier.size(56.dp),
                            tint = accentColor
                        )
                    }
                }
            }

            // Middle Section (Indicators)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 16.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(onboardingSlides.size) { index ->
                    val isCurrentPage = pagerState.currentPage == index
                    val dotWidth by animateDpAsState(
                        targetValue = if (isCurrentPage) 20.dp else 6.dp,
                        animationSpec = tween(300),
                        label = vaultText(VaultRes.string.ui_dotwidth)
                    )
                    
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .height(6.dp)
                            .width(dotWidth)
                            .clip(CircleShape)
                            .background(if (isCurrentPage) accentColor else indicatorInactiveColor)
                    )
                }
            }

            // Bottom Section (Content Card)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.55f)
                    .offset(y = cardOffset),
                color = cardColor,
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                shadowElevation = if (isDarkMode) 0.dp else 8.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()).padding(28.dp)
                ) {
                    val currentSlide = onboardingSlides[pagerState.currentPage]
                    
                    // Animated Title and Subtitle with Slide-In Vertical animation
                    AnimatedContent(
                        targetState = currentSlide,
                        transitionSpec = {
                            (slideInVertically { it } + fadeIn()).togetherWith(slideOutVertically { -it } + fadeOut())
                        },
                        label = vaultText(VaultRes.string.ui_textslidetransition)
                    ) { slide ->
                        Column {
                            Text(
                                text = buildAnnotatedString {
                                    val parts = slide.title.split(slide.highlightWord)
                                    if (parts.size > 1) {
                                        append(parts[0])
                                        withStyle(SpanStyle(color = accentColor)) {
                                            append(slide.highlightWord)
                                        }
                                        append(parts[1])
                                    } else {
                                        append(slide.title)
                                    }
                                },
                                fontSize = 26.sp,
                                fontWeight = FontWeight.Bold,
                                color = titleColor
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            Text(
                                text = slide.subtitle,
                                fontSize = 15.sp,
                                color = subtitleColor,
                                lineHeight = 24.sp
                            )
                        }
                    }

                    Text(
                        text = vaultText(VaultRes.string.screen_of, pagerState.currentPage + 1),
                        color = accentColor.copy(alpha = 0.5f),
                        fontSize = 11.sp,
                        modifier = Modifier.padding(top = 16.dp)
                    )

                    Spacer(modifier = Modifier.weight(1f))

                    // Navigation Buttons with scale feedback
                    if (pagerState.currentPage < onboardingSlides.size - 1) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(onClick = onSkip) {
                                Text(vaultText(VaultRes.string.ui_skip), color = if (isDarkMode) Color.Gray else Color.DarkGray)
                            }

                            val interactionSource = remember { MutableInteractionSource() }
                            val isPressed by interactionSource.collectIsPressedAsState()
                            val buttonScale by animateFloatAsState(if (isPressed) 0.96f else 1f, label = vaultText(VaultRes.string.ui_buttonscale))

                            Button(
                                onClick = {
                                    scope.launch {
                                        pagerState.animateScrollToPage(pagerState.currentPage + 1)
                                    }
                                },
                                modifier = Modifier
                                    .width(120.dp)
                                    .height(48.dp)
                                    .graphicsLayer(scaleX = buttonScale, scaleY = buttonScale),
                                colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                                shape = RoundedCornerShape(99.dp),
                                interactionSource = interactionSource
                            ) {
                                Text(
                                    vaultText(VaultRes.string.ui_next),
                                    color = if (isDarkMode) Color.Black else Color.White, 
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    } else {
                        val interactionSource = remember { MutableInteractionSource() }
                        val isPressed by interactionSource.collectIsPressedAsState()
                        val buttonScale by animateFloatAsState(if (isPressed) 0.96f else 1f, label = vaultText(VaultRes.string.ui_buttonscale))

                        Button(
                            onClick = onFinish,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .graphicsLayer(scaleX = buttonScale, scaleY = buttonScale),
                            colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                            shape = RoundedCornerShape(99.dp),
                            interactionSource = interactionSource
                        ) {
                            Text(
                                vaultText(VaultRes.string.ui_get_started),
                                color = if (isDarkMode) Color.Black else Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}
