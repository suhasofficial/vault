package com.suhasofficially.vault.ui

import com.suhasofficially.vault.R as VaultRes
import androidx.compose.ui.res.stringResource as vaultText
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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.text.font.FontWeight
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
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale

internal val streakMilestones = listOf(1, 11, 21, 50, 100)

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
    return streakSummaryFromDates(transactions.asSequence().map { it.date }, transactions.size, today, noSpendDates)
}

internal fun streakSummaryFromDates(
    dates: Sequence<String>,
    transactionCount: Int,
    today: LocalDate,
    noSpendDates: Set<LocalDate>
): StreakSummary {
    val zone = ZoneId.systemDefault()
    val activity = dates.mapNotNull { value ->
        value.toLongOrNull()?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }
    }.groupingBy { it }.eachCount()
    return streakSummaryFromActivity(activity, transactionCount, today, noSpendDates)
}

internal fun streakSummaryFromActivity(
    activity: Map<LocalDate, Int>,
    transactionCount: Int,
    today: LocalDate,
    noSpendDates: Set<LocalDate>
): StreakSummary {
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
    // Walk only the beginning of each run. Dates can arrive in any order.
    var longest = 0
    for (start in activeDates) {
        if (start != LocalDate.MIN && start.minusDays(1) in activeDates) continue
        var end = start
        var run = 1
        while (end != LocalDate.MAX) {
            end = end.plusDays(1)
            if (end !in activeDates) break
            run++
        }
        longest = maxOf(longest, run)
    }
    val gridStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks(25)
    return StreakSummary(
        currentStreak = current,
        longestStreak = longest,
        totalLoggedDays = activity.size,
        totalActiveDays = activeDates.size,
        totalTransactions = transactionCount,
        activityByDate = activity,
        noSpendDays = noSpendDates,
        gridStart = gridStart
    )
}

// ---------------------------------------------------------------------------
// Achievements (Reddit-style trophy case)
// ---------------------------------------------------------------------------

