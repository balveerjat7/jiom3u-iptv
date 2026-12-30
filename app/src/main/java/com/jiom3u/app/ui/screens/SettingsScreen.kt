package com.jiom3u.app.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DataSaverOn
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.graphics.vector.ImageVector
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jiom3u.app.BuildConfig
import com.jiom3u.app.data.AppLogger
import com.jiom3u.app.data.BackupManager
import com.jiom3u.app.data.BackupPayload
import com.jiom3u.app.data.BackupSummary
import com.jiom3u.app.data.UpdateInfo
import com.jiom3u.app.model.AppLinks
import com.jiom3u.app.model.AppSettings
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.jiom3u.app.model.AppThemeMode
import com.jiom3u.app.model.AspectRatioMode
import com.jiom3u.app.model.Channel
import com.jiom3u.app.model.JioTvQuality
import com.jiom3u.app.ui.components.SetPinDialog
import com.jiom3u.app.ui.theme.AccentAmber
import com.jiom3u.app.ui.theme.AccentCyan
import com.jiom3u.app.ui.theme.AccentGreen
import com.jiom3u.app.ui.theme.AccentLive
import com.jiom3u.app.ui.theme.BgCard
import com.jiom3u.app.ui.theme.BgDeep
import com.jiom3u.app.ui.theme.BgElevated
import com.jiom3u.app.ui.theme.BorderSubtle
import com.jiom3u.app.ui.theme.OnAccent
import com.jiom3u.app.ui.theme.TextMuted
import com.jiom3u.app.ui.theme.TextPrimary
import com.jiom3u.app.ui.theme.TextSecondary
import com.jiom3u.app.ui.theme.previewPaletteFor

