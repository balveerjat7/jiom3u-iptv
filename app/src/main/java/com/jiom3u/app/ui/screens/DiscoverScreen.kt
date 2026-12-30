package com.jiom3u.app.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.jiom3u.app.data.ProgramReminderManager
import com.jiom3u.app.model.Channel
import com.jiom3u.app.model.DiscoverLogic
import com.jiom3u.app.model.EpgProgram
import com.jiom3u.app.model.ProgramReminder
import com.jiom3u.app.model.TimeSlot
import com.jiom3u.app.model.WatchHabitProfile
import com.jiom3u.app.ui.theme.AccentAmber
import com.jiom3u.app.ui.theme.AccentCyan
import com.jiom3u.app.ui.theme.AccentGreen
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
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val cardShape = RoundedCornerShape(12.dp)
private val posterShape = RoundedCornerShape(8.dp)
private val POSTER_BG = Color(0xFF0F131A)

private fun minutesLeft(program: EpgProgram, nowMs: Long): Long =
    ((program.endMs - nowMs) / 60_000L).coerceAtLeast(0L)

private fun formatTimeRange(program: EpgProgram, fmt: SimpleDateFormat): String =
    "${fmt.format(Date(program.startMs))} – ${fmt.format(Date(program.endMs))}"

private fun channelLabel(channel: Channel): String = buildString {
    append(channel.name)
    if (channel.language.isNotBlank()) append(" • ${channel.language}")
}

private fun showLanguages(show: DiscoverLogic.Show): String =
    show.episodes.mapNotNull { it.channel.language.takeIf(String::isNotBlank) }
        .distinct()
        .take(2)
        .joinToString(" / ")

/**
 * Downsampled poster thumbnail using Coil target px sizing + RGB_565 to prevent OOM
 * on 192 MB heap devices. Falls back to channel logo before generic sparkle icon.
 */
