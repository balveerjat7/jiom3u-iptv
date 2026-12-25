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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.jiom3u.app.model.Channel
import com.jiom3u.app.model.EpgProgram
import com.jiom3u.app.model.JioTvServerStatus
import com.jiom3u.app.model.Playlist
import com.jiom3u.app.model.ServerRunState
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    channels: List<Channel>,
    recentChannels: List<Channel>,
    playlists: List<Playlist>,
    selectedPlaylistId: String,
    categories: List<String>,
    selectedCategory: String,
    languages: List<String>,
    selectedLanguage: String,
    searchQuery: String,
    preferGridView: Boolean,
    serverStatus: JioTvServerStatus,
    nowPlayingLookup: (Channel) -> EpgProgram?,
    nextPlayingLookup: (Channel) -> EpgProgram?,
    onPrefetchEpg: (Channel) -> Unit,
    onSearchChange: (String) -> Unit,
    onSelectPlaylist: (String) -> Unit,
    onSelectCategory: (String) -> Unit,
    onSelectLanguage: (String) -> Unit,
    onToggleGridView: () -> Unit,
    onPlayChannel: (Channel) -> Unit,
    onToggleFavorite: (Channel) -> Unit,
    onEditChannel: (Channel) -> Unit,
    onOpenJioLogin: () -> Unit,
    onOpenPlaylists: () -> Unit,
    inlinePlayerSlot: (@Composable () -> Unit)? = null
) {
    var searchExpanded by remember { mutableStateOf(false) }
    val timeFmt = remember { SimpleDateFormat("hh:mm a", Locale.getDefault()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDeep)
    ) {
        // Header bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Brush.linearGradient(listOf(AccentCyan, AccentIndigo))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.LiveTv, contentDescription = null, tint = BgDeep, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(10.dp))
                Column {
                    Text("JioM3U", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = TextPrimary, letterSpacing = (-0.4).sp)
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { onOpenPlaylists() }) {
                        val dotColor = when {
                            serverStatus.state == ServerRunState.RUNNING && serverStatus.isLoggedIn -> AccentGreen
                            serverStatus.state == ServerRunState.RUNNING -> AccentAmber
                            serverStatus.state == ServerRunState.STARTING -> AccentCyan
                            else -> AccentLive
                        }
                        Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(dotColor))
                        Spacer(Modifier.width(5.dp))
                        Text(
                            when {
                                serverStatus.state == ServerRunState.RUNNING && serverStatus.isLoggedIn -> "JioTV Ready • ${channels.size}"
                                serverStatus.state == ServerRunState.RUNNING -> "JioTV Login Needed"
                                serverStatus.state == ServerRunState.STARTING -> "Starting JioTV Go..."
                                else -> "Server Offline"
                            },
                            fontSize = 11.sp,
                            color = TextSecondary
                        )
                    }
                }
            }

            IconButton(onClick = { searchExpanded = !searchExpanded; if (!searchExpanded) onSearchChange("") }) {
                Icon(if (searchExpanded) Icons.Default.Close else Icons.Default.Search, contentDescription = "Search", tint = TextPrimary)
            }
            IconButton(onClick = onToggleGridView) {
                Icon(
                    if (preferGridView) Icons.AutoMirrored.Filled.ViewList else Icons.Default.GridView,
                    contentDescription = "Layout",
                    tint = TextPrimary
                )
            }
        }

        // Docked inline mini-player right at top of Home page
        inlinePlayerSlot?.invoke()

        if (searchExpanded) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("Search channels, category, language...") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = BgCard,
                    unfocusedContainerColor = BgCard,
                    focusedBorderColor = AccentCyan,
                    unfocusedBorderColor = BorderSubtle
                ),
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = TextSecondary) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear", tint = TextSecondary)
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
            )
        }

        // Playlist source filter chips
        if (playlists.size > 1) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = selectedPlaylistId == "ALL",
                        onClick = { onSelectPlaylist("ALL") },
                        label = { Text("All Sources", fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AccentIndigo.copy(alpha = 0.25f),
                            selectedLabelColor = AccentIndigo
                        )
                    )
                }
                items(playlists.filter { it.enabled }, key = { it.id }) { pl ->
                    FilterChip(
                        selected = selectedPlaylistId == pl.id,
                        onClick = { onSelectPlaylist(pl.id) },
                        label = { Text("${pl.name} (${pl.channelCount})", fontSize = 12.sp, maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AccentIndigo.copy(alpha = 0.25f),
                            selectedLabelColor = AccentIndigo
                        )
                    )
                }
            }
        }

        // Category filter chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(categories, key = { "cat_$it" }) { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { onSelectCategory(cat) },
                    label = { Text(cat, fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AccentCyan.copy(alpha = 0.22f),
                        selectedLabelColor = AccentCyan
                    )
                )
            }
        }

        // Language filter chips
        if (languages.size > 1) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(languages, key = { "lang_$it" }) { lang ->
                    FilterChip(
                        selected = selectedLanguage == lang,
                        onClick = { onSelectLanguage(lang) },
                        label = {
                            Text(
                                if (lang == "All") "All Languages" else lang,
                                fontSize = 11.5.sp
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AccentIndigo.copy(alpha = 0.25f),
                            selectedLabelColor = AccentIndigo
                        )
                    )
                }
            }
        }

        // Prompt banner only if JioTV Go server is running, not logged in, and no JioTV channels are loaded
        val hasJioChannelsLoaded = channels.any { it.isJioChannel }
        if (serverStatus.state == ServerRunState.RUNNING && !serverStatus.isLoggedIn && !hasJioChannelsLoaded && selectedPlaylistId != "M3U_ONLY") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Brush.horizontalGradient(listOf(Color(0xFF172554), Color(0xFF1E293B))))
                    .border(1.dp, AccentCyan.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Connect your JioTV account", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Text("Login with OTP to load 800+ JioTV channels", color = TextSecondary, fontSize = 11.sp)
                }
                Button(
                    onClick = onOpenJioLogin,
                    colors = ButtonDefaults.buttonColors(containerColor = AccentCyan),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text("Login", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = BgDeep)
                }
            }
        }

        // Continue Watching row
        if (recentChannels.isNotEmpty() && searchQuery.isBlank() && selectedCategory == "All") {
            Text(
                "Recently Watched",
                style = MaterialTheme.typography.titleSmall,
                color = TextSecondary,
                modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 4.dp)
            )
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(recentChannels, key = { "rec_${it.id}" }) { ch ->
                    val recNow = nowPlayingLookup(ch)
                    Row(
                        modifier = Modifier
                            .width(172.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(BgCard)
                            .border(1.dp, BorderSubtle, RoundedCornerShape(12.dp))
                            .clickable { onPlayChannel(ch) }
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ChannelLogoBox(ch, sizeDp = 38)
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(ch.name, color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                recNow?.title ?: ch.group,
                                color = if (recNow != null) AccentCyan.copy(alpha = 0.9f) else TextMuted,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(4.dp))

        if (channels.isEmpty()) {
            EmptyChannelsState(onOpenPlaylists = onOpenPlaylists, onOpenJioLogin = onOpenJioLogin)
        } else if (preferGridView) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 122.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(channels, key = { it.id }) { ch ->
                    val nowProg = nowPlayingLookup(ch)
                    LaunchedEffect(ch.id, nowProg == null) {
                        if (nowProg == null && ch.isJioChannel) {
                            onPrefetchEpg(ch)
                        }
                    }
                    ChannelGridCard(
                        channel = ch,
                        nowProgram = nowProg,
                        timeFmt = timeFmt,
                        onClick = { onPlayChannel(ch) },
                        onLongClick = { onEditChannel(ch) }
                    )
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(channels, key = { it.id }) { ch ->
                    val nowProg = nowPlayingLookup(ch)
                    val nextProg = nextPlayingLookup(ch)
                    LaunchedEffect(ch.id, nowProg == null) {
                        if (nowProg == null && ch.isJioChannel) {
                            onPrefetchEpg(ch)
                        }
                    }
                    ChannelListRow(
                        channel = ch,
                        nowProgram = nowProg,
                        nextProgram = nextProg,
                        timeFmt = timeFmt,
                        onClick = { onPlayChannel(ch) },
                        onLongClick = { onEditChannel(ch) },
                        onToggleFavorite = { onToggleFavorite(ch) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChannelGridCard(
    channel: Channel,
    nowProgram: EpgProgram?,
    timeFmt: SimpleDateFormat,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(BgCard)
            .border(1.dp, BorderSubtle, RoundedCornerShape(14.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            ChannelLogoBox(channel, sizeDp = 50, modifier = Modifier.align(Alignment.Center))
            if (channel.isFavorite) {
                Icon(
                    Icons.Default.Favorite,
                    contentDescription = null,
                    tint = AccentLive,
                    modifier = Modifier.align(Alignment.TopEnd).size(14.dp)
                )
            }
            if (channel.isHd) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .clip(RoundedCornerShape(4.dp))
                        .background(AccentCyan.copy(alpha = 0.2f))
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                ) {
                    Text("HD", color = AccentCyan, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(Modifier.height(7.dp))
        Text(
            channel.name,
            color = TextPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(3.dp))
        if (nowProgram != null) {
            Text(
                nowProgram.title,
                color = AccentCyan,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                "${timeFmt.format(Date(nowProgram.startMs))} - ${timeFmt.format(Date(nowProgram.endMs))}",
                color = TextMuted,
                fontSize = 9.sp,
                maxLines = 1
            )
            Spacer(Modifier.height(4.dp))
            LinearProgressIndicator(
                progress = { nowProgram.progressAt(System.currentTimeMillis()) },
                modifier = Modifier.fillMaxWidth().height(2.5.dp).clip(RoundedCornerShape(2.dp)),
                color = AccentCyan,
                trackColor = BgElevated
            )
        } else {
            Text(
                channel.group,
                color = TextMuted,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Text(
                if (channel.isJioChannel) "Loading guide..." else "No guide data",
                color = TextMuted.copy(alpha = 0.7f),
                fontSize = 9.sp,
                maxLines = 1
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChannelListRow(
    channel: Channel,
    nowProgram: EpgProgram?,
    nextProgram: EpgProgram?,
    timeFmt: SimpleDateFormat,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(BgCard)
            .border(1.dp, BorderSubtle, RoundedCornerShape(14.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 11.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ChannelLogoBox(channel, sizeDp = 46)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        channel.name,
                        color = TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (channel.isHd) MiniBadge("HD", AccentCyan)
                    if (channel.isJioChannel) MiniBadge("JIO", AccentIndigo)
                    if (channel.isCatchupAvailable) MiniBadge("7D", AccentGreen)
                    if (channel.isProtected) MiniBadge("LOCK", AccentAmber)
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    buildString {
                        append(channel.group)
                        if (channel.language.isNotBlank()) append(" • ${channel.language}")
                    },
                    color = TextMuted,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onToggleFavorite, modifier = Modifier.size(34.dp)) {
                Icon(
                    if (channel.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = "Favorite",
                    tint = if (channel.isFavorite) AccentLive else TextMuted,
                    modifier = Modifier.size(19.dp)
                )
            }
        }

        // Live EPG guide strip directly below channel
        Spacer(Modifier.height(8.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(9.dp))
                .background(BgElevated.copy(alpha = 0.72f))
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            if (nowProgram != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(AccentLive)
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    ) {
                        Text("NOW", color = Color.White, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        nowProgram.title,
                        color = TextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        "${timeFmt.format(Date(nowProgram.startMs))}–${timeFmt.format(Date(nowProgram.endMs))}",
                        color = AccentCyan,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
                LinearProgressIndicator(
                    progress = { nowProgram.progressAt(System.currentTimeMillis()) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp)),
                    color = AccentCyan,
                    trackColor = BgCard
                )
                if (nextProgram != null) {
                    Text(
                        "Next • ${timeFmt.format(Date(nextProgram.startMs))}: ${nextProgram.title}",
                        color = TextSecondary,
                        fontSize = 10.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                Text(
                    if (channel.isJioChannel) "Live Guide loading..." else "No EPG guide available",
                    color = TextMuted,
                    fontSize = 11.sp
                )
            }
        }
    }
}

@Composable
fun ChannelLogoBox(channel: Channel, sizeDp: Int, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(sizeDp.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(BgElevated),
        contentAlignment = Alignment.Center
    ) {
        if (channel.logoUrl.isNotBlank()) {
            AsyncImage(
                model = channel.logoUrl,
                contentDescription = channel.name,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().padding(4.dp)
            )
        } else {
            Text(
                channel.name.take(2).uppercase(),
                color = AccentCyan,
                fontWeight = FontWeight.Bold,
                fontSize = (sizeDp * 0.34f).sp
            )
        }
    }
}

@Composable
fun MiniBadge(label: String, color: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(color.copy(alpha = 0.16f))
            .padding(horizontal = 5.dp, vertical = 1.dp)
    ) {
        Text(label, color = color, fontSize = 9.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun EmptyChannelsState(onOpenPlaylists: () -> Unit, onOpenJioLogin: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(68.dp)
                .clip(CircleShape)
                .background(BgCard)
                .border(1.dp, BorderSubtle, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.LiveTv, contentDescription = null, tint = AccentCyan, modifier = Modifier.size(32.dp))
        }
        Spacer(Modifier.height(16.dp))
        Text("No Channels Loaded Yet", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(6.dp))
        Text(
            "Login to the built-in JioTV Go server with OTP, or add any M3U / Xtream playlist to start watching.",
            color = TextSecondary,
            style = MaterialTheme.typography.bodyMedium
        )
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = onOpenJioLogin,
                colors = ButtonDefaults.buttonColors(containerColor = AccentCyan)
            ) { Text("JioTV Login", color = BgDeep, fontWeight = FontWeight.Bold) }
            Button(
                onClick = onOpenPlaylists,
                colors = ButtonDefaults.buttonColors(containerColor = BgCard)
            ) { Text("Add M3U / Xtream", color = TextPrimary) }
        }
    }
}
