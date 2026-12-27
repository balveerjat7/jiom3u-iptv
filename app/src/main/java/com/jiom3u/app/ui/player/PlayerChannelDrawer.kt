package com.jiom3u.app.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.jiom3u.app.model.Channel
import com.jiom3u.app.model.EpgCatchupPolicy
import com.jiom3u.app.model.EpgProgram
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

private const val DRAWER_LOOKBACK_HOURS = EpgCatchupPolicy.DEFAULT_LOOKBACK_HOURS
private const val DRAWER_HORIZON_HOURS = 36
private const val DRAWER_TOTAL_HOURS = DRAWER_LOOKBACK_HOURS + DRAWER_HORIZON_HOURS
private const val DRAWER_DP_PER_MINUTE = 3.2f // Compact 192dp/hour for landscape drawer
private const val DRAWER_CULL_BUFFER_MS = 3L * 3600_000L
private const val DRAWER_CULL_BUCKET_MS = 30L * 60_000L
private val DRAWER_LOGO_WIDTH = 108.dp
private val DRAWER_POSTER_WIDTH = 74.dp
private val DRAWER_POSTER_IMG_W = 68.dp
private val DRAWER_POSTER_IMG_H = 38.dp // exact 16:9 sharp rectangular poster
private val DRAWER_CHANNEL_WIDTH = DRAWER_LOGO_WIDTH + DRAWER_POSTER_WIDTH
private val DRAWER_ROW_HEIGHT = 58.dp
private val DRAWER_RULER_HEIGHT = 26.dp
private val DRAWER_POSTER_BG = Color(0xFF0F131A)

/**
 * Player channel switcher drawer with Category + Language dropdowns
 * and a horizontally swipeable past+future EPG timeline with a moving red LIVE line.
 */
