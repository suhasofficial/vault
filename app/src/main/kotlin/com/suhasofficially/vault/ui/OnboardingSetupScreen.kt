package com.suhasofficially.vault.ui

import com.suhasofficially.vault.R as VaultRes
import androidx.compose.ui.res.stringResource as vaultText
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.suhasofficially.vault.data.model.Currency
import com.suhasofficially.vault.data.model.CurrencyData
import com.suhasofficially.vault.ui.theme.DarkLimeGreen
import com.suhasofficially.vault.ui.theme.LimeGreen
import com.suhasofficially.vault.ui.theme.VaultBackground
import com.suhasofficially.vault.ui.theme.VaultSurfaceElevated
import com.suhasofficially.vault.utils.OnboardingManager
import com.suhasofficially.vault.viewmodel.MainViewModel

@Composable
fun OnboardingSetupScreen(
    viewModel: MainViewModel,
    onFinish: () -> Unit,
    onBackToSlides: () -> Unit
) {
    val isDarkMode = isSystemInDarkTheme()
    var currentStep by remember { mutableIntStateOf(1) }
    
    // Step 1 Data
    var userName by remember { mutableStateOf("") }
    var userPhoto by remember { mutableStateOf("") }
    
    // Step 2 Data
    val privacyChecks = remember { mutableStateListOf(false, false, false) }
    
    // Step 3 Data
    val selectedCurrency by viewModel.selectedCurrency.collectAsState()
    val context = LocalContext.current

    val backgroundColor = if (isDarkMode) VaultBackground else Color(0xFFF5F5F5)
    // Use dynamic accent color if available, fallback to default onboarding green
    val baseAccentColor by viewModel.accentColor.collectAsState()
    val accentColor = if (isDarkMode) baseAccentColor else {
        if (baseAccentColor == LimeGreen) Color(0xFF7AB800) else baseAccentColor
    }
    val textColor = if (isDarkMode) Color.White else Color(0xFF1A1A1A)
    val secondaryTextColor = if (isDarkMode) Color.Gray else Color(0xFF4B5563)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundColor)
            .safeDrawingPadding()
            .padding(24.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Navigation & Progress
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = {
                    if (currentStep > 1) currentStep-- else onBackToSlides()
                }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = vaultText(VaultRes.string.ui_back), tint = textColor)
                }
                
                Spacer(modifier = Modifier.width(8.dp))
                
                Column {
                    Text(
                        text = vaultText(VaultRes.string.ui_setting_up),
                        color = secondaryTextColor,
                        fontSize = 12.sp
                    )
                    Text(
                        text = vaultText(VaultRes.string.screen_step_of, currentStep),
                        color = accentColor,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            // Main Content Area with Animation
            Box(modifier = Modifier.weight(1f)) {
                AnimatedContent(
                    targetState = currentStep,
                    transitionSpec = {
                        if (targetState > initialState) {
                            (slideInHorizontally { it } + fadeIn()).togetherWith(slideOutHorizontally { -it } + fadeOut())
                        } else {
                            (slideInHorizontally { -it } + fadeIn()).togetherWith(slideOutHorizontally { it } + fadeOut())
                        }
                    },
                    label = vaultText(VaultRes.string.ui_steptransition)
                ) { step ->
                    when (step) {
                        1 -> SetupStepName(
                            name = userName,
                            onNameChange = { userName = it },
                            photoUri = userPhoto,
                            onPhotoChange = { userPhoto = it },
                            onNext = { currentStep = 2 },
                            isDarkMode = isDarkMode,
                            accentColor = accentColor,
                            textColor = textColor,
                            secondaryTextColor = secondaryTextColor,
                            backgroundColor = backgroundColor
                        )
                        2 -> SetupStepPrivacy(
                            checks = privacyChecks,
                            onCheckChange = { index, value -> privacyChecks[index] = value },
                            onNext = { currentStep = 3 },
                            isDarkMode = isDarkMode,
                            accentColor = accentColor,
                            textColor = textColor,
                            secondaryTextColor = secondaryTextColor
                        )
                        3 -> SetupStepCurrency(
                            viewModel = viewModel,
                            selectedCurrency = selectedCurrency,
                            onFinish = {
                                viewModel.updateProfile(userName, userPhoto)
                                OnboardingManager.markOnboardingCompleted(context)
                                onFinish()
                            },
                            isDarkMode = isDarkMode,
                            accentColor = accentColor,
                            textColor = textColor,
                            secondaryTextColor = secondaryTextColor
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SetupStepName(
    name: String,
    onNameChange: (String) -> Unit,
    photoUri: String,
    onPhotoChange: (String) -> Unit,
    onNext: () -> Unit,
    isDarkMode: Boolean,
    accentColor: Color,
    textColor: Color,
    secondaryTextColor: Color,
    backgroundColor: Color
) {
    val context = LocalContext.current
    val photoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let {
            try {
                context.contentResolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (e: Exception) { e.printStackTrace() }
            onPhotoChange(it.toString())
        }
    }

    Column(
        modifier = Modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = vaultText(VaultRes.string.ui_vault),
                color = accentColor,
                fontSize = 32.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 4.sp
            )
            
            Spacer(modifier = Modifier.height(48.dp))

            Box(
                modifier = Modifier
                    .size(100.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { photoLauncher.launch("image/*") }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.1f))
                        .border(2.dp, accentColor.copy(alpha = 0.2f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (photoUri.isNotEmpty()) {
                        AsyncImage(
                            model = photoUri,
                            contentDescription = vaultText(VaultRes.string.ui_profile_photo),
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = vaultText(VaultRes.string.ui_add_photo),
                            modifier = Modifier.size(48.dp),
                            tint = accentColor.copy(alpha = 0.5f)
                        )
                    }
                }
                
                // Plus Badge
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .align(Alignment.BottomEnd)
                        .clip(CircleShape)
                        .background(accentColor)
                        .border(2.dp, backgroundColor, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = if (accentColor.luminance() > 0.5f) Color.Black else Color.White
                    )
                }
            }
            
            Text(
                text = if (photoUri.isEmpty()) vaultText(VaultRes.string.screen_add_a_profile_picture) else vaultText(VaultRes.string.screen_change_profile_picture),
                color = accentColor,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(top = 12.dp)
            )

            Spacer(modifier = Modifier.height(32.dp))

            Text(
                text = vaultText(VaultRes.string.ui_what_should_we_call_you),
                color = textColor,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold
            )
            
            Text(
                text = vaultText(VaultRes.string.ui_this_helps_us_personalize_your_experience),
                color = secondaryTextColor,
                fontSize = 14.sp,
                modifier = Modifier.padding(top = 8.dp)
            )

            Spacer(modifier = Modifier.height(32.dp))

            OutlinedTextField(
                value = name,
                onValueChange = { onNameChange(it) },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(vaultText(VaultRes.string.ui_enter_your_name), color = secondaryTextColor) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accentColor,
                    unfocusedBorderColor = textColor.copy(alpha = 0.1f),
                    focusedContainerColor = if (isDarkMode) VaultSurfaceElevated else Color.White,
                    unfocusedContainerColor = if (isDarkMode) VaultSurfaceElevated else Color.White,
                    focusedTextColor = textColor,
                    unfocusedTextColor = textColor
                )
            )
            
            Spacer(modifier = Modifier.height(24.dp))
        }

        Spacer(modifier = Modifier.height(16.dp))

        val interactionSource = remember { MutableInteractionSource() }
        val isPressed by interactionSource.collectIsPressedAsState()
        val buttonScale by animateFloatAsState(if (isPressed) 0.96f else 1f, label = vaultText(VaultRes.string.ui_buttonscale))

        Button(
            onClick = onNext,
            enabled = name.isNotBlank(),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .graphicsLayer(scaleX = buttonScale, scaleY = buttonScale),
            colors = ButtonDefaults.buttonColors(
                containerColor = accentColor,
                disabledContainerColor = if (isDarkMode) Color.Gray.copy(alpha = 0.3f) else Color.LightGray
            ),
            shape = RoundedCornerShape(12.dp),
            interactionSource = interactionSource
        ) {
            Text(
                "Next \u2192",
                color = if (accentColor.luminance() > 0.5f) Color.Black else Color.White,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun SetupStepPrivacy(
    checks: List<Boolean>,
    onCheckChange: (Int, Boolean) -> Unit,
    onNext: () -> Unit,
    isDarkMode: Boolean,
    accentColor: Color,
    textColor: Color,
    secondaryTextColor: Color
) {
    val allChecked = checks.all { it }
    
    Column(
        modifier = Modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = vaultText(VaultRes.string.ui_your_data_your_control),
                color = textColor,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold
            )
            
            Text(
                text = vaultText(VaultRes.string.ui_vault_saves_records_on_your_device_android),
                color = secondaryTextColor,
                fontSize = 14.sp,
                modifier = Modifier.padding(top = 8.dp)
            )

            DocumentLink(VaultDocument.PRIVACY)
            Spacer(Modifier.height(12.dp))

            val statements = listOf(
                vaultText(VaultRes.string.extra_i_understand_that_backup_files_can_contain),
                vaultText(VaultRes.string.extra_i_m_responsible_for_making_regular_backups),
                vaultText(VaultRes.string.extra_i_understand_the_developers_aren_t_responsible)
            )

            statements.forEachIndexed { index, statement ->
                PrivacyItem(
                    text = statement,
                    checked = checks[index],
                    onCheckedChange = { onCheckChange(index, it) },
                    accentColor = accentColor,
                    textColor = textColor
                )
                Spacer(modifier = Modifier.height(16.dp))
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        val interactionSource = remember { MutableInteractionSource() }
        val isPressed by interactionSource.collectIsPressedAsState()
        val buttonScale by animateFloatAsState(if (isPressed) 0.96f else 1f, label = vaultText(VaultRes.string.ui_buttonscale))

        Button(
            onClick = onNext,
            enabled = allChecked,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .graphicsLayer(scaleX = buttonScale, scaleY = buttonScale),
            colors = ButtonDefaults.buttonColors(
                containerColor = accentColor,
                disabledContainerColor = if (isDarkMode) Color.Gray.copy(alpha = 0.3f) else Color.LightGray
            ),
            shape = RoundedCornerShape(12.dp),
            interactionSource = interactionSource
        ) {
            Text(
                vaultText(VaultRes.string.ui_i_agree),
                color = if (allChecked) (if (accentColor.luminance() > 0.5f) Color.Black else Color.White) else textColor.copy(alpha = 0.5f),
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun PrivacyItem(
    text: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    accentColor: Color,
    textColor: Color
) {
    val checkScale by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = vaultText(VaultRes.string.ui_checkscale)
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(if (checked) accentColor else Color.Transparent)
                .border(2.dp, if (checked) accentColor else textColor.copy(alpha = 0.3f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (checked) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    modifier = Modifier
                        .size(16.dp)
                        .graphicsLayer(scaleX = checkScale, scaleY = checkScale),
                    tint = if (accentColor.luminance() > 0.5f) Color.Black else Color.White
                )
            }
        }
        
        Spacer(modifier = Modifier.width(16.dp))
        
        Text(
            text = text,
            color = textColor.copy(alpha = 0.8f),
            fontSize = 14.sp,
            lineHeight = 20.sp
        )
    }
}

@Composable
fun SetupStepCurrency(
    viewModel: MainViewModel,
    selectedCurrency: Currency,
    onFinish: () -> Unit,
    isDarkMode: Boolean,
    accentColor: Color,
    textColor: Color,
    secondaryTextColor: Color
) {
    var searchQuery by remember { mutableStateOf("") }
    
    val popularCurrencies = remember {
        CurrencyData.allCurrencies.filter { it.code in listOf("INR", "USD", "EUR", "GBP", "JPY", "CAD", "AUD") }
    }

    val filteredCurrencies = remember(searchQuery) {
        if (searchQuery.isEmpty()) {
            CurrencyData.allCurrencies.sortedBy { it.name }
        } else {
            CurrencyData.allCurrencies.filter {
                it.name.contains(searchQuery, ignoreCase = true) ||
                it.code.contains(searchQuery, ignoreCase = true)
            }.sortedBy { it.name }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            text = vaultText(VaultRes.string.ui_select_your_currency),
            color = textColor,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold
        )
        
        Text(
            text = vaultText(VaultRes.string.ui_choose_your_preferred_currency_for_transactions),
            color = secondaryTextColor,
            fontSize = 14.sp,
            modifier = Modifier.padding(top = 8.dp)
        )

        Spacer(modifier = Modifier.height(24.dp))

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(vaultText(VaultRes.string.ui_search_currency), color = secondaryTextColor) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = secondaryTextColor) },
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = accentColor,
                unfocusedBorderColor = textColor.copy(alpha = 0.1f),
                focusedContainerColor = if (isDarkMode) VaultSurfaceElevated else Color.White,
                unfocusedContainerColor = if (isDarkMode) VaultSurfaceElevated else Color.White,
                focusedTextColor = textColor,
                unfocusedTextColor = textColor
            )
        )

        Spacer(modifier = Modifier.height(16.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (searchQuery.isEmpty()) {
                item {
                    Text(
                        vaultText(VaultRes.string.ui_popular),
                        style = MaterialTheme.typography.labelSmall,
                        color = accentColor,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                }
                items(popularCurrencies) { currency ->
                    CurrencyItem(
                        currency = currency,
                        isSelected = selectedCurrency.code == currency.code,
                        onClick = { viewModel.setCurrency(currency) },
                        isDarkMode = isDarkMode,
                        accentColor = accentColor,
                        textColor = textColor,
                        secondaryTextColor = secondaryTextColor
                    )
                }
                item {
                    Text(
                        vaultText(VaultRes.string.ui_all_currencies),
                        style = MaterialTheme.typography.labelSmall,
                        color = accentColor,
                        modifier = Modifier.padding(top = 24.dp, bottom = 8.dp)
                    )
                }
            }
            
            items(filteredCurrencies) { currency ->
                CurrencyItem(
                    currency = currency,
                    isSelected = selectedCurrency.code == currency.code,
                    onClick = { viewModel.setCurrency(currency) },
                    isDarkMode = isDarkMode,
                    accentColor = accentColor,
                    textColor = textColor,
                    secondaryTextColor = secondaryTextColor
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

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
            shape = RoundedCornerShape(12.dp),
            interactionSource = interactionSource
        ) {
            Text(
                vaultText(VaultRes.string.extra_get_started) + " →",
                color = if (accentColor.luminance() > 0.5f) Color.Black else Color.White,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun CurrencyItem(
    currency: Currency,
    isSelected: Boolean,
    onClick: () -> Unit,
    isDarkMode: Boolean,
    accentColor: Color,
    textColor: Color,
    secondaryTextColor: Color
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (isSelected) accentColor.copy(alpha = 0.1f) else (if (isDarkMode) VaultSurfaceElevated else Color(0xFFF3F4F6)))
            .border(
                1.dp,
                if (isSelected) accentColor else Color.Transparent,
                RoundedCornerShape(12.dp)
            )
            .clickable { onClick() }
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = currency.flag, fontSize = 24.sp)
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = currency.name, color = textColor, fontWeight = FontWeight.Bold)
            Text(text = currency.code, color = secondaryTextColor, fontSize = 12.sp)
        }
        Text(text = currency.symbol, color = textColor, fontWeight = FontWeight.Bold)
        if (isSelected) {
            Spacer(modifier = Modifier.width(12.dp))
            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = accentColor, modifier = Modifier.size(20.dp))
        }
    }
}
