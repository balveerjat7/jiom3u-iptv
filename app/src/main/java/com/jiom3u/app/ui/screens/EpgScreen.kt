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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jiom3u.app.model.Channel
import com.jiom3u.app.model.EpgProgram
import com.jiom3u.app.ui.components.CatchupScheduleDialog
import com.jiom3u.app.ui.theme.AccentCyan
import com.jiom3u.app.ui.theme.AccentGreen
import com.jiom3u.app.ui.theme.BgCard
import com.jiom3u.app.ui.theme.BgDeep
import com.jiom3u.app.ui.theme.BgElevated
import com.jiom3u.app.ui.theme.BorderSubtle
import com.jiom3u.app.ui.theme.TextMuted
import com.jiom3u.app.ui.theme.TextPrimary
import com.jiom3u.app.ui.theme.TextSecondary
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun EpgScreen(
    channels: List<Channel>,
    nowPlayingLookup: (Channel) -> EpgProgram?,
    onSyncJioEpg: () -> Unit,
    onLoadSchedule: suspend (Channel, Int) -> List<EpgProgram>,
    onPlayLive: (Channel) -> Unit,
    onPlayCatchup: (Channel, EpgProgram) -> Unit
) {
    val scope = rememberCoroutineScope()
    var dayOffset by remember { mutableIntStateOf(0) }
    var scheduleChannel by remember { mutableStateOf<Channel?>(null) }
    var scheduleList by remember { mutableStateOf<List<EpgProgram>>(emptyList()) }
    var scheduleLoading by remember { mutableStateOf(false) }

    val timeFmt = remember { SimpleDateFormat("hh:mm a", Locale.getDefault()) }
    val dayChips = listOf(0 to "Today", -1 to "Yesterday", -2 to "2 Days Ago", 1 to "Tomorrow")

    Column(
        modifier = Modifier.fillMaxSize().background(BgDeep)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = AccentCyan, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("TV Guide & Catch-up", style = MaterialTheme.typography.headlineSmall)
                Text("Tap any channel for full schedule & past shows", style = MaterialTheme.typography.bodySmall)
            }
            IconButton(onClick = onSyncJioEpg) {
                Icon(Icons.Default.Refresh, contentDescription = "Refresh EPG", tint = AccentCyan)
            }
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(dayChips) { (offset, label) ->
                FilterChip(
                    selected = dayOffset == offset,
                    onClick = { dayOffset = offset },
                    label = { Text(label, fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AccentCyan.copy(alpha = 0.22f),
                        selectedLabelColor = AccentCyan
                    )
                )
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(channels.take(250), key = { "epg_${it.id}" }) { ch ->
                val nowProg = nowPlayingLookup(ch)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(BgCard)
                        .border(1.dp, BorderSubtle, RoundedCornerShape(14.dp))
                        .clickable {
                            scheduleChannel = ch
                            scheduleLoading = true
                            scheduleList = emptyList()
                            scope.launch {
                                scheduleList = onLoadSchedule(ch, dayOffset)
                                scheduleLoading = false
                            }
                        }
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ChannelLogoBox(ch, sizeDp = 42)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                ch.name,
                                color = TextPrimary,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (ch.isCatchupAvailable) MiniBadge("CATCH-UP", AccentGreen)
                        }
                        Spacer(Modifier.height(2.dp))
                        if (nowProg != null) {
                            Text(
                                nowProg.title,
                                color = AccentCyan,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(3.dp))
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                LinearProgressIndicator(
                                    progress = { nowProg.progressAt(System.currentTimeMillis()) },
                                    modifier = Modifier.weight(1f).height(3.dp).clip(RoundedCornerShape(2.dp)),
                                    color = AccentCyan,
                                    trackColor = BgElevated
                                )
                                Text(
                                    timeFmt.format(Date(nowProg.endMs)),
                                    color = TextMuted,
                                    fontSize = 10.sp
                                )
                            }
                        } else {
                            Text("Tap to view schedule", color = TextMuted, fontSize = 11.5.sp)
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "LIVE",
                        color = AccentCyan,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(AccentCyan.copy(alpha = 0.14f))
                            .clickable { onPlayLive(ch) }
                            .padding(horizontal = 8.dp, vertical = 5.dp)
                    )
                }
            }
        }
    }

    scheduleChannel?.let { ch ->
        CatchupScheduleDialog(
            channel = ch,
            programs = scheduleList,
            loading = scheduleLoading,
            onDismiss = { scheduleChannel = null },
            onPlayCatchup = { p -> onPlayCatchup(ch, p) }
        )
    }
}