@Composable
private fun PosterThumb(
    url: String,
    fallbackLogoUrl: String = "",
    targetWidthDp: Dp = 152.dp,
    targetHeightDp: Dp = 86.dp,
    modifier: Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val pxW = with(density) { targetWidthDp.roundToPx().coerceAtLeast(48) }
    val pxH = with(density) { targetHeightDp.roundToPx().coerceAtLeast(48) }
    var posterFailed by remember(url) { mutableStateOf(false) }
    var logoFailed by remember(fallbackLogoUrl) { mutableStateOf(false) }

    Box(
        modifier = modifier
            .clip(posterShape)
            .background(POSTER_BG)
            .border(0.6.dp, BorderSubtle.copy(alpha = 0.65f), posterShape),
        contentAlignment = Alignment.Center
    ) {
        if (url.isNotBlank() && !posterFailed) {
            val req = remember(url, pxW, pxH) {
                ImageRequest.Builder(context)
                    .data(url)
                    .size(pxW, pxH)
                    .precision(Precision.INEXACT)
                    .build()
            }
            AsyncImage(
                model = req,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                onError = { posterFailed = true },
                modifier = Modifier.fillMaxSize()
            )
        } else if (fallbackLogoUrl.isNotBlank() && !logoFailed) {
            val logoSize = minOf(pxW, pxH).coerceAtLeast(48)
            val req = remember(fallbackLogoUrl, logoSize) {
                ImageRequest.Builder(context)
                    .data(fallbackLogoUrl)
                    .size(logoSize, logoSize)
                    .precision(Precision.INEXACT)
                    .build()
            }
            AsyncImage(
                model = req,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                onError = { logoFailed = true },
                modifier = Modifier.fillMaxSize().padding(8.dp).alpha(0.7f)
            )
        } else {
            Icon(
                Icons.Default.AutoAwesome,
                contentDescription = null,
                tint = AccentCyan.copy(alpha = 0.6f),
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
                Text(subtitle, color = TextMuted, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
private fun ReasonPill(label: String, color: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(color.copy(alpha = 0.16f))
            .padding(horizontal = 5.dp, vertical = 1.5.dp)
    ) {
        Text(label, color = color, fontSize = 8.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PickCard(
    pick: DiscoverLogic.Pick,
    nowMs: Long,
    isUpcoming: Boolean = false,
    hasReminder: Boolean = false,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleReminder: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(cardShape)
            .background(BgCard)
            .border(1.dp, BorderSubtle, cardShape)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(8.dp)
    ) {
        Box {
            PosterThumb(
                url = pick.program.posterUrl,
                fallbackLogoUrl = pick.channel.logoUrl,
                targetWidthDp = 152.dp,
                targetHeightDp = 86.dp,
                modifier = Modifier.fillMaxWidth().height(86.dp)
            )
            // Top-left live / reason badge
            Row(
                modifier = Modifier.align(Alignment.TopStart).padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (isUpcoming) {
                    ReasonPill(pick.reason, AccentAmber)
                } else {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(AccentLive.copy(alpha = 0.9f))
                            .padding(horizontal = 5.dp, vertical = 1.5.dp)
                    ) {
                        Text("LIVE", color = Color.White, fontSize = 8.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                    }
                }
            }
            // Top-right quick action (Reminder bell for upcoming, Heart for live)
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.62f))
                    .clickable {
                        if (isUpcoming && onToggleReminder != null) onToggleReminder() else onToggleFavorite()
                    },
                contentAlignment = Alignment.Center
            ) {
                if (isUpcoming && onToggleReminder != null) {
                    Icon(
                        if (hasReminder) Icons.Default.NotificationsActive else Icons.Default.NotificationsNone,
                        contentDescription = if (hasReminder) "Cancel reminder" else "Set reminder",
                        tint = if (hasReminder) AccentAmber else Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                } else {
                    Icon(
                        if (pick.channel.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = "Favorite",
                        tint = if (pick.channel.isFavorite) AccentLive else Color.White,
                        modifier = Modifier.size(13.5.dp)
                    )
                }
            }
        }
        if (!isUpcoming) {
            Spacer(Modifier.height(5.dp))
            LinearProgressIndicator(
                progress = { pick.program.progressAt(nowMs) },
                modifier = Modifier.fillMaxWidth().height(2.dp).clip(RoundedCornerShape(2.dp)),
                color = AccentCyan,
                trackColor = BgElevated,
                gapSize = 0.dp,
                drawStopIndicator = {}
            )
        }
        Spacer(Modifier.height(5.dp))
        Text(
            pick.program.title,
            color = TextPrimary,
            fontSize = 11.8.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            lineHeight = 14.sp
        )
        Spacer(Modifier.height(3.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                pick.channel.name,
                color = TextSecondary,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (pick.channel.language.isNotBlank()) {
                Spacer(Modifier.width(4.dp))
                Text(
                    pick.channel.language,
                    color = AccentCyan,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1
                )
            }
        }
        Text(
            if (isUpcoming) {
                if (hasReminder) "Reminder active • ${pick.channel.group}" else pick.channel.group
            } else {
                "${minutesLeft(pick.program, nowMs)}m left • ${pick.reason}"
            },
            color = if (isUpcoming && hasReminder) AccentAmber else TextMuted,
            fontSize = 9.sp,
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
    isUpcoming: Boolean = false,
    reminderById: Map<String, ProgramReminder> = emptyMap(),
    onPlayLive: (Channel) -> Unit,
    onToggleFavorite: (Channel) -> Unit,
    onHideShow: (String) -> Unit,
    onSetReminder: (Channel, EpgProgram, Int) -> Unit = { _, _, _ -> },
    onCancelReminder: (String) -> Unit = {},
    onShowMore: (() -> Unit)? = null
) {
    if (picks.isEmpty()) return
    SectionHeader(title, subtitle, if (onShowMore != null) "See more" else null, onShowMore)
    LazyRow(
        contentPadding = PaddingValues(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(picks, key = { "${title}_${it.channel.id}_${it.program.startMs}" }) { pick ->
            val remId = ProgramReminderManager.buildReminderId(pick.channel.id, pick.program.startMs)
            val existingRem = reminderById[remId]
            PickCard(
                pick = pick,
                nowMs = nowMs,
                isUpcoming = isUpcoming,
                hasReminder = existingRem != null,
                onClick = { onPlayLive(pick.channel) },
                onLongClick = { onHideShow(pick.program.title) },
                onToggleFavorite = { onToggleFavorite(pick.channel) },
                onToggleReminder = if (isUpcoming) {
                    {
                        if (existingRem != null) onCancelReminder(existingRem.id)
                        else onSetReminder(pick.channel, pick.program, 5)
                    }
                } else null,
                modifier = Modifier.width(164.dp)
            )
        }
    }
    Spacer(Modifier.height(14.dp))
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ShowCard(
    show: DiscoverLogic.Show,
    badgeLabel: String? = null,
    onOpenEpisodes: () -> Unit,
    onPlayLatest: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val firstEp = show.episodes.firstOrNull()
    Column(
        modifier = modifier
            .clip(cardShape)
            .background(BgCard)
            .border(1.dp, BorderSubtle, cardShape)
            .combinedClickable(onClick = onOpenEpisodes, onLongClick = onLongClick)
            .padding(8.dp)
    ) {
        Box {
            PosterThumb(
                url = show.posterUrl,
                fallbackLogoUrl = firstEp?.channel?.logoUrl.orEmpty(),
                targetWidthDp = 152.dp,
                targetHeightDp = 86.dp,
                modifier = Modifier.fillMaxWidth().height(86.dp)
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(4.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color.Black.copy(alpha = 0.72f))
                    .padding(horizontal = 5.dp, vertical = 1.5.dp)
            ) {
                Text(
                    badgeLabel ?: "${show.episodes.size} eps",
                    color = AccentGreen,
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            show.title,
            color = TextPrimary,
            fontSize = 11.8.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            lineHeight = 14.sp
        )
        Spacer(Modifier.height(3.dp))
        val languages = showLanguages(show)
        Text(
            buildString {
                if (languages.isNotBlank()) append("$languages • ")
                append(firstEp?.channel?.name.orEmpty())
            },
            color = AccentCyan,
            fontSize = 9.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(5.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(6.dp))
                    .background(AccentCyan.copy(alpha = 0.16f))
                    .clickable(onClick = onPlayLatest)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, tint = AccentCyan, modifier = Modifier.size(13.dp))
                Spacer(Modifier.width(2.dp))
                Text("Latest", color = AccentCyan, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
            }
            Text(
                "All",
                color = TextSecondary,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(BgElevated)
                    .clickable(onClick = onOpenEpisodes)
                    .padding(horizontal = 9.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun EpisodeDialog(
    show: DiscoverLogic.Show,
    timeFmt: SimpleDateFormat,
    episodeFmt: SimpleDateFormat,
    onDismiss: () -> Unit,
    onHideShow: () -> Unit,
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
            LazyColumn(
                modifier = Modifier.heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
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
                                "${episodeFmt.format(Date(ep.program.startMs))}  •  ${(ep.program.endMs - ep.program.startMs) / 60_000L} min",
                                color = TextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                "${channelLabel(ep.channel)} • ${formatTimeRange(ep.program, timeFmt)}",
                                color = TextMuted,
                                fontSize = 10.sp
                            )
                        }
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = {
                onHideShow()
                onDismiss()
            }) { Text("Hide show", color = AccentLive) }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = AccentCyan) }
        },
        containerColor = BgCard
    )
}

@Composable
private fun HiddenShowsDialog(
    habitProfile: WatchHabitProfile,
    onDismiss: () -> Unit,
    onUnhideShow: (String) -> Unit,
    onClearHidden: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = BgCard,
        title = {
            Text("Hidden Shows (${habitProfile.hiddenShows.size})", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        },
        text = {
            if (habitProfile.hiddenShows.isEmpty()) {
                Text("No hidden shows. Long-press any Discover card to hide it.", color = TextMuted, fontSize = 12.sp)
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 300.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(habitProfile.hiddenShows, key = { it.key }) { entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(BgElevated)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                entry.title,
                                color = TextPrimary,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { onUnhideShow(entry.key) }) {
                                Text("Unhide", color = AccentCyan, fontSize = 11.5.sp)
                            }
                        }
                    }
                }
            }
        },
        dismissButton = {
            if (habitProfile.hiddenShows.isNotEmpty()) {
                TextButton(onClick = onClearHidden) { Text("Unhide All", color = AccentLive) }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done", color = AccentCyan) }
        }
    )
}

/**
 * Discover — smart, privacy-friendly local discovery tab built on EPG,
 * favorites, default audio language, time-of-day context, and a bounded,
 * self-decaying WatchHabitProfile (zero server calls, zero unbounded bloat).
 */
@OptIn(ExperimentalFoundationApi::class)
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
    defaultAudioLanguage: String = "auto",
    habitProfile: WatchHabitProfile = WatchHabitProfile(),
    reminders: List<ProgramReminder> = emptyList(),
    nowLookup: (Channel) -> EpgProgram?,
    nextLookup: (Channel) -> EpgProgram?,
    upcomingLookup: (Channel, Map<String, List<EpgProgram>>, Long) -> List<EpgProgram>,
    onPlayLive: (Channel) -> Unit,
    onPlayCatchup: (Channel, EpgProgram) -> Unit,
    onToggleFavorite: (Channel) -> Unit = {},
    onSetReminder: (Channel, EpgProgram, Int) -> Unit = { _, _, _ -> },
    onCancelReminder: (String) -> Unit = {},
    onHideShow: (String) -> Unit = {},
    onUnhideShow: (String) -> Unit = {},
    onClearHiddenShows: () -> Unit = {},
    onRefreshGuide: (List<Channel>) -> Unit = {},
    inlinePlayerSlot: (@Composable () -> Unit)? = null
) {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000L)
            nowMs = System.currentTimeMillis()
        }
    }

    val timeFmt = remember { SimpleDateFormat("h:mm a", Locale.getDefault()) }
    val episodeFmt = remember { SimpleDateFormat("d MMM, h:mm a", Locale.getDefault()) }
    val timeSlot = remember(nowMs) {
        val hour = Calendar.getInstance().apply { timeInMillis = nowMs }.get(Calendar.HOUR_OF_DAY)
        TimeSlot.fromHour(hour)
    }
    val reminderById = remember(reminders) { reminders.associateBy { it.id } }

    var mood by remember { mutableStateOf(DiscoverLogic.Mood.FOR_YOU) }
    var searchQuery by remember { mutableStateOf("") }
    var hdOnly by remember { mutableStateOf(false) }
    var catchupOnly by remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(false) }
    var surpriseSeed by remember { mutableIntStateOf(0) }
    var selectedShow by remember { mutableStateOf<DiscoverLogic.Show?>(null) }
    var showHiddenDialog by remember { mutableStateOf(false) }
    var pendingHideTitle by remember { mutableStateOf<String?>(null) }
    var catchupHint by remember { mutableStateOf(false) }
    var languageMenuOpen by remember { mutableStateOf(false) }

    val filteredChannels = remember(channels, selectedLanguage) {
        DiscoverLogic.filterByLanguage(channels, selectedLanguage)
    }
    val filteredRecent = remember(recentChannels, selectedLanguage) {
        DiscoverLogic.filterByLanguage(recentChannels, selectedLanguage)
    }
    val effectiveAudioBoost = if (selectedLanguage == "All") defaultAudioLanguage else "auto"

    val topLive = remember(
        filteredChannels, nowPlaying, filteredRecent, hideSubscription, mood,
        nowMs, habitProfile, effectiveAudioBoost, timeSlot, searchQuery, hdOnly, catchupOnly
    ) {
        DiscoverLogic.rankLive(
            channels = filteredChannels,
            nowLookup = nowLookup,
            recentChannels = filteredRecent,
            hideSubscription = hideSubscription,
            mood = mood,
            nowMs = nowMs,
            limit = 20,
            habitProfile = habitProfile,
            defaultAudioLanguage = effectiveAudioBoost,
            timeSlot = timeSlot,
            searchQuery = searchQuery,
            hdOnly = hdOnly,
            catchupOnly = catchupOnly
        )
    }
    val favoritesNow = remember(
        filteredChannels, nowPlaying, filteredRecent, hideSubscription, mood,
        nowMs, habitProfile, effectiveAudioBoost, timeSlot, searchQuery, hdOnly, catchupOnly
    ) {
        if (mood == DiscoverLogic.Mood.FAVORITES || mood == DiscoverLogic.Mood.FOR_YOU) {
            DiscoverLogic.rankLive(
                channels = filteredChannels,
                nowLookup = nowLookup,
                recentChannels = filteredRecent,
                hideSubscription = hideSubscription,
                mood = DiscoverLogic.Mood.FAVORITES,
                nowMs = nowMs,
                limit = 8,
                habitProfile = habitProfile,
                defaultAudioLanguage = effectiveAudioBoost,
                timeSlot = timeSlot,
                searchQuery = searchQuery,
                hdOnly = hdOnly,
                catchupOnly = catchupOnly
            )
        } else emptyList()
    }
    val affinityNow = remember(
        filteredChannels, nowPlaying, filteredRecent, hideSubscription, mood,
        nowMs, habitProfile, effectiveAudioBoost, timeSlot, searchQuery, hdOnly, catchupOnly
    ) {
        if (mood == DiscoverLogic.Mood.FOR_YOU || mood == DiscoverLogic.Mood.FAVORITES) {
            DiscoverLogic.rankAffinity(
                channels = filteredChannels,
                nowLookup = nowLookup,
                recentChannels = filteredRecent,
                hideSubscription = hideSubscription,
                mood = mood,
                nowMs = nowMs,
                limit = 8,
                habitProfile = habitProfile,
                defaultAudioLanguage = effectiveAudioBoost,
                timeSlot = timeSlot,
                searchQuery = searchQuery,
                hdOnly = hdOnly,
                catchupOnly = catchupOnly
            )
        } else emptyList()
    }
    val liveSports = remember(
        filteredChannels, nowPlaying, filteredRecent, hideSubscription, mood,
        nowMs, habitProfile, effectiveAudioBoost, timeSlot, searchQuery, hdOnly, catchupOnly
    ) {
        if (mood == DiscoverLogic.Mood.FOR_YOU) {
            DiscoverLogic.rankLive(
                channels = filteredChannels,
                nowLookup = nowLookup,
                recentChannels = filteredRecent,
                hideSubscription = hideSubscription,
                mood = DiscoverLogic.Mood.SPORTS,
                nowMs = nowMs,
                limit = 8,
                habitProfile = habitProfile,
                defaultAudioLanguage = effectiveAudioBoost,
                timeSlot = timeSlot,
                searchQuery = searchQuery,
                hdOnly = hdOnly,
                catchupOnly = catchupOnly
            )
        } else emptyList()
    }
    val liveMovies = remember(
        filteredChannels, nowPlaying, filteredRecent, hideSubscription, mood,
        nowMs, habitProfile, effectiveAudioBoost, timeSlot, searchQuery, hdOnly, catchupOnly
    ) {
        if (mood == DiscoverLogic.Mood.FOR_YOU) {
            DiscoverLogic.rankLive(
                channels = filteredChannels,
                nowLookup = nowLookup,
                recentChannels = filteredRecent,
                hideSubscription = hideSubscription,
                mood = DiscoverLogic.Mood.MOVIES,
                nowMs = nowMs,
                limit = 10,
                habitProfile = habitProfile,
                defaultAudioLanguage = effectiveAudioBoost,
                timeSlot = timeSlot,
                searchQuery = searchQuery,
                hdOnly = hdOnly,
                catchupOnly = catchupOnly
            )
        } else emptyList()
    }
    val upcoming = remember(
        filteredChannels, nextPlaying, filteredRecent, hideSubscription, mood,
        nowMs, habitProfile, effectiveAudioBoost, timeSlot, searchQuery, hdOnly, catchupOnly
    ) {
        DiscoverLogic.rankUpcoming(
            channels = filteredChannels,
            nextLookup = nextLookup,
            recentChannels = filteredRecent,
            hideSubscription = hideSubscription,
            mood = mood,
            nowMs = nowMs,
            withinMs = 60L * 60_000L,
            limit = 12,
            habitProfile = habitProfile,
            defaultAudioLanguage = effectiveAudioBoost,
            timeSlot = timeSlot,
            searchQuery = searchQuery,
            hdOnly = hdOnly,
            catchupOnly = catchupOnly
        )
    }
    val shows = remember(
        filteredChannels, upcomingEpg, filteredRecent, hideSubscription, mood,
        nowMs, habitProfile, effectiveAudioBoost, timeSlot, searchQuery, hdOnly
    ) {
        DiscoverLogic.groupCatchup(
            channels = filteredChannels,
            programsFor = { upcomingLookup(it, upcomingEpg, nowMs) },
            recentChannels = filteredRecent,
            hideSubscription = hideSubscription,
            mood = mood,
            nowMs = nowMs,
            habitProfile = habitProfile,
            defaultAudioLanguage = effectiveAudioBoost,
            timeSlot = timeSlot,
            searchQuery = searchQuery,
            hdOnly = hdOnly
        )
    }
    val continueWatching = remember(shows, habitProfile) {
        if (mood == DiscoverLogic.Mood.FOR_YOU || mood == DiscoverLogic.Mood.CATCHUP) {
            DiscoverLogic.rankContinueWatching(shows, habitProfile, limit = 8)
        } else emptyList()
    }

    val heroItems = remember(topLive, shows, mood) {
        if (mood == DiscoverLogic.Mood.CATCHUP) {
            shows.take(5).mapNotNull { sh -> sh.episodes.firstOrNull()?.let { ep -> Triple(sh.title, ep.channel to ep.program, true) } }
        } else {
            topLive.take(5).map { p -> Triple(p.program.title, p.channel to p.program, false) }
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(BgDeep)) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            if (inlinePlayerSlot != null) {
                item { inlinePlayerSlot() }
            }

            // Header with Time-of-Day Greeting + Hidden Shows button
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 10.dp, top = 10.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = AccentCyan, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(timeSlot.greeting, color = TextPrimary, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                        Text(timeSlot.focusHint, color = TextMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (habitProfile.hiddenShows.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(BgCard)
                                .border(1.dp, BorderSubtle, RoundedCornerShape(10.dp))
                                .clickable { showHiddenDialog = true }
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Default.VisibilityOff, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(13.dp))
                            Text("${habitProfile.hiddenShows.size}", color = TextSecondary, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            // Compact Search Bar + Language Dropdown
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(BgCard)
                            .border(1.dp, BorderSubtle, RoundedCornerShape(10.dp))
                            .padding(horizontal = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Search, contentDescription = null, tint = TextMuted, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(6.dp))
                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                            if (searchQuery.isEmpty()) {
                                Text("Search shows, sports...", color = TextMuted, fontSize = 11.5.sp, maxLines = 1)
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                singleLine = true,
                                textStyle = TextStyle(color = TextPrimary, fontSize = 12.sp),
                                cursorBrush = SolidColor(AccentCyan),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (searchQuery.isNotEmpty()) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "Clear search",
                                tint = TextMuted,
                                modifier = Modifier.size(15.dp).clickable { searchQuery = "" }
                            )
                        }
                    }

                    if (languages.size > 1) {
                        Box(modifier = Modifier.width(122.dp)) {
                            val langActive = selectedLanguage != "All"
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (langActive) AccentIndigo.copy(alpha = 0.22f) else BgCard)
                                    .border(1.dp, if (langActive) AccentIndigo else BorderSubtle, RoundedCornerShape(10.dp))
                                    .clickable { languageMenuOpen = true }
                                    .padding(start = 9.dp, end = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (langActive) selectedLanguage else "All Lang",
                                    color = if (langActive) AccentIndigo else TextPrimary,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    Icons.Default.ArrowDropDown,
                                    contentDescription = "Select Language",
                                    tint = if (langActive) AccentIndigo else TextSecondary,
                                    modifier = Modifier.size(17.dp)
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
                    }
                }
                Spacer(Modifier.height(8.dp))
            }

            // Mood + HD / Catch-up toggle chips
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    item {
                        FilterChip(
                            selected = hdOnly,
                            onClick = { hdOnly = !hdOnly },
                            label = { Text("HD", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AccentGreen.copy(alpha = 0.22f),
                                selectedLabelColor = AccentGreen
                            )
                        )
                    }
                    item {
                        FilterChip(
                            selected = catchupOnly,
                            onClick = { catchupOnly = !catchupOnly },
                            label = { Text("Catch-up", fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AccentAmber.copy(alpha = 0.22f),
                                selectedLabelColor = AccentAmber
                            )
                        )
                    }
                    items(DiscoverLogic.Mood.entries) { m ->
                        FilterChip(
                            selected = mood == m,
                            onClick = { mood = m; expanded = false; catchupHint = false },
                            label = { Text(m.label, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AccentCyan.copy(alpha = 0.22f),
                                selectedLabelColor = AccentCyan
                            )
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
            }

            // Swipeable Hero Carousel (Top 5 picks)
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(AccentCyan.copy(alpha = 0.16f), BgCard, BgCard)
                            )
                        )
                        .border(1.dp, AccentCyan.copy(alpha = 0.32f), RoundedCornerShape(16.dp))
                        .padding(12.dp)
                ) {
                    if (heroItems.isNotEmpty()) {
                        val pagerState = rememberPagerState(pageCount = { heroItems.size })
                        HorizontalPager(state = pagerState, modifier = Modifier.fillMaxWidth()) { page ->
                            val (title, pair, isPast) = heroItems[page]
                            val (heroChannel, heroProg) = pair
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                PosterThumb(
                                    url = heroProg.posterUrl,
                                    fallbackLogoUrl = heroChannel.logoUrl,
                                    targetWidthDp = 112.dp,
                                    targetHeightDp = 76.dp,
                                    modifier = Modifier.size(width = 112.dp, height = 76.dp)
                                )
                                Spacer(Modifier.width(11.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        ReasonPill(
                                            if (isPast) "CATCH-UP" else "TOP PICK",
                                            if (isPast) AccentAmber else AccentLive
                                        )
                                        if (heroChannel.isHd) ReasonPill("HD", AccentGreen)
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        title,
                                        color = TextPrimary,
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        lineHeight = 17.sp
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        "${channelLabel(heroChannel)} • ${
                                            if (isPast) episodeFmt.format(Date(heroProg.startMs))
                                            else formatTimeRange(heroProg, timeFmt)
                                        }",
                                        color = TextSecondary,
                                        fontSize = 10.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (!isPast) {
                                        Spacer(Modifier.height(4.dp))
                                        LinearProgressIndicator(
                                            progress = { heroProg.progressAt(nowMs) },
                                            modifier = Modifier.fillMaxWidth().height(2.5.dp).clip(RoundedCornerShape(2.dp)),
                                            color = AccentCyan,
                                            trackColor = BgElevated,
                                            gapSize = 0.dp,
                                            drawStopIndicator = {}
                                        )
                                    }
                                    Spacer(Modifier.height(7.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(AccentCyan)
                                                .clickable {
                                                    if (isPast) onPlayCatchup(heroChannel, heroProg)
                                                    else onPlayLive(heroChannel)
                                                }
                                                .padding(horizontal = 13.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Default.PlayArrow, contentDescription = null, tint = BgDeep, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(3.dp))
                                            Text("Play", color = BgDeep, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                        }
                                        IconButton(
                                            onClick = { onToggleFavorite(heroChannel) },
                                            modifier = Modifier
                                                .size(30.dp)
                                                .clip(CircleShape)
                                                .background(BgElevated)
                                        ) {
                                            Icon(
                                                if (heroChannel.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                                contentDescription = "Favorite",
                                                tint = if (heroChannel.isFavorite) AccentLive else TextSecondary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (heroItems.size > 1) {
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center
                            ) {
                                repeat(heroItems.size) { idx ->
                                    Box(
                                        modifier = Modifier
                                            .padding(horizontal = 3.dp)
                                            .size(if (pagerState.currentPage == idx) 14.dp else 5.dp, 5.dp)
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(if (pagerState.currentPage == idx) AccentCyan else BorderSubtle)
                                    )
                                }
                            }
                        }
                    } else {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)
                        ) {
                            Text(
                                when {
                                    searchQuery.isNotBlank() -> "No shows match \"$searchQuery\"."
                                    selectedLanguage != "All" -> "No $selectedLanguage programs match right now."
                                    else -> "No guide data loaded yet. Refresh the EPG to unlock Discover picks."
                                },
                                color = TextSecondary,
                                fontSize = 12.sp
                            )
                            Button(
                                onClick = {
                                    if (searchQuery.isNotBlank() || hdOnly || catchupOnly) {
                                        searchQuery = ""
                                        hdOnly = false
                                        catchupOnly = false
                                    } else {
                                        onRefreshGuide(channels)
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = AccentCyan)
                            ) {
                                Icon(
                                    if (searchQuery.isNotBlank() || hdOnly || catchupOnly) Icons.Default.Close else Icons.Default.Refresh,
                                    contentDescription = null,
                                    tint = BgDeep,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    if (searchQuery.isNotBlank() || hdOnly || catchupOnly) "Reset Filters" else "Refresh Guide",
                                    color = BgDeep,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        QuickButton(
                            icon = Icons.Default.History,
                            label = "Catch-up",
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
                            val pool = topLive.take(8)
                            if (pool.isNotEmpty()) {
                                onPlayLive(pool[surpriseSeed % pool.size].channel)
                                surpriseSeed += 1
                            }
                        }
                        QuickButton(
                            icon = Icons.Default.AutoAwesome,
                            label = if (expanded) "Compact" else "More",
                            modifier = Modifier.weight(1f)
                        ) { expanded = !expanded }
                    }
                    if (catchupHint) {
                        Text(
                            "No catch-up data available yet (refresh the EPG in Guide).",
                            color = AccentAmber,
                            fontSize = 10.5.sp,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
            }

            if (expanded && topLive.isNotEmpty()) {
                item {
                    SectionHeader("All Top Picks", "${topLive.size} live programs")
                }
                items(topLive.take(12), key = { "exp_${it.channel.id}_${it.program.startMs}" }) { pick ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 4.dp)
                            .clip(cardShape)
                            .background(BgCard)
                            .border(1.dp, BorderSubtle, cardShape)
                            .combinedClickable(
                                onClick = { onPlayLive(pick.channel) },
                                onLongClick = { pendingHideTitle = pick.program.title }
                            )
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PosterThumb(
                            url = pick.program.posterUrl,
                            fallbackLogoUrl = pick.channel.logoUrl,
                            targetWidthDp = 64.dp,
                            targetHeightDp = 40.dp,
                            modifier = Modifier.size(width = 64.dp, height = 40.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(pick.program.title, color = TextPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${channelLabel(pick.channel)} • ${minutesLeft(pick.program, nowMs)}m left • ${pick.reason}", color = TextMuted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(onClick = { onToggleFavorite(pick.channel) }, modifier = Modifier.size(30.dp)) {
                            Icon(
                                if (pick.channel.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                contentDescription = "Favorite",
                                tint = if (pick.channel.isFavorite) AccentLive else TextMuted,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
                item { Spacer(Modifier.height(12.dp)) }
            }

            // Continue Watching (learned shows/channels with catch-up episodes)
            if (continueWatching.isNotEmpty()) {
                item {
                    SectionHeader(
                        "Continue Watching",
                        "Latest episodes from shows you watch"
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(continueWatching, key = { "cw_${it.title}" }) { show ->
                            val latest = show.episodes.firstOrNull()
                            ShowCard(
                                show = show,
                                badgeLabel = "LATEST",
                                onOpenEpisodes = { selectedShow = show },
                                onPlayLatest = { if (latest != null) onPlayCatchup(latest.channel, latest.program) },
                                onLongClick = { pendingHideTitle = show.title },
                                modifier = Modifier.width(164.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                }
            }

            item {
                PickRow(
                    title = "On Your Favorites Now",
                    subtitle = "Channels you marked as favorite",
                    picks = favoritesNow,
                    nowMs = nowMs,
                    onPlayLive = onPlayLive,
                    onToggleFavorite = onToggleFavorite,
                    onHideShow = { pendingHideTitle = it },
                    onShowMore = { mood = DiscoverLogic.Mood.FAVORITES }
                )
            }
            item {
                PickRow(
                    title = "Live Sports & Matches",
                    subtitle = "Live cricket, football & sports",
                    picks = liveSports,
                    nowMs = nowMs,
                    onPlayLive = onPlayLive,
                    onToggleFavorite = onToggleFavorite,
                    onHideShow = { pendingHideTitle = it },
                    onShowMore = { mood = DiscoverLogic.Mood.SPORTS }
                )
            }
            item {
                PickRow(
                    title = "Similar to What You Watched",
                    subtitle = "Decaying 7-day habit ranking",
                    picks = affinityNow,
                    nowMs = nowMs,
                    onPlayLive = onPlayLive,
                    onToggleFavorite = onToggleFavorite,
                    onHideShow = { pendingHideTitle = it }
                )
            }
            item {
                PickRow(
                    title = "Live Movies Right Now",
                    subtitle = "Feature films currently airing",
                    picks = liveMovies,
                    nowMs = nowMs,
                    onPlayLive = onPlayLive,
                    onToggleFavorite = onToggleFavorite,
                    onHideShow = { pendingHideTitle = it },
                    onShowMore = { mood = DiscoverLogic.Mood.MOVIES }
                )
            }
            item {
                PickRow(
                    title = "Worth Watching Now • ${mood.label}",
                    subtitle = "Long-press any card to hide a show",
                    picks = topLive.take(if (expanded) 12 else 8),
                    nowMs = nowMs,
                    onPlayLive = onPlayLive,
                    onToggleFavorite = onToggleFavorite,
                    onHideShow = { pendingHideTitle = it },
                    onShowMore = { expanded = !expanded }
                )
            }
            item {
                PickRow(
                    title = "Coming Up in 60 Minutes",
                    subtitle = "Tap the bell icon to set a reminder",
                    picks = upcoming,
                    nowMs = nowMs,
                    isUpcoming = true,
                    reminderById = reminderById,
                    onPlayLive = onPlayLive,
                    onToggleFavorite = onToggleFavorite,
                    onHideShow = { pendingHideTitle = it },
                    onSetReminder = onSetReminder,
                    onCancelReminder = onCancelReminder
                )
            }

            if (shows.isNotEmpty()) {
                item {
                    SectionHeader(
                        "Past Episodes by Show",
                        "${shows.size} shows • Tap Latest or All episodes"
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(shows, key = { "sh_${it.title}" }) { show ->
                            val latest = show.episodes.firstOrNull()
                            ShowCard(
                                show = show,
                                onOpenEpisodes = { selectedShow = show },
                                onPlayLatest = { if (latest != null) onPlayCatchup(latest.channel, latest.program) },
                                onLongClick = { pendingHideTitle = show.title },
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
            timeFmt = timeFmt,
            episodeFmt = episodeFmt,
            onDismiss = { selectedShow = null },
            onHideShow = { onHideShow(show.title) },
            onPlayCatchup = onPlayCatchup
        )
    }

    pendingHideTitle?.let { title ->
        AlertDialog(
            onDismissRequest = { pendingHideTitle = null },
            containerColor = BgCard,
            title = { Text("Hide from Discover?", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold) },
            text = { Text("\"$title\" won't show up in Discover recommendations. You can unhide it anytime.", color = TextSecondary, fontSize = 12.5.sp) },
            dismissButton = {
                TextButton(onClick = { pendingHideTitle = null }) { Text("Cancel", color = TextMuted) }
            },
            confirmButton = {
                TextButton(onClick = {
                    onHideShow(title)
                    pendingHideTitle = null
                }) { Text("Hide", color = AccentLive, fontWeight = FontWeight.Bold) }
            }
        )
    }

    if (showHiddenDialog) {
        HiddenShowsDialog(
            habitProfile = habitProfile,
            onDismiss = { showHiddenDialog = false },
            onUnhideShow = onUnhideShow,
            onClearHidden = onClearHiddenShows
        )
    }
}

@Composable
private fun QuickButton(
    icon: ImageVector,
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