private data class Achievement(
    @androidx.annotation.StringRes val title: Int,
    @androidx.annotation.StringRes val description: Int,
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
        Achievement(VaultRes.string.extra_first_log, VaultRes.string.extra_register_a_transaction, Icons.Default.CheckCircle, lime, total, 1),
        Achievement(VaultRes.string.extra_verified_logger, VaultRes.string.extra_log_10_transactions, Icons.Default.Verified, blue, total, 10),
        Achievement(VaultRes.string.extra_regular, VaultRes.string.extra_log_50_transactions, Icons.Default.Flag, teal, total, 50),
        Achievement(VaultRes.string.extra_centurion, VaultRes.string.extra_log_100_transactions, Icons.Default.MilitaryTech, gold, total, 100),
        Achievement(VaultRes.string.extra_ledger_legend, VaultRes.string.extra_log_500_transactions, Icons.Default.Diamond, purple, total, 500),

        // Streaks
        Achievement(VaultRes.string.extra_3_day_streak, VaultRes.string.extra_keep_the_rhythm, Icons.Default.LocalFireDepartment, flame, longest, 3),
        Achievement(VaultRes.string.extra_week_keeper, VaultRes.string.extra_7_days_in_a_row, Icons.Default.EmojiEvents, gold, longest, 7),
        Achievement(VaultRes.string.extra_fortnight_focus, VaultRes.string.extra_14_days_in_a_row, Icons.Default.Bolt, orange, longest, 14),
        Achievement(VaultRes.string.extra_habit_builder, VaultRes.string.extra_30_days_in_a_row, Icons.Default.Star, purple, longest, 30),
        Achievement(VaultRes.string.extra_unstoppable, VaultRes.string.extra_60_days_in_a_row, Icons.Default.WorkspacePremium, pink, longest, 60),
        Achievement(VaultRes.string.extra_vault_legend, VaultRes.string.extra_100_days_in_a_row, Icons.Default.Diamond, gold, longest, 100),
        Achievement(
            VaultRes.string.extra_personal_best, VaultRes.string.extra_match_your_longest_streak,
            Icons.Default.Star, gold,
            if (longest >= 3 && summary.currentStreak == longest) 1 else 0, 1
        ),

        // No-spend
        Achievement(VaultRes.string.extra_no_spend_day, VaultRes.string.extra_save_a_whole_day, Icons.Default.Savings, orange, noSpendCount, 1),
        Achievement(VaultRes.string.extra_frugal_five, VaultRes.string.extra_5_no_spend_days, Icons.Default.Savings, teal, noSpendCount, 5),
        Achievement(VaultRes.string.extra_penny_pincher, VaultRes.string.extra_20_no_spend_days, Icons.Default.Paid, gold, noSpendCount, 20),

        // Fun trophies
        Achievement(VaultRes.string.extra_well_rounded, VaultRes.string.extra_use_5_different_categories, Icons.Default.Category, blue, categoryCount, 5),
        Achievement(VaultRes.string.extra_category_collector, VaultRes.string.extra_use_10_different_categories, Icons.Default.Category, purple, categoryCount, 10),
        Achievement(VaultRes.string.extra_money_in, VaultRes.string.extra_log_your_first_income, Icons.Default.Paid, lime, incomeCount, 1),
        Achievement(VaultRes.string.extra_night_owl, VaultRes.string.extra_log_something_between_12_and_5_am, Icons.Default.NightsStay, purple, nightLogs, 1),
        Achievement(VaultRes.string.extra_early_bird, VaultRes.string.extra_log_something_between_5_and_8_am, Icons.Default.WbSunny, orange, morningLogs, 1),
        Achievement(VaultRes.string.extra_weekend_warrior, VaultRes.string.extra_log_on_10_weekend_days, Icons.Default.Weekend, pink, weekendDays, 10),
        Achievement(VaultRes.string.extra_comeback_kid, VaultRes.string.extra_return_after_a_7_day_break, Icons.Default.Replay, teal, if (maxGap >= 7) 1 else 0, 1),
        Achievement(VaultRes.string.extra_perfect_month, VaultRes.string.extra_log_every_day_of_a_month, Icons.Default.CalendarMonth, gold, if (fullMonth) 1 else 0, 1),

        // Veteran
        Achievement(VaultRes.string.extra_six_month_club, VaultRes.string.extra_use_vault_for_180_days, Icons.Default.Cake, pink, ageDays, 180),
        Achievement(VaultRes.string.extra_one_year_club, VaultRes.string.extra_use_vault_for_a_year, Icons.Default.Cake, gold, ageDays, 365)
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
    val levelName = streakLevelName(summary.longestStreak)
    val achievements = remember(transactions, summary, noSpendDates) {
        buildAchievements(transactions, summary, noSpendDates, today).sortedByDescending { it.unlocked }
    }
    val unlockedCount = achievements.count { it.unlocked }
    var selectedAchievement by remember { mutableStateOf<Achievement?>(null) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Top Profile Header
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = vaultText(VaultRes.string.ui_close_streaks), tint = text)
                    }
                    if (userPhoto.isNotBlank()) {
                        AsyncImage(userPhoto, vaultText(VaultRes.string.extra_profile_photo), Modifier.size(42.dp).clip(CircleShape), contentScale = ContentScale.Crop)
                    } else {
                        Box(Modifier.size(42.dp).clip(CircleShape).background(accent.copy(alpha = 0.2f)), contentAlignment = Alignment.Center) {
                            Text(userName.take(1).ifBlank { "V" }, color = accent, fontWeight = FontWeight.Bold)
                        }
                    }
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        Text(userName.ifBlank { vaultText(VaultRes.string.extra_profile) }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = text)
                        Text(vaultText(VaultRes.string.display_title, levelName), style = MaterialTheme.typography.bodySmall, color = muted, fontWeight = FontWeight.Medium)
                    }
                    IconButton(onClick = {
                        scope.launch {
                            runCatching {
                                withContext(Dispatchers.IO) {
                                    createStreakShareImage(context, summary, userName, userPhoto, levelName)
                                }
                            }.onSuccess { uri ->
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "image/png"
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    clipData = ClipData.newUri(context.contentResolver, "VAULT streak", uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(sendIntent, context.getString(VaultRes.string.extra_share_your_vault_streak)))
                            }.onFailure {
                                Toast.makeText(context, context.getString(VaultRes.string.ui_couldn_t_create_the_streak_image), Toast.LENGTH_SHORT).show()
                            }
                        }
                    }) {
                        Icon(Icons.Default.Share, contentDescription = vaultText(VaultRes.string.ui_share_streak_card), tint = text)
                    }
                }

                Spacer(Modifier.height(20.dp))

                // Hero Flame Streak Display
                Box(contentAlignment = Alignment.Center) {
                    Box(
                        Modifier.size(80.dp).clip(CircleShape)
                            .background(NoSpendOrange.copy(alpha = 0.18f))
                    )
                    Icon(Icons.Default.LocalFireDepartment, null, tint = NoSpendOrange, modifier = Modifier.size(56.dp))
                }

                Spacer(Modifier.height(8.dp))
                Text(androidx.compose.ui.res.pluralStringResource(VaultRes.plurals.interval_day,
                    summary.currentStreak, summary.currentStreak), color = text,
                    style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold)
                Text(
                    vaultText(VaultRes.string.extra_longest_streak_1_d_total_logs_2, summary.longestStreak, summary.totalTransactions),
                    color = muted,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )

                Spacer(Modifier.height(22.dp))

                // --- EVOLUTION MILESTONES (1d, 11d, 21d, 50d, 100d) ---
                EvolutionSection(currentStreak = summary.currentStreak)

                Spacer(Modifier.height(22.dp))

                if (today !in noSpendDates && !hasExpenseToday) {
                    Surface(
                        onClick = onMarkNoSpendToday,
                        shape = RoundedCornerShape(16.dp),
                        color = NoSpendOrange.copy(alpha = 0.13f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, NoSpendOrange.copy(alpha = 0.55f))
                    ) {
                        Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Savings, null, tint = NoSpendOrange, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(vaultText(VaultRes.string.ui_mark_no_spend_today), color = text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(Modifier.height(22.dp))
                }

                // --- YEAR MAP HEATMAP ---
                Card(
                    Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(vaultText(VaultRes.string.ui_year_map), color = text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(vaultText(VaultRes.string.ui_last_26_weeks), color = muted, style = MaterialTheme.typography.bodySmall)
                        }
                        Spacer(Modifier.height(14.dp))
                        ActivityGrid(summary)
                        Spacer(Modifier.height(14.dp))
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(10.dp).background(loggedLevelColor(2), RoundedCornerShape(3.dp)))
                                Spacer(Modifier.width(6.dp))
                                Text(vaultText(VaultRes.string.ui_logged), color = muted, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(10.dp).background(NoSpendOrange, RoundedCornerShape(3.dp)))
                                Spacer(Modifier.width(6.dp))
                                Text(vaultText(VaultRes.string.ui_no_spend), color = muted, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(10.dp).background(MissedDayColor, RoundedCornerShape(3.dp)))
                                Spacer(Modifier.width(6.dp))
                                Text(vaultText(VaultRes.string.ui_missed), color = muted, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }

                Spacer(Modifier.height(22.dp))

                // --- TROPHY SHELF (Scrollable Horizontal Row - Borderless & Spacious) ---
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(vaultText(VaultRes.string.ui_trophy_shelf), color = text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(vaultText(VaultRes.string.display_of, unlockedCount, achievements.size), color = muted, style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.height(12.dp))

                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(achievements) { item ->
                        val isSelected = selectedAchievement == item
                        TrophyTile(
                            item = item,
                            isSelected = isSelected,
                            onClick = { selectedAchievement = if (isSelected) null else item }
                        )
                    }
                }

                selectedAchievement?.let { item ->
                    Spacer(Modifier.height(14.dp))
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Column(
                            Modifier.padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                vaultText(item.title),
                                color = text,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                vaultText(item.description),
                                color = muted,
                                style = MaterialTheme.typography.bodySmall,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(10.dp))
                            if (item.unlocked) {
                                Text(
                                    vaultText(VaultRes.string.ui_unlocked),
                                    color = item.color,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        Modifier.weight(1f).height(6.dp)
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(text.copy(alpha = 0.12f))
                                    ) {
                                        Box(
                                            Modifier.fillMaxWidth(item.progress).height(6.dp)
                                                .clip(RoundedCornerShape(3.dp))
                                                .background(item.color)
                                        )
                                    }
                                    Text(
                                        "${item.current.coerceAtMost(item.target)} / ${item.target}",
                                        color = muted,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(28.dp))
            }
        }
    }
}

