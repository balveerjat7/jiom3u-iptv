package com.jiom3u.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.jiom3u.app.model.Channel
import com.jiom3u.app.ui.theme.AccentAmber
import com.jiom3u.app.ui.theme.AccentCyan
import com.jiom3u.app.ui.theme.AccentGreen
import com.jiom3u.app.ui.theme.AccentIndigo
import com.jiom3u.app.ui.theme.BgCard
import com.jiom3u.app.ui.theme.BgDeep
import com.jiom3u.app.ui.theme.BgElevated
import com.jiom3u.app.ui.theme.BorderSubtle
import com.jiom3u.app.ui.theme.TextMuted
import com.jiom3u.app.ui.theme.TextPrimary
import com.jiom3u.app.ui.theme.TextSecondary

/**
 * Dialog for browsing, previewing, and restoring hidden channels.
 * Tapping a channel card plays/previews it directly (same as Live TV, no separate Play button).
 */
@Composable
fun HiddenChannelsDialog(
    hiddenChannels: List<Channel>,
    activeChannelId: String?,
    onPreviewChannel: (Channel) -> Unit,
    onUnhideChannel: (Channel) -> Unit,
    onUnhideAll: () -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var selectedLang by remember { mutableStateOf("All") }
    var langMenuOpen by remember { mutableStateOf(false) }
    var confirmUnhideAll by remember { mutableStateOf(false) }

    val availableLanguages = remember(hiddenChannels) {
        val langs = hiddenChannels.map { it.language }.filter { it.isNotBlank() }.distinct().sorted()
        listOf("All") + langs
    }
    if (selectedLang != "All" && selectedLang !in availableLanguages) {
        selectedLang = "All"
    }

    val filtered = remember(hiddenChannels, query, selectedLang) {
        val trimmed = query.trim()
        hiddenChannels.filter { ch ->
            if (selectedLang != "All" && !ch.language.equals(selectedLang, ignoreCase = true)) {
                return@filter false
            }
            if (trimmed.isNotBlank()) {
                ch.name.contains(trimmed, ignoreCase = true) ||
                    ch.group.contains(trimmed, ignoreCase = true) ||
                    ch.language.contains(trimmed, ignoreCase = true)
            } else {
                true
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .heightIn(max = 620.dp),
            shape = RoundedCornerShape(18.dp),
            color = BgDeep,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, BorderSubtle, RoundedCornerShape(18.dp))
                    .padding(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.VisibilityOff,
                        contentDescription = null,
                        tint = AccentAmber,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Hidden Channels (${hiddenChannels.size})",
                            color = TextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Tap a channel to preview • Restore with eye icon",
                            color = TextMuted,
                            fontSize = 11.sp
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = TextSecondary, modifier = Modifier.size(18.dp))
                    }
                }

                Spacer(Modifier.height(10.dp))

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search hidden channels...", fontSize = 13.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = BgCard,
                        unfocusedContainerColor = BgCard,
                        focusedBorderColor = AccentCyan,
                        unfocusedBorderColor = BorderSubtle
                    ),
                    leadingIcon = {
                        Icon(Icons.Default.Search, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(18.dp))
                    },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Default.Close, contentDescription = "Clear", tint = TextSecondary, modifier = Modifier.size(16.dp))
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (availableLanguages.size > 1) {
                        Box(modifier = Modifier.weight(1f)) {
                            val langActive = selectedLang != "All"
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (langActive) AccentIndigo.copy(alpha = 0.22f) else BgCard)
                                    .border(1.dp, if (langActive) AccentIndigo else BorderSubtle, RoundedCornerShape(10.dp))
                                    .clickable { langMenuOpen = true }
                                    .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    if (selectedLang == "All") "Language: All" else selectedLang,
                                    color = if (langActive) AccentIndigo else TextPrimary,
                                    fontSize = 11.5.sp,
                                    fontWeight = if (langActive) FontWeight.SemiBold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    Icons.Default.ArrowDropDown,
                                    contentDescription = "Filter language",
                                    tint = if (langActive) AccentIndigo else TextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            DropdownMenu(
                                expanded = langMenuOpen,
                                onDismissRequest = { langMenuOpen = false },
                                modifier = Modifier.background(BgCard).heightIn(max = 260.dp)
                            ) {
                                availableLanguages.forEach { lang ->
                                    val isSel = lang == selectedLang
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
                                            langMenuOpen = false
                                            selectedLang = lang
                                        }
                                    )
                                }
                            }
                        }
                    } else {
                        Spacer(Modifier.weight(1f))
                    }

                    if (hiddenChannels.isNotEmpty()) {
                        TextButton(
                            onClick = { confirmUnhideAll = true },
                            colors = ButtonDefaults.textButtonColors(contentColor = AccentCyan),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text("Unhide All", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))

                if (filtered.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            if (hiddenChannels.isEmpty()) "No hidden channels" else "No matches for current filter",
                            color = TextMuted,
                            fontSize = 13.sp
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false),
                        verticalArrangement = Arrangement.spacedBy(7.dp),
                        contentPadding = PaddingValues(vertical = 4.dp)
                    ) {
                        items(filtered, key = { it.id }) { ch ->
                            val isPlaying = ch.id == activeChannelId
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isPlaying) AccentCyan.copy(alpha = 0.14f) else BgCard)
                                    .border(
                                        width = if (isPlaying) 1.4.dp else 0.7.dp,
                                        color = if (isPlaying) AccentCyan else BorderSubtle.copy(alpha = 0.8f),
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .clickable {
                                        onPreviewChannel(ch)
                                        onDismiss()
                                    }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ChannelLogoBox(ch, sizeDp = 42, isHighlighted = isPlaying)
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Text(
                                            ch.name,
                                            color = if (isPlaying) AccentCyan else TextPrimary,
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (isPlaying) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(4.dp))
                                                    .background(AccentGreen)
                                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                                            ) {
                                                Text(
                                                    "PLAYING",
                                                    color = BgDeep,
                                                    fontSize = 7.5.sp,
                                                    fontWeight = FontWeight.ExtraBold
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        buildString {
                                            append(ch.group.ifBlank { "General" })
                                            if (ch.language.isNotBlank()) append(" • ${ch.language}")
                                        },
                                        color = TextMuted,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { onUnhideChannel(ch) },
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(BgElevated)
                                ) {
                                    Icon(
                                        Icons.Default.Visibility,
                                        contentDescription = "Unhide ${ch.name}",
                                        tint = AccentCyan,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirmUnhideAll) {
        AlertDialog(
            onDismissRequest = { confirmUnhideAll = false },
            containerColor = BgCard,
            title = { Text("Unhide all channels?", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Restore all ${hiddenChannels.size} hidden channel${if (hiddenChannels.size == 1) "" else "s"} back to Live TV?",
                    color = TextSecondary,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmUnhideAll = false
                        onUnhideAll()
                    }
                ) {
                    Text("Unhide All", color = AccentCyan, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmUnhideAll = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}
