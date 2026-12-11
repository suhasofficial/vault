package com.suhasofficially.vault.ui

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Paid
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Weekend
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.suhasofficially.vault.data.model.VaultTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.NumberFormat
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale

data class StreakSummary(
    val currentStreak: Int,
    val longestStreak: Int,
    val totalLoggedDays: Int,
    val totalActiveDays: Int,
    val totalTransactions: Int,
    val activityByDate: Map<LocalDate, Int>,
    val noSpendDays: Set<LocalDate>,
    val gridStart: LocalDate
) {
    fun levelFor(date: LocalDate): Int {
        val count = activityByDate[date] ?: 0
        return when {
            count == 0 -> 0
            count == 1 -> 1
            count <= 3 -> 2
            count <= 6 -> 3
            else -> 4
        }
    }

    fun isNoSpendDay(date: LocalDate) = date in noSpendDays
}

fun transactionLocalDate(transaction: VaultTransaction): LocalDate? =
    transaction.date.toLongOrNull()?.let { millis ->
        runCatching {
            Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()
        }.getOrNull()
    }

fun calculateStreakSummary(
    transactions: List<VaultTransaction>,
    today: LocalDate = LocalDate.now(),
    noSpendDates: Set<LocalDate> = emptySet()
): StreakSummary {
    val activity = transactions.mapNotNull(::transactionLocalDate).groupingBy { it }.eachCount()
    val activeDates = activity.keys + noSpendDates
    var cursor = when {
        today in activeDates -> today
        today.minusDays(1) in activeDates -> today.minusDays(1)
        else -> null
    }
    var current = 0
    while (cursor != null && cursor in activeDates) {
        current++
        cursor = cursor.minusDays(1)
    }
    var longest = 0
    var run = 0
    var previous: LocalDate? = null
    activeDates.sorted().forEach { date ->
        run = if (previous?.plusDays(1) == date) run + 1 else 1
        longest = maxOf(longest, run)
        previous = date
    }
    val gridStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks(25)
    return StreakSummary(
        currentStreak = current,
        longestStreak = longest,
        totalLoggedDays = activity.size,
        totalActiveDays = activeDates.size,
        totalTransactions = transactions.size,
        activityByDate = activity,
        noSpendDays = noSpendDates,
        gridStart = gridStart
    )
}

// ---------------------------------------------------------------------------
// Achievements (Reddit-style trophy case)
// ---------------------------------------------------------------------------

private data class Achievement(
    val title: String,
    val description: String,
    val icon: ImageVector,
    val color: Color,
    val current: Int,
    val target: Int
) {
    val unlocked: Boolean get() = current >= target
    val progress: Float get() = (current.toFloat() / target.toFloat()).coerceIn(0f, 1f)
}

