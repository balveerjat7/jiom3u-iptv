package com.jiom3u.app.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddLink
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DataSaverOn
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Swipe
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
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jiom3u.app.model.AppLinks
import com.jiom3u.app.model.FreeTvSource
import com.jiom3u.app.model.JioTvServerStatus
import com.jiom3u.app.model.OnlineIptvList
import com.jiom3u.app.model.Playlist
import com.jiom3u.app.model.ServerRunState
import com.jiom3u.app.ui.components.AddM3uUrlDialog
import com.jiom3u.app.ui.components.AddXtreamDialog
import com.jiom3u.app.ui.components.OnlineFreeTvBrowserDialog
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
    onQuickFetchIndiaTv: suspend () -> Result<Int>,
    onFetchOnlineCatalog: suspend (FreeTvSource, Boolean) -> Result<List<OnlineIptvList>>,
    onFetchOnlineLanguages: suspend (Boolean) -> Result<List<OnlineIptvList>>,
    onAddOnlineList: suspend (OnlineIptvList) -> Result<Int>,
    onStartJioServer: () -> Unit,
    onOpenJioLogin: () -> Unit,
    onSyncJioChannels: suspend () -> Result<Int>,
    onAddM3uUrl: suspend (String, String, String) -> Result<Int>,
    onImportM3uFile: suspend (String, Uri) -> Result<Int>,
    onAddXtream: suspend (String, String, String, String) -> Result<Int>,
    onFinishSetup: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current
    var step by remember { mutableIntStateOf(0) } // 0 = Free TV, 1 = Login/Playlists, 2 = Quick Tips
    var showAddM3u by remember { mutableStateOf(false) }
    var showAddXtream by remember { mutableStateOf(false) }
    var showFreeBrowser by remember { mutableStateOf(false) }
    var loadingKey by remember { mutableStateOf<String?>(null) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val existingIds = remember(playlists) { playlists.filter { it.channelCount > 0 }.map { it.id }.toSet() }
    val freeCount = remember(playlists) {
        playlists.filter { it.id.startsWith("fc_") || it.id.startsWith("ftv_") }.sumOf { it.channelCount }
    }
    val jioCount = remember(playlists) {
        playlists.firstOrNull { it.id == "builtin_jiotv_go" }?.channelCount ?: 0
    }
    val m3uCount = remember(playlists) {
        playlists.filter {
            it.id != "builtin_jiotv_go" &&
                !it.id.startsWith("fc_") &&
                !it.id.startsWith("ftv_") &&
                it.type.name == "M3U_URL"
        }.sumOf { it.channelCount }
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
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(BgDeep)
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(Brush.linearGradient(listOf(AccentCyan, AccentIndigo))),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.LiveTv, contentDescription = null, tint = OnAccent, modifier = Modifier.size(22.dp))
                        }
                        Column {
                            Text("JioM3U Setup", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Text("Step ${step + 1} of 3", color = AccentCyan, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    TextButton(onClick = onFinishSetup) {
                        Text("Skip", color = TextSecondary, fontSize = 12.5.sp)
                    }
                }

                // 3-step visual progress bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("1. Free TV", "2. Login & Lists", "3. Tips").forEachIndexed { idx, label ->
                        val active = idx == step
                        val done = idx < step
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { step = idx },
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(
                                        when {
                                            active -> AccentCyan
                                            done -> AccentGreen
                                            else -> BorderSubtle
                                        }
                                    )
                            )
                            Text(
                                label,
                                color = when {
                                    active -> AccentCyan
                                    done -> AccentGreen
                                    else -> TextMuted
                                },
                                fontSize = 10.5.sp,
                                fontWeight = if (active || done) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(BgSurface)
                    .navigationBarsPadding()
            ) {
                HorizontalDivider(color = BorderSubtle)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (step > 0) {
                        OutlinedButton(
                            onClick = { step-- },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Back", fontSize = 13.sp)
                        }
                    }
                    Button(
                        onClick = {
                            if (step < 2) step++ else onFinishSetup()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (step == 2 || totalChannels > 0) AccentCyan else BgElevated
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text(
                            when {
                                step < 2 && totalChannels > 0 -> "Next ($totalChannels ch ready)"
                                step < 2 -> "Next Step"
                                totalChannels > 0 -> "Start Watching ($totalChannels ch)"
                                else -> "Open App"
                            },
                            color = if (step == 2 || totalChannels > 0) OnAccent else TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            tint = if (step == 2 || totalChannels > 0) OnAccent else TextPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        AnimatedContent(
            targetState = step,
            label = "setup_step",
            modifier = Modifier.fillMaxSize().padding(innerPadding)
        ) { activeStep ->
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (errorText != null) {
                    item {
                        Text(
                            errorText!!,
                            color = AccentLive,
                            fontSize = 12.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(AccentLive.copy(alpha = 0.12f))
                                .border(1.dp, AccentLive.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }

                when (activeStep) {
                    // STEP 1: Welcome & Free Live TV (No Login)
                    0 -> {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    "Start with Free Live TV",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "No playlists are preloaded. Tap below to fetch verified live channels from the internet — zero login needed!",
                                    color = TextSecondary,
                                    fontSize = 13.sp,
                                    lineHeight = 18.sp
                                )
                            }
                        }

                        item {
                            SetupSourceCard(
                                title = "Free India Live TV",
                                badge = "RECOMMENDED",
                                subtitle = if (freeCount > 0) {
                                    "$freeCount free channels loaded • Ready to watch"
                                } else {
                                    "1-tap fetch of verified Indian channels (Free-Codecs + iptv-org)"
                                },
                                icon = Icons.Default.Public,
                                accent = AccentGreen,
                                isAdded = freeCount > 0,
                                isLoading = loadingKey == "free_india",
                                actionLabel = "Load Now",
                                onClick = {
                                    scope.launch {
                                        loadingKey = "free_india"
                                        errorText = null
                                        onQuickFetchIndiaTv()
                                            .onFailure { errorText = "Free TV fetch failed: ${it.message}" }
                                        loadingKey = null
                                    }
                                }
                            )
                        }

                        item {
                            SetupSourceCard(
                                title = "Browse All Countries & Languages",
                                badge = "LIVE CATALOG",
                                subtitle = "Pick from Free-Codecs, iptv-org (200+ languages), or Free-TV curated lists",
                                icon = Icons.Default.LiveTv,
                                accent = AccentCyan,
                                isAdded = false,
                                isLoading = false,
                                actionLabel = "Browse",
                                onClick = { showFreeBrowser = true }
                            )
                        }

                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(BgCard)
                                    .border(1.dp, AccentCyan.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                                    .padding(horizontal = 13.dp, vertical = 11.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .background(AccentCyan.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, tint = AccentCyan, modifier = Modifier.size(16.dp))
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Join Our Community & Support", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("Get updates, free tips & fast help anytime", color = TextSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = { runCatching { uriHandler.openUri(AppLinks.TELEGRAM_SUPPORT_URL) } },
                                        colors = ButtonDefaults.buttonColors(containerColor = AccentCyan),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 7.dp),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.weight(1f).height(38.dp)
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, tint = OnAccent, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(5.dp))
                                        Text("Join Telegram", color = OnAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                    }
                                    OutlinedButton(
                                        onClick = { runCatching { uriHandler.openUri(AppLinks.GITHUB_REPO_URL) } },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 7.dp),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.weight(1f).height(38.dp)
                                    ) {
                                        Icon(Icons.Default.Code, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(5.dp))
                                        Text("GitHub", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                                    }
                                }
                            }
                        }

                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(BgCard)
                                    .border(1.dp, BorderSubtle, RoundedCornerShape(14.dp))
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text("Want JioTV or your own playlist?", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp)
                                Text(
                                    "Tap \"Next Step\" to connect JioTV OTP Login, M3U URL, Local File, or Xtream Codes.",
                                    color = TextMuted,
                                    fontSize = 11.5.sp
                                )
                            }
                        }
                    }

                    // STEP 2: JioTV Login & Custom Playlists
                    1 -> {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    "Connect JioTV or Add Playlist",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "This step is optional. Follow the 3 mini-steps below for JioTV, or add any M3U / Xtream playlist.",
                                    color = TextSecondary,
                                    fontSize = 13.sp,
                                    lineHeight = 18.sp
                                )
                            }
                        }

                        // Clear 3-step visual JioTV Login card (where new users get stuck most often!)
                        item {
                            val isRunning = serverStatus.state == ServerRunState.RUNNING
                            val isStarting = serverStatus.state == ServerRunState.STARTING
                            val isLogged = serverStatus.isLoggedIn
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(BgCard)
                                    .border(
                                        width = 1.dp,
                                        color = if (jioCount > 0) AccentGreen.copy(alpha = 0.6f) else AccentIndigo.copy(alpha = 0.45f),
                                        shape = RoundedCornerShape(16.dp)
                                    )
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Default.Tv, contentDescription = null, tint = AccentIndigo, modifier = Modifier.size(20.dp))
                                    Text(
                                        "JioTV Go (Built-in • Optional)",
                                        color = TextPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    MiniBadge("3 STEPS", AccentIndigo)
                                }

                                MiniStepRow(
                                    number = "1",
                                    title = "Start local server",
                                    subtitle = if (isRunning) "Server is running" else if (isStarting) "Starting..." else "Runs quietly on your phone",
                                    done = isRunning,
                                    actionLabel = if (isStarting) "..." else "Start",
                                    enabled = !isRunning && !isStarting,
                                    onClick = onStartJioServer
                                )
                                MiniStepRow(
                                    number = "2",
                                    title = "Sign in with Jio number & OTP",
                                    subtitle = if (isLogged) "Logged in successfully" else "Tap Start first, then enter your OTP",
                                    done = isLogged,
                                    actionLabel = "OTP Login",
                                    enabled = isRunning && !isLogged,
                                    onClick = onOpenJioLogin
                                )
                                MiniStepRow(
                                    number = "3",
                                    title = "Sync JioTV channels",
                                    subtitle = if (jioCount > 0) "$jioCount channels loaded" else "Loads live channels & 36h TV guide",
                                    done = jioCount > 0,
                                    actionLabel = if (loadingKey == "jio_sync") "Syncing..." else "Sync",
                                    enabled = isRunning && isLogged && loadingKey != "jio_sync",
                                    onClick = {
                                        scope.launch {
                                            loadingKey = "jio_sync"
                                            errorText = null
                                            onSyncJioChannels()
                                                .onFailure { errorText = "JioTV sync failed: ${it.message}" }
                                            loadingKey = null
                                        }
                                    }
                                )
                            }
                        }

                        item {
                            Text("Or add your own playlist", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }

                        item {
                            SetupSourceCard(
                                title = "M3U / M3U8 URL",
                                badge = "URL",
                                subtitle = if (m3uCount > 0) "$m3uCount channels added" else "Paste any link ending in .m3u or .m3u8 (+ optional EPG URL)",
                                icon = Icons.Default.AddLink,
                                accent = AccentCyan,
                                isAdded = m3uCount > 0,
                                isLoading = loadingKey == "m3u_url",
                                actionLabel = "Add",
                                onClick = { showAddM3u = true }
                            )
                        }

                        item {
                            SetupSourceCard(
                                title = "Local Playlist File",
                                badge = "FILE",
                                subtitle = if (fileCount > 0) "$fileCount channels imported" else "Pick a saved .m3u file from your phone storage",
                                icon = Icons.Default.FileOpen,
                                accent = AccentAmber,
                                isAdded = fileCount > 0,
                                isLoading = loadingKey == "local_file",
                                actionLabel = "Pick",
                                onClick = { filePicker.launch(arrayOf("*/*")) }
                            )
                        }

                        item {
                            SetupSourceCard(
                                title = "Xtream Codes API",
                                badge = "API",
                                subtitle = if (xtreamCount > 0) "$xtreamCount channels connected" else "Enter Host URL, Username & Password (stored locally only)",
                                icon = Icons.Default.Dns,
                                accent = AccentIndigo,
                                isAdded = xtreamCount > 0,
                                isLoading = loadingKey == "xtream",
                                actionLabel = "Connect",
                                onClick = { showAddXtream = true }
                            )
                        }
                    }

                    // STEP 3: Quick Tips & Ready
                    else -> {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    if (totalChannels > 0) "You're All Set!" else "Ready to Explore",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    if (totalChannels > 0) {
                                        "$totalChannels live channels are ready. Here's a quick overview of everything you can do:"
                                    } else {
                                        "You can add Free TV, JioTV, or M3U playlists anytime from Sources. Here's what's inside:"
                                    },
                                    color = TextSecondary,
                                    fontSize = 13.sp,
                                    lineHeight = 18.sp
                                )
                            }
                        }

                        item {
                            SetupTipCard(
                                icon = Icons.Default.Swipe,
                                accent = AccentCyan,
                                title = "Quick Player Gestures",
                                text = "Swipe left/right to switch channels (with logo banner). Swipe up/down on the left for Brightness, right for Volume."
                            )
                        }
                        item {
                            SetupTipCard(
                                icon = Icons.Default.PictureInPictureAlt,
                                accent = AccentIndigo,
                                title = "Mini-Player & Picture-in-Picture",
                                text = "Watch inside Live TV or Guide, expand to fullscreen, or multitask in PiP with Prev / Play-Pause / Next buttons."
                            )
                        }
                        item {
                            SetupTipCard(
                                icon = Icons.Default.Headphones,
                                accent = AccentGreen,
                                title = "Audio-Only Mode (Screen Off)",
                                text = "Tap the Headphones button in the player or mini-player to listen to music & news with your screen off."
                            )
                        }
                        item {
                            SetupTipCard(
                                icon = Icons.Default.DataSaverOn,
                                accent = AccentAmber,
                                title = "Save Mobile Data",
                                text = "Open Settings → Data Usage Control to cap mobile data at 720p/480p/360p or enable \"HD only on Wi-Fi\"."
                            )
                        }
                        item {
                            SetupTipCard(
                                icon = Icons.Default.NotificationsActive,
                                accent = AccentCyan,
                                title = "36h Guide, Reminders & Free EPG",
                                text = "Tap any upcoming show in Guide for a reminder. Free TV EPG works for India (tvepg) and other countries (url-tvg)."
                            )
                        }
                        item {
                            SetupTipCard(
                                icon = Icons.Default.Edit,
                                accent = AccentGreen,
                                title = "Organize Channels & Long-Press Menu",
                                text = "Long-press any channel to rename, favorite, move category, hide, lock with PIN, or pin it to the top."
                            )
                        }
                        item {
                            SetupTipCard(
                                icon = Icons.Default.NetworkCheck,
                                accent = AccentAmber,
                                title = "Dead Channel Checker & Filters",
                                text = "Filter by Category, Language, or Favorites. In Sources, tap Check Dead to find & hide broken free links."
                            )
                        }
                        item {
                            SetupTipCard(
                                icon = Icons.Default.Palette,
                                accent = AccentIndigo,
                                title = "5 Material You Themes",
                                text = "Switch between System, Light, Dusk, Dark, and OLED pure black with Android 12+ wallpaper Dynamic Colors."
                            )
                        }
                        item {
                            SetupTipCard(
                                icon = Icons.Default.Lock,
                                accent = AccentLive,
                                title = "PIN Lock, Auto-Resume & Updates",
                                text = "Set a 4-digit App PIN, auto-play your last channel on launch, share Diagnostics logs, and update right in-app."
                            )
                        }
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(BgCard)
                                    .border(1.dp, AccentCyan.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("Support & Community", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                                    Text("Need help, updates, or want to report a bug? Join us:", color = TextSecondary, fontSize = 11.5.sp)
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = { runCatching { uriHandler.openUri(AppLinks.TELEGRAM_SUPPORT_URL) } },
                                        colors = ButtonDefaults.buttonColors(containerColor = AccentCyan),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                        shape = RoundedCornerShape(11.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, tint = OnAccent, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Telegram", color = OnAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                    }
                                    OutlinedButton(
                                        onClick = { runCatching { uriHandler.openUri(AppLinks.GITHUB_REPO_URL) } },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                        shape = RoundedCornerShape(11.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.Code, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("GitHub", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                                    }
                                }
                            }
                        }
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
private fun MiniStepRow(
    number: String,
    title: String,
    subtitle: String,
    done: Boolean,
    actionLabel: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(BgElevated.copy(alpha = 0.7f))
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(if (done) AccentGreen else AccentIndigo.copy(alpha = 0.25f)),
            contentAlignment = Alignment.Center
        ) {
            if (done) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = BgDeep, modifier = Modifier.size(16.dp))
            } else {
                Text(number, color = AccentIndigo, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                color = if (done) AccentGreen else TextPrimary,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                subtitle,
                color = TextMuted,
                fontSize = 10.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (!done) {
            Spacer(Modifier.width(8.dp))
            Text(
                actionLabel,
                color = if (enabled) OnAccent else TextMuted,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (enabled) AccentCyan else BgCard)
                    .clickable(enabled = enabled, onClick = onClick)
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            )
        }
    }
}

@Composable
private fun SetupTipCard(
    icon: ImageVector,
    accent: Color,
    title: String,
    text: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(BgCard)
            .border(1.dp, BorderSubtle, RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(19.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
            Text(text, color = TextSecondary, fontSize = 12.sp, lineHeight = 16.5.sp)
        }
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
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            MiniBadge(badge, accent)
            Text(
                title,
                color = TextPrimary,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                lineHeight = 18.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                subtitle,
                color = TextSecondary,
                fontSize = 11.5.sp,
                lineHeight = 15.5.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(10.dp))
        when {
            isLoading -> CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = accent)
            isAdded -> Icon(Icons.Default.CheckCircle, contentDescription = "Added", tint = accent, modifier = Modifier.size(22.dp))
            else -> Text(
                actionLabel,
                color = accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.14f))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
    }
}
