package com.jiom3u.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.jiom3u.app.data.ProgramReminderManager
import com.jiom3u.app.model.Channel
import com.jiom3u.app.model.EpgCatchupPolicy
import com.jiom3u.app.model.EpgProgram
import com.jiom3u.app.ui.theme.AccentAmber
import com.jiom3u.app.ui.theme.AccentCyan
import com.jiom3u.app.ui.theme.AccentGreen
import com.jiom3u.app.ui.theme.AccentIndigo
import com.jiom3u.app.ui.theme.AccentLive
import com.jiom3u.app.ui.theme.BgCard
import com.jiom3u.app.ui.theme.BgDeep
import com.jiom3u.app.ui.theme.BgElevated
import com.jiom3u.app.ui.theme.BgSurface
import com.jiom3u.app.ui.theme.BorderSubtle
import com.jiom3u.app.ui.theme.TextMuted
import com.jiom3u.app.ui.theme.TextPrimary
import com.jiom3u.app.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private const val LOOKBACK_HOURS = EpgCatchupPolicy.DEFAULT_LOOKBACK_HOURS
private const val HORIZON_HOURS = 36
private const val TOTAL_HOURS = LOOKBACK_HOURS + HORIZON_HOURS
private const val DP_PER_MINUTE = 4.0f // 240.dp per hour (120.dp per 30m slot)
private val LOGO_COL_WIDTH = 62.dp
private val POSTER_COL_WIDTH = 86.dp
private val POSTER_IMG_WIDTH = 80.dp
private val POSTER_IMG_HEIGHT = 45.dp // exact 16:9 slightly rounded poster
private val CHANNEL_COL_WIDTH = LOGO_COL_WIDTH + POSTER_COL_WIDTH
private val ROW_HEIGHT = 76.dp
private val HEADER_HEIGHT = 38.dp
private val JUMP_OFFSETS = listOf(-24, -12, -6, 0, 6, 12, 18, 24, 36)
private const val CULL_BUFFER_MS = 3L * 3600_000L
private const val CULL_BUCKET_MS = 30L * 60_000L
private val POSTER_BG = Color(0xFF0F131A)

private fun formatCompactTime(
    ms: Long,
    includePeriod: Boolean,
    fmtWithPeriod: SimpleDateFormat,
    fmtNoPeriod: SimpleDateFormat
): String {
    val fmt = if (includePeriod) fmtWithPeriod else fmtNoPeriod
    return fmt.format(Date(ms)).lowercase(Locale.getDefault())
        .replace(" am", "a")
        .replace(" pm", "p")
}

private fun formatCompactRange(
    startMs: Long,
    endMs: Long,
    currentDayOfYear: Int,
    dayFmt: SimpleDateFormat,
    fmtWithPeriod: SimpleDateFormat,
    fmtNoPeriod: SimpleDateFormat,
    cal: Calendar
): String {
    cal.timeInMillis = startMs
    val startAmPm = cal.get(Calendar.AM_PM)
    val startDay = cal.get(Calendar.DAY_OF_YEAR)
    cal.timeInMillis = endMs
    val endAmPm = cal.get(Calendar.AM_PM)
    val samePeriod = startAmPm == endAmPm
    val startStr = formatCompactTime(startMs, includePeriod = !samePeriod, fmtWithPeriod, fmtNoPeriod)
    val endStr = formatCompactTime(endMs, includePeriod = true, fmtWithPeriod, fmtNoPeriod)
    return if (startDay != currentDayOfYear) {
        "${dayFmt.format(Date(startMs))} $startStr–$endStr"
    } else {
        "$startStr–$endStr"
    }
}