private fun buildAchievements(
    transactions: List<VaultTransaction>,
    summary: StreakSummary,
    noSpendDates: Set<LocalDate>,
    today: LocalDate
): List<Achievement> {
    val zone = ZoneId.systemDefault()
    val hours = transactions.mapNotNull { tx ->
        tx.date.toLongOrNull()?.let { runCatching { Instant.ofEpochMilli(it).atZone(zone).hour }.getOrNull() }
    }
    val activeDates = (summary.activityByDate.keys + noSpendDates).sorted()
    val total = summary.totalTransactions
    val incomeCount = transactions.count { it.type == "income" }
    val categoryCount = transactions.map { it.category.trim() }.filter { it.isNotEmpty() }.distinct().size
    val nightLogs = hours.count { it in 0..4 }
    val morningLogs = hours.count { it in 5..7 }
    val weekendDays = summary.activityByDate.keys.count {
        it.dayOfWeek == DayOfWeek.SATURDAY || it.dayOfWeek == DayOfWeek.SUNDAY
    }
    val firstDate = activeDates.firstOrNull()
    val ageDays = firstDate?.let { ChronoUnit.DAYS.between(it, today).toInt() } ?: 0
    val maxGap = activeDates.zipWithNext { a, b -> ChronoUnit.DAYS.between(a, b).toInt() }.maxOrNull() ?: 0
    val fullMonth = activeDates.groupBy { YearMonth.from(it) }
        .any { (month, days) -> days.size == month.lengthOfMonth() }
    val longest = summary.longestStreak
    val noSpendCount = noSpendDates.size

    val gold = Color(0xFFFFC247)
    val orange = Color(0xFFFF9D32)
    val flame = Color(0xFFFF7B35)
    val purple = Color(0xFFB88CFF)
    val blue = Color(0xFF5BA8FF)
    val teal = Color(0xFF3DDBB0)
    val pink = Color(0xFFFF6B9A)
    val lime = Color(0xFFC6FF00)

    return listOf(
        // Getting started
        Achievement("First Log", "Register a transaction", Icons.Default.CheckCircle, lime, total, 1),
        Achievement("Verified Logger", "Log 10 transactions", Icons.Default.Verified, blue, total, 10),
        Achievement("Regular", "Log 50 transactions", Icons.Default.Flag, teal, total, 50),
        Achievement("Centurion", "Log 100 transactions", Icons.Default.MilitaryTech, gold, total, 100),
        Achievement("Ledger Legend", "Log 500 transactions", Icons.Default.Diamond, purple, total, 500),

        // Streaks
        Achievement("3-Day Streak", "Keep the rhythm", Icons.Default.LocalFireDepartment, flame, longest, 3),
        Achievement("Week Keeper", "7 days in a row", Icons.Default.EmojiEvents, gold, longest, 7),
        Achievement("Fortnight Focus", "14 days in a row", Icons.Default.Bolt, orange, longest, 14),
        Achievement("Habit Builder", "30 days in a row", Icons.Default.Star, purple, longest, 30),
        Achievement("Unstoppable", "60 days in a row", Icons.Default.WorkspacePremium, pink, longest, 60),
        Achievement("Vault Legend", "100 days in a row", Icons.Default.Diamond, gold, longest, 100),
        Achievement(
            "Personal Best", "Match your longest streak",
            Icons.Default.Star, gold,
            if (longest >= 3 && summary.currentStreak == longest) 1 else 0, 1
        ),

        // No-spend
        Achievement("No-Spend Day", "Save a whole day", Icons.Default.Savings, orange, noSpendCount, 1),
        Achievement("Frugal Five", "5 no-spend days", Icons.Default.Savings, teal, noSpendCount, 5),
        Achievement("Penny Pincher", "20 no-spend days", Icons.Default.Paid, gold, noSpendCount, 20),

        // Reddit-style fun trophies
        Achievement("Well-Rounded", "Use 5 different categories", Icons.Default.Category, blue, categoryCount, 5),
        Achievement("Category Collector", "Use 10 different categories", Icons.Default.Category, purple, categoryCount, 10),
        Achievement("Money In", "Log your first income", Icons.Default.Paid, lime, incomeCount, 1),
        Achievement("Night Owl", "Log something between 12 and 5 AM", Icons.Default.NightsStay, purple, nightLogs, 1),
        Achievement("Early Bird", "Log something between 5 and 8 AM", Icons.Default.WbSunny, orange, morningLogs, 1),
        Achievement("Weekend Warrior", "Log on 10 weekend days", Icons.Default.Weekend, pink, weekendDays, 10),
        Achievement("Comeback Kid", "Return after a 7+ day break", Icons.Default.Replay, teal, if (maxGap >= 7) 1 else 0, 1),
        Achievement("Perfect Month", "Log every day of a month", Icons.Default.CalendarMonth, gold, if (fullMonth) 1 else 0, 1),

        // Veteran
        Achievement("Six-Month Club", "Use VAULT for 180 days", Icons.Default.Cake, pink, ageDays, 180),
        Achievement("One-Year Club", "Use VAULT for a year", Icons.Default.Cake, gold, ageDays, 365)
    )
}

