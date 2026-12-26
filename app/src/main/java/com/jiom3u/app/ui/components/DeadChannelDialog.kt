package com.jiom3u.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jiom3u.app.model.Channel
import com.jiom3u.app.ui.DeadCheckUiState
import com.jiom3u.app.ui.theme.AccentCyan
import com.jiom3u.app.ui.theme.AccentGreen
import com.jiom3u.app.ui.theme.AccentLive
import com.jiom3u.app.ui.theme.BgCard
import com.jiom3u.app.ui.theme.BgDeep
import com.jiom3u.app.ui.theme.BorderSubtle
import com.jiom3u.app.ui.theme.OnAccent
import com.jiom3u.app.ui.theme.TextMuted
import com.jiom3u.app.ui.theme.TextPrimary
import com.jiom3u.app.ui.theme.TextSecondary

@Composable
fun DeadChannelDialog(
    state: DeadCheckUiState,
    onStop: () -> Unit,
    onHideSelected: (List<Channel>) -> Unit,
    onDismiss: () -> Unit
) {
    // Default every discovered dead channel to checked so 1 tap hides them all
    val selectedIds = remember(state.scopeLabel) { mutableStateMapOf<String, Boolean>() }
    LaunchedEffect(state.deadResults.size) {
        state.deadResults.forEach { res ->
            if (!selectedIds.containsKey(res.channel.id)) {
                selectedIds[res.channel.id] = true
            }
        }
    }

    val chosenChannels = state.deadResults.map { it.channel }.filter { selectedIds[it.id] == true }
    val progress = if (state.total > 0) state.checked.toFloat() / state.total.toFloat() else 0f

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = BgCard,
        title = {
            Column {
                Text("Dead Channel Checker", color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Text(state.scopeLabel, color = AccentCyan, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (state.total == 0 && !state.isRunning) {
                    Text(
                        "No Free IPTV / M3U / Xtream channels found to check. (JioTV channels are skipped.)",
                        color = TextSecondary,
                        fontSize = 12.5.sp
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        LinearProgressIndicator(
                            progress = { progress.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(4.dp)),
                            color = if (state.isRunning) AccentCyan else AccentGreen,
                            trackColor = BgDeep
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                if (state.isRunning) "Checking ${state.checked}/${state.total}..." else "Checked ${state.checked}/${state.total}",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                            Text(
                                "Working: ${state.aliveCount} • Dead: ${state.deadResults.size}" +
                                    if (state.skippedCount > 0) " • Skip: ${state.skippedCount}" else "",
                                color = TextPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    if (state.deadResults.isEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(BgDeep)
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = AccentGreen,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                if (state.isRunning) "Scanning streams... no dead channels yet." else "All checked channels appear reachable!",
                                color = TextSecondary,
                                fontSize = 12.sp
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Select dead channels to hide:",
                                color = TextSecondary,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                if (chosenChannels.size == state.deadResults.size) "Unselect All" else "Select All",
                                color = AccentCyan,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.clickable {
                                    val target = chosenChannels.size != state.deadResults.size
                                    state.deadResults.forEach { selectedIds[it.channel.id] = target }
                                }
                            )
                        }

                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 80.dp, max = 260.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(BgDeep)
                                .border(1.dp, BorderSubtle, RoundedCornerShape(10.dp)),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            items(state.deadResults, key = { it.channel.id }) { res ->
                                val checked = selectedIds[res.channel.id] == true
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { selectedIds[res.channel.id] = !checked }
                                        .padding(horizontal = 6.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = checked,
                                        onCheckedChange = { selectedIds[res.channel.id] = it },
                                        colors = CheckboxDefaults.colors(checkedColor = AccentLive, uncheckedColor = TextMuted),
                                        modifier = Modifier.size(32.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            res.channel.name,
                                            color = TextPrimary,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            res.channel.group,
                                            color = TextMuted,
                                            fontSize = 10.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(AccentLive.copy(alpha = 0.16f))
                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = AccentLive, modifier = Modifier.size(11.dp))
                                        Text(res.reason, color = AccentLive, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                    }
                                }
                            }
                        }

                        Text(
                            "Hidden channels can be restored anytime in Settings → Hidden Channels.",
                            color = TextMuted,
                            fontSize = 10.5.sp
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (chosenChannels.isNotEmpty()) {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = AccentLive, contentColor = Color.White),
                    onClick = { onHideSelected(chosenChannels) }
                ) {
                    Icon(Icons.Default.VisibilityOff, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Hide (${chosenChannels.size})", fontWeight = FontWeight.Bold)
                }
            } else if (!state.isRunning) {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = AccentCyan, contentColor = OnAccent),
                    onClick = onDismiss
                ) {
                    Text("Done", fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            if (state.isRunning) {
                TextButton(onClick = onStop) {
                    Text("Stop", color = AccentLive, fontWeight = FontWeight.SemiBold)
                }
            } else if (chosenChannels.isNotEmpty()) {
                TextButton(onClick = onDismiss) {
                    Text("Close", color = TextSecondary)
                }
            }
        }
    )
}
