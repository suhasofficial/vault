package com.suhasofficially.vault.ui

import com.suhasofficially.vault.ui.theme.*

import android.graphics.Typeface
import android.view.ViewGroup
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.toColorInt
import com.github.mikephil.charting.animation.Easing
import com.github.mikephil.charting.charts.BarChart
import com.github.mikephil.charting.charts.LineChart
import com.github.mikephil.charting.charts.PieChart
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.*
import com.github.mikephil.charting.formatter.ValueFormatter
import com.github.mikephil.charting.formatter.PercentFormatter
import com.suhasofficially.vault.R
import com.suhasofficially.vault.data.model.*
import com.suhasofficially.vault.ui.formatCurrency
import com.suhasofficially.vault.ui.VaultDateUtils
import com.suhasofficially.vault.ui.theme.RedBalance
import com.suhasofficially.vault.viewmodel.MainViewModel
import java.text.SimpleDateFormat
import java.util.*

val CategoryPalette = listOf(
    Color(0xFFC6FF00), // Lime
    Color(0xFF18FFFF), // Cyan
    Color(0xFFFF4081), // Pink
    Color(0xFF7C4DFF), // Deep Purple
    Color(0xFF00E676), // Green
    Color(0xFFFFAB40), // Orange
    Color(0xFF448AFF), // Blue
    Color(0xFFFF5252), // Red
    Color(0xFFE040FB), // Purple
    Color(0xFF00B0FF), // Light Blue
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val transactions by viewModel.transactions.collectAsState(initial = emptyList())
    val categories by viewModel.categories.collectAsState(initial = emptyList())
    val accounts by viewModel.accounts.collectAsState(initial = emptyList())
    val debts by viewModel.debts.collectAsState(initial = emptyList())
    val loans by viewModel.loans.collectAsState(initial = emptyList())
    val savingsGoals by viewModel.savingsGoals.collectAsState(initial = emptyList())
    val currencySymbol by viewModel.currencySymbol.collectAsState(initial = "₹")
    val isBalanceVisible by viewModel.isBalanceVisible.collectAsState(initial = true)
    
    var selectedType by remember { mutableStateOf("expense") }
    var selectedPeriod by remember { mutableStateOf("Month") } // Day, Week, Month, Year
    val calendar = remember { Calendar.getInstance() }
    var currentOffset by remember { mutableIntStateOf(0) }

    val isDarkMode by viewModel.isDarkMode.collectAsState()
    
    val textColor = MaterialTheme.colorScheme.onSurface
    
    // Theme-based colors - Fix: Use primary color from theme which already handles darkening for Light Mode
    val currentAccent = MaterialTheme.colorScheme.primary

    val filteredTransactions = remember(transactions, selectedType, selectedPeriod, currentOffset) {
        val cal = Calendar.getInstance()
        when (selectedPeriod) {
            "Day" -> cal.add(Calendar.DAY_OF_YEAR, currentOffset)
            "Week" -> cal.add(Calendar.WEEK_OF_YEAR, currentOffset)
            "Month" -> cal.add(Calendar.MONTH, currentOffset)
            "Year" -> cal.add(Calendar.YEAR, currentOffset)
        }
        
        val startOfPeriod = getStartOfPeriod(cal, selectedPeriod)
        val endOfPeriod = getEndOfPeriod(cal, selectedPeriod)

        transactions.filter { tx ->
            val txDate = tx.date.toLongOrNull() ?: 0L
            tx.type == selectedType && txDate in startOfPeriod..endOfPeriod
        }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        stringResource(R.string.stats_appbar_title).uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = currentAccent,
                        letterSpacing = 2.sp
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.common_back), tint = textColor)
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = Color.Transparent),
                windowInsets = WindowInsets(top = 0.dp)
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .padding(paddingValues)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            // Type Selector (Expense / Income / Transfer)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .background(if (isDarkMode) Color.White.copy(alpha = 0.05f) else Color(0xFFF0F0F0), RoundedCornerShape(12.dp))
                    .padding(4.dp)
            ) {
                listOf("expense" to "Expense", "income" to "Income", "transfer" to "Transfer").forEach { (type, label) ->
                    val isSelected = selectedType == type
                    val categoryColor = when (type) {
                        "expense" -> if (isDarkMode) RedBalance else LightExpense
                        "income" -> currentAccent
                        else -> if (isDarkMode) Color(0xFF18FFFF) else LightTransfer
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (isSelected) categoryColor.copy(alpha = 0.15f) 
                                else Color.Transparent
                            )
                            .clickable { selectedType = type },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = if (isSelected) categoryColor 
                                    else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }

            // Period Selector
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { currentOffset-- }) {
                    Icon(Icons.Default.ChevronLeft, contentDescription = "Prev", tint = textColor)
                }
                
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.CalendarMonth, 
                        contentDescription = null, 
                        modifier = Modifier.size(16.dp), 
                        tint = textColor.copy(alpha = 0.6f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = getPeriodLabel(selectedPeriod, currentOffset),
                        style = MaterialTheme.typography.titleMedium,
                        color = textColor,
                        fontWeight = FontWeight.Bold
                    )
                }

                IconButton(onClick = { currentOffset++ }) {
                    Icon(Icons.Default.ChevronRight, contentDescription = "Next", tint = textColor)
                }
            }

            // Tabs for Period Length
            val selectedTabIndex = listOf("Day", "Week", "Month", "Year").indexOf(selectedPeriod)
            val indicatorColor = when (selectedType) {
                "expense" -> if (isDarkMode) RedBalance else LightExpense
                "income" -> currentAccent
                else -> if (isDarkMode) Color(0xFF18FFFF) else LightTransfer
            }

            ScrollableTabRow(
                selectedTabIndex = selectedTabIndex,
                containerColor = Color.Transparent,
                contentColor = textColor,
                edgePadding = 16.dp,
                divider = {},
                indicator = { tabPositions ->
                    TabRowDefaults.SecondaryIndicator(
                        modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTabIndex]),
                        color = indicatorColor
                    )
                }
            ) {
                listOf("Day", "Week", "Month", "Year").forEach { period ->
                    val isSelected = selectedPeriod == period
                    Tab(
                        selected = isSelected,
                        onClick = { 
                            selectedPeriod = period
                            currentOffset = 0
                        },
                        text = { 
                            Text(
                                text = period,
                                color = if (isSelected) indicatorColor else textColor.copy(alpha = 0.6f)
                            ) 
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (filteredTransactions.isEmpty()) {
                Box(modifier = Modifier.fillMaxWidth().height(300.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("No data available for this period", color = textColor.copy(alpha = 0.4f))
                    }
                }
            } else {
                // Total Summary Card
                val totalAmount = filteredTransactions.sumOf { it.amount }
                SummaryCard(totalAmount, selectedType, currencySymbol, isBalanceVisible, isDarkMode, currentAccent)

                Spacer(modifier = Modifier.height(24.dp))

                // Pie Chart for Categories
                CategoryDistributionCard(filteredTransactions, categories, currencySymbol, isBalanceVisible, isDarkMode, currentAccent)

                Spacer(modifier = Modifier.height(24.dp))

                // Trend Chart (Line/Bar)
                TrendChartCard(filteredTransactions, selectedPeriod, selectedType, isDarkMode, currentAccent)

                Spacer(modifier = Modifier.height(24.dp))

                // List of Transactions in this period
                Text(
                    "Details",
                    modifier = Modifier.padding(horizontal = 16.dp),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = currentAccent
                )
                
                val groupedTransactions = remember(filteredTransactions) {
                    filteredTransactions
                        .sortedByDescending { it.date.toLongOrNull() ?: 0L }
                        .groupBy { VaultDateUtils.formatDateHeader(it.date) }
                }

                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    groupedTransactions.forEach { (date, txList) ->
                        DateGroupHeader(
                            dateLabel = date,
                            dailyIncome = 0.0, // Don't mention income/expense as requested
                            dailyExpense = 0.0,
                            currencySymbol = currencySymbol,
                            isDarkMode = isDarkMode
                        )
                        
                        txList.forEach { transaction ->
                            val category = categories.find { it.name == transaction.category }
                            val account = accounts.find { it.id == transaction.accountId }
                            val debt = debts.find { it.id == transaction.debtId }
                            val loan = loans.find { it.id == transaction.loanId }
                            val goal = savingsGoals.find { it.id == transaction.linkedGoalId }
                            
                            TransactionListItem(
                                transaction = transaction,
                                category = category,
                                accountName = account?.name ?: "Unknown",
                                currencySymbol = currencySymbol,
                                isDarkMode = isDarkMode,
                                isBalanceVisible = isBalanceVisible,
                                debt = debt,
                                loan = loan,
                                goal = goal,
                                accentColor = currentAccent,
                                onClick = { /* Detail dialog could go here */ }
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
            }
            
            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

@Composable
fun SummaryCard(amount: Double, type: String, currency: String, isVisible: Boolean, isDarkMode: Boolean, accentColor: Color) {
    val color = when (type) {
        "expense" -> if (isDarkMode) RedBalance else LightExpense
        "income" -> accentColor
        else -> if (isDarkMode) Color(0xFF18FFFF) else LightTransfer
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(24.dp)
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                "Total ${type.replaceFirstChar { it.uppercase() }}",
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = formatCurrency(amount, currency, isVisible = isVisible),
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.ExtraBold,
                color = color
            )
        }
    }
}

@Composable
fun CategoryDistributionCard(
    transactions: List<VaultTransaction>,
    categories: List<Category>,
    currencySymbol: String,
    isVisible: Boolean,
    isDarkMode: Boolean,
    accentColor: Color
) {
    val categoryTotals = transactions.groupBy { it.category }
        .mapValues { it.value.sumOf { tx -> tx.amount } }
        .toList()
        .sortedByDescending { it.second }

    val textColor = MaterialTheme.colorScheme.onSurface

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(24.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 24.dp)) {
            Text("Category Distribution", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = textColor, modifier = Modifier.padding(horizontal = 12.dp))
            Spacer(modifier = Modifier.height(24.dp))

            // Pie Chart - Increased height to 450.dp for a bigger chart
            Box(modifier = Modifier.fillMaxWidth().height(450.dp)) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { context ->
                        PieChart(context).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            description.isEnabled = false
                            isDrawHoleEnabled = true
                            setHoleColor(android.graphics.Color.TRANSPARENT)
                            setTransparentCircleColor(android.graphics.Color.TRANSPARENT)
                            setTransparentCircleAlpha(0)
                            holeRadius = 75f // Keeps the ring thin as requested before
                            legend.isEnabled = false
                            setUsePercentValues(true)
                            // Reduced horizontal offsets slightly to let the chart grow bigger
                            setExtraOffsets(50f, 20f, 50f, 20f)
                            animateY(1000, Easing.EaseInOutQuad)
                        }
                    },
                    update = { pieChart ->
                        val entries = categoryTotals.map { PieEntry(it.second.toFloat(), it.first) }
                        val dataSet = PieDataSet(entries, "").apply {
                            val colors = categoryTotals.mapIndexed { index, (catName, _) ->
                                try {
                                    val cat = categories.find { it.name == catName }
                                    val colorHex = when {
                                        catName.equals("Transfer", ignoreCase = true) -> "#18FFFF"
                                        catName.equals("Loan", ignoreCase = true) -> "#00E5FF"
                                        catName.equals("Savings", ignoreCase = true) -> "#7C4DFF"
                                        else -> cat?.color
                                    }
                                    if (colorHex != null && colorHex != "#757575") {
                                        android.graphics.Color.parseColor(colorHex)
                                    } else {
                                        CategoryPalette[index % CategoryPalette.size].toArgb()
                                    }
                                } catch (e: Exception) {
                                    CategoryPalette[index % CategoryPalette.size].toArgb()
                                }
                            }
                            setColors(colors)
                            
                            // External labels settings
                            xValuePosition = PieDataSet.ValuePosition.OUTSIDE_SLICE
                            yValuePosition = PieDataSet.ValuePosition.OUTSIDE_SLICE
                            valueLinePart1OffsetPercentage = 80f
                            valueLinePart1Length = 0.4f
                            valueLinePart2Length = 0.5f
                            valueLineColor = if (isDarkMode) android.graphics.Color.GRAY else android.graphics.Color.LTGRAY
                            
                            valueTextSize = 10f
                            valueTextColor = if (isDarkMode) android.graphics.Color.WHITE else android.graphics.Color.BLACK
                            
                            setDrawValues(true)
                        }
                        
                        pieChart.setEntryLabelColor(if (isDarkMode) android.graphics.Color.WHITE else android.graphics.Color.BLACK)
                        pieChart.setEntryLabelTextSize(10f)
                        
                        val pieData = PieData(dataSet)
                        pieData.setValueFormatter(PercentFormatter(pieChart))
                        pieChart.data = pieData
                        pieChart.invalidate()
                    }
                )
            }

            Spacer(modifier = Modifier.height(24.dp))
            
            // Legend
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                categoryTotals.forEachIndexed { index, (catName, amount) ->
                    val cat = categories.find { it.name == catName }
                    val colorHex = when {
                        catName.equals("Transfer", ignoreCase = true) -> "#18FFFF"
                        catName.equals("Loan", ignoreCase = true) -> "#00E5FF"
                        catName.equals("Savings", ignoreCase = true) -> "#7C4DFF"
                        else -> cat?.color
                    }
                    
                    val color = try { 
                        if (colorHex != null && colorHex != "#757575") {
                            Color(colorHex.toColorInt())
                        } else {
                            CategoryPalette[index % CategoryPalette.size]
                        }
                    } catch(e: Exception) { 
                        CategoryPalette[index % CategoryPalette.size] 
                    }
                    
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val iconId = when {
                                catName.equals("Transfer", ignoreCase = true) -> "transfer"
                                catName.equals("Loan", ignoreCase = true) -> "bank"
                                catName.equals("Savings", ignoreCase = true) -> "savings"
                                else -> cat?.icon ?: "miscellaneous"
                            }

                            CategoryIcon(
                                iconId = iconId,
                                categoryColor = colorHex,
                                size = 48.dp, // Larger icons as per design
                                backgroundColors = color.copy(alpha = 0.2f)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(catName, color = textColor, style = MaterialTheme.typography.bodyMedium)
                        }
                        Text(
                            text = formatCurrency(amount, currencySymbol, isVisible = isVisible),
                            color = textColor,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TrendChartCard(
    transactions: List<VaultTransaction>,
    period: String,
    type: String,
    isDarkMode: Boolean,
    accentColor: Color
) {
    val textColor = MaterialTheme.colorScheme.onSurface
    val primaryColor = when (type) {
        "expense" -> if (isDarkMode) RedBalance else LightExpense
        "income" -> accentColor
        else -> if (isDarkMode) Color(0xFF18FFFF) else LightTransfer
    }
    val chartTextColor = textColor.toArgb()

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(24.dp)
    ) {
        Column(modifier = Modifier.padding(24.dp)) {
            Text("${type.replaceFirstChar { it.uppercase() }} Trend", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = textColor)
            Spacer(modifier = Modifier.height(24.dp))

            Box(modifier = Modifier.fillMaxWidth().height(200.dp)) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { context ->
                        BarChart(context).apply {
                            description.isEnabled = false
                            legend.isEnabled = false
                            setTouchEnabled(true)
                            setPinchZoom(false)
                            setDrawGridBackground(false)
                            setDrawBarShadow(false)
                            setDrawValueAboveBar(true)
                            setPinchZoom(false)
                            setDoubleTapToZoomEnabled(false)
                            
                            xAxis.apply {
                                position = XAxis.XAxisPosition.BOTTOM
                                setDrawGridLines(false)
                                setTextColor(chartTextColor)
                                granularity = 1f
                            }
                            
                            axisLeft.apply {
                                setDrawGridLines(true)
                                gridColor = if (isDarkMode) 0x1AFFFFFF else 0x1A000000
                                setTextColor(chartTextColor)
                                axisMinimum = 0f
                            }
                            
                            axisRight.isEnabled = false
                            animateY(1000)
                        }
                    },
                    update = { chart ->
                        val entries = mutableListOf<BarEntry>()
                        val labels = mutableListOf<String>()
                        
                        // Grouping logic based on period
                        val sdf = SimpleDateFormat("dd MMM", Locale.getDefault())
                        val grouped = transactions.groupBy { tx ->
                            val cal = Calendar.getInstance()
                            cal.timeInMillis = tx.date.toLongOrNull() ?: 0L
                            when (period) {
                                "Day" -> SimpleDateFormat("HH:00", Locale.getDefault()).format(cal.time)
                                "Week" -> SimpleDateFormat("EEE", Locale.getDefault()).format(cal.time)
                                "Month" -> SimpleDateFormat("dd", Locale.getDefault()).format(cal.time)
                                "Year" -> SimpleDateFormat("MMM", Locale.getDefault()).format(cal.time)
                                else -> sdf.format(cal.time)
                            }
                        }

                        // This is a simplified sort/map for the chart data
                        var i = 0f
                        grouped.toSortedMap().forEach { (label, txs) ->
                            entries.add(BarEntry(i, txs.sumOf { it.amount }.toFloat()))
                            labels.add(label)
                            i++
                        }

                        val dataSet = BarDataSet(entries, "").apply {
                            setColor(primaryColor.toArgb())
                            setDrawValues(false)
                        }
                        
                        chart.xAxis.valueFormatter = object : ValueFormatter() {
                            override fun getFormattedValue(value: Float): String {
                                return if (value.toInt() in labels.indices) labels[value.toInt()] else ""
                            }
                        }
                        
                        chart.data = BarData(dataSet)
                        chart.invalidate()
                    }
                )
            }
        }
    }
}

// Utility functions for dates
fun getStartOfPeriod(cal: Calendar, period: String): Long {
    val temp = cal.clone() as Calendar
    when (period) {
        "Day" -> {
            temp.set(Calendar.HOUR_OF_DAY, 0)
            temp.set(Calendar.MINUTE, 0)
            temp.set(Calendar.SECOND, 0)
            temp.set(Calendar.MILLISECOND, 0)
        }
        "Week" -> {
            temp.set(Calendar.DAY_OF_WEEK, temp.firstDayOfWeek)
            temp.set(Calendar.HOUR_OF_DAY, 0)
            temp.set(Calendar.MINUTE, 0)
            temp.set(Calendar.SECOND, 0)
        }
        "Month" -> {
            temp.set(Calendar.DAY_OF_MONTH, 1)
            temp.set(Calendar.HOUR_OF_DAY, 0)
            temp.set(Calendar.MINUTE, 0)
            temp.set(Calendar.SECOND, 0)
        }
        "Year" -> {
            temp.set(Calendar.DAY_OF_YEAR, 1)
            temp.set(Calendar.HOUR_OF_DAY, 0)
            temp.set(Calendar.MINUTE, 0)
            temp.set(Calendar.SECOND, 0)
        }
    }
    return temp.timeInMillis
}

fun getEndOfPeriod(cal: Calendar, period: String): Long {
    val temp = cal.clone() as Calendar
    when (period) {
        "Day" -> {
            temp.set(Calendar.HOUR_OF_DAY, 23)
            temp.set(Calendar.MINUTE, 59)
            temp.set(Calendar.SECOND, 59)
        }
        "Week" -> {
            temp.set(Calendar.DAY_OF_WEEK, temp.firstDayOfWeek)
            temp.add(Calendar.DAY_OF_WEEK, 6)
            temp.set(Calendar.HOUR_OF_DAY, 23)
            temp.set(Calendar.MINUTE, 59)
            temp.set(Calendar.SECOND, 59)
        }
        "Month" -> {
            temp.set(Calendar.DAY_OF_MONTH, temp.getActualMaximum(Calendar.DAY_OF_MONTH))
            temp.set(Calendar.HOUR_OF_DAY, 23)
            temp.set(Calendar.MINUTE, 59)
            temp.set(Calendar.SECOND, 59)
        }
        "Year" -> {
            temp.set(Calendar.DAY_OF_YEAR, temp.getActualMaximum(Calendar.YEAR))
            temp.set(Calendar.HOUR_OF_DAY, 23)
            temp.set(Calendar.MINUTE, 59)
            temp.set(Calendar.SECOND, 59)
        }
    }
    return temp.timeInMillis
}

fun getPeriodLabel(period: String, offset: Int): String {
    val cal = Calendar.getInstance()
    when (period) {
        "Day" -> {
            cal.add(Calendar.DAY_OF_YEAR, offset)
            return SimpleDateFormat("dd MMM, yyyy", Locale.getDefault()).format(cal.time)
        }
        "Week" -> {
            cal.add(Calendar.WEEK_OF_YEAR, offset)
            val start = cal.clone() as Calendar
            start.set(Calendar.DAY_OF_WEEK, start.firstDayOfWeek)
            val end = start.clone() as Calendar
            end.add(Calendar.DAY_OF_WEEK, 6)
            return "${SimpleDateFormat("dd MMM", Locale.getDefault()).format(start.time)} - ${SimpleDateFormat("dd MMM", Locale.getDefault()).format(end.time)}"
        }
        "Month" -> {
            cal.add(Calendar.MONTH, offset)
            return SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(cal.time)
        }
        "Year" -> {
            cal.add(Calendar.YEAR, offset)
            return SimpleDateFormat("yyyy", Locale.getDefault()).format(cal.time)
        }
    }
    return ""
}
