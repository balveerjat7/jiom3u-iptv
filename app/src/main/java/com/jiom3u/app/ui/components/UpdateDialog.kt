package com.jiom3u.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jiom3u.app.BuildConfig
import com.jiom3u.app.data.UpdateDownloadState
import com.jiom3u.app.data.UpdateInfo
import com.jiom3u.app.ui.screens.MiniBadge
import com.jiom3u.app.ui.theme.AccentAmber
import com.jiom3u.app.ui.theme.AccentCyan
import com.jiom3u.app.ui.theme.AccentGreen
import com.jiom3u.app.ui.theme.AccentLive
import com.jiom3u.app.ui.theme.BgCard
import com.jiom3u.app.ui.theme.BgElevated
import com.jiom3u.app.ui.theme.BorderSubtle
import com.jiom3u.app.ui.theme.OnAccent
import com.jiom3u.app.ui.theme.TextMuted
import com.jiom3u.app.ui.theme.TextPrimary
import com.jiom3u.app.ui.theme.TextSecondary
import java.util.Locale

@Composable
fun UpdateDialog(
    updateInfo: UpdateInfo,
    downloadState: UpdateDownloadState,
    canInstallPackages: Boolean,
    onStartDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onInstallNow: () -> Unit,
    onOpenInstallPermission: () -> Unit,
    onDismiss: () -> Unit
) {
    val uriHandler = LocalUriHandler.current
    val isDownloading = downloadState is UpdateDownloadState.Downloading

    AlertDialog(
        onDismissRequest = { if (!isDownloading) onDismiss() },
        containerColor = BgCard,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(AccentGreen.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.SystemUpdate,
                        contentDescription = null,
                        tint = AccentGreen,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Update Available!", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            "v${BuildConfig.VERSION_NAME} → v${updateInfo.versionName}",
                            color = AccentCyan,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (updateInfo.sizeBytes > 0L) {
                            MiniBadge(formatBytes(updateInfo.sizeBytes), AccentGreen)
                        }
                    }
                }
                IconButton(onClick = { runCatching { uriHandler.openUri(updateInfo.apkUrl) } }) {
                    Icon(
                        Icons.Default.OpenInBrowser,
                        contentDescription = "Open in browser",
                        tint = TextSecondary,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (updateInfo.notes.isNotBlank()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 180.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(BgElevated)
                            .border(1.dp, BorderSubtle, RoundedCornerShape(12.dp))
                            .verticalScroll(rememberScrollState())
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("What's new", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text(
                            updateInfo.notes.replace("**", "").replace("### ", "").replace("## ", ""),
                            color = TextSecondary,
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp
                        )
                    }
                }

                when (downloadState) {
                    is UpdateDownloadState.Idle -> {
                        Text(
                            "Download and install directly inside the app — your playlists and settings will be preserved.",
                            color = TextMuted,
                            fontSize = 11.5.sp
                        )
                    }
                    is UpdateDownloadState.Downloading -> {
                        val pct = (downloadState.progress * 100).toInt()
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (downloadState.totalBytes > 0L) {
                                LinearProgressIndicator(
                                    progress = { downloadState.progress },
                                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp)),
                                    color = AccentGreen,
                                    trackColor = BgElevated
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        "${formatBytes(downloadState.downloadedBytes)} / ${formatBytes(downloadState.totalBytes)}",
                                        color = TextSecondary,
                                        fontSize = 11.5.sp
                                    )
                                    Text("$pct%", color = AccentGreen, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                }
                            } else {
                                LinearProgressIndicator(
                                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp)),
                                    color = AccentGreen,
                                    trackColor = BgElevated
                                )
                                Text(
                                    "Downloading... ${formatBytes(downloadState.downloadedBytes)}",
                                    color = TextSecondary,
                                    fontSize = 11.5.sp
                                )
                            }
                        }
                    }
                    is UpdateDownloadState.ReadyToInstall -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background((if (canInstallPackages) AccentGreen else AccentAmber).copy(alpha = 0.14f))
                                .border(
                                    1.dp,
                                    (if (canInstallPackages) AccentGreen else AccentAmber).copy(alpha = 0.5f),
                                    RoundedCornerShape(12.dp)
                                )
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                if (canInstallPackages) "Download complete! Ready to install."
                                else "Download complete! Allow 'Install unknown apps' once to install.",
                                color = if (canInstallPackages) AccentGreen else AccentAmber,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                downloadState.apkFile.name,
                                color = TextMuted,
                                fontSize = 10.5.sp
                            )
                        }
                    }
                    is UpdateDownloadState.Error -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(AccentLive.copy(alpha = 0.12f))
                                .border(1.dp, AccentLive.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                                .padding(10.dp)
                        ) {
                            Text("Download failed", color = AccentLive, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text(downloadState.message, color = TextSecondary, fontSize = 11.sp)
                        }
                    }
                }
            }
        },
        confirmButton = {
            when (downloadState) {
                is UpdateDownloadState.Idle -> {
                    Button(
                        onClick = onStartDownload,
                        colors = ButtonDefaults.buttonColors(containerColor = AccentGreen)
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, tint = OnAccent, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Download & Install", color = OnAccent, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                    }
                }
                is UpdateDownloadState.Downloading -> {
                    OutlinedButton(onClick = onCancelDownload) {
                        Text("Cancel", color = AccentLive)
                    }
                }
                is UpdateDownloadState.ReadyToInstall -> {
                    if (canInstallPackages) {
                        Button(
                            onClick = onInstallNow,
                            colors = ButtonDefaults.buttonColors(containerColor = AccentGreen)
                        ) {
                            Icon(Icons.Default.InstallMobile, contentDescription = null, tint = OnAccent, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Install Now", color = OnAccent, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                        }
                    } else {
                        Button(
                            onClick = onOpenInstallPermission,
                            colors = ButtonDefaults.buttonColors(containerColor = AccentCyan)
                        ) {
                            Text("Allow Install", color = OnAccent, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                        }
                    }
                }
                is UpdateDownloadState.Error -> {
                    Button(
                        onClick = onStartDownload,
                        colors = ButtonDefaults.buttonColors(containerColor = AccentCyan)
                    ) {
                        Text("Retry", color = OnAccent, fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
        dismissButton = {
            when (downloadState) {
                is UpdateDownloadState.Downloading -> Unit
                is UpdateDownloadState.ReadyToInstall -> {
                    if (!canInstallPackages) {
                        TextButton(onClick = onInstallNow) {
                            Text("Install", color = AccentCyan)
                        }
                    } else {
                        TextButton(onClick = onDismiss) {
                            Text("Later", color = TextSecondary)
                        }
                    }
                }
                else -> {
                    TextButton(onClick = onDismiss) {
                        Text("Later", color = TextSecondary)
                    }
                }
            }
        }
    )
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 MB"
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1.0) {
        String.format(Locale.US, "%.1f MB", mb)
    } else {
        String.format(Locale.US, "%.0f KB", bytes / 1024.0)
    }
}
