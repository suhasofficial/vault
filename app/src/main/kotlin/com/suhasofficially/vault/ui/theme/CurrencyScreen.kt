package com.suhasofficially.vault.ui

import com.suhasofficially.vault.R as VaultRes
import androidx.compose.ui.res.stringResource as vaultText
import com.suhasofficially.vault.ui.theme.*

import android.widget.Toast
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suhasofficially.vault.data.model.Currency
import com.suhasofficially.vault.data.model.CurrencyData
import com.suhasofficially.vault.viewmodel.MainViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun CurrencyPickerScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val accentColor by viewModel.accentColor.collectAsState()
    val isDarkMode by viewModel.isDarkMode.collectAsState()
    val currentAccent = if (isDarkMode) accentColor else Color(0xFF7AB800)
    
    val selectedCurrency by viewModel.selectedCurrency.collectAsState()
    val textColor = MaterialTheme.colorScheme.onSurface
    val context = LocalContext.current
    
    var searchQuery by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    val filteredCurrencies by remember(searchQuery) {
        derivedStateOf {
            if (searchQuery.isEmpty()) {
                CurrencyData.allCurrencies.sortedBy { it.name }
            } else {
                CurrencyData.allCurrencies.filter { 
                    it.name.contains(searchQuery, ignoreCase = true) || 
                    it.code.contains(searchQuery, ignoreCase = true) ||
                    it.symbol.contains(searchQuery, ignoreCase = true)
                }.sortedBy { it.name }
            }
        }
    }

    val groupedCurrencies by remember(filteredCurrencies) {
        derivedStateOf {
            filteredCurrencies.groupBy { it.name.first().uppercaseChar() }
        }
    }

    val popularCurrenciesList = remember {
        CurrencyData.allCurrencies.filter { it.code in CurrencyData.popularCurrencies }
            .sortedBy { CurrencyData.popularCurrencies.indexOf(it.code) }
    }

    Scaffold(
        topBar = {
            Column(modifier = Modifier.background(MaterialTheme.colorScheme.background)) {
                TopAppBar(
                    title = { Text(vaultText(VaultRes.string.ui_currency), style = MaterialTheme.typography.titleLarge, color = textColor) },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = vaultText(VaultRes.string.ui_back), tint = textColor)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
                )
                
                // Sticky Search Bar
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(vaultText(VaultRes.string.ui_search_currency_name_or_code), fontSize = 14.sp) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = textColor.copy(alpha = 0.5f)) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = vaultText(VaultRes.string.ui_clear), tint = textColor.copy(alpha = 0.5f))
                            }
                        }
                    },
                    shape = RoundedCornerShape(24.dp),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = textColor.copy(alpha = 0.05f),
                        unfocusedContainerColor = textColor.copy(alpha = 0.05f),
                        focusedBorderColor = currentAccent,
                        unfocusedBorderColor = Color.Transparent,
                        focusedTextColor = textColor,
                        unfocusedTextColor = textColor
                    )
                )
            }
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .padding(paddingValues)
                .fillMaxSize()
        ) {
            if (searchQuery.isEmpty()) {
                // Current Selection Section
                item {
                    Text(
                        vaultText(VaultRes.string.ui_currently_selected),
                        style = MaterialTheme.typography.labelSmall,
                        color = currentAccent,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(2.dp, currentAccent),
                        colors = CardDefaults.cardColors(containerColor = currentAccent.copy(alpha = 0.1f))
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp).fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(text = vaultText(VaultRes.string.screen_current, selectedCurrency.flag, selectedCurrency.name, selectedCurrency.symbol), fontWeight = FontWeight.Bold, color = textColor)
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }

                // Popular Section
                item {
                    Text(
                        vaultText(VaultRes.string.ui_popular_currencies),
                        style = MaterialTheme.typography.labelSmall,
                        color = currentAccent,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
                items(popularCurrenciesList, key = { "popular_${it.code}" }) { currency ->
                    CurrencyRow(
                        currency = currency,
                        isSelected = selectedCurrency.code == currency.code,
                        accentColor = currentAccent,
                        onClick = {
                            viewModel.setCurrency(currency)
                            Toast.makeText(context, context.getString(VaultRes.string.extra_currency_changed_to_1_s, currency.symbol), Toast.LENGTH_SHORT).show()
                            scope.launch {
                                delay(1000)
                                onBack()
                            }
                        }
                    )
                }

                item {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
                        color = textColor.copy(alpha = 0.1f)
                    )
                    Text(
                        vaultText(VaultRes.string.ui_all_currencies),
                        style = MaterialTheme.typography.labelSmall,
                        color = currentAccent,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }

                // All Currencies with Sticky Headers
                groupedCurrencies.forEach { (initial, currencies) ->
                    stickyHeader {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.background.copy(alpha = 0.95f))
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = initial.toString(),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = currentAccent
                            )
                        }
                    }
                    items(currencies, key = { it.code }) { currency ->
                        CurrencyRow(
                            currency = currency,
                            isSelected = selectedCurrency.code == currency.code,
                            accentColor = currentAccent,
                            onClick = {
                                viewModel.setCurrency(currency)
                                Toast.makeText(context, context.getString(VaultRes.string.extra_currency_changed_to_1_s, currency.symbol), Toast.LENGTH_SHORT).show()
                                scope.launch {
                                    delay(1000)
                                    onBack()
                                }
                            }
                        )
                    }
                }
            } else {
                // Search Results
                if (filteredCurrencies.isEmpty()) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(vaultText(VaultRes.string.display_no_currency_found_for, searchQuery), color = textColor.copy(alpha = 0.6f))
                            Text(vaultText(VaultRes.string.ui_try_searching_by_name_or_code), fontSize = 12.sp, color = textColor.copy(alpha = 0.4f))
                        }
                    }
                } else {
                    items(filteredCurrencies, key = { it.code }) { currency ->
                        CurrencyRow(
                            currency = currency,
                            isSelected = selectedCurrency.code == currency.code,
                            accentColor = currentAccent,
                            onClick = {
                                viewModel.setCurrency(currency)
                                Toast.makeText(context, context.getString(VaultRes.string.extra_currency_changed_to_1_s, currency.symbol), Toast.LENGTH_SHORT).show()
                                scope.launch {
                                    delay(1000)
                                    onBack()
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CurrencyRow(
    currency: Currency,
    isSelected: Boolean,
    accentColor: Color,
    onClick: () -> Unit
) {
    val textColor = MaterialTheme.colorScheme.onSurface
    
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) accentColor.copy(alpha = 0.1f) else textColor.copy(alpha = 0.05f)
        ),
        border = if (isSelected) BorderStroke(1.dp, accentColor) else null
    ) {
        Row(
            modifier = Modifier.padding(16.dp).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Flag
            Text(
                text = currency.flag,
                fontSize = 24.sp,
                modifier = Modifier.size(36.dp)
            )
            
            Spacer(modifier = Modifier.width(16.dp))
            
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = currency.name,
                    color = textColor,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = currency.code,
                    color = textColor.copy(alpha = 0.5f),
                    style = MaterialTheme.typography.bodySmall
                )
            }
            
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = currency.symbol,
                    color = textColor,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                if (isSelected) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        Icons.Default.CheckCircle,
                        contentDescription = vaultText(VaultRes.string.ui_selected),
                        tint = accentColor,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    }
}