@Composable
fun SettingsScreen(
    settings: AppSettings,
    hiddenChannels: List<Channel>,
    availableUpdate: UpdateInfo? = null,
    isCheckingUpdate: Boolean = false,
    updateStatusText: String = "",
    onCheckForUpdate: () -> Unit = {},
    onOpenUpdateDialog: () -> Unit = {},
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onApplyServerChanges: () -> Unit,
    onSetPin: (String) -> Unit,
    onClearPin: () -> Unit,
    onUnhideChannel: (Channel) -> Unit,
    onResetEdits: () -> Unit,
    onOpenSetup: () -> Unit = {},
    reminders: List<com.jiom3u.app.model.ProgramReminder> = emptyList(),
    onCancelReminder: (String) -> Unit = {},
    onClearAllReminders: () -> Unit = {},
    onSyncFreeEpg: () -> Unit = {},
    networkKind: com.jiom3u.app.data.NetworkKind = com.jiom3u.app.data.NetworkKind.OTHER,
    hasXtreamPlaylists: Boolean = false,
    onExportBackup: suspend (Uri, Boolean, String?) -> Result<BackupSummary> = { _, _, _ -> Result.failure(UnsupportedOperationException()) },
    onReadBackupText: suspend (Uri) -> Result<String> = { Result.failure(UnsupportedOperationException()) },
    onApplyBackupRestore: (BackupPayload, Boolean) -> Unit = { _, _ -> },
    watchHabitSummary: String = "",
    onClearWatchHabits: () -> Unit = {},
    onNotify: (String) -> Unit = {}
) {
    var remoteUrlDraft by remember(settings.jioRemoteServerUrl) { mutableStateOf(settings.jioRemoteServerUrl) }
    var portDraft by remember(settings.jioPort) { mutableStateOf(settings.jioPort.toString()) }
    var uaDraft by remember(settings.customUserAgent) { mutableStateOf(settings.customUserAgent) }
    var freeEpgUrlDraft by remember(settings.customFreeEpgUrl) { mutableStateOf(settings.customFreeEpgUrl) }
    var showPinDialog by remember { mutableStateOf(false) }
    var showPublicLanWarning by remember { mutableStateOf(false) }
    var showAdvancedServer by remember { mutableStateOf(settings.jioUseRemoteServer || settings.jioPublicLan) }
    var showLogsDialog by remember { mutableStateOf(false) }
    var logsVersion by remember { mutableIntStateOf(0) }
    var copiedFeedback by remember { mutableStateOf(false) }

    // Backup & Restore state
    val scope = rememberCoroutineScope()
    var includeXtreamPasswords by remember { mutableStateOf(false) }
    var pendingExportPassword by remember { mutableStateOf<String?>(null) }
    var showExportPasswordDialog by remember { mutableStateOf(false) }
    var exportPassDraft by remember { mutableStateOf("") }
    var exportPassConfirm by remember { mutableStateOf("") }
    var exportPassError by remember { mutableStateOf<String?>(null) }
    var isBackupBusy by remember { mutableStateOf(false) }

    var pendingEncryptedRaw by remember { mutableStateOf<String?>(null) }
    var decryptPassDraft by remember { mutableStateOf("") }
    var decryptPassError by remember { mutableStateOf<String?>(null) }
    var pendingRestorePayload by remember { mutableStateOf<BackupPayload?>(null) }
    var restoreReplaceMode by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null) {
            val encPass = pendingExportPassword
            val includePass = !encPass.isNullOrEmpty() && includeXtreamPasswords
            scope.launch {
                isBackupBusy = true
                onExportBackup(uri, includePass, encPass)
                    .onSuccess { s ->
                        val kind = if (includePass) "encrypted backup" else "safe JSON backup"
                        onNotify("Saved $kind (${s.favoriteCount} favorites, ${s.playlistCount} playlists)")
                    }
                    .onFailure { onNotify("Backup failed: ${it.message}") }
                pendingExportPassword = null
                isBackupBusy = false
            }
        } else {
            pendingExportPassword = null
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isBackupBusy = true
                onReadBackupText(uri)
                    .onSuccess { raw ->
                        if (BackupManager.isEncrypted(raw)) {
                            decryptPassDraft = ""
                            decryptPassError = null
                            pendingEncryptedRaw = raw
                        } else {
                            BackupManager.decodeBackup(raw)
                                .onSuccess { pendingRestorePayload = it; restoreReplaceMode = false }
                                .onFailure { onNotify("Invalid backup: ${it.message}") }
                        }
                    }
                    .onFailure { onNotify("Could not read file: ${it.message}") }
                isBackupBusy = false
            }
        }
    }

    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val uriHandler = LocalUriHandler.current
    val systemDark = isSystemInDarkTheme()
    val dynamicSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(BgDeep),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Settings", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
                    Text("Theme, JioTV Go server, player behavior & security", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(AccentCyan.copy(alpha = 0.14f))
                        .border(0.8.dp, AccentCyan.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                ) {
                    Text(
                        "v${BuildConfig.VERSION_NAME}",
                        color = AccentCyan,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Appearance & Material You Theme Picker
        item {
            SectionCard("Appearance & Theme", icon = Icons.Default.Palette) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(AppThemeMode.entries, key = { it.name }) { mode ->
                        val selected = settings.themeMode == mode
                        val swatch = previewPaletteFor(mode, systemDark)
                        Column(
                            modifier = Modifier
                                .width(84.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (selected) AccentCyan.copy(alpha = 0.16f) else BgElevated)
                                .border(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) AccentCyan else BorderSubtle,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable { onUpdateSettings { it.copy(themeMode = mode) } }
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(swatch.bgDeep)
                                    .border(2.dp, swatch.borderSubtle, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(if (selected) AccentCyan else swatch.accentCyan),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (selected) {
                                        Icon(
                                            Icons.Default.Check,
                                            contentDescription = null,
                                            tint = OnAccent,
                                            modifier = Modifier.size(11.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                mode.label,
                                color = if (selected) AccentCyan else TextPrimary,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                mode.subtitle,
                                color = TextMuted,
                                fontSize = 9.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                SwitchRow(
                    title = "Material You Dynamic Colors",
                    subtitle = if (dynamicSupported) {
                        "Matches accents to your wallpaper (Dusk & OLED keep custom dark backgrounds)"
                    } else {
                        "Requires Android 12+ (currently using curated palette)"
                    },
                    checked = settings.useDynamicColor && dynamicSupported,
                    enabled = dynamicSupported,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(useDynamicColor = v) } }
                )
            }
        }

        // JioTV Go Server Section
        item {
            SectionCard("JioTV Go Server", icon = Icons.Default.Dns) {
                SwitchRow(
                    title = "Auto-start embedded server",
                    subtitle = "Runs JioTV Go automatically when app opens",
                    checked = settings.jioAutoStart,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(jioAutoStart = v) } }
                )
                if (!settings.jioUseRemoteServer) {
                    SwitchRow(
                        title = "Enable DRM (Widevine)",
                        subtitle = "Required for encrypted JioTV channels",
                        checked = settings.jioEnableDrm,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(jioEnableDrm = v) } }
                    )
                    SwitchRow(
                        title = "Enable EPG generation",
                        subtitle = "Serves compressed XMLTV guide at /epg.xml.gz",
                        checked = settings.jioEnableEpg,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(jioEnableEpg = v) } }
                    )
                }

                // Collapsible Advanced Server Options
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(BgElevated.copy(alpha = 0.7f))
                        .border(1.dp, BorderSubtle, RoundedCornerShape(10.dp))
                        .clickable { showAdvancedServer = !showAdvancedServer }
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Advanced Server Options",
                            color = TextPrimary,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "Remote server, port, LAN access, TS mode & filters",
                            color = TextMuted,
                            fontSize = 10.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        if (showAdvancedServer) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        contentDescription = if (showAdvancedServer) "Collapse" else "Expand",
                        tint = AccentCyan,
                        modifier = Modifier.size(20.dp)
                    )
                }

                if (showAdvancedServer) {
                    SwitchRow(
                        title = "Use remote JioTV Go server",
                        subtitle = "Connect to Termux / PC / VPS instead of built-in binary",
                        checked = settings.jioUseRemoteServer,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(jioUseRemoteServer = v) } }
                    )
                    if (settings.jioUseRemoteServer) {
                        OutlinedTextField(
                            value = remoteUrlDraft,
                            onValueChange = { remoteUrlDraft = it },
                            label = { Text("Remote Server URL") },
                            placeholder = { Text("http://192.168.1.10:5001") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        OutlinedTextField(
                            value = portDraft,
                            onValueChange = { portDraft = it.filter { c -> c.isDigit() }.take(5) },
                            label = { Text("Local Server Port") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        SwitchRow(
                            title = "Expose on local Wi-Fi (0.0.0.0)",
                            subtitle = "Share JioTV Go M3U playlist with other devices on LAN (no password)",
                            checked = settings.jioPublicLan,
                            onCheckedChange = { v ->
                                if (v) showPublicLanWarning = true
                                else onUpdateSettings { it.copy(jioPublicLan = false) }
                            }
                        )
                        if (settings.jioPublicLan) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(AccentAmber.copy(alpha = 0.14f))
                                    .border(1.dp, AccentAmber.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = AccentAmber, modifier = Modifier.size(16.dp))
                                Text(
                                    "Security Warning: Anyone on the same Wi-Fi/LAN can access your logged-in JioTV Go server on port $portDraft.",
                                    color = AccentAmber,
                                    fontSize = 11.sp,
                                    lineHeight = 14.sp
                                )
                            }
                        }
                        SwitchRow(
                            title = "Direct TS streaming",
                            subtitle = "Disable TS proxy handler to reduce CPU/battery load",
                            checked = settings.jioDisableTsHandler,
                            onCheckedChange = { v -> onUpdateSettings { it.copy(jioDisableTsHandler = v) } }
                        )
                    }
                    SwitchRow(
                        title = "Hide subscription-only channels",
                        subtitle = "Filter out channels requiring extra Jio add-on plans",
                        checked = settings.jioHideSubscriptionChannels,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(jioHideSubscriptionChannels = v) } }
                    )
                }


                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = AccentCyan),
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        val parsedPort = portDraft.toIntOrNull()?.takeIf { it in 1024..65535 } ?: 5001
                        onUpdateSettings {
                            it.copy(
                                jioPort = parsedPort,
                                jioRemoteServerUrl = remoteUrlDraft.trim().trimEnd('/')
                            )
                        }
                        onApplyServerChanges()
                    }
                ) {
                    Text("Apply & Restart Server", color = OnAccent, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Playback Section
        item {
            SectionCard("Playback", icon = Icons.Default.PlayCircle) {
                Text("Default Aspect Ratio", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AspectRatioMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.defaultAspectRatio == mode,
                            onClick = { onUpdateSettings { it.copy(defaultAspectRatio = mode) } },
                            label = { Text(mode.label, fontSize = 12.sp) },
                            colors = settingsChipColors()
                        )
                    }
                }
                HorizontalDivider(color = BorderSubtle.copy(alpha = 0.45f))
                Text("Default Audio Language", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                Text(
                    "Auto-selects this track on multi-audio channels when available",
                    color = TextMuted,
                    fontSize = 11.sp
                )
                androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(com.jiom3u.app.model.AudioLanguageOptions.ALL) { opt ->
                        FilterChip(
                            selected = settings.defaultAudioLanguage.equals(opt.code, ignoreCase = true),
                            onClick = { onUpdateSettings { it.copy(defaultAudioLanguage = opt.code) } },
                            label = { Text(opt.label, fontSize = 12.sp) },
                            colors = settingsChipColors()
                        )
                    }
                }
                HorizontalDivider(color = BorderSubtle.copy(alpha = 0.45f))
                SwitchRow(
                    title = "Auto-reconnect on error",
                    subtitle = "Automatically retries dropped live streams",
                    checked = settings.autoReconnect,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(autoReconnect = v) } }
                )
                SwitchRow(
                    title = "Auto-play last channel",
                    subtitle = "Automatically resume your last watched channel when opening the app",
                    checked = settings.autoResumeLastChannel,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(autoResumeLastChannel = v) } }
                )
                HorizontalDivider(color = BorderSubtle.copy(alpha = 0.45f))
                OutlinedTextField(
                    value = uaDraft,
                    onValueChange = { uaDraft = it },
                    label = { Text("Custom User-Agent (optional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = { onUpdateSettings { it.copy(customUserAgent = uaDraft.trim()) } },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(42.dp)
                ) { Text("Save User-Agent", color = AccentCyan, fontWeight = FontWeight.SemiBold) }
                if (watchHabitSummary.isNotBlank()) {
                    HorizontalDivider(color = BorderSubtle.copy(alpha = 0.45f))
                    Text("Discover Watch Habits", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    Text(
                        "$watchHabitSummary (auto-decays in 7 days, capped & cleaned automatically)",
                        color = TextMuted,
                        fontSize = 11.sp
                    )
                    OutlinedButton(
                        onClick = onClearWatchHabits,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(42.dp)
                    ) { Text("Clear Watch Habits", color = TextSecondary, fontWeight = FontWeight.Medium) }
                }
            }
        }

        // Data Usage Control Section
        item {
            val activeLimit = com.jiom3u.app.data.DataUsagePolicy.describeActiveLimit(
                networkKind = networkKind,
                mobileDataMaxHeight = settings.mobileDataMaxHeight,
                hdOnlyOnWifi = settings.hdOnlyOnWifi
            )
            val netLabel = when (networkKind) {
                com.jiom3u.app.data.NetworkKind.WIFI -> "Connected to Wi-Fi"
                com.jiom3u.app.data.NetworkKind.MOBILE -> "On Mobile Data"
                com.jiom3u.app.data.NetworkKind.OTHER -> "Network status unknown"
            }
            SectionCard("Data Usage Control", icon = Icons.Default.DataSaverOn) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background((if (activeLimit != null) AccentAmber else AccentGreen).copy(alpha = 0.14f))
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                ) {
                    Text(
                        if (activeLimit != null) "$netLabel • $activeLimit" else "$netLabel • Full quality",
                        color = if (activeLimit != null) AccentAmber else AccentGreen,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                SwitchRow(
                    title = "HD only on Wi-Fi",
                    subtitle = "Automatically limits streams to 480p while on mobile data",
                    checked = settings.hdOnlyOnWifi,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(hdOnlyOnWifi = v) } }
                )
                HorizontalDivider(color = BorderSubtle.copy(alpha = 0.45f))
                Text("Mobile data quality limit", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0 to "No limit", 720 to "720p", 480 to "480p", 360 to "360p").forEach { (h, label) ->
                        FilterChip(
                            selected = settings.mobileDataMaxHeight == h,
                            onClick = { onUpdateSettings { it.copy(mobileDataMaxHeight = h) } },
                            label = { Text(label, fontSize = 11.5.sp) },
                            colors = settingsChipColors()
                        )
                    }
                }
                Text("Default JioTV Quality", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(JioTvQuality.entries) { q ->
                        FilterChip(
                            selected = settings.jioDefaultQuality == q,
                            onClick = { onUpdateSettings { it.copy(jioDefaultQuality = q) } },
                            label = { Text(q.label, fontSize = 12.sp) },
                            colors = settingsChipColors()
                        )
                    }
                }
            }
        }

        // Free Playlist EPG Section
        item {
            SectionCard("Free Playlist EPG (Guide)", icon = Icons.Default.CalendarMonth) {
                SwitchRow(
                    title = "Enable Free TV EPG",
                    subtitle = "India uses mitthu786/tvepg (+ epgshare01 fallback); other countries use each playlist's url-tvg header",
                    checked = settings.freeEpgEnabled,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(freeEpgEnabled = v) } }
                )
                OutlinedTextField(
                    value = freeEpgUrlDraft,
                    onValueChange = { freeEpgUrlDraft = it },
                    label = { Text("Custom Free EPG URL (optional)") },
                    placeholder = { Text("https://.../epg.xml.gz") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { onUpdateSettings { it.copy(customFreeEpgUrl = freeEpgUrlDraft.trim()) } },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(42.dp)
                    ) { Text("Save URL", color = AccentCyan, fontWeight = FontWeight.SemiBold) }
                    Button(
                        onClick = {
                            onUpdateSettings { it.copy(customFreeEpgUrl = freeEpgUrlDraft.trim()) }
                            onSyncFreeEpg()
                        },
                        enabled = settings.freeEpgEnabled,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AccentCyan),
                        modifier = Modifier.weight(1f).height(42.dp)
                    ) { Text("Sync EPG", color = OnAccent, fontWeight = FontWeight.Bold) }
                }
            }
        }

        if (reminders.isNotEmpty()) {
            item {
                SectionCard("Upcoming Reminders (${reminders.size})", icon = Icons.Default.NotificationsActive) {
                    val fmt = remember {
                        java.text.SimpleDateFormat("EEE h:mm a", java.util.Locale.getDefault())
                    }
                    reminders.take(8).forEach { r ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(r.programTitle, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                val leadText = if (r.leadMinutes <= 0) "at start" else "${r.leadMinutes}m before"
                                Text(
                                    "${r.channelName} • ${fmt.format(java.util.Date(r.startMs))} ($leadText)",
                                    color = TextMuted,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            TextButton(onClick = { onCancelReminder(r.id) }) {
                                Text("Cancel", color = AccentLive, fontSize = 12.sp)
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = onClearAllReminders,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(42.dp)
                    ) { Text("Clear All Reminders", color = AccentLive) }
                }
            }
        }

        // Backup & Restore Section
        item {
            SectionCard("Backup & Restore", icon = Icons.Default.CloudDownload) {
                Text(
                    "Save Favorites, playlists, edits, settings & reminders so switching phones is effortless. JioTV login tokens stay strictly on your device (1-time OTP login on a new phone).",
                    color = TextMuted,
                    fontSize = 11.sp,
                    lineHeight = 14.5.sp
                )
                if (hasXtreamPlaylists) {
                    SwitchRow(
                        title = "Include Xtream passwords",
                        subtitle = if (includeXtreamPasswords) {
                            "Encrypted with a backup password (.jiom3ubak)"
                        } else {
                            "OFF = safe plain JSON (passwords left blank)"
                        },
                        checked = includeXtreamPasswords,
                        onCheckedChange = { includeXtreamPasswords = it }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        enabled = !isBackupBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = AccentCyan, contentColor = OnAccent),
                        modifier = Modifier.weight(1f),
                        onClick = {
                            if (hasXtreamPlaylists && includeXtreamPasswords) {
                                exportPassDraft = ""
                                exportPassConfirm = ""
                                exportPassError = null
                                showExportPasswordDialog = true
                            } else {
                                pendingExportPassword = null
                                val stamp = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
                                exportLauncher.launch("jiom3u-backup-$stamp.json")
                            }
                        }
                    ) {
                        Text(if (isBackupBusy) "Working..." else "Export Backup", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                    }
                    OutlinedButton(
                        enabled = !isBackupBusy,
                        modifier = Modifier.weight(1f),
                        onClick = { importLauncher.launch(arrayOf("*/*")) }
                    ) {
                        Text("Restore Backup", fontSize = 12.sp, maxLines = 1, softWrap = false)
                    }
                }
            }
        }

        // Security Section (PIN Lock like m3u-ip.tv)
        item {
            SectionCard("Privacy & PIN Lock") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("4-Digit App PIN Lock", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        Text(
                            if (settings.pinLockEnabled) "Enabled — PIN required on app open" else "Disabled",
                            color = TextMuted,
                            fontSize = 11.5.sp
                        )
                    }
                    if (settings.pinLockEnabled) {
                        OutlinedButton(onClick = onClearPin) { Text("Disable", color = AccentLive) }
                    } else {
                        Button(
                            onClick = { showPinDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = AccentCyan)
                        ) { Text("Set PIN", color = OnAccent, fontWeight = FontWeight.Bold) }
                    }
                }
            }
        }

        // Hidden Channels / Edits
        item {
            SectionCard("Channel Organization") {
                if (hiddenChannels.isNotEmpty()) {
                    Text("Hidden Channels (${hiddenChannels.size}) — tap to restore", color = TextSecondary, fontSize = 12.sp)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        hiddenChannels.take(15).forEach { ch ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(BgElevated)
                                    .clickable { onUnhideChannel(ch) }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(ch.name, color = TextPrimary, fontSize = 13.sp)
                                Text("Restore", color = AccentCyan, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                } else {
                    Text("Long-press any channel on Home to favorite, rename, move group, or hide it.", color = TextMuted, fontSize = 12.sp)
                }
                OutlinedButton(onClick = onOpenSetup, modifier = Modifier.fillMaxWidth()) {
                    Text("Open Setup Screen (Free TV / Sources)")
                }
                OutlinedButton(onClick = onResetEdits, modifier = Modifier.fillMaxWidth()) {
                    Text("Reset All Custom Edits & Favorites", color = AccentLive)
                }
            }
        }

        // App Updates Section
        item {
            SectionCard("App Updates") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text(
                            "Current Version: v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                            color = TextPrimary,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                        val status = when {
                            availableUpdate != null -> "New version v${availableUpdate.versionName} available!"
                            updateStatusText.isNotBlank() -> updateStatusText
                            else -> "Checks GitHub Releases & downloads inside app"
                        }
                        Text(
                            status,
                            color = if (availableUpdate != null) AccentGreen else TextMuted,
                            fontSize = 11.sp
                        )
                    }
                    if (availableUpdate != null) {
                        Button(
                            onClick = onOpenUpdateDialog,
                            colors = ButtonDefaults.buttonColors(containerColor = AccentGreen),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text("Update", color = OnAccent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
                OutlinedButton(
                    enabled = !isCheckingUpdate,
                    onClick = onCheckForUpdate,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (isCheckingUpdate) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = AccentCyan)
                        Spacer(Modifier.width(8.dp))
                        Text("Checking...", color = AccentCyan)
                    } else {
                        Text("Check for Updates")
                    }
                }
            }
        }

        item {
            val hasCrash = remember(logsVersion) { AppLogger.hasCrashReport() }
            val logCount = remember(logsVersion) { AppLogger.getLogCount() }
            SectionCard("Diagnostics & Logs") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (hasCrash) "Last crash saved • $logCount recent events" else "No crashes recorded • $logCount recent events",
                        color = if (hasCrash) AccentAmber else TextSecondary,
                        fontSize = 12.5.sp,
                        fontWeight = if (hasCrash) FontWeight.SemiBold else FontWeight.Normal
                    )
                    Text(
                        "Captures crashes, stream/DRM errors, JioTV Go server issues, EPG/playlist errors, and update errors. Passwords, OTP, and tokens are hidden automatically.",
                        color = TextMuted,
                        fontSize = 11.sp,
                        lineHeight = 14.5.sp
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                logsVersion++
                                copiedFeedback = false
                                showLogsDialog = true
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("View Logs", fontSize = 12.sp)
                        }
                        Button(
                            onClick = {
                                val report = AppLogger.getFormattedReport(context)
                                clipboard.setText(AnnotatedString(report))
                                copiedFeedback = true
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = AccentCyan, contentColor = OnAccent),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (copiedFeedback) "Copied!" else "Copy Logs", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val report = AppLogger.getFormattedReport(context)
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "JioM3U IPTV Logs v${BuildConfig.VERSION_NAME}")
                                    putExtra(Intent.EXTRA_TEXT, report)
                                }
                                runCatching {
                                    context.startActivity(Intent.createChooser(sendIntent, "Share diagnostic logs"))
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Share", fontSize = 12.sp)
                        }
                        OutlinedButton(
                            onClick = {
                                AppLogger.clear()
                                copiedFeedback = false
                                logsVersion++
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Clear", fontSize = 12.sp, color = AccentLive)
                        }
                    }
                }
            }
        }

        // Support & Community Links
        item {
            SectionCard("Support & Community") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(BgElevated.copy(alpha = 0.72f))
                        .border(1.dp, AccentCyan.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                        .clickable { runCatching { uriHandler.openUri(AppLinks.TELEGRAM_SUPPORT_URL) } }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(AccentCyan.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, tint = AccentCyan, modifier = Modifier.size(17.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Telegram Support Group", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text("t.me/jiom3u_iptv • Help, feedback & updates", color = TextMuted, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Open Telegram", tint = AccentCyan, modifier = Modifier.size(16.dp))
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(BgElevated.copy(alpha = 0.72f))
                        .border(1.dp, BorderSubtle, RoundedCornerShape(12.dp))
                        .clickable { runCatching { uriHandler.openUri(AppLinks.GITHUB_REPO_URL) } }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(TextSecondary.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Code, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("GitHub Repository", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text("github.com/balveerjat7/jiom3u-iptv", color = TextMuted, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Open GitHub", tint = TextSecondary, modifier = Modifier.size(16.dp))
                }
            }
        }

        item {
            Column(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("JioM3U IPTV v${BuildConfig.VERSION_NAME} • Build ${BuildConfig.VERSION_CODE}", color = TextSecondary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                Text("Bundled JioTV Go (latest release) • Media3 ExoPlayer • M3U/Xtream/XMLTV", color = TextMuted, fontSize = 11.sp)
            }
        }
    }

    if (showPinDialog) {
        SetPinDialog(onDismiss = { showPinDialog = false }, onSavePin = onSetPin)
    }

    if (showLogsDialog) {
        val report = remember(logsVersion) { AppLogger.getFormattedReport(context) }
        AlertDialog(
            onDismissRequest = { showLogsDialog = false },
            containerColor = BgCard,
            title = { Text("Diagnostic Logs", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 160.dp, max = 380.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(BgDeep)
                        .border(1.dp, BorderSubtle, RoundedCornerShape(10.dp))
                        .verticalScroll(rememberScrollState())
                        .padding(10.dp)
                ) {
                    Text(
                        report,
                        color = TextSecondary,
                        fontSize = 10.5.sp,
                        lineHeight = 14.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = AccentCyan, contentColor = OnAccent),
                    onClick = {
                        clipboard.setText(AnnotatedString(report))
                        copiedFeedback = true
                    }
                ) {
                    Text(if (copiedFeedback) "Copied!" else "Copy", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogsDialog = false }) {
                    Text("Close", color = TextSecondary)
                }
            }
        )
    }

    if (showPublicLanWarning) {
        AlertDialog(
            onDismissRequest = { showPublicLanWarning = false },
            containerColor = BgCard,
            icon = { Icon(Icons.Default.Warning, contentDescription = null, tint = AccentAmber) },
            title = { Text("Expose Server on Wi-Fi?", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Turning this on binds your local JioTV Go server to 0.0.0.0:$portDraft with no password.\n\n" +
                        "Any device connected to the same Wi-Fi/LAN will be able to view your playlist and stream using your logged-in JioTV account. " +
                        "Only enable this on a trusted home network.",
                    color = TextSecondary,
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = AccentAmber, contentColor = BgDeep),
                    onClick = {
                        showPublicLanWarning = false
                        onUpdateSettings { it.copy(jioPublicLan = true) }
                    }
                ) {
                    Text("Enable Anyway", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showPublicLanWarning = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }

    if (showExportPasswordDialog) {
        AlertDialog(
            onDismissRequest = { showExportPasswordDialog = false },
            containerColor = BgCard,
            title = { Text("Encrypt Backup", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Set a password to protect your Xtream credentials using AES-256 encryption. You will need this exact password to restore.",
                        color = TextSecondary,
                        fontSize = 12.sp,
                        lineHeight = 16.sp
                    )
                    OutlinedTextField(
                        value = exportPassDraft,
                        onValueChange = { exportPassDraft = it; exportPassError = null },
                        label = { Text("Backup Password") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = exportPassConfirm,
                        onValueChange = { exportPassConfirm = it; exportPassError = null },
                        label = { Text("Confirm Password") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (exportPassError != null) {
                        Text(exportPassError!!, color = AccentLive, fontSize = 11.5.sp)
                    }
                }
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = AccentCyan, contentColor = OnAccent),
                    onClick = {
                        when {
                            exportPassDraft.length < 4 -> exportPassError = "Use at least 4 characters"
                            exportPassDraft != exportPassConfirm -> exportPassError = "Passwords do not match"
                            else -> {
                                pendingExportPassword = exportPassDraft
                                showExportPasswordDialog = false
                                val stamp = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
                                exportLauncher.launch("jiom3u-backup-$stamp.jiom3ubak")
                            }
                        }
                    }
                ) {
                    Text("Choose File", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showExportPasswordDialog = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }

    pendingEncryptedRaw?.let { encryptedText ->
        AlertDialog(
            onDismissRequest = { pendingEncryptedRaw = null },
            containerColor = BgCard,
            title = { Text("Unlock Encrypted Backup", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Enter the password used when this backup was created.",
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                    OutlinedTextField(
                        value = decryptPassDraft,
                        onValueChange = { decryptPassDraft = it; decryptPassError = null },
                        label = { Text("Backup Password") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (decryptPassError != null) {
                        Text(decryptPassError!!, color = AccentLive, fontSize = 11.5.sp)
                    }
                }
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = AccentCyan, contentColor = OnAccent),
                    onClick = {
                        BackupManager.decodeBackup(encryptedText, password = decryptPassDraft)
                            .onSuccess { decoded ->
                                pendingEncryptedRaw = null
                                pendingRestorePayload = decoded
                                restoreReplaceMode = false
                            }
                            .onFailure { err ->
                                decryptPassError = err.message ?: "Wrong password"
                            }
                    }
                ) {
                    Text("Unlock", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingEncryptedRaw = null }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }

    pendingRestorePayload?.let { payload ->
        val summary = remember(payload) { BackupManager.summarize(payload) }
        val dateText = remember(summary.exportedAtMs) {
            if (summary.exportedAtMs > 0L) {
                SimpleDateFormat("dd MMM yyyy, h:mm a", Locale.getDefault()).format(Date(summary.exportedAtMs))
            } else {
                "Unknown date"
            }
        }
        AlertDialog(
            onDismissRequest = { pendingRestorePayload = null },
            containerColor = BgCard,
            title = { Text("Restore Backup?", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "From v${summary.appVersion.ifBlank { "?" }} • $dateText",
                        color = AccentCyan,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        "• ${summary.playlistCount} playlist(s)\n" +
                            "• ${summary.favoriteCount} favorite(s)\n" +
                            "• ${summary.editCount} channel edit(s)\n" +
                            "• ${summary.reminderCount} upcoming reminder(s)\n" +
                            "• App settings (current PIN lock preserved)",
                        color = TextPrimary,
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp
                    )
                    if (summary.jioEditCount > 0) {
                        Text(
                            "JioTV tip: Log in with OTP & sync to see your ${summary.jioEditCount} restored JioTV favorite(s)/edit(s).",
                            color = TextMuted,
                            fontSize = 11.sp,
                            lineHeight = 14.5.sp
                        )
                    }
                    if (summary.xtreamWithoutPasswordCount > 0) {
                        Text(
                            "Note: ${summary.xtreamWithoutPasswordCount} Xtream playlist(s) had no saved password — re-enter it after restoring.",
                            color = AccentAmber,
                            fontSize = 11.sp,
                            lineHeight = 14.5.sp
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !restoreReplaceMode,
                            onClick = { restoreReplaceMode = false },
                            label = { Text("Merge", fontSize = 12.sp) },
                            colors = settingsChipColors()
                        )
                        FilterChip(
                            selected = restoreReplaceMode,
                            onClick = { restoreReplaceMode = true },
                            label = { Text("Replace All", fontSize = 12.sp) },
                            colors = settingsChipColors()
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = AccentCyan, contentColor = OnAccent),
                    onClick = {
                        pendingRestorePayload = null
                        onApplyBackupRestore(payload, restoreReplaceMode)
                    }
                ) {
                    Text("Restore", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestorePayload = null }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun settingsChipColors() = FilterChipDefaults.filterChipColors(
    selectedContainerColor = AccentCyan.copy(alpha = 0.2f),
    selectedLabelColor = AccentCyan,
    selectedLeadingIconColor = AccentCyan,
    containerColor = BgElevated,
    labelColor = TextSecondary
)

@Composable
private fun SectionCard(
    title: String,
    icon: ImageVector? = null,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(BgCard)
            .border(0.9.dp, BorderSubtle.copy(alpha = 0.72f), RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (icon != null) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(AccentCyan.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        icon,
                        contentDescription = null,
                        tint = AccentCyan,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Text(title, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
        content()
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 1.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, color = if (enabled) TextPrimary else TextMuted, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = TextMuted, fontSize = 11.sp, lineHeight = 14.5.sp)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
    }
}
