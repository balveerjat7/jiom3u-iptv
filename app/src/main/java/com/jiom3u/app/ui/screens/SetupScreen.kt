package com.jiom3u.app.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AddLink
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jiom3u.app.model.BUILTIN_FREE_PRESETS
import com.jiom3u.app.model.FreePlaylistPreset
import com.jiom3u.app.model.JioTvServerStatus
import com.jiom3u.app.model.Playlist
import com.jiom3u.app.model.ServerRunState
import com.jiom3u.app.ui.components.AddM3uUrlDialog
import com.jiom3u.app.ui.components.AddXtreamDialog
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
import com.jiom3u.app.ui.theme.OnAccent
import com.jiom3u.app.ui.theme.TextMuted
import com.jiom3u.app.ui.theme.TextPrimary
import com.jiom3u.app.ui.theme.TextSecondary
import kotlinx.coroutines.launch

@Composable
fun SetupScreen(
    playlists: List<Playlist>,
    totalChannels: Int,
    serverStatus: JioTvServerStatus,
    snackbarHostState: SnackbarHostState,
    onLoadFreePreset: suspend (FreePlaylistPreset) -> Result<Int>,
    onStartJioServer: () -> Unit,
    onOpenJioLogin: () -> Unit,
    onSyncJioChannels: suspend () -> Result<Int>,
    onAddM3uUrl: suspend (String, String, String) -> Result<Int>,
    onImportM3uFile: suspend (String, Uri) -> Result<Int>,
    onAddXtream: suspend (String, String, String, String) -> Result<Int>,
    onFinishSetup: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var showAddM3u by remember { mutableStateOf(false) }
    var showAddXtream by remember { mutableStateOf(false) }
    var loadingKey by remember { mutableStateOf<String?>(null) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val quickPresets = remember {
        BUILTIN_FREE_PRESETS.filter {
            it.id in setOf("free_iptv_india", "free_iptv_hindi", "free_iptv_global")
        }
    }
    val addedIds = remember(playlists) { playlists.filter { it.channelCount > 0 }.map { it.id }.toSet() }
    val jioCount = remember(playlists) {
        playlists.firstOrNull { it.id == "builtin_jiotv_go" }?.channelCount ?: 0
    }
    val m3uCount = remember(playlists) {
        playlists.filter { it.id != "builtin_jiotv_go" && it.id !in quickPresets.map { p -> p.id } && it.type.name == "M3U_URL" }
            .sumOf { it.channelCount }
    }
    val fileCount = remember(playlists) {
        playlists.filter { it.type.name == "M3U_FILE" }.sumOf { it.channelCount }
    }
    val xtreamCount = remember(playlists) {
        playlists.filter { it.type.name == "XTREAM" }.sumOf { it.channelCount }
    }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                loadingKey = "local_file"
                errorText = null
                onImportM3uFile("Local M3U", uri)
                    .onFailure { errorText = "File import failed: ${it.message}" }
                loadingKey = null
            }
        }
    }

    Scaffold(
        containerColor = BgDeep,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(BgSurface)
            ) {
                HorizontalDivider(color = BorderSubtle)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (totalChannels == 0) {
                        TextButton(onClick = onFinishSetup) {
                            Text("Skip for now", color = TextSecondary, fontSize = 13.sp)
                        }
                    }
                    Button(
                        onClick = onFinishSetup,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (totalChannels > 0) AccentCyan else BgElevated
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text(
                            if (totalChannels > 0) "Start Watching ($totalChannels ch)" else "Continue to Home",
                            color = if (totalChannels > 0) OnAccent else TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            tint = if (totalChannels > 0) OnAccent else TextPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Hero Header
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Brush.linearGradient(listOf(AccentCyan, AccentIndigo))),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.LiveTv, contentDescription = null, tint = OnAccent, modifier = Modifier.size(28.dp))
                        }
                        Column {
                            Text(
                                "Welcome to JioM3U IPTV",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                "Quick Setup • Pick what you want to add",
                                color = AccentCyan,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    Text(
                        "You can load fresh Free Live TV directly from the internet (no login needed), or connect JioTV, M3U URL, Local File, or Xtream Codes.",
                        color = TextSecondary,
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp
                    )
                }
            }

            if (errorText != null) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(AccentLive.copy(alpha = 0.14f))
                            .border(1.dp, AccentLive.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(errorText!!, color = AccentLive, fontSize = 12.sp, modifier = Modifier.weight(1f))
                        TextButton(onClick = { errorText = null }, contentPadding = PaddingValues(horizontal = 6.dp)) {
                            Text("OK", color = AccentLive, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // 1. Load Free Live TV (No Login, Live Internet Fetch with Auto-Fallback Mirrors)
            item {
                val indiaPreset = quickPresets.firstOrNull { it.id == "free_iptv_india" } ?: BUILTIN_FREE_PRESETS.first()
                val indiaAdded = indiaPreset.id in addedIds
                val indiaCount = playlists.firstOrNull { it.id == indiaPreset.id }?.channelCount ?: 0

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(Brush.linearGradient(listOf(BgCard, BgElevated)))
                        .border(
                            width = 1.5.dp,
                            color = if (indiaAdded) AccentGreen else AccentGreen.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(18.dp)
                        )
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(AccentGreen.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Public, contentDescription = null, tint = AccentGreen, modifier = Modifier.size(22.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Free Live TV", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.5.sp)
                                MiniBadge("NO LOGIN", AccentGreen)
                            }
                            Text(
                                if (indiaAdded) "$indiaCount fresh channels ready • auto-fallback active"
                                else "Fetches live public channels from internet (auto-switches mirror if a link is down)",
                                color = TextSecondary,
                                fontSize = 11.5.sp
                            )
                        }
                        if (indiaAdded) {
                            Icon(Icons.Default.CheckCircle, contentDescription = "Added", tint = AccentGreen, modifier = Modifier.size(22.dp))
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        quickPresets.forEach { preset ->
                            val isLoadingThis = loadingKey == preset.id
                            val isDone = preset.id in addedIds
                            val chipLabel = when (preset.id) {
                                "free_iptv_india" -> "India"
                                "free_iptv_hindi" -> "Hindi"
                                else -> "Global"
                            }
                            if (preset.id == "free_iptv_india") {
                                Button(
                                    enabled = loadingKey == null,
                                    onClick = {
                                        scope.launch {
                                            loadingKey = preset.id
                                            errorText = null
                                            onLoadFreePreset(preset)
                                                .onFailure { errorText = "Free TV fetch failed: ${it.message}" }
                                            loadingKey = null
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = AccentGreen),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    modifier = Modifier.weight(1.3f).height(40.dp)
                                ) {
                                    if (isLoadingThis) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = OnAccent)
                                    } else {
                                        Text(
                                            if (isDone) "Refresh India" else "Load India TV",
                                            color = Color(0xFF041A0B),
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            maxLines = 1
                                        )
                                    }
                                }
                            } else {
                                OutlinedButton(
                                    enabled = loadingKey == null,
                                    onClick = {
                                        scope.launch {
                                            loadingKey = preset.id
                                            errorText = null
                                            onLoadFreePreset(preset)
                                                .onFailure { errorText = "$chipLabel fetch failed: ${it.message}" }
                                            loadingKey = null
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                    modifier = Modifier.weight(1f).height(40.dp)
                                ) {
                                    if (isLoadingThis) {
                                        CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp, color = AccentGreen)
                                    } else {
                                        Text(
                                            if (isDone) "✓ $chipLabel" else "+ $chipLabel",
                                            color = if (isDone) AccentGreen else TextPrimary,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    "Or connect your own source",
                    color = TextMuted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 4.dp, start = 2.dp)
                )
            }

            // 2. JioTV Go (Built-in Server + OTP Login)
            item {
                val jioSubtitle = when {
                    serverStatus.isLoggedIn && jioCount > 0 -> "Logged in • $jioCount channels synced"
                    serverStatus.isLoggedIn -> "Logged in • Tap to sync 800+ channels"
                    serverStatus.state == ServerRunState.RUNNING -> "Server ready • Login with Jio number & OTP"
                    serverStatus.state == ServerRunState.STARTING -> "Starting embedded JioTV Go server..."
                    else -> "Tap to start server & login with Jio OTP"
                }
                SetupSourceCard(
                    title = "JioTV Go (Built-in)",
                    badge = "OTP",
                    subtitle = jioSubtitle,
                    icon = Icons.Default.Tv,
                    accent = AccentCyan,
                    isAdded = jioCount > 0,
                    isLoading = loadingKey == "jiotv",
                    actionLabel = when {
                        serverStatus.isLoggedIn -> "Sync"
                        serverStatus.state == ServerRunState.RUNNING -> "Login"
                        else -> "Start"
                    },
                    onClick = {
                        when {
                            serverStatus.isLoggedIn -> scope.launch {
                                loadingKey = "jiotv"
                                errorText = null
                                onSyncJioChannels()
                                    .onFailure { errorText = "JioTV sync failed: ${it.message}" }
                                loadingKey = null
                            }
                            serverStatus.state == ServerRunState.RUNNING -> onOpenJioLogin()
                            else -> {
                                onStartJioServer()
                                onOpenJioLogin()
                            }
                        }
                    }
                )
            }

            // 3. M3U / M3U8 URL
            item {
                SetupSourceCard(
                    title = "M3U / M3U8 URL",
                    badge = "URL",
                    subtitle = if (m3uCount > 0) "$m3uCount channels added from custom URL" else "Paste any IPTV playlist link (+ optional EPG URL)",
                    icon = Icons.Default.AddLink,
                    accent = AccentIndigo,
                    isAdded = m3uCount > 0,
                    isLoading = loadingKey == "m3u_url",
                    actionLabel = "Add",
                    onClick = { showAddM3u = true }
                )
            }

            // 4. Local M3U File
            item {
                SetupSourceCard(
                    title = "Local M3U File",
                    badge = "FILE",
                    subtitle = if (fileCount > 0) "$fileCount channels imported from device" else "Pick an .m3u or .m3u8 file stored on your phone",
                    icon = Icons.Default.FileOpen,
                    accent = AccentCyan,
                    isAdded = fileCount > 0,
                    isLoading = loadingKey == "local_file",
                    actionLabel = "Browse",
                    onClick = { filePicker.launch(arrayOf("*/*")) }
                )
            }

            // 5. Xtream Codes API
            item {
                SetupSourceCard(
                    title = "Xtream Codes API",
                    badge = "SERVER",
                    subtitle = if (xtreamCount > 0) "$xtreamCount channels loaded from Xtream" else "Connect using server URL, username & password",
                    icon = Icons.Default.Dns,
                    accent = AccentAmber,
                    isAdded = xtreamCount > 0,
                    isLoading = loadingKey == "xtream",
                    actionLabel = "Connect",
                    onClick = { showAddXtream = true }
                )
            }

            item {
                Text(
                    "Tip: You can add more playlists, switch themes, or reopen this Setup Screen anytime from Settings & Sources.",
                    color = TextMuted,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(top = 4.dp, bottom = 8.dp)
                )
            }
        }
    }

    if (showAddM3u) {
        AddM3uUrlDialog(
            onDismiss = { showAddM3u = false },
            onAdd = { name, url, epg ->
                scope.launch {
                    loadingKey = "m3u_url"
                    errorText = null
                    onAddM3uUrl(name, url, epg)
                        .onFailure { errorText = "M3U failed: ${it.message}" }
                    loadingKey = null
                }
            }
        )
    }

    if (showAddXtream) {
        AddXtreamDialog(
            onDismiss = { showAddXtream = false },
            onAdd = { name, host, user, pass ->
                scope.launch {
                    loadingKey = "xtream"
                    errorText = null
                    onAddXtream(name, host, user, pass)
                        .onFailure { errorText = "Xtream failed: ${it.message}" }
                    loadingKey = null
                }
            }
        )
    }
}

@Composable
private fun SetupSourceCard(
    title: String,
    badge: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    isAdded: Boolean,
    isLoading: Boolean,
    actionLabel: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(BgCard)
            .border(
                width = 1.dp,
                color = if (isAdded) accent.copy(alpha = 0.6f) else BorderSubtle,
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(enabled = !isLoading, onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(title, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                MiniBadge(badge, accent)
            }
            Spacer(Modifier.height(2.dp))
            Text(subtitle, color = TextSecondary, fontSize = 11.5.sp, maxLines = 2)
        }
        Spacer(Modifier.width(8.dp))
        when {
            isLoading -> CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = accent)
            isAdded -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(Icons.Default.CheckCircle, contentDescription = "Added", tint = accent, modifier = Modifier.size(20.dp))
            }
            else -> Text(
                actionLabel,
                color = accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.14f))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
    }
}