@Composable
internal fun CategoryChannelSwitcherDrawer(
    channels: List<Channel>,
    currentChannel: Channel,
    selectedLanguage: String,
    onSelectLanguage: (String) -> Unit,
    timeFmt: SimpleDateFormat,
    nowPlayingLookup: (Channel) -> EpgProgram?,
    nextPlayingLookup: (Channel) -> EpgProgram?,
    upcomingEpg: Map<String, List<EpgProgram>> = emptyMap(),
    upcomingLookup: (Channel, Map<String, List<EpgProgram>>, Long) -> List<EpgProgram> = { _, _, _ -> emptyList() },
    onPrefetchEpg: (Channel) -> Unit,
    onPrefetchExtendedEpg: (Channel) -> Unit = onPrefetchEpg,
    onDismiss: () -> Unit,
    onSelectChannel: (Channel) -> Unit,
    onPlayCatchup: (Channel, EpgProgram) -> Unit = { ch, _ -> onSelectChannel(ch) }
) {
    var drawerSearch by remember { mutableStateOf("") }
    var selectedCategory by remember {
        mutableStateOf(currentChannel.group.ifBlank { "All" })
    }
    var showCatMenu by remember { mutableStateOf(false) }
    var showLangMenu by remember { mutableStateOf(false) }

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000L)
            nowMs = System.currentTimeMillis()
        }
    }

    val languages = remember(channels) {
        val langs = channels.map { it.language }.filter { it.isNotBlank() }.distinct().sorted()
        listOf("All") + langs
    }
    val effectiveLanguage = if (languages.any { it.equals(selectedLanguage, ignoreCase = true) }) selectedLanguage else "All"

    val langFiltered = remember(channels, effectiveLanguage, drawerSearch) {
        val q = drawerSearch.trim()
        channels.filter { ch ->
            (effectiveLanguage == "All" || ch.language.equals(effectiveLanguage, ignoreCase = true)) &&
                (q.isBlank() || ch.name.contains(q, ignoreCase = true) || ch.group.contains(q, ignoreCase = true))
        }
    }

    val categories = remember(langFiltered) {
        val groups = langFiltered.map { it.group }.filter { it.isNotBlank() }.distinct().sorted()
        val hasFavs = langFiltered.any { it.isFavorite }
        buildList {
            add("All")
            if (hasFavs) add("Favorites")
            addAll(groups)
        }
    }
    val effectiveCategory = if (selectedCategory in categories) selectedCategory else "All"

    val shownChannels = remember(langFiltered, effectiveCategory) {
        when (effectiveCategory) {
            "All" -> langFiltered
            "Favorites" -> langFiltered.filter { it.isFavorite }
            else -> langFiltered.filter { it.group == effectiveCategory }
        }
    }

    val timelineStartMs = nowMs - DRAWER_LOOKBACK_HOURS * 3600_000L
    val timelineEndMs = nowMs + DRAWER_HORIZON_HOURS * 3600_000L
    val totalWidthDp: Dp = (DRAWER_TOTAL_HOURS * 60f * DRAWER_DP_PER_MINUTE).dp
    val nowOffsetDp: Dp = (DRAWER_LOOKBACK_HOURS * 60f * DRAWER_DP_PER_MINUTE).dp

    val timelineScroll = rememberScrollState()
    val density = LocalDensity.current
    val appCtx = LocalContext.current
    val pxPerMinute = with(density) { DRAWER_DP_PER_MINUTE.dp.toPx() }
    val nowOffsetPx = with(density) { nowOffsetDp.toPx() }
    val posterPxW = with(density) { DRAWER_POSTER_IMG_W.roundToPx().coerceAtLeast(64) }
    val posterPxH = with(density) { DRAWER_POSTER_IMG_H.roundToPx().coerceAtLeast(36) }
    val logoPx = with(density) { 32.dp.roundToPx().coerceAtLeast(32) }
    val leadOffsetPx = with(density) { 48.dp.toPx() }
    val initialLiveScrollPx = (nowOffsetPx - leadOffsetPx).coerceAtLeast(0f).toInt()
    val scope = rememberCoroutineScope()
    val shortTimeFmt = remember { SimpleDateFormat("h:mm a", Locale.getDefault()) }

    LaunchedEffect(Unit) {
        timelineScroll.scrollTo(initialLiveScrollPx)
    }

    val focusedTimeMs by remember(timelineStartMs, pxPerMinute) {
        derivedStateOf {
            val mins = if (pxPerMinute > 0f) timelineScroll.value / pxPerMinute else DRAWER_LOOKBACK_HOURS * 60f
            val rawMs = timelineStartMs + (mins * 60_000f).toLong()
            (rawMs / 300_000L) * 300_000L
        }
    }
    val renderWindowStartMs by remember(timelineStartMs, pxPerMinute) {
        derivedStateOf {
            val mins = if (pxPerMinute > 0f) timelineScroll.value / pxPerMinute else DRAWER_LOOKBACK_HOURS * 60f
            val rawMs = timelineStartMs + (mins * 60_000f).toLong() - DRAWER_CULL_BUFFER_MS
            (rawMs / DRAWER_CULL_BUCKET_MS) * DRAWER_CULL_BUCKET_MS
        }
    }
    val renderWindowEndMs by remember(timelineStartMs, pxPerMinute) {
        derivedStateOf {
            val mins = if (pxPerMinute > 0f) timelineScroll.value / pxPerMinute else DRAWER_LOOKBACK_HOURS * 60f
            val rawMs = timelineStartMs + (mins * 60_000f).toLong() + DRAWER_CULL_BUFFER_MS + 5L * 3600_000L
            (rawMs / DRAWER_CULL_BUCKET_MS) * DRAWER_CULL_BUCKET_MS
        }
    }

    val ticks = remember(nowMs) {
        val list = mutableListOf<Pair<Long, String>>()
        val cal = Calendar.getInstance().apply { timeInMillis = timelineStartMs }
        val min = cal.get(Calendar.MINUTE)
        val add = if (min == 0) 0 else if (min < 30) 30 - min else 60 - min
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        cal.add(Calendar.MINUTE, add)
        while (cal.timeInMillis <= timelineEndMs) {
            if (abs(cal.timeInMillis - nowMs) >= 20 * 60_000L) {
                list.add(cal.timeInMillis to shortTimeFmt.format(Date(cal.timeInMillis)).lowercase(Locale.getDefault()))
            }
            cal.add(Calendar.MINUTE, 30)
        }
        list
    }
    val isAwayFromLive by remember(nowOffsetPx, leadOffsetPx) {
        derivedStateOf { abs(timelineScroll.value - (nowOffsetPx - leadOffsetPx)) > 110f }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.52f))
            .clickable { onDismiss() }
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .fillMaxWidth(0.74f)
                .background(BgCard.copy(alpha = 0.97f))
                .border(1.dp, BorderSubtle)
                .windowInsetsPadding(WindowInsets.statusBars.only(WindowInsetsSides.Top))
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Top + WindowInsetsSides.End))
                .clickable(enabled = false) {}
                .padding(top = 16.dp, bottom = 6.dp)
        ) {
            // Compact single-row header: Title + Category dropdown + Language dropdown + LIVE + Close
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    "Channels & Guide",
                    color = TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )

                // Category dropdown
                Box(modifier = Modifier.weight(1f)) {
                    val catActive = effectiveCategory != "All"
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(28.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (catActive) AccentCyan.copy(alpha = 0.16f) else BgElevated)
                            .border(1.dp, if (catActive) AccentCyan else BorderSubtle, RoundedCornerShape(8.dp))
                            .clickable { showCatMenu = true }
                            .padding(start = 8.dp, end = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            if (effectiveCategory == "All") "All Categories" else effectiveCategory,
                            color = if (catActive) AccentCyan else TextPrimary,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = if (catActive) AccentCyan else TextSecondary, modifier = Modifier.size(16.dp))
                    }
                    DropdownMenu(
                        expanded = showCatMenu,
                        onDismissRequest = { showCatMenu = false },
                        modifier = Modifier.background(BgCard).heightIn(max = 260.dp)
                    ) {
                        categories.forEach { cat ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        cat,
                                        color = if (cat == effectiveCategory) AccentCyan else TextPrimary,
                                        fontWeight = if (cat == effectiveCategory) FontWeight.Bold else FontWeight.Normal,
                                        fontSize = 12.sp
                                    )
                                },
                                onClick = {
                                    showCatMenu = false
                                    selectedCategory = cat
                                }
                            )
                        }
                    }
                }

                // Language dropdown
                if (languages.size > 1) {
                    Box(modifier = Modifier.width(108.dp)) {
                        val langActive = effectiveLanguage != "All"
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(28.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (langActive) AccentIndigo.copy(alpha = 0.2f) else BgElevated)
                                .border(1.dp, if (langActive) AccentIndigo else BorderSubtle, RoundedCornerShape(8.dp))
                                .clickable { showLangMenu = true }
                                .padding(start = 8.dp, end = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                if (effectiveLanguage == "All") "All Lang" else effectiveLanguage,
                                color = if (langActive) AccentIndigo else TextPrimary,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = if (langActive) AccentIndigo else TextSecondary, modifier = Modifier.size(16.dp))
                        }
                        DropdownMenu(
                            expanded = showLangMenu,
                            onDismissRequest = { showLangMenu = false },
                            modifier = Modifier.background(BgCard).heightIn(max = 260.dp)
                        ) {
                            languages.forEach { lang ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            if (lang == "All") "All Languages" else lang,
                                            color = if (lang == effectiveLanguage) AccentIndigo else TextPrimary,
                                            fontWeight = if (lang == effectiveLanguage) FontWeight.Bold else FontWeight.Normal,
                                            fontSize = 12.sp
                                        )
                                    },
                                    onClick = {
                                        showLangMenu = false
                                        onSelectLanguage(lang)
                                    }
                                )
                            }
                        }
                    }
                }

                if (isAwayFromLive) {
                    Text(
                        "LIVE",
                        color = Color.White,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(AccentLive)
                            .clickable { scope.launch { timelineScroll.animateScrollTo(initialLiveScrollPx.coerceIn(0, timelineScroll.maxValue)) } }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = TextSecondary, modifier = Modifier.size(18.dp))
                }
            }

            Spacer(Modifier.height(5.dp))

            // Slim search bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp)
                    .height(30.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(BgElevated)
                    .border(0.7.dp, BorderSubtle, RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Search, contentDescription = null, tint = TextMuted, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(6.dp))
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (drawerSearch.isEmpty()) {
                        Text("Search channel... (${shownChannels.size})", color = TextMuted, fontSize = 11.sp)
                    }
                    BasicTextField(
                        value = drawerSearch,
                        onValueChange = { drawerSearch = it },
                        singleLine = true,
                        textStyle = TextStyle(color = TextPrimary, fontSize = 11.5.sp),
                        cursorBrush = SolidColor(AccentCyan),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (drawerSearch.isNotEmpty()) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = "Clear",
                        tint = TextMuted,
                        modifier = Modifier.size(15.dp).clickable { drawerSearch = "" }
                    )
                }
            }

            Spacer(Modifier.height(5.dp))
            HorizontalDivider(color = BorderSubtle)

            // Synced Ruler + Channel/Poster/EPG rows + single unbroken vertical red LIVE line
            BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                val drawerChannelColPx = with(density) { DRAWER_CHANNEL_WIDTH.toPx() }
                val viewportTimelinePx = with(density) { (maxWidth - DRAWER_CHANNEL_WIDTH).toPx() }

                Column(modifier = Modifier.fillMaxSize()) {
                    // Time Ruler
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(DRAWER_RULER_HEIGHT)
                            .background(BgSurface)
                    ) {
                        Row(
                            modifier = Modifier
                                .width(DRAWER_CHANNEL_WIDTH)
                                .fillMaxHeight()
                                .border(0.5.dp, BorderSubtle),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.width(DRAWER_LOGO_WIDTH), contentAlignment = Alignment.Center) {
                                Text("CHANNEL", color = TextMuted, fontSize = 8.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
                            }
                            Box(modifier = Modifier.width(DRAWER_POSTER_WIDTH), contentAlignment = Alignment.Center) {
                                Text("POSTER", color = TextMuted, fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.4.sp)
                            }
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .horizontalScroll(timelineScroll)
                        ) {
                            Box(modifier = Modifier.width(totalWidthDp).fillMaxHeight()) {
                                Box(
                                    modifier = Modifier
                                        .width(nowOffsetDp)
                                        .fillMaxHeight()
                                        .background(Color.Black.copy(alpha = 0.28f))
                                )
                                ticks.forEach { (tickMs, label) ->
                                    val x = (((tickMs - timelineStartMs) / 60_000f) * DRAWER_DP_PER_MINUTE).dp
                                    Row(
                                        modifier = Modifier.offset(x = x).fillMaxHeight().padding(start = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(modifier = Modifier.width(1.dp).fillMaxHeight(0.45f).background(BorderSubtle))
                                        Spacer(Modifier.width(3.dp))
                                        Text(
                                            label,
                                            color = if (tickMs < nowMs) TextMuted else TextSecondary,
                                            fontSize = 9.sp,
                                            maxLines = 1
                                        )
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .offset(x = nowOffsetDp - 14.dp)
                                        .align(Alignment.BottomStart)
                                        .padding(bottom = 2.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(AccentLive)
                                        .padding(horizontal = 3.dp, vertical = 0.5.dp)
                                ) {
                                    Text("LIVE", color = Color.White, fontSize = 6.5.sp, lineHeight = 8.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, softWrap = false)
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = BorderSubtle)

                    if (shownChannels.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("No channels match this filter", color = TextMuted, fontSize = 12.sp)
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            contentPadding = PaddingValues(bottom = 8.dp)
                        ) {
                            items(shownChannels.take(250), key = { "drw_${it.id}" }) { ch ->
                                val isCurrent = ch.id == currentChannel.id
                                val programs = remember(ch.id, upcomingEpg, nowMs) {
                                    upcomingLookup(ch, upcomingEpg, nowMs)
                                }
                                val nowProg = remember(ch.id, nowMs) { nowPlayingLookup(ch) }
                                val focusedProgram = remember(programs, focusedTimeMs, nowProg) {
                                    programs.firstOrNull { focusedTimeMs in it.startMs until it.endMs }
                                        ?: programs.firstOrNull { it.endMs > focusedTimeMs }
                                        ?: nowProg
                                        ?: programs.lastOrNull()
                                }
                                LaunchedEffect(ch.id, programs.isEmpty()) {
                                    if (ch.isJioChannel && programs.isEmpty()) {
                                        onPrefetchExtendedEpg(ch)
                                    } else if (nowProg == null && ch.isJioChannel) {
                                        onPrefetchEpg(ch)
                                    }
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(DRAWER_ROW_HEIGHT)
                                        .background(if (isCurrent) AccentCyan.copy(alpha = 0.12f) else BgDeep)
                                ) {
                                    // Sticky Channel Cell + Dynamic SHARP 16:9 Program Poster
                                    Row(
                                        modifier = Modifier
                                            .width(DRAWER_CHANNEL_WIDTH)
                                            .fillMaxHeight()
                                            .background(if (isCurrent) AccentCyan.copy(alpha = 0.18f) else BgCard)
                                            .border(0.5.dp, if (isCurrent) AccentCyan else BorderSubtle)
                                            .clickable { onSelectChannel(ch) },
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .width(DRAWER_LOGO_WIDTH)
                                                .fillMaxHeight()
                                                .padding(horizontal = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(30.dp)
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(BgElevated)
                                                    .border(0.6.dp, if (isCurrent) AccentCyan else BorderSubtle, RoundedCornerShape(6.dp)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                if (ch.logoUrl.isNotBlank()) {
                                                    val logoReq = remember(ch.logoUrl, logoPx) {
                                                        ImageRequest.Builder(appCtx)
                                                            .data(ch.logoUrl)
                                                            .size(logoPx, logoPx)
                                                            .precision(Precision.INEXACT)
                                                            .build()
                                                    }
                                                    AsyncImage(
                                                        model = logoReq,
                                                        contentDescription = ch.name,
                                                        contentScale = ContentScale.Fit,
                                                        modifier = Modifier.fillMaxSize().padding(1.dp)
                                                    )
                                                } else {
                                                    Icon(Icons.Default.LiveTv, contentDescription = null, tint = AccentCyan, modifier = Modifier.size(15.dp))
                                                }
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                                    Text(
                                                        ch.name,
                                                        color = if (isCurrent) AccentCyan else TextPrimary,
                                                        fontSize = 10.sp,
                                                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f, fill = false)
                                                    )
                                                    if (ch.isFavorite) {
                                                        Icon(Icons.Default.Favorite, contentDescription = null, tint = AccentLive, modifier = Modifier.size(8.5.dp))
                                                    }
                                                    if (ch.isProtected) {
                                                        Icon(Icons.Default.Lock, contentDescription = null, tint = AccentIndigo, modifier = Modifier.size(8.5.dp))
                                                    }
                                                }
                                                Text(
                                                    if (isCurrent) "PLAYING" else ch.group,
                                                    color = if (isCurrent) AccentGreen else TextMuted,
                                                    fontSize = 8.sp,
                                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }

                                        // Dynamic sharp rectangular 16:9 poster (zero rounding, zero clipping!)
                                        Box(
                                            modifier = Modifier
                                                .width(DRAWER_POSTER_WIDTH)
                                                .fillMaxHeight()
                                                .padding(horizontal = 3.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .width(DRAWER_POSTER_IMG_W)
                                                    .height(DRAWER_POSTER_IMG_H)
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(DRAWER_POSTER_BG)
                                                    .border(0.5.dp, BorderSubtle.copy(alpha = 0.65f), RoundedCornerShape(6.dp)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                val posterUrl = focusedProgram?.posterUrl.orEmpty()
                                                var posterFailed by remember(posterUrl) { mutableStateOf(false) }
                                                if (posterUrl.isNotBlank() && !posterFailed) {
                                                    val posterReq = remember(posterUrl, posterPxW, posterPxH) {
                                                        ImageRequest.Builder(appCtx)
                                                            .data(posterUrl)
                                                            .size(posterPxW, posterPxH)
                                                            .precision(Precision.INEXACT)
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
                                                    val fallbackReq = remember(ch.logoUrl, posterPxH) {
                                                        ImageRequest.Builder(appCtx)
                                                            .data(ch.logoUrl)
                                                            .size(posterPxH, posterPxH)
                                                            .precision(Precision.INEXACT)
                                                            .build()
                                                    }
                                                    AsyncImage(
                                                        model = fallbackReq,
                                                        contentDescription = ch.name,
                                                        contentScale = ContentScale.Fit,
                                                        modifier = Modifier.fillMaxSize().padding(3.dp).alpha(0.45f)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    // Swipeable EPG timeline row (viewport-culled to prevent OOM!)
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .horizontalScroll(timelineScroll)
                                            .border(0.4.dp, BorderSubtle.copy(alpha = 0.35f))
                                    ) {
                                        Box(modifier = Modifier.width(totalWidthDp).fillMaxHeight()) {
                                            if (programs.isEmpty()) {
                                                Box(
                                                    modifier = Modifier.offset(x = nowOffsetDp).fillMaxHeight().padding(start = 8.dp),
                                                    contentAlignment = Alignment.CenterStart
                                                ) {
                                                    Text(
                                                        nowProg?.title ?: if (ch.isJioChannel) "Loading guide..." else "Tap channel to play",
                                                        color = if (nowProg != null) TextPrimary else TextMuted,
                                                        fontSize = 10.sp,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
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
                                                    val mins = (visEnd - visStart) / 60_000f
                                                    val x = (((visStart - timelineStartMs) / 60_000f) * DRAWER_DP_PER_MINUTE).dp
                                                    val w = (mins * DRAWER_DP_PER_MINUTE).dp - 2.dp
                                                    if (w < 10.dp) return@forEachIndexed

                                                    val isLive = prog.isLiveAt(nowMs)
                                                    val isPast = prog.endMs <= nowMs
                                                    val canCatchup = EpgCatchupPolicy.isPlayableCatchup(ch, prog, nowMs)
                                                    val isDisabledPast = isPast && !canCatchup

                                                    Column(
                                                        modifier = Modifier
                                                            .offset(x = x)
                                                            .width(w)
                                                            .fillMaxHeight()
                                                            .padding(vertical = 3.dp)
                                                            .alpha(if (isDisabledPast) 0.42f else 1f)
                                                            .clip(RoundedCornerShape(5.dp))
                                                            .background(
                                                                when {
                                                                    isLive -> AccentCyan.copy(alpha = 0.17f)
                                                                    isDisabledPast -> Color(0xFF23262B)
                                                                    canCatchup -> BgElevated.copy(alpha = 0.92f)
                                                                    else -> BgElevated.copy(alpha = 0.8f)
                                                                }
                                                            )
                                                            .border(
                                                                width = if (isLive) 1.dp else 0.5.dp,
                                                                color = when {
                                                                    isLive -> AccentCyan
                                                                    canCatchup -> AccentGreen.copy(alpha = 0.5f)
                                                                    else -> BorderSubtle.copy(alpha = 0.6f)
                                                                },
                                                                shape = RoundedCornerShape(5.dp)
                                                            )
                                                            .clickable {
                                                                when {
                                                                    canCatchup -> onPlayCatchup(ch, prog)
                                                                    isLive -> onSelectChannel(ch)
                                                                    isPast -> Unit // non-playable past show
                                                                    else -> onSelectChannel(ch)
                                                                }
                                                            }
                                                            .padding(horizontal = 4.dp, vertical = 3.dp),
                                                        verticalArrangement = Arrangement.SpaceBetween
                                                    ) {
                                                        if (w >= 26.dp) {
                                                            Text(
                                                                prog.title,
                                                                color = if (isDisabledPast) TextMuted else TextPrimary,
                                                                fontSize = 9.5.sp,
                                                                lineHeight = 11.sp,
                                                                fontWeight = if (isLive) FontWeight.SemiBold else FontWeight.Medium,
                                                                maxLines = 2,
                                                                overflow = TextOverflow.Ellipsis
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
                                                            } else if (canCatchup && w >= 48.dp) {
                                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                                                    Icon(Icons.Default.History, contentDescription = null, tint = AccentGreen, modifier = Modifier.size(9.dp))
                                                                    Text(timeFmt.format(Date(prog.startMs)).lowercase(Locale.getDefault()), color = AccentGreen, fontSize = 7.5.sp, maxLines = 1)
                                                                }
                                                            } else if (w >= 52.dp) {
                                                                Text(
                                                                    timeFmt.format(Date(prog.startMs)).lowercase(Locale.getDefault()),
                                                                    color = TextMuted,
                                                                    fontSize = 7.5.sp,
                                                                    maxLines = 1
                                                                )
                                                            }
                                                        } else if (isLive) {
                                                            Box(Modifier.size(6.dp).clip(RoundedCornerShape(3.dp)).background(AccentLive).align(Alignment.CenterHorizontally))
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                                HorizontalDivider(color = BorderSubtle.copy(alpha = 0.4f))
                            }
                        }
                    }
                }

                // Unbroken vertical red LIVE line inside Player Drawer (layout-phase offset!)
                Box(
                    modifier = Modifier
                        .offset {
                            val relPx = nowOffsetPx - timelineScroll.value
                            val visible = relPx >= 0f && relPx <= viewportTimelinePx
                            IntOffset(
                                x = if (visible) (drawerChannelColPx + relPx).toInt() else -100,
                                y = 0
                            )
                        }
                        .width(2.dp)
                        .fillMaxHeight()
                        .background(AccentLive)
                )
            }
        }
    }
}