@Composable
private fun EvolutionSection(currentStreak: Int) {
    val text = MaterialTheme.colorScheme.onSurface
    val muted = text.copy(alpha = 0.62f)
    val milestones = remember { streakMilestones.map { it to "${it}d" } }
    val nextMilestone = milestones.firstOrNull { currentStreak < it.first }
    val remainingDays = nextMilestone?.let { it.first - currentStreak } ?: 0

    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(vaultText(VaultRes.string.ui_evolution), color = text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (nextMilestone != null) {
                Text(vaultText(VaultRes.string.display_d_to, remainingDays, nextMilestone.second), color = NoSpendOrange, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
            } else {
                Text(vaultText(VaultRes.string.ui_max_level_unlocked), color = NoSpendOrange, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
            }
        }

        Spacer(Modifier.height(10.dp))

        Card(
            Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Box(Modifier.fillMaxWidth().padding(vertical = 18.dp, horizontal = 16.dp)) {
                // Connecting progress line behind icons
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .align(Alignment.Center)
                        .padding(horizontal = 20.dp)
                        .background(text.copy(alpha = 0.12f))
                )

                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    milestones.forEach { (targetDays, label) ->
                        val unlocked = currentStreak >= targetDays
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Box(
                                Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(if (unlocked) NoSpendOrange.copy(alpha = 0.20f) else MaterialTheme.colorScheme.surface),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.LocalFireDepartment,
                                    contentDescription = label,
                                    tint = if (unlocked) NoSpendOrange else text.copy(alpha = 0.28f),
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                label,
                                fontSize = 11.sp,
                                fontWeight = if (unlocked) FontWeight.Bold else FontWeight.Medium,
                                color = if (unlocked) NoSpendOrange else muted
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrophyTile(
    item: Achievement,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val text = MaterialTheme.colorScheme.onSurface
    val unlocked = item.unlocked

    Card(
        modifier = Modifier
            .width(112.dp)
            .height(130.dp)
            .clickable { onClick() },
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) item.color.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceVariant
        ),
        border = if (isSelected) androidx.compose.foundation.BorderStroke(2.dp, item.color) else null
    ) {
        Column(
            Modifier.fillMaxSize().padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                Modifier.size(50.dp).clip(CircleShape)
                    .background(item.color.copy(alpha = if (unlocked) 0.25f else 0.08f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    item.icon,
                    contentDescription = vaultText(item.title),
                    tint = if (unlocked) item.color else text.copy(alpha = 0.3f),
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                vaultText(item.title),
                color = if (unlocked) text else text.copy(alpha = 0.55f),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(3.dp))
            Text(
                if (unlocked) vaultText(VaultRes.string.extra_unlocked) else "${item.current}/${item.target}",
                color = if (unlocked) item.color else text.copy(alpha = 0.45f),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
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

private val NoSpendOrange = Color(0xFFFF9D32)
private val MissedDayColor = Color(0xFF3E3E46)

private fun loggedLevelColor(level: Int): Color = when (level) {
    1 -> Color(0xFF315D3C)
    2 -> Color(0xFF3F8D4F)
    3 -> Color(0xFF62B86B)
    else -> Color(0xFF8CE99A)
}

@Composable
private fun streakLevelName(longestStreak: Int): String = when {
    longestStreak >= 100 -> vaultText(VaultRes.string.extra_vault_legend_more)
    longestStreak >= 30 -> vaultText(VaultRes.string.extra_habit_builder_more)
    longestStreak >= 7 -> vaultText(VaultRes.string.extra_week_keeper_more)
    longestStreak >= 3 -> vaultText(VaultRes.string.extra_steady_saver)
    longestStreak >= 1 -> vaultText(VaultRes.string.extra_getting_started)
    else -> vaultText(VaultRes.string.extra_fresh_start)
}

private fun createStreakShareImage(
    context: Context,
    summary: StreakSummary,
    userName: String,
    userPhoto: String,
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
    labelValue("Total logs", summary.totalTransactions.toString(), 92f, 744f)
    labelValue("No-spend days", summary.noSpendDays.size.toString() + " days", 570f, 744f)
    text("HABIT TRACKER", 92f, 866f, 22f, muted, true)
    text("One day at a time", 92f, 910f, 36f, white, true)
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