@Composable
fun EpgScreen(
    channels: List<Channel>,
    categories: List<String>,
    selectedCategory: String,
    onSelectCategory: (String) -> Unit,
    languages: List<String>,
    selectedLanguage: String,
    onSelectLanguage: (String) -> Unit,
    upcomingEpg: Map<String, List<EpgProgram>>,
    isRefreshing: Boolean = false,
    upcomingLookup: (Channel, Map<String, List<EpgProgram>>, Long) -> List<EpgProgram>,
    onPrefetchExtendedEpg: (Channel) -> Unit,
    onRefreshGuide: (List<Channel>) -> Unit,
    onPlayLive: (Channel) -> Unit,
    onPlayCatchup: (Channel, EpgProgram) -> Unit = { ch, _ -> onPlayLive(ch) },
    activeChannelId: String? = null,
    reminders: List<com.jiom3u.app.model.ProgramReminder> = emptyList(),
    onSetReminder: (Channel, EpgProgram, Int) -> Unit = { _, _, _ -> },
    onCancelReminder: (String) -> Unit = {},
    inlinePlayerSlot: (@Composable () -> Unit)? = null
) {
    val reminderById = remember(reminders) { reminders.associateBy { it.id } }
    // Keep live clock updated every minute so the red LIVE line advances automatically
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000L)
            nowMs = System.currentTimeMillis()
        }
    }

    val timelineStartMs = nowMs - LOOKBACK_HOURS * 3600_000L
    val timelineEndMs = nowMs + HORIZON_HOURS * 3600_000L
    val totalMinutes = TOTAL_HOURS * 60f
    val totalWidthDp: Dp = (totalMinutes * DP_PER_MINUTE).dp
    val nowOffsetDp: Dp = (LOOKBACK_HOURS * 60f * DP_PER_MINUTE).dp

    // Single shared horizontal scroll state keeps ruler + ALL channel rows perfectly synced
    val timelineScroll = rememberScrollState()
    val jumpChipScroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val pxPerMinute = with(density) { DP_PER_MINUTE.dp.toPx() }
    val pxPerHour = pxPerMinute * 60f
    val nowOffsetPx = with(density) { nowOffsetDp.toPx() }
    val leadOffsetPx = with(density) { 48.dp.toPx() }
    val initialLiveScrollPx = (nowOffsetPx - leadOffsetPx).coerceAtLeast(0f).toInt()

    // Scroll timeline slightly left of LIVE NOW so the red LIVE pill & live show stay fully visible
    var didInitialScroll by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!didInitialScroll) {
            timelineScroll.scrollTo(initialLiveScrollPx)
            didInitialScroll = true
        }
    }

    // Track focused visible time (bucketed to 5 min) so sticky posters update smoothly while swiping
    val focusedTimeMs by remember(timelineStartMs, pxPerMinute) {
        derivedStateOf {
            val mins = if (pxPerMinute > 0f) timelineScroll.value / pxPerMinute else LOOKBACK_HOURS * 60f
            val rawMs = timelineStartMs + (mins * 60_000f).toLong()
            (rawMs / 300_000L) * 300_000L
        }
    }
    // Bucketed horizontal render window (~6–8h around viewport) prevents OOM from composing all 60h at once
    val renderWindowStartMs by remember(timelineStartMs, pxPerMinute) {
        derivedStateOf {
            val mins = if (pxPerMinute > 0f) timelineScroll.value / pxPerMinute else LOOKBACK_HOURS * 60f
            val rawMs = timelineStartMs + (mins * 60_000f).toLong() - CULL_BUFFER_MS
            (rawMs / CULL_BUCKET_MS) * CULL_BUCKET_MS
        }
    }
    val renderWindowEndMs by remember(timelineStartMs, pxPerMinute) {
        derivedStateOf {
            val mins = if (pxPerMinute > 0f) timelineScroll.value / pxPerMinute else LOOKBACK_HOURS * 60f
            val rawMs = timelineStartMs + (mins * 60_000f).toLong() + CULL_BUFFER_MS + 4L * 3600_000L
            (rawMs / CULL_BUCKET_MS) * CULL_BUCKET_MS
        }
    }

    val timeFmt = remember { SimpleDateFormat("h:mm a", Locale.getDefault()) }
    val timeNoPeriodFmt = remember { SimpleDateFormat("h:mm", Locale.getDefault()) }
    val dayFmt = remember { SimpleDateFormat("EEE", Locale.getDefault()) }
    val fullDayFmt = remember { SimpleDateFormat("EEE, h:mm a", Locale.getDefault()) }
    val scratchCal = remember { Calendar.getInstance() }
    val appCtx = androidx.compose.ui.platform.LocalContext.current
    val posterPxW = with(density) { POSTER_IMG_WIDTH.roundToPx().coerceAtLeast(64) }
    val posterPxH = with(density) { POSTER_IMG_HEIGHT.roundToPx().coerceAtLeast(36) }

    var selectedProgramPair by remember { mutableStateOf<Pair<Channel, EpgProgram>?>(null) }
    var categoryMenuOpen by remember { mutableStateOf(false) }
    var languageMenuOpen by remember { mutableStateOf(false) }

    val currentDayOfYear = remember(nowMs) {
        Calendar.getInstance().apply { timeInMillis = nowMs }.get(Calendar.DAY_OF_YEAR)
    }

    // Build 30-minute ruler ticks across full -24h .. +36h window
    val ticks = remember(nowMs) {
        val list = mutableListOf<Triple<Long, String, Boolean>>()
        val cal = Calendar.getInstance().apply { timeInMillis = timelineStartMs }
        val minute = cal.get(Calendar.MINUTE)
        val addMins = if (minute == 0) 0 else if (minute < 30) 30 - minute else 60 - minute
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        cal.add(Calendar.MINUTE, addMins)

        while (cal.timeInMillis <= timelineEndMs) {
            val t = cal.timeInMillis
            if (abs(t - nowMs) >= 18 * 60_000L) {
                val isMidnight = cal.get(Calendar.HOUR_OF_DAY) == 0 && cal.get(Calendar.MINUTE) == 0
                val isOtherDay = cal.get(Calendar.DAY_OF_YEAR) != currentDayOfYear
                val label = when {
                    isMidnight -> "${dayFmt.format(Date(t))} 12 AM"
                    isOtherDay -> "${dayFmt.format(Date(t))} ${timeFmt.format(Date(t))}"
                    else -> timeFmt.format(Date(t))
                }
                list.add(Triple(t, label, isMidnight))
            }
            cal.add(Calendar.MINUTE, 30)
        }
        list
    }

    val currentHourOffset by remember(nowOffsetPx, pxPerHour) {
        derivedStateOf {
            if (pxPerHour > 0f) ((timelineScroll.value - nowOffsetPx) / pxPerHour).toInt() else 0
        }
    }
    val isAwayFromLive by remember(nowOffsetPx, leadOffsetPx) {
        derivedStateOf { abs(timelineScroll.value - (nowOffsetPx - leadOffsetPx)) > 110f }
    }
    val hasActiveFilter = selectedCategory != "All" || selectedLanguage != "All"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDeep)
    ) {
        // Top Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = AccentCyan, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Live TV Guide", style = MaterialTheme.typography.headlineSmall)
                Text("-${LOOKBACK_HOURS}h Catch-up • +${HORIZON_HOURS}h • ${channels.size} channels", style = MaterialTheme.typography.bodySmall)
            }
            if (isAwayFromLive) {
                Text(
                    "LIVE",
                    color = Color.White,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(AccentLive)
                        .clickable { scope.launch { timelineScroll.animateScrollTo(initialLiveScrollPx.coerceIn(0, timelineScroll.maxValue)) } }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
            IconButton(onClick = { onRefreshGuide(channels) }) {
                Icon(Icons.Default.Refresh, contentDescription = "Refresh Guide", tint = AccentCyan)
            }
        }

        // Docked inline mini-player right at top of Guide (just like Live TV tab)
        inlinePlayerSlot?.invoke()

        // Category + Language Dropdown Filter Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 3.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Category Selector
            Box(modifier = Modifier.weight(1f)) {
                val catActive = selectedCategory != "All"
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (catActive) AccentCyan.copy(alpha = 0.16f) else BgCard)
                        .border(1.dp, if (catActive) AccentCyan else BorderSubtle, RoundedCornerShape(12.dp))
                        .clickable { categoryMenuOpen = true }
                        .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (selectedCategory == "All") "Category: All" else selectedCategory,
                        color = if (catActive) AccentCyan else TextPrimary,
                        fontSize = 11.5.sp,
                        fontWeight = if (catActive) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        Icons.Default.ArrowDropDown,
                        contentDescription = "Select Category",
                        tint = if (catActive) AccentCyan else TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                DropdownMenu(
                    expanded = categoryMenuOpen,
                    onDismissRequest = { categoryMenuOpen = false },
                    modifier = Modifier.background(BgCard).heightIn(max = 320.dp)
                ) {
                    categories.forEach { cat ->
                        val isSel = cat == selectedCategory
                        DropdownMenuItem(
                            text = {
                                Text(
                                    cat,
                                    color = if (isSel) AccentCyan else TextPrimary,
                                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal,
                                    fontSize = 13.sp
                                )
                            },
                            onClick = {
                                categoryMenuOpen = false
                                onSelectCategory(cat)
                            }
                        )
                    }
                }
            }

            // Language Selector
            if (languages.size > 1) {
                Box(modifier = Modifier.weight(1f)) {
                    val langActive = selectedLanguage != "All"
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (langActive) AccentIndigo.copy(alpha = 0.22f) else BgCard)
                            .border(1.dp, if (langActive) AccentIndigo else BorderSubtle, RoundedCornerShape(12.dp))
                            .clickable { languageMenuOpen = true }
                            .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (selectedLanguage == "All") "Language: All" else selectedLanguage,
                            color = if (langActive) AccentIndigo else TextPrimary,
                            fontSize = 11.5.sp,
                            fontWeight = if (langActive) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            Icons.Default.ArrowDropDown,
                            contentDescription = "Select Language",
                            tint = if (langActive) AccentIndigo else TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = languageMenuOpen,
                        onDismissRequest = { languageMenuOpen = false },
                        modifier = Modifier.background(BgCard).heightIn(max = 320.dp)
                    ) {
                        languages.forEach { lang ->
                            val isSel = lang == selectedLanguage
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (lang == "All") "All Languages" else lang,
                                        color = if (isSel) AccentIndigo else TextPrimary,
                                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal,
                                        fontSize = 13.sp
                                    )
                                },
                                onClick = {
                                    languageMenuOpen = false
                                    onSelectLanguage(lang)
                                }
                            )
                        }
                    }
                }
            }

            if (hasActiveFilter) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(BgElevated)
                        .border(1.dp, BorderSubtle, RoundedCornerShape(10.dp))
                        .clickable {
                            onSelectCategory("All")
                            onSelectLanguage("All")
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = "Clear Filters",
                        tint = TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        // Quick -24h .. +36h Time Jump Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(jumpChipScroll)
                .padding(horizontal = 14.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            JUMP_OFFSETS.forEach { hr ->
                val isSelected = when (hr) {
                    0 -> abs(timelineScroll.value - nowOffsetPx) < (pxPerHour * 1.5f)
                    -LOOKBACK_HOURS -> timelineScroll.value < (pxPerHour * 2f)
                    HORIZON_HOURS -> timelineScroll.maxValue > 0 && timelineScroll.value >= timelineScroll.maxValue - (pxPerHour * 2f)
                    else -> currentHourOffset in (hr - 2)..(hr + 2)
                }
                val label = when {
                    hr == 0 -> "NOW"
                    hr < 0 -> "${hr}h"
                    else -> "+${hr}h"
                }
                val chipAccent = if (hr == 0) AccentLive else AccentCyan
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isSelected) chipAccent.copy(alpha = 0.2f) else BgElevated)
                        .border(
                            width = 1.dp,
                            color = if (isSelected) chipAccent else BorderSubtle,
                            shape = RoundedCornerShape(16.dp)
                        )
                        .clickable {
                            scope.launch {
                                val targetPx = when (hr) {
                                    -LOOKBACK_HOURS -> 0
                                    0 -> initialLiveScrollPx.coerceIn(0, timelineScroll.maxValue)
                                    HORIZON_HOURS -> timelineScroll.maxValue
                                    else -> (nowOffsetPx + hr * pxPerHour).toInt().coerceIn(0, timelineScroll.maxValue)
                                }
                                timelineScroll.animateScrollTo(targetPx)
                            }
                        }
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                ) {
                    Text(
                        label,
                        color = if (isSelected) chipAccent else TextSecondary,
                        fontSize = 11.5.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }

        if (isRefreshing) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth().height(2.dp),
                color = AccentCyan,
                trackColor = BgDeep,
                gapSize = 0.dp
            )
        } else {
            Spacer(Modifier.height(2.dp))
        }

        // Wrapper Box hosts BOTH the Ruler + LazyColumn AND one unbroken top-to-bottom red LIVE line
        androidx.compose.foundation.layout.BoxWithConstraints(
            modifier = Modifier.weight(1f).fillMaxWidth()
        ) {
            val channelColPx = with(density) { CHANNEL_COL_WIDTH.toPx() }
            val viewportTimelinePx = with(density) { (maxWidth - CHANNEL_COL_WIDTH).toPx() }

            Column(modifier = Modifier.fillMaxSize()) {
                // Sticky Header Row: "CHANNEL | SHOW" corner + synced horizontal Time Ruler
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(HEADER_HEIGHT)
                        .background(BgSurface)
                ) {
                    Row(
                        modifier = Modifier
                            .width(CHANNEL_COL_WIDTH)
                            .fillMaxHeight()
                            .background(BgSurface)
                            .border(0.5.dp, BorderSubtle),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.width(LOGO_COL_WIDTH), contentAlignment = Alignment.Center) {
                            Text("CHANNEL", color = TextSecondary, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.4.sp)
                        }
                        Box(modifier = Modifier.width(POSTER_COL_WIDTH), contentAlignment = Alignment.Center) {
                            Text("POSTER", color = TextSecondary, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.4.sp)
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .horizontalScroll(timelineScroll)
                    ) {
                        Box(modifier = Modifier.width(totalWidthDp).fillMaxHeight()) {
                            // Subtle tint behind past portion of ruler
                            Box(
                                modifier = Modifier
                                    .width(nowOffsetDp)
                                    .fillMaxHeight()
                                    .background(Color.Black.copy(alpha = 0.28f))
                            )
                            ticks.forEach { (tickMs, label, highlight) ->
                                val offsetX = (((tickMs - timelineStartMs) / 60_000f) * DP_PER_MINUTE).dp
                                Row(
                                    modifier = Modifier
                                        .offset(x = offsetX)
                                        .fillMaxHeight()
                                        .padding(start = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(if (highlight) 2.dp else 1.dp)
                                            .fillMaxHeight(if (highlight) 1f else 0.45f)
                                            .background(if (highlight) AccentCyan.copy(alpha = 0.8f) else BorderSubtle)
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        label,
                                        color = when {
                                            tickMs < nowMs -> TextMuted
                                            highlight -> AccentCyan
                                            else -> TextSecondary
                                        },
                                        fontSize = if (highlight) 10.sp else 10.5.sp,
                                        fontWeight = if (highlight) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1
                                    )
                                }
                            }
                            // "NOW" badge anchored directly on the red live line inside the ruler
                            Box(
                                modifier = Modifier
                                    .offset(x = nowOffsetDp - 18.dp)
                                    .align(Alignment.BottomStart)
                                    .padding(bottom = 3.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(AccentLive)
                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                            ) {
                                Text("LIVE", color = Color.White, fontSize = 7.5.sp, lineHeight = 9.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }

                HorizontalDivider(color = BorderSubtle)

                // Vertically scrolling channels with STICKY Logo + Dynamic Sharp Poster + SYNCED horizontal timeline
                if (channels.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                if (hasActiveFilter) "No channels match this filter." else "No channels loaded yet.",
                                color = TextMuted
                            )
                            if (hasActiveFilter) {
                                TextButton(onClick = {
                                    onSelectCategory("All")
                                    onSelectLanguage("All")
                                }) {
                                    Text("Reset Filters", color = AccentCyan, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentPadding = PaddingValues(bottom = 12.dp)
                    ) {
                        items(channels.take(250), key = { "epg_grid_${it.id}" }) { ch ->
                            val programs = remember(ch.id, upcomingEpg, nowMs) {
                                upcomingLookup(ch, upcomingEpg, nowMs)
                            }
                            val latestEndMs = programs.maxOfOrNull { it.endMs } ?: 0L
                            val earliestStartMs = programs.minOfOrNull { it.startMs } ?: Long.MAX_VALUE
                            val needsExtendedFetch = ch.isJioChannel && (
                                programs.isEmpty() ||
                                    latestEndMs < nowMs + 34L * 3600_000L ||
                                    earliestStartMs > nowMs - 12L * 3600_000L
                                )
                            LaunchedEffect(ch.id, needsExtendedFetch) {
                                if (needsExtendedFetch) {
                                    // Debounce so fast scrolling past rows doesn't fire a prefetch storm.
                                    kotlinx.coroutines.delay(600)
                                    onPrefetchExtendedEpg(ch)
                                }
                            }

                            // Dynamically pick the program visible right beside the poster column
                            val focusedProgram = remember(programs, focusedTimeMs) {
                                programs.firstOrNull { focusedTimeMs in it.startMs until it.endMs }
                                    ?: programs.firstOrNull { it.endMs > focusedTimeMs }
                                    ?: programs.lastOrNull()
                            }

                            val isChannelPlaying = ch.id == activeChannelId
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(ROW_HEIGHT)
                                    .background(if (isChannelPlaying) AccentCyan.copy(alpha = 0.08f) else BgDeep)
                            ) {
                                // STICKY Channel Logo + Name + Dynamic SHARP Rectangular Program Poster
                                Row(
                                    modifier = Modifier
                                        .width(CHANNEL_COL_WIDTH)
                                        .fillMaxHeight()
                                        .background(if (isChannelPlaying) AccentCyan.copy(alpha = 0.22f) else BgCard)
                                        .border(
                                            width = if (isChannelPlaying) 1.4.dp else 0.5.dp,
                                            color = if (isChannelPlaying) AccentCyan else BorderSubtle
                                        )
                                        .clickable { onPlayLive(ch) },
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(modifier = Modifier.width(LOGO_COL_WIDTH).fillMaxHeight()) {
                                        if (isChannelPlaying) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.CenterStart)
                                                    .width(3.dp)
                                                    .fillMaxHeight()
                                                    .background(AccentCyan)
                                            )
                                        }
                                        Column(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(horizontal = 3.dp, vertical = 4.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            ChannelLogoBox(ch, sizeDp = 34, isHighlighted = isChannelPlaying)
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                ch.name,
                                                color = if (isChannelPlaying) AccentCyan else TextPrimary,
                                                fontSize = 8.5.sp,
                                                lineHeight = 9.5.sp,
                                                fontWeight = if (isChannelPlaying) FontWeight.Bold else FontWeight.SemiBold,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                            )
                                            if (isChannelPlaying) {
                                                Text("PLAYING", color = AccentCyan, fontSize = 6.5.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                                            }
                                        }
                                    }

                                    // Dynamic slightly rounded 16:9 program poster (zero clipping, fallback to logo on error)
                                    Box(
                                        modifier = Modifier
                                            .width(POSTER_COL_WIDTH)
                                            .fillMaxHeight()
                                            .padding(horizontal = 3.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .width(POSTER_IMG_WIDTH)
                                                .height(POSTER_IMG_HEIGHT)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(POSTER_BG)
                                                .border(0.5.dp, BorderSubtle.copy(alpha = 0.7f), RoundedCornerShape(6.dp)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            val posterUrl = focusedProgram?.posterUrl.orEmpty()
                                            var posterFailed by remember(posterUrl) { mutableStateOf(false) }
                                            if (posterUrl.isNotBlank() && !posterFailed) {
                                                val posterReq = remember(posterUrl, posterPxW, posterPxH) {
                                                    coil.request.ImageRequest.Builder(appCtx)
                                                        .data(posterUrl)
                                                        .size(posterPxW, posterPxH)
                                                        .precision(coil.size.Precision.INEXACT)
                                                        .build()
                                                }
                                                AsyncImage(
                                                    model = posterReq,
                                                    contentDescription = focusedProgram?.title,
                                                    contentScale = ContentScale.Fit,
                                                    onError = { posterFailed = true },
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            } else if (ch.logoUrl.isNotBlank()) {
                                                val logoReq = remember(ch.logoUrl, posterPxH) {
                                                    coil.request.ImageRequest.Builder(appCtx)
                                                        .data(ch.logoUrl)
                                                        .size(posterPxH, posterPxH)
                                                        .precision(coil.size.Precision.INEXACT)
                                                        .build()
                                                }
                                                AsyncImage(
                                                    model = logoReq,
                                                    contentDescription = ch.name,
                                                    contentScale = ContentScale.Fit,
                                                    modifier = Modifier.fillMaxSize().padding(4.dp).alpha(0.5f)
                                                )
                                            }
                                        }
                                    }
                                }

                                // Synced Horizontal Timeline (-24h past .. NOW .. +36h future, viewport-culled to prevent OOM)
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .horizontalScroll(timelineScroll)
                                        .border(0.5.dp, BorderSubtle.copy(alpha = 0.35f))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(totalWidthDp)
                                            .fillMaxHeight()
                                    ) {
                                        if (programs.isEmpty()) {
                                            Box(
                                                modifier = Modifier
                                                    .offset(x = nowOffsetDp)
                                                    .fillMaxHeight()
                                                    .padding(start = 12.dp),
                                                contentAlignment = Alignment.CenterStart
                                            ) {
                                                Text(
                                                    if (ch.isJioChannel) "Loading guide..." else "No guide data",
                                                    color = TextMuted,
                                                    fontSize = 11.sp
                                                )
                                            }
                                        } else {
                                            val cullStart = maxOf(timelineStartMs, renderWindowStartMs)
                                            val cullEnd = minOf(timelineEndMs, renderWindowEndMs)
                                            programs.forEachIndexed { idx, prog ->
                                                if (prog.endMs <= cullStart || prog.startMs >= cullEnd) return@forEachIndexed
                                                val visStart = maxOf(prog.startMs, timelineStartMs)
                                                val nextStart = programs.getOrNull(idx + 1)?.startMs ?: timelineEndMs
                                                val visEnd = minOf(prog.endMs, nextStart, timelineEndMs)
                                                if (visEnd <= visStart) return@forEachIndexed
                                                val durationMins = (visEnd - visStart) / 60_000f
                                                val startOffsetDp = (((visStart - timelineStartMs) / 60_000f) * DP_PER_MINUTE).dp
                                                val cardWidthDp = (durationMins * DP_PER_MINUTE).dp - 3.dp
                                                if (cardWidthDp < 12.dp) return@forEachIndexed
                                                val isLive = prog.isLiveAt(nowMs)
                                                val isPast = prog.endMs <= nowMs
                                                val canCatchup = EpgCatchupPolicy.isPlayableCatchup(ch, prog, nowMs)
                                                val isPastDisabled = isPast && !canCatchup
                                                val isUltraNarrow = cardWidthDp < 58.dp
                                                val isNarrow = cardWidthDp < 92.dp
                                                val timeLabel = formatCompactRange(
                                                    prog.startMs, prog.endMs, currentDayOfYear,
                                                    dayFmt, timeFmt, timeNoPeriodFmt, scratchCal
                                                )
                                                val hasReminder = !isLive && !isPast && reminderById.containsKey(
                                                    ProgramReminderManager.buildReminderId(ch.id, prog.startMs)
                                                )

                                                Column(
                                                    modifier = Modifier
                                                        .offset(x = startOffsetDp)
                                                        .width(cardWidthDp)
                                                        .fillMaxHeight()
                                                        .padding(vertical = 4.dp)
                                                        .alpha(if (isPastDisabled) 0.45f else 1f)
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .background(
                                                            when {
                                                                isLive -> AccentCyan.copy(alpha = 0.17f)
                                                                isPastDisabled -> Color(0xFF23262B)
                                                                canCatchup -> BgElevated.copy(alpha = 0.92f)
                                                                hasReminder -> AccentAmber.copy(alpha = 0.14f)
                                                                else -> BgElevated.copy(alpha = 0.86f)
                                                            }
                                                        )
                                                        .border(
                                                            width = if (isLive || hasReminder) 1.2.dp else 0.7.dp,
                                                            color = when {
                                                                isLive -> AccentCyan
                                                                isPastDisabled -> BorderSubtle.copy(alpha = 0.5f)
                                                                canCatchup -> AccentGreen.copy(alpha = 0.55f)
                                                                hasReminder -> AccentAmber.copy(alpha = 0.85f)
                                                                else -> BorderSubtle
                                                            },
                                                            shape = RoundedCornerShape(6.dp)
                                                        )
                                                        .clickable { selectedProgramPair = ch to prog }
                                                        .padding(
                                                            horizontal = if (isUltraNarrow) 4.dp else 6.dp,
                                                            vertical = 5.dp
                                                        ),
                                                    horizontalAlignment = if (cardWidthDp < 28.dp) Alignment.CenterHorizontally else Alignment.Start,
                                                    verticalArrangement = if (cardWidthDp < 28.dp) Arrangement.Center else Arrangement.SpaceBetween
                                                ) {
                                                    if (cardWidthDp < 28.dp) {
                                                        if (isLive) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .size(7.dp)
                                                                    .clip(RoundedCornerShape(4.dp))
                                                                    .background(AccentLive)
                                                            )
                                                        } else {
                                                            Text("•", color = TextMuted, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                                        }
                                                    } else if (isUltraNarrow) {
                                                        Text(
                                                            prog.title,
                                                            color = if (isPastDisabled) TextMuted else TextPrimary,
                                                            fontSize = 9.5.sp,
                                                            lineHeight = 11.5.sp,
                                                            fontWeight = if (isLive) FontWeight.SemiBold else FontWeight.Medium,
                                                            maxLines = 3,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.fillMaxWidth()
                                                        )
                                                        if (isLive) {
                                                            LinearProgressIndicator(
                                                                progress = { prog.progressAt(nowMs) },
                                                                modifier = Modifier.fillMaxWidth().height(2.dp).clip(RoundedCornerShape(2.dp)),
                                                                color = AccentCyan,
                                                                trackColor = BgCard,
                                                                gapSize = 0.dp,
                                                                drawStopIndicator = {}
                                                            )
                                                        }
                                                    } else if (isNarrow) {
                                                        Text(
                                                            prog.title,
                                                            color = if (isPastDisabled) TextMuted else TextPrimary,
                                                            fontSize = 10.5.sp,
                                                            lineHeight = 12.5.sp,
                                                            fontWeight = if (isLive) FontWeight.SemiBold else FontWeight.Medium,
                                                            maxLines = 2,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.fillMaxWidth()
                                                        )
                                                        if (isLive) {
                                                            LinearProgressIndicator(
                                                                progress = { prog.progressAt(nowMs) },
                                                                modifier = Modifier.fillMaxWidth().height(2.5.dp).clip(RoundedCornerShape(2.dp)),
                                                                color = AccentCyan,
                                                                trackColor = BgCard,
                                                                gapSize = 0.dp,
                                                                drawStopIndicator = {}
                                                            )
                                                        } else {
                                                            Text(
                                                                formatCompactTime(prog.startMs, true, timeFmt, timeNoPeriodFmt),
                                                                color = if (canCatchup) AccentGreen else TextMuted,
                                                                fontSize = 9.sp,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        }
                                                    } else {
                                                        Text(
                                                            prog.title,
                                                            color = if (isPastDisabled) TextMuted else TextPrimary,
                                                            fontSize = 11.5.sp,
                                                            lineHeight = 13.5.sp,
                                                            fontWeight = if (isLive) FontWeight.SemiBold else FontWeight.Medium,
                                                            maxLines = 2,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.fillMaxWidth()
                                                        )
                                                        Column(modifier = Modifier.fillMaxWidth()) {
                                                            Row(
                                                                verticalAlignment = Alignment.CenterVertically,
                                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                            ) {
                                                                if (isLive) {
                                                                    Box(
                                                                        modifier = Modifier
                                                                            .clip(RoundedCornerShape(3.dp))
                                                                            .background(AccentLive)
                                                                            .padding(horizontal = 3.5.dp, vertical = 0.5.dp)
                                                                    ) {
                                                                        Text("LIVE", color = Color.White, fontSize = 7.sp, lineHeight = 8.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                                                    }
                                                                } else if (canCatchup) {
                                                                    Icon(
                                                                        Icons.Default.History,
                                                                        contentDescription = "Catch-up available",
                                                                        tint = AccentGreen,
                                                                        modifier = Modifier.size(11.dp)
                                                                    )
                                                                } else if (hasReminder) {
                                                                    Icon(
                                                                        Icons.Default.NotificationsActive,
                                                                        contentDescription = "Reminder set",
                                                                        tint = AccentAmber,
                                                                        modifier = Modifier.size(11.dp)
                                                                    )
                                                                }
                                                                Text(
                                                                    timeLabel,
                                                                    color = when {
                                                                        isLive -> AccentCyan
                                                                        canCatchup -> AccentGreen
                                                                        isPastDisabled -> TextMuted
                                                                        hasReminder -> AccentAmber
                                                                        else -> TextSecondary
                                                                    },
                                                                    fontSize = 9.5.sp,
                                                                    maxLines = 1,
                                                                    overflow = TextOverflow.Ellipsis
                                                                )
                                                            }
                                                            if (isLive) {
                                                                Spacer(Modifier.height(2.5.dp))
                                                                LinearProgressIndicator(
                                                                    progress = { prog.progressAt(nowMs) },
                                                                    modifier = Modifier.fillMaxWidth().height(2.5.dp).clip(RoundedCornerShape(2.dp)),
                                                                    color = AccentCyan,
                                                                    trackColor = BgCard,
                                                                    gapSize = 0.dp,
                                                                    drawStopIndicator = {}
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            HorizontalDivider(color = BorderSubtle.copy(alpha = 0.45f))
                        }
                    }
                }
            }

            // Single unbroken vertical RED LIVE line (layout-phase offset = zero recomposition on scroll!)
            Box(
                modifier = Modifier
                    .offset {
                        val relPx = nowOffsetPx - timelineScroll.value
                        val visible = relPx >= 0f && relPx <= viewportTimelinePx
                        androidx.compose.ui.unit.IntOffset(
                            x = if (visible) (channelColPx + relPx).toInt() else -100,
                            y = 0
                        )
                    }
                    .width(2.dp)
                    .fillMaxHeight()
                    .background(AccentLive)
            )
        }
    }

    selectedProgramPair?.let { (ch, prog) ->
        val isLive = prog.isLiveAt(nowMs)
        val isPast = prog.endMs <= nowMs
        val canCatchup = EpgCatchupPolicy.isPlayableCatchup(ch, prog, nowMs)
        val isUpcoming = !isLive && prog.startMs > nowMs
        val durationMin = ((prog.endMs - prog.startMs) / 60_000L).coerceAtLeast(1L)
        val existingReminder = reminderById[ProgramReminderManager.buildReminderId(ch.id, prog.startMs)]
        var selectedLead by remember(ch.id, prog.startMs) {
            mutableIntStateOf(existingReminder?.leadMinutes ?: 5)
        }
        AlertDialog(
            onDismissRequest = { selectedProgramPair = null },
            containerColor = BgCard,
            title = {
                Column {
                    Text(ch.name, color = AccentCyan, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Text(prog.title, color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (prog.posterUrl.isNotBlank()) {
                        val dlgPosterReq = remember(prog.posterUrl) {
                            coil.request.ImageRequest.Builder(appCtx)
                                .data(prog.posterUrl)
                                .size(640, 360)
                                .precision(coil.size.Precision.INEXACT)
                                .build()
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(POSTER_BG)
                                .border(0.7.dp, BorderSubtle, RoundedCornerShape(8.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            AsyncImage(
                                model = dlgPosterReq,
                                contentDescription = prog.title,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                    Text(
                        "${fullDayFmt.format(Date(prog.startMs))} – ${timeFmt.format(Date(prog.endMs))} • $durationMin min" +
                            when {
                                isLive -> " • LIVE NOW"
                                canCatchup -> " • CATCH-UP"
                                isPast -> " • ENDED"
                                else -> ""
                            },
                        color = when {
                            isLive -> AccentLive
                            canCatchup -> AccentGreen
                            isPast -> TextMuted
                            else -> TextSecondary
                        },
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                    if (prog.category.isNotBlank()) {
                        MiniBadge(prog.category, AccentCyan)
                    }
                    if (prog.description.isNotBlank()) {
                        Text(prog.description, color = TextSecondary, fontSize = 13.sp)
                    } else if (isPast && !canCatchup) {
                        Text("Catch-up playback is not available for this show on ${ch.name}.", color = TextMuted, fontSize = 12.5.sp)
                    } else if (canCatchup) {
                        Text("Tap Watch Catch-up below to play this past program.", color = AccentGreen, fontSize = 12.5.sp)
                    } else {
                        Text("Upcoming broadcast on ${ch.name}.", color = TextMuted, fontSize = 12.5.sp)
                    }

                    if (isUpcoming) {
                        HorizontalDivider(color = BorderSubtle.copy(alpha = 0.6f))
                        if (existingReminder != null) {
                            val leadText = if (existingReminder.leadMinutes <= 0) "at start" else "${existingReminder.leadMinutes} min before"
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Default.NotificationsActive,
                                    contentDescription = null,
                                    tint = AccentAmber,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    "Reminder active ($leadText)",
                                    color = AccentAmber,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    onCancelReminder(existingReminder.id)
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.Close, contentDescription = null, tint = AccentLive, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("Cancel Reminder", color = AccentLive, fontWeight = FontWeight.SemiBold)
                            }
                        } else {
                            val ctx = androidx.compose.ui.platform.LocalContext.current
                            val hasNotifPerm = ProgramReminderManager.hasNotificationPermission(ctx)
                            if (!hasNotifPerm) {
                                Text(
                                    "Notifications are off — enable them in App Settings to get reminders.",
                                    color = AccentLive,
                                    fontSize = 11.5.sp
                                )
                                OutlinedButton(
                                    onClick = { ProgramReminderManager.openAppNotificationSettings(ctx) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Open Notification Settings", color = AccentCyan, fontWeight = FontWeight.SemiBold)
                                }
                            } else {
                                Text("Notify me:", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(0 to "At start", 5 to "5m before", 15 to "15m before").forEach { (mins, label) ->
                                        FilterChip(
                                            selected = selectedLead == mins,
                                            onClick = { selectedLead = mins },
                                            label = { Text(label, fontSize = 11.sp) }
                                        )
                                    }
                                }
                                OutlinedButton(
                                    onClick = {
                                        onSetReminder(ch, prog, selectedLead)
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Default.NotificationsNone, contentDescription = null, tint = AccentAmber, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Set Reminder", color = AccentAmber, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = if (canCatchup) AccentGreen else AccentCyan),
                    onClick = {
                        selectedProgramPair = null
                        if (canCatchup) onPlayCatchup(ch, prog) else onPlayLive(ch)
                    }
                ) {
                    Icon(if (canCatchup) Icons.Default.History else Icons.Default.PlayArrow, contentDescription = null, tint = BgDeep, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        when {
                            canCatchup -> "Watch Catch-up"
                            isLive -> "Watch Live"
                            else -> "Open Channel"
                        },
                        color = BgDeep,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedProgramPair = null }) {
                    Text("Close", color = TextSecondary)
                }
            }
        )
    }
}