@Composable
fun StreakDetailsDialog(
    transactions: List<VaultTransaction>,
    onDismiss: () -> Unit,
    userName: String = "",
    userPhoto: String = "",
    currencySymbol: String = "₹",
    noSpendDates: Set<LocalDate> = emptySet(),
    onMarkNoSpendToday: () -> Unit = {}
) {
    val summary = remember(transactions, noSpendDates) {
        calculateStreakSummary(transactions, noSpendDates = noSpendDates)
    }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val text = MaterialTheme.colorScheme.onSurface
    val muted = text.copy(alpha = 0.62f)
    val accent = MaterialTheme.colorScheme.primary
    val today = LocalDate.now()
    val hasExpenseToday = remember(transactions, today) {
        transactions.any { it.type == "expense" && transactionLocalDate(it) == today }
    }
    val monthTransactions = remember(transactions, today) {
        transactions.filter { transactionLocalDate(it)?.let { date -> date.year == today.year && date.month == today.month } == true }
    }
    val monthlySpent = remember(monthTransactions) {
        monthTransactions.filter { it.type == "expense" }.sumOf { it.amount }
    }
    val topCategory = remember(monthTransactions) {
        monthTransactions.filter { it.type == "expense" }
            .groupBy { it.category.ifBlank { "Other" } }
            .maxByOrNull { (_, entries) -> entries.sumOf { it.amount } }?.key ?: "No spending yet"
    }
    val levelName = streakLevelName(summary.longestStreak)
    val achievements = remember(transactions, summary, noSpendDates) {
        buildAchievements(transactions, summary, noSpendDates, today).sortedByDescending { it.unlocked }
    }
    val unlockedCount = achievements.count { it.unlocked }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Close streaks", tint = text)
                    }
                    if (userPhoto.isNotBlank()) {
                        AsyncImage(userPhoto, "Profile photo", Modifier.size(40.dp).clip(CircleShape), contentScale = ContentScale.Crop)
                    } else {
                        Box(Modifier.size(40.dp).clip(CircleShape).background(accent.copy(alpha = 0.2f)), contentAlignment = Alignment.Center) {
                            Text(userName.take(1).ifBlank { "V" }, color = accent)
                        }
                    }
                    Column(Modifier.weight(1f).padding(start = 10.dp)) {
                        Text("Activity streak", style = MaterialTheme.typography.titleLarge, color = text)
                        Text(userName.ifBlank { "VAULT member" }, style = MaterialTheme.typography.bodySmall, color = muted)
                    }
                    IconButton(onClick = {
                        scope.launch {
                            runCatching {
                                withContext(Dispatchers.IO) {
                                    createStreakShareImage(context, summary, userName, userPhoto, currencySymbol, topCategory, monthlySpent, levelName)
                                }
                            }.onSuccess { uri ->
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "image/png"
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    clipData = ClipData.newUri(context.contentResolver, "VAULT streak", uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "Share your VAULT streak"))
                            }.onFailure {
                                Toast.makeText(context, "Couldn't create the streak image", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }) {
                        Icon(Icons.Default.Share, contentDescription = "Share streak card", tint = text)
                    }
                }

                Spacer(Modifier.height(18.dp))
                Icon(Icons.Default.LocalFireDepartment, null, tint = NoSpendOrange, modifier = Modifier.size(58.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(summary.currentStreak.toString(), color = text, style = MaterialTheme.typography.displayLarge)
                    Text(" day streak", color = muted, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 8.dp, bottom = 8.dp))
                }
                Text("$levelName  •  Longest " + summary.longestStreak + " days", color = muted)
                Text(
                    summary.totalActiveDays.toString() + " active days  •  " + summary.totalTransactions + " transactions registered",
                    color = muted,
                    style = MaterialTheme.typography.bodyMedium
                )

                Spacer(Modifier.height(18.dp))
                if (today !in noSpendDates && !hasExpenseToday) {
                    Surface(
                        onClick = onMarkNoSpendToday,
                        shape = RoundedCornerShape(16.dp),
                        color = NoSpendOrange.copy(alpha = 0.13f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, NoSpendOrange.copy(alpha = 0.55f))
                    ) {
                        Row(Modifier.padding(horizontal = 16.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Savings, null, tint = NoSpendOrange, modifier = Modifier.size(18.dp))
                            Text("  Mark no-spend today", color = text, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                }

                Card(
                    Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Activity", color = text, style = MaterialTheme.typography.titleMedium)
                            Text("Last 26 weeks", color = muted, style = MaterialTheme.typography.bodySmall)
                        }
                        Spacer(Modifier.height(14.dp))
                        ActivityGrid(summary)
                        Spacer(Modifier.height(14.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                        Spacer(Modifier.height(10.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(9.dp).background(MissedDayColor, RoundedCornerShape(2.dp)))
                                Text(" Missed", color = muted, fontSize = 10.sp)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                                (1..4).forEach { level ->
                                    Box(Modifier.size(9.dp).background(loggedLevelColor(level), RoundedCornerShape(2.dp)))
                                }
                                Text("Logged levels", color = muted, fontSize = 10.sp)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(9.dp).background(NoSpendOrange, RoundedCornerShape(2.dp)))
                                Text(" No spend", color = muted, fontSize = 10.sp)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text("Level intensity reflects transactions logged that day.", color = muted, fontSize = 11.sp)
                    }
                }

                Spacer(Modifier.height(22.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Trophy case", color = text, style = MaterialTheme.typography.titleLarge)
                    Text("$unlockedCount of ${achievements.size} unlocked", color = muted, style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.height(12.dp))

                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    achievements.chunked(2).forEach { rowItems ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            rowItems.forEach { item ->
                                AchievementCard(item, Modifier.weight(1f))
                            }
                            if (rowItems.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

/**
 * Draws the 26 x 7 activity grid in a single Canvas with ONE exact cell size,
 * so every square is identical. All math is done in pixels (Float) to avoid
 * Dp operator issues.
 */
@SuppressLint("UnusedBoxWithConstraintsScope")
@Composable
private fun ActivityGrid(summary: StreakSummary) {
    val columns = 26
    val rows = 7
    val density = LocalDensity.current
    val gapPx = with(density) { 3.dp.toPx() }

    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val totalWidthPx = with(density) { maxWidth.toPx() }
        val cellPx = (totalWidthPx - gapPx * (columns - 1)) / columns
        val gridHeightDp = with(density) { (cellPx * rows + gapPx * (rows - 1)).toDp() }

        androidx.compose.foundation.Canvas(
            Modifier
                .fillMaxWidth()
                .height(gridHeightDp)
        ) {
            val radius = CornerRadius(cellPx * 0.18f, cellPx * 0.18f)

            for (week in 0 until columns) {
                for (day in 0 until rows) {
                    val date = summary.gridStart.plusDays(week * 7L + day)
                    val color = when {
                        summary.isNoSpendDay(date) -> NoSpendOrange
                        summary.levelFor(date) > 0 -> loggedLevelColor(summary.levelFor(date))
                        else -> MissedDayColor
                    }
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(week * (cellPx + gapPx), day * (cellPx + gapPx)),
                        size = Size(cellPx, cellPx),
                        cornerRadius = radius
                    )
                }
            }
        }
    }
}

@Composable
private fun AchievementCard(item: Achievement, modifier: Modifier = Modifier) {
    val text = MaterialTheme.colorScheme.onSurface
    val unlocked = item.unlocked
    Card(
        modifier.height(150.dp),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (unlocked) item.color.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
        )
    ) {
        Column(
            Modifier.fillMaxSize().padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                Modifier.size(40.dp).clip(CircleShape)
                    .background(item.color.copy(alpha = if (unlocked) 0.2f else 0.07f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(item.icon, null, tint = if (unlocked) item.color else text.copy(alpha = 0.35f))
            }
            Spacer(Modifier.height(8.dp))
            Text(
                item.title,
                color = if (unlocked) text else text.copy(alpha = 0.55f),
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            Text(
                if (unlocked) "Unlocked" else item.description,
                color = if (unlocked) item.color else text.copy(alpha = 0.45f),
                fontSize = 10.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            if (!unlocked) {
                Spacer(Modifier.height(8.dp))
                Box(
                    Modifier.fillMaxWidth().height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(text.copy(alpha = 0.12f))
                ) {
                    Box(
                        Modifier.fillMaxWidth(item.progress).height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(item.color.copy(alpha = 0.8f))
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    "${item.current.coerceAtMost(item.target)}/${item.target}",
                    color = text.copy(alpha = 0.45f),
                    fontSize = 10.sp
                )
            }
        }
    }
}

private val NoSpendOrange = Color(0xFFFF9D32)
private val MissedDayColor = Color(0xFF3E3E46)

private fun loggedLevelColor(level: Int): Color = when (level) {
    1 -> Color(0xFF315D3C)
    2 -> Color(0xFF3F8D4F)
    3 -> Color(0xFF62B86B)
    else -> Color(0xFF8CE99A)
}

private fun streakLevelName(longestStreak: Int): String = when {
    longestStreak >= 100 -> "Vault legend"
    longestStreak >= 30 -> "Habit builder"
    longestStreak >= 7 -> "Week keeper"
    longestStreak >= 3 -> "Steady saver"
    longestStreak >= 1 -> "Getting started"
    else -> "Fresh start"
}

private fun createStreakShareImage(
    context: Context,
    summary: StreakSummary,
    userName: String,
    userPhoto: String,
    currencySymbol: String,
    topCategory: String,
    monthlySpent: Double,
    levelName: String
): Uri {
    val width = 1080
    val height = 1440
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val background = android.graphics.Color.rgb(11, 10, 15)
    val panel = android.graphics.Color.rgb(36, 35, 41)
    val muted = android.graphics.Color.rgb(170, 169, 178)
    val white = android.graphics.Color.WHITE
    val green = android.graphics.Color.rgb(140, 233, 154)
    val orange = android.graphics.Color.rgb(255, 157, 50)
    canvas.drawColor(background)
    canvas.drawRoundRect(RectF(36f, 36f, 1044f, 1404f), 48f, 48f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = panel })

    fun text(value: String, x: Float, y: Float, size: Float, color: Int, bold: Boolean = false) {
        paint.color = color
        paint.textSize = size
        paint.typeface = Typeface.create("sans-serif", if (bold) Typeface.BOLD else Typeface.NORMAL)
        canvas.drawText(value, x, y, paint)
    }
    fun labelValue(label: String, value: String, x: Float, y: Float) {
        text(label.uppercase(Locale.getDefault()), x, y, 22f, muted, true)
        text(value, x, y + 48f, 34f, white, true)
    }

    text("VAULT", 92f, 126f, 34f, green, true)
    text("ACTIVITY STREAK", 92f, 170f, 23f, muted, true)
    val avatar = decodeProfilePhoto(context, userPhoto)
    val avatarRect = RectF(92f, 214f, 212f, 334f)
    canvas.save()
    canvas.clipPath(Path().apply { addCircle(152f, 274f, 60f, Path.Direction.CW) })
    if (avatar != null) canvas.drawBitmap(avatar, null, avatarRect, paint) else {
        paint.color = green
        canvas.drawCircle(152f, 274f, 60f, paint)
        text(userName.take(1).ifBlank { "V" }.uppercase(), 132f, 288f, 42f, background, true)
    }
    canvas.restore()
    paint.color = android.graphics.Color.rgb(75, 73, 84)
    paint.style = Paint.Style.STROKE
    paint.strokeWidth = 4f
    canvas.drawCircle(152f, 274f, 62f, paint)
    paint.style = Paint.Style.FILL
    text(userName.ifBlank { "VAULT member" }.take(26), 240f, 272f, 40f, white, true)
    text("Your money habit, one day at a time", 240f, 318f, 24f, muted)

    text("🔥", 92f, 440f, 62f, orange)
    text(summary.currentStreak.toString(), 178f, 452f, 110f, white, true)
    text("DAY STREAK", 180f, 496f, 24f, muted, true)
    text(levelName.uppercase(Locale.getDefault()), 92f, 558f, 26f, green, true)
    labelValue("Longest streak", summary.longestStreak.toString() + " days", 92f, 634f)
    labelValue("Active days", summary.totalActiveDays.toString(), 570f, 634f)
    labelValue("Transactions registered", summary.totalTransactions.toString(), 92f, 744f)
    labelValue("Spent this month", currencySymbol + formatShareAmount(monthlySpent), 570f, 744f)
    text("TOP SPENDING CATEGORY", 92f, 866f, 22f, muted, true)
    text(topCategory.take(36), 92f, 910f, 36f, white, true)
    text("ACTIVITY · LAST 26 WEEKS", 92f, 986f, 22f, muted, true)

    val cell = 22f
    val gap = 9f
    val gridWidth = 26 * cell + 25 * gap
    val startX = (width - gridWidth) / 2f
    val colors = intArrayOf(
        android.graphics.Color.rgb(62, 62, 70),
        android.graphics.Color.rgb(49, 93, 60),
        android.graphics.Color.rgb(63, 141, 79),
        android.graphics.Color.rgb(98, 184, 107),
        android.graphics.Color.rgb(140, 233, 154)
    )
    repeat(26) { week ->
        repeat(7) { day ->
            val date = summary.gridStart.plusDays(week * 7L + day)
            paint.color = when {
                summary.isNoSpendDay(date) -> orange
                summary.levelFor(date) > 0 -> colors[summary.levelFor(date)]
                else -> colors[0]
            }
            val left = startX + week * (cell + gap)
            val top = 1018f + day * (cell + gap)
            canvas.drawRoundRect(RectF(left, top, left + cell, top + cell), 5f, 5f, paint)
        }
    }
    text("GREEN  LOGGED", 92f, 1248f, 20f, green, true)
    text("ORANGE  NO SPEND", 366f, 1248f, 20f, orange, true)
    text("GRAY  MISSED", 692f, 1248f, 20f, muted, true)
    text("Track it. Build the habit. VAULT.", 92f, 1348f, 24f, muted)
    text("VAULT", 880f, 1348f, 24f, green, true)

    val output = File(context.cacheDir, "vault-streak-" + System.currentTimeMillis() + ".png")
    output.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    bitmap.recycle()
    avatar?.recycle()
    return FileProvider.getUriForFile(context, context.packageName + ".fileprovider", output)
}

private fun decodeProfilePhoto(context: Context, photo: String): Bitmap? {
    if (photo.isBlank()) return null
    return runCatching {
        val parsed = Uri.parse(photo)
        val uri = if (parsed.scheme == null) Uri.fromFile(File(photo)) else parsed
        context.contentResolver.openInputStream(uri)?.use(BitmapFactory::decodeStream)
    }.getOrNull()
}

private fun formatShareAmount(amount: Double): String =
    NumberFormat.getNumberInstance(Locale.getDefault()).apply {
        minimumFractionDigits = 2
        maximumFractionDigits = 2
    }.format(amount)