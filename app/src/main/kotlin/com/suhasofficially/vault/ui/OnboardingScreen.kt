package com.suhasofficially.vault.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suhasofficially.vault.R
import com.suhasofficially.vault.ui.theme.FloatingAction
import com.suhasofficially.vault.ui.theme.formViewport
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Currency
import kotlin.math.abs
import kotlin.math.roundToInt

/** This tour deliberately has no ViewModel, database or permissions. All values are examples. */
@Composable
fun OnboardingScreen(onSkip: () -> Unit, onFinish: () -> Unit, onRestore: (() -> Unit)? = null) {
    val colors = MaterialTheme.colorScheme
    val slides = localizedSlides()
    val pager = rememberPagerState { 4 }
    val scope = rememberCoroutineScope()
    var hidden by rememberSaveable { mutableStateOf(false) }
    var recorded by rememberSaveable { mutableStateOf(false) }
    var limit by rememberSaveable { mutableIntStateOf(600) }
    val locale = LocalConfiguration.current.locales[0]
    val format = remember(locale) {
        NumberFormat.getCurrencyInstance(locale).apply {
            currency = Currency.getInstance("INR")
            minimumFractionDigits = 0
            maximumFractionDigits = 0
        }
    }
    val spent = if (recorded) 120 else 0
    val index = pager.currentPage
    fun move(step: Int) {
        if (!pager.isScrollInProgress) scope.launch { pager.animateScrollToPage(step, animationSpec = tween(195)) }
    }
    BackHandler(enabled = index > 0) { move(index - 1) }
    Surface(Modifier.fillMaxSize(), color = colors.background, contentColor = colors.onBackground) {
        Column(Modifier.fillMaxSize().formViewport().wrapContentWidth(Alignment.CenterHorizontally)
            .widthIn(max = 560.dp).fillMaxWidth().padding(horizontal = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (index > 0) IconButton(onClick = { move(index - 1) }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.common_back))
                } else {
                    Image(painterResource(R.drawable.vault_), null, Modifier.size(44.dp).graphicsLayer {
                        scaleX = 1.5f
                        scaleY = 1.5f
                    })
                }
                Text(stringResource(R.string.ui_vault), fontWeight = FontWeight.ExtraBold,
                    style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                if (index == 0) FilledTonalButton(onClick = onSkip, modifier = Modifier.testTag("tourSkip")) {
                    Text(stringResource(R.string.v_begin))
                } else if (index < 3) TextButton(onClick = onSkip, modifier = Modifier.testTag("tourSkip")) {
                    Text(stringResource(R.string.ui_skip))
                }
            }
            val pageInfo = stringResource(R.string.tour_pages, index + 1, pager.pageCount)
            Row(Modifier.fillMaxWidth().padding(vertical = 10.dp).semantics { contentDescription = pageInfo },
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(pager.pageCount) { segment ->
                    Box(Modifier.weight(1f).height(4.dp).clip(CircleShape).background(colors.surfaceVariant)
                        .drawBehind {
                            val fraction = (pager.currentPage + pager.currentPageOffsetFraction + 1f - segment).coerceIn(0f, 1f)
                            val width = size.width * fraction
                            drawRect(colors.primary, topLeft = Offset(if (layoutDirection == androidx.compose.ui.unit.LayoutDirection.Rtl)
                                size.width - width else 0f, 0f), size = androidx.compose.ui.geometry.Size(width, size.height))
                        })
                }
            }
            HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth().testTag("tourPager")) { page ->
                Column(
                    Modifier.fillMaxSize().graphicsLayer {
                        val distance = abs(pager.getOffsetDistanceInPages(page)).coerceIn(0f, 1f)
                        scaleX = 1f - .054f * distance
                        scaleY = scaleX
                        alpha = 1f - .5f * distance
                    }.verticalScroll(rememberScrollState()).padding(vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterVertically)
                ) {
                    when (page) {
                        0, 1 -> SampleCard(format.format(5000 - spent), hidden) { hidden = !hidden }
                        2 -> SampleBudget(format, spent, limit) { limit = it }
                        else -> Icon(Icons.Default.VerifiedUser, null,
                            Modifier.size(64.dp).clip(CircleShape).background(colors.primary.copy(.12f)).padding(13.dp),
                            tint = colors.primary)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val title = when (page) {
                            0 -> stringResource(R.string.v_welcome)
                            1 -> slides[2].title
                            2 -> slides[3].title
                            else -> slides[5].title
                        }
                        Text(title, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold,
                            letterSpacing = (-.7).sp, modifier = Modifier.semantics { heading() })
                        Text(when (page) {
                            0 -> stringResource(R.string.v_start)
                            1 -> stringResource(R.string.tour_spend)
                            2 -> stringResource(R.string.tour_budget)
                            else -> slides[5].subtitle
                        }, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
                    }
                    if (page == 1 || page == 2) {
                        SampleEntry(format.format(120), recorded) {
                            recorded = !recorded
                            hidden = false
                        }
                    }
                    if (page < 3) Text(stringResource(R.string.tour_sample),
                        style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                    when (page) {
                        0 -> Unit
                        1 -> TourDetails(listOf(slides[2].copy(title = stringResource(R.string.tour_help))))
                        2 -> TourDetails(listOf(slides[4]))
                        else -> TourDetails(slides.drop(6))
                    }
                }
            }
            if (index == 0 && onRestore != null) {
                OutlinedButton(onClick = onRestore, modifier = Modifier.fillMaxWidth()
                    .heightIn(min = 48.dp).testTag("tourRestore")) {
                    Icon(Icons.Default.Restore, null, Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.tour_have_backup), style = MaterialTheme.typography.labelMedium,
                            color = colors.onSurfaceVariant)
                        Text(stringResource(R.string.drive_restore_old), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            FloatingAction(onClick = {
                if (index == 3) onFinish() else move(index + 1)
            }, modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp).testTag("tourNext")) {
                Text(stringResource(when (index) {
                    0 -> R.string.v_guided
                    3 -> R.string.tour_setup
                    else -> R.string.ui_continue
                }), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

@Composable
private fun SampleCard(balance: String, hidden: Boolean, toggle: () -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    val accent = Color(0xFFD7FF61)
    Box(Modifier.fillMaxWidth().padding(top = 14.dp), contentAlignment = Alignment.TopCenter) {
        Box(Modifier.fillMaxWidth(.84f).height(56.dp).offset(y = (-12).dp)
            .clip(shape).background(accent))
        Box(Modifier.fillMaxWidth().clip(shape)
            .background(Brush.linearGradient(listOf(Color(0xff3D3867), Color(0xff24223B), Color(0xff151420))))
            .border(1.dp, Color.White.copy(.15f), shape)) {
            Canvas(Modifier.matchParentSize()) {
                val center = Offset(size.width * 1.06f, size.height * 1.12f)
                repeat(18) {
                    drawCircle(Color(0xffBBACFF).copy(alpha = .26f), size.width * (.19f + it * .018f),
                        center, style = Stroke(1.dp.toPx()))
                }
            }
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.tour_card), color = Color.White, modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    IconButton(toggle, Modifier.testTag("tourMask")) {
                        Icon(if (hidden) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                            stringResource(if (hidden) R.string.tour_show else R.string.tour_hide), tint = Color.White)
                    }
                }
                Column {
                    Text(stringResource(R.string.ui_balance), color = Color.White.copy(.82f))
                    AnimatedContent(if (hidden) "•••••" else balance,
                        transitionSpec = { (fadeIn() + slideInVertically { it / 4 }).togetherWith(fadeOut()) },
                        label = "Sample balance") {
                        Text(it, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold,
                            color = Color.White, modifier = Modifier.testTag("tourBalance")
                                .semantics { liveRegion = LiveRegionMode.Polite })
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.AccountBalanceWallet, null, tint = accent, modifier = Modifier.size(20.dp))
                    Text("••••   4826", color = Color.White, style = MaterialTheme.typography.labelLarge, letterSpacing = 2.sp)
                }
            }
        }
    }
}

@Composable
private fun SampleEntry(price: String, recorded: Boolean, toggle: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(onClick = toggle, modifier = Modifier.fillMaxWidth().testTag("tourRecord"),
        shape = RoundedCornerShape(20.dp), color = colors.surfaceVariant) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Default.LocalCafe, null, tint = colors.primary)
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.tour_coffee) + "  ·  " + price, fontWeight = FontWeight.Bold)
                Text(stringResource(if (recorded) R.string.tour_undo else R.string.tour_record),
                    color = colors.primary, style = MaterialTheme.typography.bodyMedium)
            }
            Crossfade(recorded, label = "Practice entry") {
                Icon(if (it) Icons.Default.CheckCircle else Icons.Default.AddCircle, null, tint = colors.primary)
            }
        }
    }
}

