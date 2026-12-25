package com.jiom3u.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jiom3u.app.model.AppSettings
import com.jiom3u.app.model.AspectRatioMode
import com.jiom3u.app.model.Channel
import com.jiom3u.app.model.JioTvQuality
import com.jiom3u.app.ui.components.SetPinDialog
import com.jiom3u.app.ui.theme.AccentCyan
import com.jiom3u.app.ui.theme.AccentLive
import com.jiom3u.app.ui.theme.BgCard
import com.jiom3u.app.ui.theme.BgDeep
import com.jiom3u.app.ui.theme.BgElevated
import com.jiom3u.app.ui.theme.BorderSubtle
import com.jiom3u.app.ui.theme.TextMuted
import com.jiom3u.app.ui.theme.TextPrimary
import com.jiom3u.app.ui.theme.TextSecondary

@Composable
fun SettingsScreen(
    settings: AppSettings,
    hiddenChannels: List<Channel>,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onApplyServerChanges: () -> Unit,
    onSetPin: (String) -> Unit,
    onClearPin: () -> Unit,
    onUnhideChannel: (Channel) -> Unit,
    onResetEdits: () -> Unit
) {
    var remoteUrlDraft by remember(settings.jioRemoteServerUrl) { mutableStateOf(settings.jioRemoteServerUrl) }
    var portDraft by remember(settings.jioPort) { mutableStateOf(settings.jioPort.toString()) }
    var uaDraft by remember(settings.customUserAgent) { mutableStateOf(settings.customUserAgent) }
    var showPinDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(BgDeep),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Settings", style = MaterialTheme.typography.headlineSmall)
            Text("Configure JioTV Go server, player behavior, and security", style = MaterialTheme.typography.bodySmall)
        }

        // JioTV Go Server Section
        item {
            SectionCard("JioTV Go Server") {
                SwitchRow(
                    title = "Auto-start embedded server",
                    subtitle = "Runs JioTV Go automatically when app opens",
                    checked = settings.jioAutoStart,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(jioAutoStart = v) } }
                )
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
                        subtitle = "Share JioTV Go M3U playlist with other devices on LAN",
                        checked = settings.jioPublicLan,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(jioPublicLan = v) } }
                    )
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

                Text("Default JioTV Quality", color = TextSecondary, fontSize = 12.sp)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(JioTvQuality.entries) { q ->
                        FilterChip(
                            selected = settings.jioDefaultQuality == q,
                            onClick = { onUpdateSettings { it.copy(jioDefaultQuality = q) } },
                            label = { Text(q.label, fontSize = 12.sp) }
                        )
                    }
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
                    Text("Apply & Restart Server", color = BgDeep, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Playback Section
        item {
            SectionCard("Playback") {
                Text("Default Aspect Ratio", color = TextSecondary, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AspectRatioMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.defaultAspectRatio == mode,
                            onClick = { onUpdateSettings { it.copy(defaultAspectRatio = mode) } },
                            label = { Text(mode.label, fontSize = 12.sp) }
                        )
                    }
                }
                SwitchRow(
                    title = "Auto-reconnect on error",
                    subtitle = "Automatically retries dropped live streams",
                    checked = settings.autoReconnect,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(autoReconnect = v) } }
                )
                OutlinedTextField(
                    value = uaDraft,
                    onValueChange = { uaDraft = it },
                    label = { Text("Custom User-Agent (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = { onUpdateSettings { it.copy(customUserAgent = uaDraft.trim()) } },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Save User-Agent") }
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
                        ) { Text("Set PIN", color = BgDeep, fontWeight = FontWeight.Bold) }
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
                OutlinedButton(onClick = onResetEdits, modifier = Modifier.fillMaxWidth()) {
                    Text("Reset All Custom Edits & Favorites", color = AccentLive)
                }
            }
        }

        item {
            Column(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("JioM3U IPTV v1.5.0", color = TextSecondary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                Text("Bundled JioTV Go v3.22.0 • Media3 ExoPlayer • M3U/Xtream/XMLTV", color = TextMuted, fontSize = 11.sp)
            }
        }
    }

    if (showPinDialog) {
        SetPinDialog(onDismiss = { showPinDialog = false }, onSavePin = onSetPin)
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(BgCard)
            .border(1.dp, BorderSubtle, RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(title, color = AccentCyan, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(0.dp))
        content()
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, color = TextPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = TextMuted, fontSize = 11.sp)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
