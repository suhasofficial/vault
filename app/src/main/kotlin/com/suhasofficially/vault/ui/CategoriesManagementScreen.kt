package com.suhasofficially.vault.ui

import com.suhasofficially.vault.R as VaultRes
import androidx.compose.ui.res.stringResource as vaultText
import androidx.activity.compose.BackHandler
import com.suhasofficially.vault.data.CategoryChange
import com.suhasofficially.vault.ui.theme.FloatingAction
import com.suhasofficially.vault.ui.theme.FloatingForm
import androidx.compose.ui.platform.testTag
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.toColorInt
import com.suhasofficially.vault.data.model.Category
import com.suhasofficially.vault.ui.theme.CategoryIcon
import com.suhasofficially.vault.ui.theme.IconMapper
import com.suhasofficially.vault.ui.theme.IconOption
import com.suhasofficially.vault.ui.theme.IconPickerBottomSheet
import com.suhasofficially.vault.ui.theme.RedBalance
import com.suhasofficially.vault.viewmodel.MainViewModel
import kotlinx.coroutines.launch
import java.util.Locale

private const val MAX_CATEGORY_NAME_LENGTH = 24
private const val ICONS_PER_PAGE = 12
private const val ICON_GRID_COLUMNS = 4

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoriesManagementScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val categories by viewModel.categories.collectAsState(initial = emptyList())
    val accentColor by viewModel.accentColor.collectAsState()
    val textColor = MaterialTheme.colorScheme.onSurface
    val currentAccent = MaterialTheme.colorScheme.primary
    val isDarkTheme = MaterialTheme.colorScheme.background.luminance() < 0.5f

    var selectedTab by remember { mutableStateOf("Income") }
    var showEditor by remember { mutableStateOf(false) }
    var categoryToEdit by remember { mutableStateOf<Category?>(null) }

    val filteredCategories = remember(categories, selectedTab) {
        when (selectedTab) {
            "Income" -> categories.filter { it.type.equals("income", ignoreCase = true) }
            "Expense" -> categories.filter { it.type.equals("expense", ignoreCase = true) }
            else -> categories
        }
    }

    val writer = rememberFormWriter()
    var pending by remember { mutableStateOf<CategoryChange?>(null) }

    fun closeEditor(saved: Category? = null) {
        if (saved != null) selectedTab = if (saved.type.equals("income", true)) "Income" else "Expense"
        showEditor = false
        categoryToEdit = null
        pending = null
    }

    fun request(before: Category, after: Category?) {
        writer.submit({ viewModel.reviewCategory(before, after) }) { change ->
            if (after != null && before.name == after.name && before.type == after.type &&
                change.blocked == null && change.merge == null) {
                writer.submit({ viewModel.applyCategory(change) }) { closeEditor(after) }
            } else pending = change
        }
    }

    pending?.let { change ->
        CategoryConfirmation(change, writer.busy, onCancel = { pending = null }) {
            pending = null
            writer.submit({ viewModel.applyCategory(change) }) { closeEditor(change.after) }
        }
    }

    if (showEditor) {
        BackHandler { if (!writer.busy) closeEditor() }
        AddEditCategoryScreen(
            category = categoryToEdit,
            initialType = categoryToEdit?.type?.lowercase()
                ?: if (selectedTab == "Income") "income" else "expense",
            accentColor = currentAccent,
            saving = writer.busy,
            onDismiss = { if (!writer.busy) closeEditor() },
            onSave = { saved ->
                val original = categoryToEdit
                if (original == null) {
                    writer.submit({ viewModel.createCategory(saved) }) { closeEditor(saved) }
                } else request(original, saved)
            }
        )
        return
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column(modifier = Modifier.background(Color.Transparent)) {
                TopAppBar(
                    title = { Text(vaultText(VaultRes.string.ui_categories), color = textColor, fontWeight = FontWeight.SemiBold) },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = vaultText(VaultRes.string.ui_back),
                                tint = textColor
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
                )

                // Top Pill Segmented Filter Bar (Income first, then Expense)
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (isDarkTheme) Color(0xFF2A292F) else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, if (isDarkTheme) Color.White.copy(alpha = 0.08f) else MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf("Income", "Expense").forEach { tab ->
                            val isSelected = selectedTab == tab
                            val pillColor by animateColorAsState(
                                targetValue = if (isSelected) currentAccent else Color.Transparent,
                                label = vaultText(VaultRes.string.ui_cattabpill)
                            )
                            val labelColor = if (isSelected) {
                                if (currentAccent.luminance() > 0.5f) Color.Black else Color.White
                            } else {
                                textColor.copy(alpha = 0.55f)
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(50))
                                    .background(pillColor)
                                    .clickable { selectedTab = tab }
                                    .padding(vertical = 11.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (tab == "Income") vaultText(VaultRes.string.screen_income) else vaultText(VaultRes.string.screen_expense),
                                    color = labelColor,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    categoryToEdit = null
                    showEditor = true
                },
                containerColor = currentAccent,
                contentColor = if (currentAccent.luminance() > 0.5f) Color.Black else Color.White,
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = vaultText(VaultRes.string.ui_add_category))
            }
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .padding(paddingValues)
                .fillMaxSize().elasticScroll(),
            contentPadding = PaddingValues(top = 4.dp, bottom = 96.dp)
        ) {
            items(filteredCategories, key = { it.id }) { category ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable {
                            categoryToEdit = category
                            showEditor = true
                        },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = if (isDarkTheme) Color(0xFF2A292F) else MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, if (isDarkTheme) Color.White.copy(alpha = 0.08f) else MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .padding(16.dp)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            val iconColor = try {
                                Color(category.color.toColorInt())
                            } catch (_: Exception) {
                                accentColor
                            }
                            CategoryIcon(
                                iconId = category.icon,
                                size = 40.dp,
                                backgroundColors = iconColor.copy(alpha = 0.2f),
                                categoryColor = category.color
                            )
                            Spacer(modifier = Modifier.width(16.dp))
                            Column {
                                Text(
                                    text = com.suhasofficially.vault.ui.theme.localCategoryName(category),
                                    color = textColor,
                                    style = MaterialTheme.typography.bodyLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (category.type == "income") vaultText(VaultRes.string.screen_income) else vaultText(VaultRes.string.screen_expense),
                                    color = textColor.copy(alpha = 0.45f),
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                        Row {
                            IconButton(
                                onClick = {
                                    categoryToEdit = category
                                    showEditor = true
                                }
                            ) {
                                Icon(
                                    Icons.Default.Edit,
                                    contentDescription = vaultText(VaultRes.string.display_edit, category.name),
                                    tint = textColor.copy(alpha = 0.55f)
                                )
                            }
                            IconButton(enabled = !writer.busy, onClick = { request(category, null) }) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = vaultText(VaultRes.string.display_delete, category.name),
                                    tint = RedBalance.copy(alpha = 0.75f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AddEditCategoryScreen(
    category: Category? = null,
    initialType: String = "income",
    fixedType: Boolean = false,
    saving: Boolean = false,
    accentColor: Color,
    onDismiss: () -> Unit,
    onSave: (Category) -> Unit
) {
    val bgColor = MaterialTheme.colorScheme.background
    val textColor = MaterialTheme.colorScheme.onSurface
    val isDarkTheme = bgColor.luminance() < 0.5f
    val cardColor = if (isDarkTheme) Color(0xFF2A292F) else MaterialTheme.colorScheme.surface
    val subtleSurface = if (isDarkTheme) Color.White.copy(alpha = 0.06f) else Color(0xFFF3F4F6)
    val cardBorderColor = if (isDarkTheme) Color.White.copy(alpha = 0.08f) else MaterialTheme.colorScheme.outline

    val defaultHex = remember(accentColor) {
        val hex = String.format(Locale.US, "#%06X", 0xFFFFFF and accentColor.toArgb())
        IconMapper.categoryColorPalette.find { it.hex.equals(hex, ignoreCase = true) }?.hex ?: "#C6FF00"
    }

    var selectedType by rememberSaveable(category?.id) { mutableStateOf(category?.type?.lowercase() ?: initialType) }
    var name by rememberSaveable(category?.id) { mutableStateOf(category?.name?.take(MAX_CATEGORY_NAME_LENGTH) ?: "") }
    var selectedColor by rememberSaveable(category?.id) { mutableStateOf(category?.color ?: defaultHex) }
    var selectedIcon by rememberSaveable(category?.id) {
        mutableStateOf(
            category?.icon ?: if ((category?.type ?: initialType) == "income") "salary" else "coffee"
        )
    }
    var showAllIconsSheet by remember { mutableStateOf(false) }
    var isNameFocused by remember { mutableStateOf(false) }

    val iconPages = remember { IconMapper.mostUsedCategoryIcons.chunked(ICONS_PER_PAGE) }
    val initialPage = remember(category) {
        val idx = IconMapper.mostUsedCategoryIcons.indexOfFirst { it.id == selectedIcon }
        if (idx >= 0) (idx / ICONS_PER_PAGE).coerceIn(0, (iconPages.size - 1).coerceAtLeast(0)) else 0
    }
    val pagerState = rememberPagerState(initialPage = initialPage, pageCount = { iconPages.size.coerceAtLeast(1) })
    val coroutineScope = rememberCoroutineScope()

    val parsedSelectedColor = remember(selectedColor, accentColor) {
        try {
            Color(selectedColor.toColorInt())
        } catch (_: Exception) {
            accentColor
        }
    }

    val readableSelectedColor = if (!isDarkTheme && parsedSelectedColor.luminance() > 0.68f) {
        Color(0xFF4B5563)
    } else {
        parsedSelectedColor
    }

    Scaffold(
        containerColor = bgColor,
        topBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = vaultText(VaultRes.string.ui_back),
                        tint = textColor,
                        modifier = Modifier.size(26.dp)
                    )
                }

                Text(
                    text = if (category == null) vaultText(VaultRes.string.screen_add_category) else vaultText(VaultRes.string.screen_edit_category),
                    color = textColor,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.Center)
                )

                Surface(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(50),
                    color = cardColor,
                    border = BorderStroke(1.dp, cardBorderColor),
                    modifier = Modifier.align(Alignment.CenterEnd)
                ) {
                    Text(
                        text = vaultText(VaultRes.string.ui_close),
                        color = textColor.copy(alpha = 0.85f),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                    )
                }
            }
        }
    ) { paddingValues ->
        FloatingForm(
            Modifier.padding(paddingValues).consumeWindowInsets(paddingValues),
            horizontal = 16.dp, spacing = 16.dp, action = {
            val canSave = !saving && name.trim().isNotEmpty()
            FloatingAction(
                onClick = {
                    val trimmedName = name.trim()
                    if (trimmedName.isNotEmpty()) {
                        onSave(
                            Category(
                                id = category?.id ?: java.util.UUID.randomUUID().toString(),
                                name = trimmedName,
                                icon = selectedIcon,
                                type = selectedType,
                                color = selectedColor
                            )
                        )
                    }
                },
                enabled = canSave,
                modifier = Modifier
                    .widthIn(min = 208.dp)
                    .heightIn(min = 56.dp).testTag("categorySave")
            ) {
                Text(
                    text = if (category == null) vaultText(VaultRes.string.screen_save_category) else vaultText(VaultRes.string.screen_update_category),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }) {
            // Segmented Income / Expense Pill Bar (Income first, then Expense)
            if (fixedType) Text(
                vaultText(if (initialType == "income") VaultRes.string.screen_income else VaultRes.string.screen_expense),
                color = accentColor, style = MaterialTheme.typography.titleSmall
            ) else Surface(
                shape = RoundedCornerShape(50),
                color = cardColor,
                border = BorderStroke(1.dp, cardBorderColor),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf("income" to vaultText(VaultRes.string.screen_income), "expense" to vaultText(VaultRes.string.screen_expense)).forEach { (typeKey, label) ->
                        val isSelected = selectedType == typeKey
                        val pillColor by animateColorAsState(
                            targetValue = if (isSelected) accentColor else Color.Transparent,
                            label = vaultText(VaultRes.string.ui_typetabpill)
                        )
                        val labelColor = if (isSelected) {
                            if (accentColor.luminance() > 0.5f) Color.Black else Color.White
                        } else {
                            textColor.copy(alpha = 0.55f)
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(50))
                                .background(pillColor)
                                .clickable { selectedType = typeKey }
                                .padding(vertical = 11.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                color = labelColor,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            // Main Editor Card
            val typeTitle = if (selectedType == "income") vaultText(VaultRes.string.screen_income) else vaultText(VaultRes.string.screen_expense)
            val cardHeading = if (category == null) vaultText(VaultRes.string.screen_add_category_alt, typeTitle) else vaultText(VaultRes.string.screen_edit_category_alt, typeTitle)

            Surface(
                shape = RoundedCornerShape(24.dp),
                color = cardColor,
                border = BorderStroke(1.dp, cardBorderColor),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    // Header + char count
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = cardHeading,
                            color = textColor,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = vaultText(VaultRes.string.screen_, name.length, MAX_CATEGORY_NAME_LENGTH),
                            color = textColor.copy(alpha = 0.45f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    // Live icon preview + Category name field
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(parsedSelectedColor.copy(alpha = 0.18f))
                                .border(
                                    width = 1.dp,
                                    color = readableSelectedColor.copy(alpha = 0.6f),
                                    shape = RoundedCornerShape(14.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = IconMapper.getIconById(selectedIcon),
                                contentDescription = null,
                                tint = readableSelectedColor,
                                modifier = Modifier.size(24.dp)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(subtleSurface)
                                .border(
                                    width = 1.dp,
                                    color = if (isNameFocused) accentColor else cardBorderColor,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .padding(horizontal = 14.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (name.isEmpty()) {
                                Text(
                                    text = if (selectedType == "expense") {
                                        vaultText(VaultRes.string.extra_category_name_e_g_coffee_gym)
                                    } else {
                                        vaultText(VaultRes.string.extra_category_name_e_g_salary_bonus)
                                    },
                                    color = textColor.copy(alpha = 0.4f),
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BasicTextField(
                                value = name,
                                onValueChange = { input ->
                                    if (input.length <= MAX_CATEGORY_NAME_LENGTH) {
                                        name = input
                                    }
                                },
                                singleLine = true,
                                textStyle = TextStyle(
                                    color = textColor,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                cursorBrush = SolidColor(accentColor),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("categoryName").onFocusChanged { isNameFocused = it.isFocused }
                            )
                        }
                    }

                    // COLOR Section
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = vaultText(VaultRes.string.ui_color),
                                color = textColor.copy(alpha = 0.55f),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.8.sp
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(parsedSelectedColor)
                                )
                                Text(
                                    text = IconMapper.getCategoryColorName(selectedColor),
                                    color = readableSelectedColor,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        val colorRows = IconMapper.categoryColorPalette.chunked(5)
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            colorRows.forEach { rowColors ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    rowColors.forEach { colorOption ->
                                        val swatchColor = remember(colorOption.hex) {
                                            Color(colorOption.hex.toColorInt())
                                        }
                                        val isSelected = selectedColor.equals(colorOption.hex, ignoreCase = true)
                                        val ringColor = if (isDarkTheme) {
                                            swatchColor
                                        } else if (swatchColor.luminance() > 0.7f) {
                                            Color.Black.copy(alpha = 0.65f)
                                        } else {
                                            swatchColor
                                        }
                                        val checkTint = if (swatchColor.luminance() > 0.55f) Color.Black else Color.White

                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(CircleShape)
                                                .then(
                                                    if (isSelected) {
                                                        Modifier.border(2.dp, ringColor, CircleShape)
                                                    } else {
                                                        Modifier
                                                    }
                                                )
                                                .clickable { selectedColor = colorOption.hex },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(if (isSelected) 30.dp else 36.dp)
                                                    .clip(CircleShape)
                                                    .background(swatchColor),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                if (isSelected) {
                                                    Icon(
                                                        imageVector = Icons.Default.Check,
                                                        contentDescription = colorOption.name,
                                                        tint = checkTint,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // SELECT ICON Section
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = vaultText(VaultRes.string.ui_select_icon),
                                color = textColor.copy(alpha = 0.55f),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.8.sp
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { showAllIconsSheet = true }
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Search,
                                        contentDescription = vaultText(VaultRes.string.ui_browse_all_icons),
                                        tint = accentColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = vaultText(VaultRes.string.ui_all),
                                        color = accentColor,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Text(
                                    text = vaultText(VaultRes.string.screen__alt, pagerState.currentPage + 1, iconPages.size),
                                    color = textColor.copy(alpha = 0.55f),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }

                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier.fillMaxWidth(),
                            pageSpacing = 12.dp
                        ) { pageIndex ->
                            val pageIcons = iconPages[pageIndex]
                            val rows = pageIcons.chunked(ICON_GRID_COLUMNS)
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rows.forEach { rowIcons ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        rowIcons.forEach { iconOption ->
                                            IconGridTile(
                                                iconOption = iconOption,
                                                isSelected = selectedIcon == iconOption.id,
                                                selectedTint = readableSelectedColor,
                                                selectedBgTint = parsedSelectedColor,
                                                textColor = textColor,
                                                unselectedBg = subtleSurface,
                                                unselectedBorder = cardBorderColor,
                                                onClick = { selectedIcon = iconOption.id },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        repeat(ICON_GRID_COLUMNS - rowIcons.size) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }

                        // Pager dots
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            repeat(iconPages.size) { index ->
                                val isCurrent = pagerState.currentPage == index
                                val dotWidth by animateDpAsState(
                                    targetValue = if (isCurrent) 20.dp else 6.dp,
                                    label = vaultText(VaultRes.string.ui_dotwidth)
                                )
                                Box(
                                    modifier = Modifier
                                        .padding(horizontal = 3.dp)
                                        .height(6.dp)
                                        .width(dotWidth)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(
                                            if (isCurrent) accentColor else textColor.copy(alpha = 0.2f)
                                        )
                                        .clickable {
                                            coroutineScope.launch {
                                                pagerState.animateScrollToPage(index)
                                            }
                                        }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAllIconsSheet) {
        IconPickerBottomSheet(
            currentIconId = selectedIcon,
            onIconSelected = { iconId ->
                selectedIcon = iconId
                val idx = IconMapper.mostUsedCategoryIcons.indexOfFirst { it.id == iconId }
                if (idx >= 0) {
                    coroutineScope.launch {
                        pagerState.animateScrollToPage(idx / ICONS_PER_PAGE)
                    }
                }
            },
            onDismiss = { showAllIconsSheet = false },
            accentColor = accentColor
        )
    }
}

@Composable
private fun IconGridTile(
    iconOption: IconOption,
    isSelected: Boolean,
    selectedTint: Color,
    selectedBgTint: Color,
    textColor: Color,
    unselectedBg: Color,
    unselectedBorder: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = if (isSelected) selectedBgTint.copy(alpha = 0.14f) else unselectedBg
    val borderColor = if (isSelected) selectedTint else unselectedBorder
    val borderWidth = if (isSelected) 1.5.dp else 1.dp
    val iconTint = if (isSelected) selectedTint else textColor.copy(alpha = 0.85f)
    val labelColor = if (isSelected) selectedTint else textColor.copy(alpha = 0.65f)

    Column(
        modifier = modifier
            .height(66.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .border(borderWidth, borderColor, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = iconOption.icon,
            contentDescription = vaultText(iconOption.name),
            tint = iconTint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = vaultText(iconOption.name),
            color = labelColor,
            fontSize = 11.sp,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
internal fun CategoryConfirmation(
    change: CategoryChange,
    busy: Boolean,
    onCancel: () -> Unit,
    onConfirm: () -> Unit
) {
    val target = change.merge ?: change.after
    AlertDialog(
        onDismissRequest = onCancel,
        title = {
            Text(when {
                target == null -> vaultText(VaultRes.string.category_remove, change.before.name)
                change.merge != null -> vaultText(VaultRes.string.category_merge, change.before.name, target.name)
                else -> vaultText(VaultRes.string.category_change, change.before.name, target.name)
            })
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(vaultText(VaultRes.string.category_impact, change.entries, change.budgets,
                    change.bills, change.rules, change.templates))
                val note = change.blocked ?: when {
                    change.merge != null -> VaultRes.string.category_merge_note
                    target != null -> VaultRes.string.category_move_note
                    else -> null
                }
                if (note != null) Text(vaultText(note))
            }
        },
        dismissButton = { TextButton(onClick = onCancel) { Text(vaultText(VaultRes.string.ui_cancel)) } },
        confirmButton = {
            if (change.blocked == null) {
                Button(onClick = onConfirm, enabled = !busy, modifier = Modifier.testTag("categoryConfirm")) {
                    Text(vaultText(when {
                        target == null -> VaultRes.string.ui_delete
                        change.merge != null -> VaultRes.string.category_merge_action
                        else -> VaultRes.string.ui_save
                    }))
                }
            }
        }
    )
}
