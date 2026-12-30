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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
    isLoadingFreeChannels: Boolean = false,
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
    hiddenChannels: List<Channel> = emptyList(),
    onHideChannel: (Channel) -> Unit = {},
    onUnhideChannel: (Channel) -> Unit = {},
    onUnhideAllChannels: () -> Unit = {},
    onHideLanguage: (String) -> Unit = {},
    onOpenJioLogin: () -> Unit,
    onLoadFreeChannels: () -> Unit = {},
    onOpenPlaylists: () -> Unit,
    activeChannelId: String? = null,
    inlinePlayerSlot: (@Composable () -> Unit)? = null
) {
    var searchExpanded by remember { mutableStateOf(false) }
    var bannerDismissed by remember { mutableStateOf(false) }
    var categoryMenuOpen by remember { mutableStateOf(false) }
    var languageMenuOpen by remember { mutableStateOf(false) }
    var showHiddenDialog by remember { mutableStateOf(false) }
    var confirmHideLanguage by remember { mutableStateOf<String?>(null) }
    val showSourceBadge = remember(playlists) { playlists.count { it.enabled } > 1 }
    val timeFmt = remember { SimpleDateFormat("h:mm a", Locale.getDefault()) }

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
                        val hasFree = channels.any { !it.isJioChannel }
                        val dotColor = when {
                            serverStatus.state == ServerRunState.RUNNING && serverStatus.isLoggedIn -> AccentGreen
                            hasFree -> AccentGreen
                            serverStatus.state == ServerRunState.RUNNING -> AccentAmber
                            serverStatus.state == ServerRunState.STARTING -> AccentCyan
                            else -> AccentLive
                        }
                        Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(dotColor))
                        Spacer(Modifier.width(5.dp))
                        Text(
                            when {
                                serverStatus.state == ServerRunState.RUNNING && serverStatus.isLoggedIn -> "JioTV Ready • ${channels.size}"
                                hasFree -> "Free Live TV • ${channels.size} (No Login)"
                                serverStatus.state == ServerRunState.RUNNING -> "JioTV Login Optional"
                                serverStatus.state == ServerRunState.STARTING -> "Starting JioTV Go..."
                                else -> "Offline • Tap for Free TV"
                            },
                            fontSize = 11.sp,
                            color = TextSecondary
                        )
                    }
                }
            }

            if (hiddenChannels.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .height(30.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(BgCard)
                        .border(1.dp, AccentAmber.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                        .clickable { showHiddenDialog = true }
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        Icons.Default.VisibilityOff,
                        contentDescription = "Hidden channels (${hiddenChannels.size})",
                        tint = AccentAmber,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        "${hiddenChannels.size}",
                        color = AccentAmber,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                Spacer(Modifier.width(2.dp))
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

        // Compact 1-row Category + Language Dropdown Filter Bar (matches Guide tab)
        val hasActiveFilter = selectedCategory != "All" || selectedLanguage != "All"
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.weight(1f)) {
                val catActive = selectedCategory != "All"
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(11.dp))
                        .background(if (catActive) AccentCyan.copy(alpha = 0.16f) else BgCard)
                        .border(1.dp, if (catActive) AccentCyan else BorderSubtle, RoundedCornerShape(11.dp))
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

            if (languages.size > 1) {
                Box(modifier = Modifier.weight(1f)) {
                    val langActive = selectedLanguage != "All"
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(11.dp))
                            .background(if (langActive) AccentIndigo.copy(alpha = 0.22f) else BgCard)
                            .border(1.dp, if (langActive) AccentIndigo else BorderSubtle, RoundedCornerShape(11.dp))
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
                        val canHideLangInMenu = selectedLanguage != "All" && channels.any {
                            it.language.equals(selectedLanguage, ignoreCase = true)
                        }
                        if (canHideLangInMenu) {
                            androidx.compose.material3.HorizontalDivider(color = BorderSubtle.copy(alpha = 0.6f))
                            DropdownMenuItem(
                                leadingIcon = {
                                    Icon(
                                        Icons.Default.VisibilityOff,
                                        contentDescription = null,
                                        tint = AccentAmber,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                text = {
                                    Text(
                                        "Hide all $selectedLanguage",
                                        color = AccentAmber,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.5.sp
                                    )
                                },
                                onClick = {
                                    languageMenuOpen = false
                                    confirmHideLanguage = selectedLanguage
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

        // Optional JioTV banner (free live TV already works without any login)
        val hasJioChannelsLoaded = channels.any { it.isJioChannel }
        val hasFreeChannelsLoaded = channels.any { !it.isJioChannel }
        if (!bannerDismissed && serverStatus.state == ServerRunState.RUNNING && !serverStatus.isLoggedIn && !hasJioChannelsLoaded && selectedPlaylistId != "M3U_ONLY") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Brush.horizontalGradient(listOf(BgCard, BgElevated)))
                    .border(1.dp, (if (hasFreeChannelsLoaded) AccentGreen else AccentCyan).copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                    .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        if (hasFreeChannelsLoaded) "Free Live TV Ready (No Login)" else "Connect JioTV (Optional)",
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.5.sp
                    )
                    Text(
                        if (hasFreeChannelsLoaded) "Optional: Login with JioTV OTP for 800+ extra channels" else "Login with OTP or tap Load Free TV below",
                        color = TextSecondary,
                        fontSize = 10.5.sp
                    )
                }
                Button(
                    onClick = onOpenJioLogin,
                    colors = ButtonDefaults.buttonColors(containerColor = AccentCyan),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.height(32.dp)
                ) {
                    Text("JioTV", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = BgDeep)
                }
                IconButton(onClick = { bannerDismissed = true }, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Dismiss", tint = TextMuted, modifier = Modifier.size(16.dp))
                }
            }
        }

        // Compact Continue Watching strip
        if (recentChannels.isNotEmpty() && searchQuery.isBlank() && selectedCategory == "All") {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 3.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                item {
                    Text(
                        "RECENT",
                        color = TextMuted,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp
                    )
                }
                items(recentChannels, key = { "rec_${it.id}" }) { ch ->
                    val isPlaying = ch.id == activeChannelId
                    Row(
                        modifier = Modifier
                            .width(142.dp)
                            .height(42.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isPlaying) AccentCyan.copy(alpha = 0.16f) else BgCard)
                            .border(
                                width = if (isPlaying) 1.4.dp else 0.8.dp,
                                color = if (isPlaying) AccentCyan else BorderSubtle,
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable { onPlayChannel(ch) }
                            .padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ChannelLogoBox(ch, sizeDp = 28, isHighlighted = isPlaying)
                        Spacer(Modifier.width(7.dp))
                        if (isPlaying) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(androidx.compose.foundation.shape.CircleShape)
                                    .background(AccentGreen)
                            )
                            Spacer(Modifier.width(5.dp))
                        }
                        Text(
                            ch.name,
                            color = if (isPlaying) AccentCyan else TextPrimary,
                            fontSize = 11.sp,
                            fontWeight = if (isPlaying) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(2.dp))

        if (channels.isEmpty() && isLoadingFreeChannels) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator(color = AccentCyan, modifier = Modifier.size(34.dp), strokeWidth = 3.dp)
                    Text("Loading Free Live TV (No Login Needed)...", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
                    Text("Fetching 800+ public Indian channels", color = TextMuted, fontSize = 11.5.sp)
                }
            }
        } else if (channels.isEmpty()) {
            EmptyChannelsState(
                onLoadFreeChannels = onLoadFreeChannels,
                onOpenPlaylists = onOpenPlaylists,
                onOpenJioLogin = onOpenJioLogin
            )
        } else if (preferGridView) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 116.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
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
                        isPlaying = ch.id == activeChannelId,
                        timeFmt = timeFmt,
                        onClick = { onPlayChannel(ch) },
                        onLongClick = { onEditChannel(ch) },
                        onHideChannel = { onHideChannel(ch) }
                    )
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp),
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
                        isPlaying = ch.id == activeChannelId,
                        showSourceBadge = showSourceBadge,
                        timeFmt = timeFmt,
                        onClick = { onPlayChannel(ch) },
                        onLongClick = { onEditChannel(ch) },
                        onToggleFavorite = { onToggleFavorite(ch) },
                        onHideChannel = { onHideChannel(ch) }
                    )
                }
            }
        }
    }

    if (showHiddenDialog) {
        HiddenChannelsDialog(
            hiddenChannels = hiddenChannels,
            activeChannelId = activeChannelId,
            onPreviewChannel = onPlayChannel,
            onUnhideChannel = onUnhideChannel,
            onUnhideAll = onUnhideAllChannels,
            onDismiss = { showHiddenDialog = false }
        )
    }

    confirmHideLanguage?.let { lang ->
        val count = channels.count { it.language.equals(lang, ignoreCase = true) }
        AlertDialog(
            onDismissRequest = { confirmHideLanguage = null },
            containerColor = BgCard,
            title = {
                Text("Hide all $lang channels?", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    "This will hide $count $lang channel${if (count == 1) "" else "s"} from Live TV. You can preview or restore them anytime from Hidden Channels.",
                    color = TextSecondary,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmHideLanguage = null
                        onHideLanguage(lang)
                    }
                ) {
                    Text("Hide All", color = AccentAmber, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmHideLanguage = null }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChannelGridCard(
    channel: Channel,
    nowProgram: EpgProgram?,
    isPlaying: Boolean,
    timeFmt: SimpleDateFormat,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onHideChannel: () -> Unit
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(13.dp))
            .background(if (isPlaying) AccentCyan.copy(alpha = 0.16f) else BgCard)
            .border(
                width = if (isPlaying) 1.6.dp else 0.8.dp,
                color = if (isPlaying) AccentCyan else BorderSubtle,
                shape = RoundedCornerShape(13.dp)
            )
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 8.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Dedicated badge row above the logo so PLAY/HD never overlaps the logo box
        Row(
            modifier = Modifier.fillMaxWidth().height(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            when {
                isPlaying -> Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(AccentGreen)
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                ) {
                    Text("PLAY", color = BgDeep, fontSize = 7.5.sp, lineHeight = 9.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, softWrap = false)
                }
                channel.isHd -> Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(AccentCyan.copy(alpha = 0.2f))
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                ) {
                    Text("HD", color = AccentCyan, fontSize = 7.5.sp, lineHeight = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                }
                else -> Spacer(Modifier.width(1.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                if (channel.isFavorite) {
                    Icon(
                        Icons.Default.Favorite,
                        contentDescription = null,
                        tint = AccentLive,
                        modifier = Modifier.size(13.dp)
                    )
                }
                Icon(
                    Icons.Default.VisibilityOff,
                    contentDescription = "Hide ${channel.name}",
                    tint = TextMuted.copy(alpha = 0.8f),
                    modifier = Modifier
                        .size(14.dp)
                        .clickable { onHideChannel() }
                )
            }
        }
        Spacer(Modifier.height(2.dp))
        ChannelLogoBox(channel, sizeDp = 52, isHighlighted = isPlaying)
        Spacer(Modifier.height(6.dp))
        Text(
            channel.name,
            color = if (isPlaying) AccentCyan else TextPrimary,
            fontSize = 11.5.sp,
            fontWeight = if (isPlaying) FontWeight.Bold else FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(2.dp))
        if (nowProgram != null) {
            Text(
                nowProgram.title,
                color = AccentCyan,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                formatShortProgramRange(nowProgram.startMs, nowProgram.endMs, timeFmt),
                color = TextMuted,
                fontSize = 9.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            LinearProgressIndicator(
                progress = { nowProgram.progressAt(System.currentTimeMillis()) },
                modifier = Modifier.fillMaxWidth().height(2.5.dp).clip(RoundedCornerShape(2.dp)),
                color = AccentCyan,
                trackColor = BgElevated,
                gapSize = 0.dp,
                drawStopIndicator = {}
            )
        } else {
            Text(
                channel.group,
                color = TextMuted,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(3.dp))
            Text(
                if (channel.isJioChannel) "Loading..." else "No guide",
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
    isPlaying: Boolean,
    showSourceBadge: Boolean,
    timeFmt: SimpleDateFormat,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onHideChannel: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(13.dp))
            .background(if (isPlaying) AccentCyan.copy(alpha = 0.14f) else BgCard)
            .border(
                width = if (isPlaying) 1.6.dp else 0.7.dp,
                color = if (isPlaying) AccentCyan else BorderSubtle.copy(alpha = 0.75f),
                shape = RoundedCornerShape(13.dp)
            )
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ChannelLogoBox(channel, sizeDp = 50, isHighlighted = isPlaying)
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        channel.name,
                        color = if (isPlaying) AccentCyan else TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = if (isPlaying) FontWeight.Bold else FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isPlaying) MiniBadge("PLAYING", AccentGreen)
                    if (channel.isHd) MiniBadge("HD", AccentCyan)
                    if (showSourceBadge && channel.isJioChannel) MiniBadge("JIO", AccentIndigo)
                    if (channel.isCatchupAvailable) MiniBadge("7D", AccentGreen)
                    if (channel.isProtected) MiniBadge("LOCK", AccentAmber)
                }
                Spacer(Modifier.height(1.dp))
                Text(
                    buildString {
                        append(channel.group)
                        if (channel.language.isNotBlank()) append(" • ${channel.language}")
                    },
                    color = if (isPlaying) TextSecondary else TextMuted,
                    fontSize = 10.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onHideChannel, modifier = Modifier.size(30.dp)) {
                Icon(
                    Icons.Default.VisibilityOff,
                    contentDescription = "Hide ${channel.name}",
                    tint = TextMuted,
                    modifier = Modifier.size(17.dp)
                )
            }
            IconButton(onClick = onToggleFavorite, modifier = Modifier.size(30.dp)) {
                Icon(
                    if (channel.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = "Favorite",
                    tint = if (channel.isFavorite) AccentLive else TextMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // Sleek flat live EPG guide strip directly below channel
        Spacer(Modifier.height(6.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(if (isPlaying) BgCard.copy(alpha = 0.72f) else BgElevated.copy(alpha = 0.45f))
                .padding(horizontal = 8.dp, vertical = 5.dp),
            verticalArrangement = Arrangement.spacedBy(2.5.dp)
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
                        Text("NOW", color = Color.White, fontSize = 7.5.sp, lineHeight = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                    }
                    Text(
                        nowProgram.title,
                        color = TextPrimary,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        formatShortProgramRange(nowProgram.startMs, nowProgram.endMs, timeFmt),
                        color = AccentCyan,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                LinearProgressIndicator(
                    progress = { nowProgram.progressAt(System.currentTimeMillis()) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp)
                        .clip(RoundedCornerShape(2.dp)),
                    color = AccentCyan,
                    trackColor = BgCard,
                    gapSize = 0.dp,
                    drawStopIndicator = {}
                )
                if (nextProgram != null) {
                    Text(
                        "Next • ${formatShortTime(nextProgram.startMs, timeFmt)}: ${nextProgram.title}",
                        color = TextSecondary,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                Text(
                    if (channel.isJioChannel) "Live Guide loading..." else "No EPG guide available",
                    color = TextMuted,
                    fontSize = 10.5.sp
                )
            }
        }
    }
}

private fun formatShortTime(ms: Long, timeFmt: SimpleDateFormat): String {
    return timeFmt.format(Date(ms)).lowercase(Locale.getDefault())
}

private fun formatShortProgramRange(startMs: Long, endMs: Long, timeFmt: SimpleDateFormat): String {
    val start = timeFmt.format(Date(startMs)).lowercase(Locale.getDefault())
    val end = timeFmt.format(Date(endMs)).lowercase(Locale.getDefault())
    val startParts = start.split(" ")
    val endParts = end.split(" ")
    return if (startParts.size == 2 && endParts.size == 2 && startParts[1] == endParts[1]) {
        "${startParts[0]}–${endParts[0]} ${endParts[1]}"
    } else {
        "$start–$end"
    }
}

@Composable
fun ChannelLogoBox(
    channel: Channel,
    sizeDp: Int,
    modifier: Modifier = Modifier,
    isHighlighted: Boolean = false
) {
    val initials = androidx.compose.runtime.remember(channel.name) {
        channel.name
            .trim()
            .split(Regex("""\s+"""))
            .filter { it.isNotBlank() }
            .take(2)
            .mapNotNull { it.firstOrNull()?.uppercaseChar() }
            .joinToString("")
            .ifBlank { channel.name.take(2).uppercase() }
    }
    var showFallback by androidx.compose.runtime.remember(channel.logoUrl) {
        mutableStateOf(channel.logoUrl.isBlank())
    }
    Box(
        modifier = modifier
            .size(sizeDp.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(BgElevated)
            .border(
                width = if (isHighlighted) 1.5.dp else 0.7.dp,
                color = if (isHighlighted) AccentCyan else BorderSubtle.copy(alpha = 0.75f),
                shape = RoundedCornerShape(10.dp)
            ),
        contentAlignment = Alignment.Center
    ) {
        if (channel.logoUrl.isNotBlank()) {
            val context = androidx.compose.ui.platform.LocalContext.current
            val targetPx = with(androidx.compose.ui.platform.LocalDensity.current) { (sizeDp.dp).roundToPx().coerceAtLeast(32) }
            val req = androidx.compose.runtime.remember(channel.logoUrl, targetPx) {
                coil.request.ImageRequest.Builder(context)
                    .data(channel.logoUrl)
                    .size(targetPx, targetPx)
                    .precision(coil.size.Precision.INEXACT)
                    .crossfade(true)
                    .build()
            }
            AsyncImage(
                model = req,
                contentDescription = channel.name,
                contentScale = ContentScale.Fit,
                onLoading = { showFallback = true },
                onSuccess = { showFallback = false },
                onError = { showFallback = true },
                modifier = Modifier.fillMaxSize().padding(2.dp)
            )
        }
        if (showFallback) {
            Text(
                initials,
                color = if (isHighlighted) AccentCyan else TextSecondary,
                fontWeight = FontWeight.Bold,
                fontSize = (sizeDp * 0.32f).sp,
                maxLines = 1,
                softWrap = false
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
            .padding(horizontal = 5.dp, vertical = 1.5.dp)
    ) {
        Text(
            label,
            color = color,
            fontSize = 9.sp,
            lineHeight = 11.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun EmptyChannelsState(
    onLoadFreeChannels: () -> Unit,
    onOpenPlaylists: () -> Unit,
    onOpenJioLogin: () -> Unit
) {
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
        Text("Ready to Watch Live TV", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(6.dp))
        Text(
            "Load 800+ free public Indian channels instantly with no login, or connect JioTV Go / add M3U & Xtream playlists.",
            color = TextSecondary,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        Spacer(Modifier.height(20.dp))
        Button(
            onClick = onLoadFreeChannels,
            colors = ButtonDefaults.buttonColors(containerColor = AccentGreen),
            modifier = Modifier.fillMaxWidth(0.82f)
        ) {
            Text("Load Free Live TV (No Login)", color = BgDeep, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = onOpenJioLogin,
                colors = ButtonDefaults.buttonColors(containerColor = AccentCyan)
            ) { Text("JioTV Login", color = BgDeep, fontWeight = FontWeight.Bold) }
            Button(
                onClick = onOpenPlaylists,
                colors = ButtonDefaults.buttonColors(containerColor = BgCard)
            ) { Text("Free Servers / M3U", color = TextPrimary) }
        }
    }
}
