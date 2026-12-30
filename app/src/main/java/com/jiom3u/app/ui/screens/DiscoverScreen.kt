package com.jiom3u.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.jiom3u.app.model.Channel
import com.jiom3u.app.model.DiscoverLogic
import com.jiom3u.app.model.EpgProgram
import com.jiom3u.app.ui.theme.AccentAmber
import com.jiom3u.app.ui.theme.AccentCyan
import com.jiom3u.app.ui.theme.AccentIndigo
import com.jiom3u.app.ui.theme.AccentLive
import com.jiom3u.app.ui.theme.BgCard
import com.jiom3u.app.ui.theme.BgDeep
import com.jiom3u.app.ui.theme.BgElevated
import com.jiom3u.app.ui.theme.BorderSubtle
import com.jiom3u.app.ui.theme.TextMuted
import com.jiom3u.app.ui.theme.TextPrimary
import com.jiom3u.app.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val cardShape = RoundedCornerShape(12.dp)
private val episodeTimeFormat = SimpleDateFormat("d MMM, h:mm a", Locale.US)

private fun minutesLeft(program: EpgProgram, nowMs: Long): Long =
    ((program.endMs - nowMs) / 60_000L).coerceAtLeast(0L)

private fun timeRange(program: EpgProgram): String {
    val fmt = SimpleDateFormat("h:mm a", Locale.US)
    return "${fmt.format(Date(program.startMs))} - ${fmt.format(Date(program.endMs))}"
}

private fun channelLabel(channel: Channel): String = buildString {
    append(channel.name)
    if (channel.language.isNotBlank()) append(" • ${channel.language}")
}

private fun showLanguages(show: DiscoverLogic.Show): String =
    show.episodes.mapNotNull { it.channel.language.takeIf(String::isNotBlank) }
        .distinct()
        .take(2)
        .joinToString(" / ")