@Composable
private fun SampleBudget(format: NumberFormat, spent: Int, limit: Int, onChange: (Int) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val progress by animateFloatAsState(spent.toFloat() / limit, tween(230), label = "Practice budget")
    val label = stringResource(R.string.ui_monthly_budget_alt)
    val value = format.format(limit)
    Surface(color = colors.surfaceVariant, shape = RoundedCornerShape(24.dp)) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(label, Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                Text(value, color = colors.primary, fontWeight = FontWeight.Bold)
            }
            Row(Modifier.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                CircularProgressIndicator(progress = { progress }, Modifier.size(74.dp),
                    color = colors.primary, trackColor = colors.onSurface.copy(.12f), strokeWidth = 9.dp)
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.ui_budget_left), color = colors.onSurfaceVariant)
                    Text(format.format(limit - spent), style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold, modifier = Modifier.testTag("tourLeft"))
                }
            }
            Slider(limit.toFloat(), { onChange(it.roundToInt()) }, steps = 8, valueRange = 200f..2000f,
                modifier = Modifier.testTag("tourLimit").semantics { contentDescription = label; stateDescription = value })
        }
    }
}

@Composable
private fun TourDetails(slides: List<OnboardingSlide>) {
    var selection by rememberSaveable { mutableIntStateOf(-1) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        slides.forEach { slide ->
            val open = selection == slide.stepNumber
            Surface(onClick = { selection = if (open) -1 else slide.stepNumber },
                color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.fillMaxWidth().padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(slide.icon, null, tint = MaterialTheme.colorScheme.primary)
                        Text(slide.title, modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                        Icon(if (open) Icons.Default.ExpandLess else Icons.Default.ExpandMore, null)
                    }
                    AnimatedVisibility(open) {
                        Text(slide.subtitle, Modifier.padding(top = 10.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}
