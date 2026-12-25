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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jiom3u.app.model.Channel
import com.jiom3u.app.model.EpgProgram
import com.jiom3u.app.ui.theme.AccentCyan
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

private const val HORIZON_HOURS = 48
private const val DP_PER_MINUTE = 3.0f // 180.dp per hour
private val CHANNEL_COL_WIDTH = 110.dp
private val ROW_HEIGHT = 68.dp
private val HEADER_HEIGHT = 38.dp
private val JUMP_HOURS = listOf(0, 6, 12, 24, 36, 48)

@Composable
fun EpgScreen(
    channels: List<Channel>,
    upcomingEpg: Map<String, List<EpgProgram>>,
    isRefreshing: Boolean = false,
    upcomingLookup: (Channel, Map<String, List<EpgProgram>>, Long) -> List<EpgProgram>,
    onPrefetchExtendedEpg: (Channel) -> Unit,
    onRefreshGuide: (List<Channel>) -> Unit,
    onPlayLive: (Channel) -> Unit
) {
    // Anchor timeline strictly at LIVE NOW (no past programs shown before Live)
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000L)
            nowMs = System.currentTimeMillis()
        }
    }

    val timelineEndMs = nowMs + HORIZON_HOURS * 3600_000L
    val totalMinutes = HORIZON_HOURS * 60f
    val totalWidthDp: Dp = (totalMinutes * DP_PER_MINUTE).dp

    // Single shared horizontal scroll state keeps ruler + ALL channel rows perfectly synced
    val timelineScroll = rememberScrollState()
    val jumpChipScroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val pxPerHour = with(density) { (60f * DP_PER_MINUTE).dp.toPx() }

    val timeFmt = remember { SimpleDateFormat("hh:mm a", Locale.getDefault()) }
    val dayFmt = remember { SimpleDateFormat("EEE", Locale.getDefault()) }
    val fullDayFmt = remember { SimpleDateFormat("EEE, hh:mm a", Locale.getDefault()) }

    var selectedProgramPair by remember { mutableStateOf<Pair<Channel, EpgProgram>?>(null) }

    val currentDayOfYear = remember(nowMs) {
        Calendar.getInstance().apply { timeInMillis = nowMs }.get(Calendar.DAY_OF_YEAR)
    }

    // Build 30-minute ruler ticks starting strictly from NOW onwards across full 48h
    val ticks = remember(nowMs) {
        val list = mutableListOf<Triple<Long, String, Boolean>>()
        list.add(Triple(nowMs, "LIVE NOW", true))
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        val minute = cal.get(Calendar.MINUTE)
        val addMins = if (minute < 30) 30 - minute else 60 - minute
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        cal.add(Calendar.MINUTE, addMins)

        while (cal.timeInMillis <= timelineEndMs) {
            val t = cal.timeInMillis
            val isMidnight = cal.get(Calendar.HOUR_OF_DAY) == 0 && cal.get(Calendar.MINUTE) == 0
            val isNextDay = cal.get(Calendar.DAY_OF_YEAR) != currentDayOfYear
            val label = when {
                isMidnight && isNextDay -> "${dayFmt.format(Date(t))} 12 AM"
                isNextDay -> "${dayFmt.format(Date(t))} ${timeFmt.format(Date(t))}"
                else -> timeFmt.format(Date(t))
            }
            list.add(Triple(t, label, isMidnight && isNextDay))
            cal.add(Calendar.MINUTE, 30)
        }
        list
    }

    val currentHourOffset = if (pxPerHour > 0f) (timelineScroll.value / pxPerHour).toInt() else 0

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
                Text("Next ${HORIZON_HOURS}h • Swipe right or tap jump chips • Channels pinned", style = MaterialTheme.typography.bodySmall)
            }
            if (timelineScroll.value > 120) {
                Text(
                    "LIVE",
                    color = Color.White,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(AccentLive)
                        .clickable { scope.launch { timelineScroll.animateScrollTo(0) } }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
            IconButton(onClick = { onRefreshGuide(channels) }) {
                Icon(Icons.Default.Refresh, contentDescription = "Refresh 48h Guide", tint = AccentCyan)
            }
        }

        // Quick 48h Time Jump Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(jumpChipScroll)
                .padding(horizontal = 14.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            JUMP_HOURS.forEach { hr ->
                val isSelected = when (hr) {
                    0 -> timelineScroll.value < (pxPerHour * 2f)
                    HORIZON_HOURS -> timelineScroll.maxValue > 0 && timelineScroll.value >= timelineScroll.maxValue - (pxPerHour * 2f)
                    else -> currentHourOffset in (hr - 2)..(hr + 3)
                }
                val label = when (hr) {
                    0 -> "Now"
                    else -> "+${hr}h"
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isSelected) AccentCyan.copy(alpha = 0.2f) else BgElevated)
                        .border(
                            width = 1.dp,
                            color = if (isSelected) AccentCyan else BorderSubtle,
                            shape = RoundedCornerShape(16.dp)
                        )
                        .clickable {
                            scope.launch {
                                val targetPx = if (hr == HORIZON_HOURS) {
                                    timelineScroll.maxValue
                                } else {
                                    (hr * pxPerHour).toInt().coerceIn(0, timelineScroll.maxValue)
                                }
                                timelineScroll.animateScrollTo(targetPx)
                            }
                        }
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                ) {
                    Text(
                        label,
                        color = if (isSelected) AccentCyan else TextSecondary,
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
                trackColor = BgDeep
            )
        } else {
            Spacer(Modifier.height(2.dp))
        }

        // Sticky Header Row: "Channel" corner + synced horizontal Time Ruler
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(HEADER_HEIGHT)
                .background(BgSurface)
        ) {
            Box(
                modifier = Modifier
                    .width(CHANNEL_COL_WIDTH)
                    .fillMaxHeight()
                    .background(BgSurface)
                    .border(0.5.dp, BorderSubtle),
                contentAlignment = Alignment.Center
            ) {
                Text("CHANNELS", color = TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp)
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .horizontalScroll(timelineScroll)
            ) {
                Box(modifier = Modifier.width(totalWidthDp).fillMaxHeight()) {
                    ticks.forEachIndexed { idx, (tickMs, label, highlight) ->
                        val offsetX = (((tickMs - nowMs) / 60_000f) * DP_PER_MINUTE).dp
                        Row(
                            modifier = Modifier
                                .offset(x = offsetX)
                                .fillMaxHeight()
                                .padding(start = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(if (idx == 0 || highlight) 2.dp else 1.dp)
                                    .fillMaxHeight(if (idx == 0 || highlight) 1f else 0.45f)
                                    .background(
                                        when {
                                            idx == 0 -> AccentLive
                                            highlight -> AccentCyan.copy(alpha = 0.8f)
                                            else -> BorderSubtle
                                        }
                                    )
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                label,
                                color = when {
                                    idx == 0 -> AccentLive
                                    highlight -> AccentCyan
                                    else -> TextSecondary
                                },
                                fontSize = if (idx == 0 || highlight) 10.5.sp else 11.sp,
                                fontWeight = if (idx == 0 || highlight) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = BorderSubtle)

        // Vertically scrolling channels with STICKY left logo/name column + SYNCED horizontal timeline
        if (channels.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No channels loaded yet.", color = TextMuted)
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(bottom = 12.dp)
            ) {
                items(channels.take(250), key = { "epg_grid_${it.id}" }) { ch ->
                    // Keyed on upcomingEpg so the row recomposes immediately as offset 0/1/2 data arrives
                    val programs = remember(ch.id, upcomingEpg, nowMs) {
                        upcomingLookup(ch, upcomingEpg, nowMs)
                    }
                    val latestEndMs = programs.maxOfOrNull { it.endMs } ?: 0L
                    val needsExtendedFetch = ch.isJioChannel && (programs.isEmpty() || latestEndMs < nowMs + 40L * 3600_000L)
                    LaunchedEffect(ch.id, needsExtendedFetch) {
                        if (needsExtendedFetch) {
                            onPrefetchExtendedEpg(ch)
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(ROW_HEIGHT)
                            .background(BgDeep)
                    ) {
                        // STICKY Channel Logo + Name Column
                        Column(
                            modifier = Modifier
                                .width(CHANNEL_COL_WIDTH)
                                .fillMaxHeight()
                                .background(BgCard)
                                .border(0.5.dp, BorderSubtle)
                                .clickable { onPlayLive(ch) }
                                .padding(horizontal = 6.dp, vertical = 5.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            ChannelLogoBox(ch, sizeDp = 32)
                            Spacer(Modifier.height(3.dp))
                            Text(
                                ch.name,
                                color = TextPrimary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // Synced Horizontal Timeline starting strictly at LIVE NOW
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
                                            .fillMaxHeight()
                                            .padding(start = 12.dp),
                                        contentAlignment = Alignment.CenterStart
                                    ) {
                                        Text(
                                            if (ch.isJioChannel) "Loading 48h guide..." else "No guide data",
                                            color = TextMuted,
                                            fontSize = 11.sp
                                        )
                                    }
                                } else {
                                    programs.forEach { prog ->
                                        if (prog.endMs <= nowMs || prog.startMs >= timelineEndMs) return@forEach
                                        val visStart = maxOf(prog.startMs, nowMs)
                                        val visEnd = minOf(prog.endMs, timelineEndMs)
                                        val durationMins = ((visEnd - visStart) / 60_000f).coerceAtLeast(10f)
                                        val startOffsetDp = (((visStart - nowMs) / 60_000f) * DP_PER_MINUTE).dp
                                        val widthDp = (durationMins * DP_PER_MINUTE).dp
                                        val isLive = prog.isLiveAt(nowMs)
                                        val progDay = Calendar.getInstance().apply { timeInMillis = prog.startMs }.get(Calendar.DAY_OF_YEAR)
                                        val timeLabel = if (progDay != currentDayOfYear) {
                                            "${dayFmt.format(Date(prog.startMs))} ${timeFmt.format(Date(prog.startMs))}–${timeFmt.format(Date(prog.endMs))}"
                                        } else {
                                            "${timeFmt.format(Date(prog.startMs))}–${timeFmt.format(Date(prog.endMs))}"
                                        }

                                        Column(
                                            modifier = Modifier
                                                .offset(x = startOffsetDp)
                                                .width(widthDp - 3.dp)
                                                .fillMaxHeight()
                                                .padding(vertical = 4.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(
                                                    if (isLive) AccentCyan.copy(alpha = 0.17f) else BgElevated.copy(alpha = 0.86f)
                                                )
                                                .border(
                                                    width = if (isLive) 1.2.dp else 0.7.dp,
                                                    color = if (isLive) AccentCyan else BorderSubtle,
                                                    shape = RoundedCornerShape(8.dp)
                                                )
                                                .clickable { selectedProgramPair = ch to prog }
                                                .padding(horizontal = 8.dp, vertical = 6.dp),
                                            verticalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                if (isLive) {
                                                    Box(
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(3.dp))
                                                            .background(AccentLive)
                                                            .padding(horizontal = 3.dp, vertical = 1.dp)
                                                    ) {
                                                        Text("LIVE", color = Color.White, fontSize = 7.sp, fontWeight = FontWeight.Bold)
                                                    }
                                                }
                                                Text(
                                                    prog.title,
                                                    color = if (isLive) Color.White else TextPrimary,
                                                    fontSize = 11.5.sp,
                                                    fontWeight = if (isLive) FontWeight.SemiBold else FontWeight.Medium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Column {
                                                Text(
                                                    timeLabel,
                                                    color = if (isLive) AccentCyan else TextSecondary,
                                                    fontSize = 9.5.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (isLive) {
                                                    Spacer(Modifier.height(2.dp))
                                                    LinearProgressIndicator(
                                                        progress = { prog.progressAt(nowMs) },
                                                        modifier = Modifier.fillMaxWidth().height(2.5.dp).clip(RoundedCornerShape(2.dp)),
                                                        color = AccentCyan,
                                                        trackColor = BgCard
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                // Live edge line at x = 0
                                Box(
                                    modifier = Modifier
                                        .width(2.dp)
                                        .fillMaxHeight()
                                        .background(AccentLive.copy(alpha = 0.85f))
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = BorderSubtle.copy(alpha = 0.45f))
                }
            }
        }
    }

    selectedProgramPair?.let { (ch, prog) ->
        val isLive = prog.isLiveAt(nowMs)
        val durationMin = ((prog.endMs - prog.startMs) / 60_000L).coerceAtLeast(1L)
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
                    Text(
                        "${fullDayFmt.format(Date(prog.startMs))} – ${timeFmt.format(Date(prog.endMs))} • $durationMin min" +
                            (if (isLive) " • LIVE NOW" else ""),
                        color = if (isLive) AccentLive else TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                    if (prog.category.isNotBlank()) {
                        MiniBadge(prog.category, AccentCyan)
                    }
                    if (prog.description.isNotBlank()) {
                        Text(prog.description, color = TextSecondary, fontSize = 13.sp)
                    } else {
                        Text("Upcoming broadcast on ${ch.name}.", color = TextMuted, fontSize = 12.5.sp)
                    }
                }
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = AccentCyan),
                    onClick = {
                        selectedProgramPair = null
                        onPlayLive(ch)
                    }
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, tint = BgDeep, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (isLive) "Watch Live" else "Open Channel", color = BgDeep, fontWeight = FontWeight.Bold)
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