@Composable
private fun PosterThumb(
    url: String,
    modifier: Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    var failed by remember(url) { mutableStateOf(false) }
    Box(
        modifier = modifier.clip(RoundedCornerShape(8.dp)).background(BgElevated),
        contentAlignment = Alignment.Center
    ) {
        if (url.isNotBlank() && !failed) {
            AsyncImage(
                model = url,
                contentDescription = null,
                contentScale = contentScale,
                onError = { failed = true },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                Icons.Default.AutoAwesome,
                contentDescription = null,
                tint = AccentCyan.copy(alpha = 0.65f),
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    subtitle: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = TextPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, color = TextMuted, fontSize = 10.5.sp)
            }
        }
        if (actionLabel != null && onAction != null) {
            TextButton(onClick = onAction) {
                Text(actionLabel, color = AccentCyan, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
    Spacer(Modifier.height(6.dp))
}

@Composable
private fun PickCard(
    pick: DiscoverLogic.Pick,
    nowMs: Long,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(cardShape)
            .background(BgCard)
            .border(1.dp, BorderSubtle, cardShape)
            .clickable(onClick = onClick)
            .padding(8.dp)
    ) {
        PosterThumb(
            url = pick.program.posterUrl,
            modifier = Modifier.fillMaxWidth().height(84.dp)
        )
        Spacer(Modifier.height(6.dp))
        Text(
            pick.program.title,
            color = TextPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(3.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                pick.channel.name,
                color = TextSecondary,
                fontSize = 10.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (pick.channel.language.isNotBlank()) {
                Spacer(Modifier.width(4.dp))
                Text(
                    pick.channel.language,
                    color = AccentCyan,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1
                )
            }
            Spacer(Modifier.width(4.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(AccentLive.copy(alpha = 0.16f))
                    .padding(horizontal = 5.dp, vertical = 2.dp)
            ) {
                Text("LIVE", color = AccentLive, fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
            }
        }
        Text(
            "${minutesLeft(pick.program, nowMs)} min left • ${pick.reason}",
            color = TextMuted,
            fontSize = 9.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun PickRow(
    title: String,
    subtitle: String?,
    picks: List<DiscoverLogic.Pick>,
    nowMs: Long,
    onPlayLive: (Channel) -> Unit,
    onShowMore: (() -> Unit)? = null
) {
    if (picks.isEmpty()) return
    SectionHeader(title, subtitle, "See more", onShowMore)
    LazyRow(
        contentPadding = PaddingValues(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(picks, key = { "${it.channel.id}_${it.program.startMs}" }) { pick ->
            PickCard(
                pick = pick,
                nowMs = nowMs,
                onClick = { onPlayLive(pick.channel) },
                modifier = Modifier.width(164.dp)
            )
        }
    }
    Spacer(Modifier.height(14.dp))
}

@Composable
private fun ShowCard(
    show: DiscoverLogic.Show,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(cardShape)
            .background(BgCard)
            .border(1.dp, BorderSubtle, cardShape)
            .clickable(onClick = onClick)
            .padding(8.dp)
    ) {
        PosterThumb(url = show.posterUrl, modifier = Modifier.fillMaxWidth().height(88.dp))
        Spacer(Modifier.height(6.dp))
        Text(
            show.title,
            color = TextPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(3.dp))
        val languages = showLanguages(show)
        Text(
            buildString {
                if (languages.isNotBlank()) append("$languages • ")
                append("${show.episodes.size} episodes")
            },
            color = AccentCyan,
            fontSize = 10.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            show.reason,
            color = TextMuted,
            fontSize = 9.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun EpisodeDialog(
    show: DiscoverLogic.Show,
    onDismiss: () -> Unit,
    onPlayCatchup: (Channel, EpgProgram) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                show.title,
                color = TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(show.episodes, key = { "${it.channel.id}_${it.program.startMs}" }) { ep ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(BgElevated)
                            .clickable {
                                onDismiss()
                                onPlayCatchup(ep.channel, ep.program)
                            }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = AccentCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "${episodeTimeFormat.format(Date(ep.program.startMs))}  •  ${(ep.program.endMs - ep.program.startMs) / 60_000L} min",
                                color = TextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                "${channelLabel(ep.channel)} • ${timeRange(ep.program)}",
                                color = TextMuted,
                                fontSize = 10.sp
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = AccentCyan) }
        },
        containerColor = BgCard
    )
}

/**
 * Discover — curated screen built entirely from EPG + favorites +
 * watch history already cached on the device. No extra network calls, no changes
 * to the player, DRM, catch-up resolution or channel database.
 */
@Composable
fun DiscoverScreen(
    channels: List<Channel>,
    nowPlaying: Map<String, EpgProgram>,
    nextPlaying: Map<String, EpgProgram>,
    upcomingEpg: Map<String, List<EpgProgram>>,
    recentChannels: List<Channel>,
    languages: List<String>,
    selectedLanguage: String,
    onSelectLanguage: (String) -> Unit,
    hideSubscription: Boolean,
    nowLookup: (Channel) -> EpgProgram?,
    nextLookup: (Channel) -> EpgProgram?,
    upcomingLookup: (Channel, Map<String, List<EpgProgram>>, Long) -> List<EpgProgram>,
    onPlayLive: (Channel) -> Unit,
    onPlayCatchup: (Channel, EpgProgram) -> Unit,
    inlinePlayerSlot: (@Composable () -> Unit)? = null
) {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000L)
            nowMs = System.currentTimeMillis()
        }
    }

    var mood by remember { mutableStateOf(DiscoverLogic.Mood.FOR_YOU) }
    var expanded by remember { mutableStateOf(false) }
    var surpriseSeed by remember { mutableIntStateOf(0) }
    var selectedShow by remember { mutableStateOf<DiscoverLogic.Show?>(null) }
    var catchupHint by remember { mutableStateOf(false) }
    var languageMenuOpen by remember { mutableStateOf(false) }

    val filteredChannels = remember(channels, selectedLanguage) {
        DiscoverLogic.filterByLanguage(channels, selectedLanguage)
    }
    val filteredRecent = remember(recentChannels, selectedLanguage) {
        DiscoverLogic.filterByLanguage(recentChannels, selectedLanguage)
    }

    val topLive = remember(filteredChannels, nowPlaying, filteredRecent, hideSubscription, mood, nowMs) {
        DiscoverLogic.rankLive(filteredChannels, nowLookup, filteredRecent, hideSubscription, mood, nowMs)
    }
    val favoritesNow = remember(filteredChannels, nowPlaying, filteredRecent, hideSubscription, mood, nowMs) {
        if (mood == DiscoverLogic.Mood.FAVORITES || mood == DiscoverLogic.Mood.FOR_YOU) {
            DiscoverLogic.rankLive(
                filteredChannels, nowLookup, filteredRecent, hideSubscription,
                DiscoverLogic.Mood.FAVORITES, nowMs, limit = 8
            )
        } else emptyList()
    }
    val affinityNow = remember(filteredChannels, nowPlaying, filteredRecent, hideSubscription, mood, nowMs) {
        if (mood == DiscoverLogic.Mood.FOR_YOU || mood == DiscoverLogic.Mood.FAVORITES) {
            DiscoverLogic.rankAffinity(filteredChannels, nowLookup, filteredRecent, hideSubscription, mood, nowMs)
        } else emptyList()
    }
    val upcoming = remember(filteredChannels, nextPlaying, filteredRecent, hideSubscription, mood, nowMs) {
        DiscoverLogic.rankUpcoming(filteredChannels, nextLookup, filteredRecent, hideSubscription, mood, nowMs)
    }
    val shows = remember(filteredChannels, upcomingEpg, filteredRecent, hideSubscription, mood, nowMs) {
        DiscoverLogic.groupCatchup(
            channels = filteredChannels,
            programsFor = { upcomingLookup(it, upcomingEpg, nowMs) },
            recentChannels = filteredRecent,
            hideSubscription = hideSubscription,
            mood = mood,
            nowMs = nowMs
        )
    }

    val heroPick = topLive.firstOrNull()
    val heroEpisode = if (mood == DiscoverLogic.Mood.CATCHUP) shows.firstOrNull()?.episodes?.firstOrNull() else null

    Box(modifier = Modifier.fillMaxSize().background(BgDeep)) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            if (inlinePlayerSlot != null) {
                item { inlinePlayerSlot() }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = AccentCyan, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text("Discover", color = TextPrimary, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                        Text("Hand-picked live and past shows for you", color = TextMuted, fontSize = 11.sp)
                    }
                }
            }

            if (languages.size > 1) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            val langActive = selectedLanguage != "All"
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (langActive) AccentIndigo.copy(alpha = 0.22f) else BgCard)
                                    .border(1.dp, if (langActive) AccentIndigo else BorderSubtle, RoundedCornerShape(10.dp))
                                    .clickable { languageMenuOpen = true }
                                    .padding(start = 10.dp, end = 4.dp, top = 7.dp, bottom = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (langActive) "Language: $selectedLanguage" else "Language: All",
                                    color = if (langActive) AccentIndigo else TextPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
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
                                            selectedShow = null
                                            onSelectLanguage(lang)
                                        }
                                    )
                                }
                            }
                        }
                        if (selectedLanguage != "All") {
                            Spacer(Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(BgElevated)
                                    .border(1.dp, BorderSubtle, RoundedCornerShape(10.dp))
                                    .clickable {
                                        selectedShow = null
                                        onSelectLanguage("All")
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Clear Language", tint = TextSecondary, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }
            }

            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(DiscoverLogic.Mood.entries) { m ->
                        FilterChip(
                            selected = mood == m,
                            onClick = { mood = m; expanded = false; catchupHint = false },
                            label = { Text(m.label, fontSize = 11.5.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AccentCyan.copy(alpha = 0.22f),
                                selectedLabelColor = AccentCyan
                            )
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
            }

            // Hero: one clear decision, one tap to play
            item {
                val heroTitle = heroEpisode?.program?.title ?: heroPick?.program?.title
                val heroChannel = heroEpisode?.channel ?: heroPick?.channel
                val heroSubtitle = heroEpisode?.program?.let { episodeTimeFormat.format(Date(it.startMs)) }
                    ?: heroPick?.program?.let { timeRange(it) }
                val heroReason = heroEpisode?.let { "Past episode • ${channelLabel(it.channel)}" }
                    ?: heroPick?.reason.orEmpty()
                val heroPoster = heroEpisode?.program?.posterUrl ?: heroPick?.program?.posterUrl.orEmpty()
                val hasHero = heroChannel != null && heroTitle != null

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            androidx.compose.ui.graphics.Brush.linearGradient(
                                listOf(AccentCyan.copy(alpha = 0.18f), BgCard, BgCard)
                            )
                        )
                        .border(1.dp, AccentCyan.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                        .padding(12.dp)
                ) {
                    if (hasHero) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            PosterThumb(
                                url = heroPoster,
                                modifier = Modifier.size(width = 92.dp, height = 108.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(if (heroEpisode != null) AccentAmber.copy(alpha = 0.18f) else AccentLive.copy(alpha = 0.18f))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        if (heroEpisode != null) "CATCH-UP" else "WATCH NOW",
                                        color = if (heroEpisode != null) AccentAmber else AccentLive,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(Modifier.height(5.dp))
                                Text(
                                    heroTitle,
                                    color = TextPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(3.dp))
                                Text("${channelLabel(heroChannel)} • $heroSubtitle", color = TextSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(heroReason, color = TextMuted, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(AccentCyan)
                                        .clickable {
                                            if (heroEpisode != null) {
                                                onPlayCatchup(heroEpisode.channel, heroEpisode.program)
                                            } else if (heroPick != null) {
                                                onPlayLive(heroPick.channel)
                                            }
                                        }
                                        .padding(horizontal = 14.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = null, tint = BgDeep, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Play", color = BgDeep, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    } else {
                        Text(
                            if (selectedLanguage != "All") {
                                "No $selectedLanguage programs available yet. Pick another language or All."
                            } else {
                                "No program data available yet. Refresh the EPG in Guide or Sources."
                            },
                            color = TextSecondary,
                            fontSize = 12.sp
                        )
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        QuickButton(
                            icon = Icons.Default.History,
                            label = "Past episode",
                            modifier = Modifier.weight(1f)
                        ) {
                            val first = shows.firstOrNull()
                            if (first != null) selectedShow = first else catchupHint = true
                        }
                        QuickButton(
                            icon = Icons.Default.Casino,
                            label = "Surprise",
                            modifier = Modifier.weight(1f)
                        ) {
                            val pool = topLive.take(6)
                            if (pool.isNotEmpty()) {
                                onPlayLive(pool[surpriseSeed % pool.size].channel)
                                surpriseSeed += 1
                            }
                        }
                        QuickButton(
                            icon = Icons.Default.AutoAwesome,
                            label = if (expanded) "Show less" else "More picks",
                            modifier = Modifier.weight(1f)
                        ) { expanded = !expanded }
                    }
                    if (catchupHint) {
                        Text(
                            "No catch-up data available yet (wait for the EPG to refresh).",
                            color = AccentAmber,
                            fontSize = 10.5.sp,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
            }

            if (expanded) {
                item {
                    SectionHeader("Top picks", topLive.size.toString() + " live programs")
                }
                items(topLive.take(12), key = { "${it.channel.id}_${it.program.startMs}" }) { pick ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 4.dp)
                            .clip(cardShape)
                            .background(BgCard)
                            .border(1.dp, BorderSubtle, cardShape)
                            .clickable { onPlayLive(pick.channel) }
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PosterThumb(url = pick.program.posterUrl, modifier = Modifier.size(52.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(pick.program.title, color = TextPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${channelLabel(pick.channel)} • ${minutesLeft(pick.program, nowMs)} min left", color = TextMuted, fontSize = 10.5.sp)
                        }
                        Icon(Icons.Default.PlayArrow, contentDescription = null, tint = AccentCyan, modifier = Modifier.size(18.dp))
                    }
                }
                item { Spacer(Modifier.height(12.dp)) }
            }

            item {
                PickRow(
                    title = "On Your Favorites Now",
                    subtitle = "Only channels you marked as favorite",
                    picks = favoritesNow,
                    nowMs = nowMs,
                    onPlayLive = onPlayLive,
                    onShowMore = { mood = DiscoverLogic.Mood.FAVORITES }
                )
            }
            item {
                PickRow(
                    title = "Similar to What You Watched",
                    subtitle = "Based on recently watched channels and categories",
                    picks = affinityNow,
                    nowMs = nowMs,
                    onPlayLive = onPlayLive
                )
            }
            item {
                PickRow(
                    title = "Worth Watching Now • " + mood.label,
                    subtitle = "Ranked by HD, posters and your preferences",
                    picks = topLive.take(if (expanded) 12 else 8),
                    nowMs = nowMs,
                    onPlayLive = onPlayLive,
                    onShowMore = { expanded = !expanded }
                )
            }
            item {
                PickRow(
                    title = "Coming Up in 30 Minutes",
                    subtitle = "A quick peek at what starts next",
                    picks = upcoming,
                    nowMs = nowMs,
                    onPlayLive = onPlayLive
                )
            }

            if (shows.isNotEmpty()) {
                item {
                    SectionHeader(
                        "Past Episodes by Show",
                        "All in one place • ${shows.size} shows • tap an episode to play"
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(shows, key = { it.title }) { show ->
                            ShowCard(
                                show = show,
                                onClick = { selectedShow = show },
                                modifier = Modifier.width(164.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                }
            }
        }
    }

    selectedShow?.let { show ->
        EpisodeDialog(
            show = show,
            onDismiss = { selectedShow = null },
            onPlayCatchup = onPlayCatchup
        )
    }
}

@Composable
private fun QuickButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(BgElevated)
            .border(1.dp, BorderSubtle, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = null, tint = AccentCyan, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(4.dp))
        Text(label, color = TextPrimary, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}
