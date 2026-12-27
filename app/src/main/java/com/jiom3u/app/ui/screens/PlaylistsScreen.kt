package com.jiom3u.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddLink
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.clickable
import com.jiom3u.app.data.FreeIptvCatalogClient
import com.jiom3u.app.model.FreeTvSource
import com.jiom3u.app.model.JioTvServerStatus
import com.jiom3u.app.model.OnlineIptvList
import com.jiom3u.app.model.Playlist
import com.jiom3u.app.model.PlaylistType
import com.jiom3u.app.model.ServerRunState
import com.jiom3u.app.ui.components.AddM3uUrlDialog
import com.jiom3u.app.ui.components.AddXtreamDialog
import com.jiom3u.app.ui.components.OnlineFreeTvBrowserDialog
import com.jiom3u.app.ui.components.ServerLogsDialog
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

@Composable
fun PlaylistsScreen(
    playlists: List<Playlist>,
    serverStatus: JioTvServerStatus,
    onStartServer: () -> Unit,
    onStopServer: () -> Unit,
    onRestartServer: () -> Unit,
    onOpenJioLogin: () -> Unit,
    onLogoutJio: () -> Unit,
    onSyncJioChannels: () -> Unit,
    onFetchOnlineCatalog: suspend (FreeTvSource, Boolean) -> Result<List<OnlineIptvList>>,
    onFetchOnlineLanguages: suspend (Boolean) -> Result<List<OnlineIptvList>>,
    onAddOnlineList: suspend (OnlineIptvList) -> Result<Int>,
    onAddM3uUrl: (String, String, String) -> Unit,
    onImportM3uFile: (String, Uri) -> Unit,
    onAddXtream: (String, String, String, String) -> Unit,
    onRefreshPlaylist: (Playlist) -> Unit,
    onTogglePlaylistEnabled: (Playlist, Boolean) -> Unit,
    onDeletePlaylist: (Playlist) -> Unit,
    onCheckAllDead: () -> Unit = {},
    onCheckPlaylistDead: (Playlist) -> Unit = {},
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    var showAddM3u by remember { mutableStateOf(false) }
    var showAddXtream by remember { mutableStateOf(false) }
    var showFreeBrowser by remember { mutableStateOf(false) }
    var showLogs by remember { mutableStateOf(false) }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            onImportM3uFile("Imported M3U", uri)
        }
    }

    fun copyToClipboard(label: String, text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
        onNotify("Copied $label")
    }

    val existingIds = remember(playlists) { playlists.map { it.id }.toSet() }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(BgDeep),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Sources & Playlists", style = MaterialTheme.typography.headlineSmall)
            Text("Free public TV (no login) + optional JioTV Go + M3U & Xtream", style = MaterialTheme.typography.bodySmall)
        }

        // Built-in JioTV Go Control Card
        item {
            val statusColor = when {
                serverStatus.state == ServerRunState.RUNNING && serverStatus.isLoggedIn -> AccentGreen
                serverStatus.state == ServerRunState.RUNNING -> AccentAmber
                serverStatus.state == ServerRunState.STARTING -> AccentCyan
                else -> AccentLive
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Brush.linearGradient(listOf(BgCard, BgElevated)))
                    .border(1.dp, AccentCyan.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(AccentCyan.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Tv, contentDescription = null, tint = AccentCyan)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            if (serverStatus.isRemoteMode) "JioTV Go (Remote)" else "JioTV Go (Built-in • Optional)",
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.5.sp
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(statusColor))
                            Spacer(Modifier.width(6.dp))
                            val hostShort = serverStatus.baseUrl.removePrefix("http://").removePrefix("https://")
                            Text(
                                "${serverStatus.state.name} • ${if (serverStatus.isLoggedIn) "Logged In" else "Not Logged In"} • $hostShort",
                                color = TextSecondary,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    IconButton(onClick = { showLogs = true }) {
                        Icon(Icons.Default.Terminal, contentDescription = "Server logs", tint = TextSecondary)
                    }
                }

                if (serverStatus.errorMessage != null) {
                    Text(serverStatus.errorMessage, color = AccentLive, fontSize = 11.5.sp)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (serverStatus.state == ServerRunState.RUNNING) {
                        if (!serverStatus.isRemoteMode) {
                            OutlinedButton(
                                onClick = onStopServer,
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(vertical = 8.dp)
                            ) {
                                Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Stop", fontSize = 12.sp)
                            }
                        }
                        Button(
                            onClick = if (serverStatus.isLoggedIn) onSyncJioChannels else onOpenJioLogin,
                            colors = ButtonDefaults.buttonColors(containerColor = AccentCyan),
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(vertical = 8.dp)
                        ) {
                            Text(
                                if (serverStatus.isLoggedIn) "Sync Channels" else "OTP Login",
                                color = BgDeep,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                    } else {
                        Button(
                            onClick = onStartServer,
                            colors = ButtonDefaults.buttonColors(containerColor = AccentCyan),
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(vertical = 8.dp)
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, tint = BgDeep, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (serverStatus.isRemoteMode) "Reconnect" else "Start Server", color = BgDeep, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                    OutlinedButton(onClick = onRestartServer, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)) {
                        Icon(Icons.Default.RestartAlt, contentDescription = "Restart server", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Restart", fontSize = 11.5.sp)
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(
                        onClick = { copyToClipboard("M3U URL", "${serverStatus.baseUrl}/playlist.m3u") },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(13.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Copy M3U", fontSize = 11.sp)
                    }
                    OutlinedButton(
                        onClick = { copyToClipboard("EPG URL", "${serverStatus.baseUrl}/epg.xml.gz") },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(13.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Copy EPG", fontSize = 11.sp)
                    }
                    if (serverStatus.isLoggedIn) {
                        Spacer(Modifier.weight(1f))
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(AccentLive.copy(alpha = 0.12f))
                                .border(1.dp, AccentLive.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                                .clickable(onClick = onLogoutJio)
                                .padding(horizontal = 9.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Logout JioTV", tint = AccentLive, modifier = Modifier.size(14.dp))
                            Text("Logout", color = AccentLive, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }

        // Add External Playlists buttons
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ActionTile(
                    title = "M3U URL",
                    icon = Icons.Default.AddLink,
                    accent = AccentCyan,
                    modifier = Modifier.weight(1f),
                    onClick = { showAddM3u = true }
                )
                ActionTile(
                    title = "Local File",
                    icon = Icons.Default.FileOpen,
                    accent = AccentIndigo,
                    modifier = Modifier.weight(1f),
                    onClick = { filePicker.launch(arrayOf("*/*")) }
                )
                ActionTile(
                    title = "Xtream",
                    icon = Icons.Default.Tv,
                    accent = AccentGreen,
                    modifier = Modifier.weight(1f),
                    onClick = { showAddXtream = true }
                )
            }
        }

        // Online Free TV Fetcher Card (No hardcoded M3U playlists — fetched live from internet)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Brush.linearGradient(listOf(BgCard, BgElevated)))
                    .border(1.dp, AccentGreen.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                    .clickable { showFreeBrowser = true }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(AccentGreen.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Public, contentDescription = null, tint = AccentGreen, modifier = Modifier.size(21.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            "Fetch Free TV Online",
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        MiniBadge("LIVE", AccentGreen)
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "Free-Codecs, iptv-org (200+ languages) & Free-TV ↗",
                        color = AccentCyan.copy(alpha = 0.9f),
                        fontSize = 11.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable {
                            runCatching { uriHandler.openUri(FreeIptvCatalogClient.FREE_CODECS_FINDER_PAGE) }
                        }
                    )
                }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = { showFreeBrowser = true },
                    colors = ButtonDefaults.buttonColors(containerColor = AccentGreen),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.height(36.dp)
                ) {
                    Text("Browse", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF041A0B))
                }
            }
        }

        item {
            val hasFreePlaylists = playlists.any { it.type != PlaylistType.JIOTV_GO && it.enabled }
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "Configured Playlists (${playlists.size})",
                    style = MaterialTheme.typography.titleSmall,
                    color = TextSecondary
                )
                if (hasFreePlaylists) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(AccentCyan.copy(alpha = 0.14f))
                            .border(1.dp, AccentCyan.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                            .clickable { onCheckAllDead() }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Default.NetworkCheck, contentDescription = null, tint = AccentCyan, modifier = Modifier.size(14.dp))
                        Text("Check Dead", color = AccentCyan, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        items(playlists, key = { it.id }) { pl ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(BgCard)
                    .border(1.dp, BorderSubtle, RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(pl.name, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                        if (pl.type != PlaylistType.JIOTV_GO || !pl.name.contains("JioTV Go", ignoreCase = true)) {
                            MiniBadge(pl.type.name.replace("_", " "), AccentIndigo)
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text("${pl.channelCount} channels", color = TextMuted, fontSize = 11.5.sp)
                }
                if (pl.type != PlaylistType.JIOTV_GO) {
                    IconButton(onClick = { onCheckPlaylistDead(pl) }) {
                        Icon(Icons.Default.NetworkCheck, contentDescription = "Check dead channels", tint = AccentGreen, modifier = Modifier.size(19.dp))
                    }
                }
                IconButton(onClick = { onRefreshPlaylist(pl) }) {
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = AccentCyan, modifier = Modifier.size(19.dp))
                }
                Switch(
                    checked = pl.enabled,
                    onCheckedChange = { onTogglePlaylistEnabled(pl, it) }
                )
                if (pl.type != PlaylistType.JIOTV_GO) {
                    IconButton(onClick = { onDeletePlaylist(pl) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = AccentLive, modifier = Modifier.size(19.dp))
                    }
                }
            }
        }
    }

    if (showFreeBrowser) {
        OnlineFreeTvBrowserDialog(
            existingPlaylistIds = existingIds,
            onDismiss = { showFreeBrowser = false },
            onFetchCatalog = onFetchOnlineCatalog,
            onFetchLanguages = onFetchOnlineLanguages,
            onAddOnlineList = onAddOnlineList
        )
    }

    if (showAddM3u) {
        AddM3uUrlDialog(onDismiss = { showAddM3u = false }, onAdd = onAddM3uUrl)
    }
    if (showAddXtream) {
        AddXtreamDialog(onDismiss = { showAddXtream = false }, onAdd = onAddXtream)
    }
    if (showLogs) {
        ServerLogsDialog(logs = serverStatus.lastLogs, onDismiss = { showLogs = false })
    }
}

@Composable
private fun ActionTile(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(BgCard)
            .border(1.dp, BorderSubtle, RoundedCornerShape(14.dp))
            .padding(vertical = 12.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        IconButton(
            onClick = onClick,
            modifier = Modifier.size(38.dp).clip(CircleShape).background(accent.copy(alpha = 0.16f))
        ) {
            Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text(title, color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}
